// Run a fixed, non-travel prompt and report timings from llama.cpp via JNI.
#include <jni.h>
#include "llama.h"
#include <chrono>
#include <functional>
#include <memory>
#include <mutex>
#include <stdexcept>
#include <string>
#include <vector>

namespace {
using Clock = std::chrono::steady_clock;
using Model = std::unique_ptr<llama_model, decltype(&llama_model_free)>;
using Context = std::unique_ptr<llama_context, decltype(&llama_free)>;
using Sampler = std::unique_ptr<llama_sampler, decltype(&llama_sampler_free)>;
using Batch = std::unique_ptr<llama_batch_ext, decltype(&llama_batch_ext_free)>;

void set_batch(llama_batch_ext *batch, const std::vector<llama_token> &tokens, int position) {
    llama_batch_ext_clear(batch);
    for (size_t i = 0; i < tokens.size(); ++i) {
        const int index = llama_batch_ext_add_token(batch, 0, tokens[i]);
        const llama_pos pos = position + static_cast<int>(i);
        if (index < 0 || !llama_batch_ext_set_pos(batch, index, &pos)) {
            throw std::runtime_error("Could not prepare token batch");
        }
    }
    if (!llama_batch_ext_set_output_logits(batch, static_cast<int>(tokens.size()) - 1, true)) {
        throw std::runtime_error("Could not request output logits");
    }
}

std::string benchmark(const std::string &path, const std::function<void(const std::string &)> &emit) {
    static std::once_flag backend_once;
    std::call_once(backend_once, llama_backend_init);
    // This is intentionally not a travel question or advice.
    const std::string prompt = "<start_of_turn>user\nDescribe the sky in one sentence."
                               "<end_of_turn>\n<start_of_turn>model\n";
    auto model_params = llama_model_default_params();
    model_params.n_gpu_layers = 0;
    Model model(llama_model_load_from_file(path.c_str(), model_params), llama_model_free);
    if (!model) throw std::runtime_error("Model could not be loaded");
    const llama_vocab *vocab = llama_model_get_vocab(model.get());
    int n = -llama_tokenize(vocab, prompt.c_str(), prompt.size(), nullptr, 0, true, true);
    if (n <= 0 || n + 120 > 1024) throw std::runtime_error("Invalid prompt size");
    std::vector<llama_token> tokens(n);
    if (llama_tokenize(vocab, prompt.c_str(), prompt.size(), tokens.data(), n, true, true) != n)
        throw std::runtime_error("Tokenization failed");
    auto params = llama_context_default_params();
    params.n_ctx = 1024;
    params.n_batch = 1024;
    Context ctx(llama_init_from_model(model.get(), params), llama_free);
    if (!ctx) throw std::runtime_error("Context could not be created");
    Sampler sampler(llama_sampler_chain_init(llama_sampler_chain_default_params()), llama_sampler_free);
    if (!sampler) throw std::runtime_error("Sampler could not be created");
    llama_sampler_chain_add(sampler.get(), llama_sampler_init_greedy());
    Batch batch(llama_batch_ext_init(ctx.get()), llama_batch_ext_free);
    if (!batch) throw std::runtime_error("Batch could not be created");
    set_batch(batch.get(), tokens, 0);

    const auto start = Clock::now();
    auto first = start, last = start;
    int count = 0, position = n;
    std::string answer;
    for (int i = 0; i < 120; ++i) {
        if (llama_process(ctx.get(), LLAMA_PROCESS_TYPE_DECODE, batch.get()) != 0)
            throw std::runtime_error("Model inference failed");
        const llama_token token = llama_sampler_sample(sampler.get(), ctx.get(), -1);
        if (llama_vocab_is_eog(vocab, token)) break;
        const auto now = Clock::now();
        if (count == 0) first = now;
        last = now;
        ++count;
        char buffer[256];
        int length = llama_token_to_piece(vocab, token, buffer, sizeof(buffer), 0, false);
        if (length < 0) throw std::runtime_error("Token conversion failed");
        answer.append(buffer, length);
        emit(answer);
        set_batch(batch.get(), std::vector<llama_token>{token}, position++);
    }
    if (!count) throw std::runtime_error("Model generated no tokens");
    const auto first_ms = std::chrono::duration<double, std::milli>(first - start).count();
    const auto decode_ms = std::chrono::duration<double, std::milli>(last - first).count();
    return std::to_string(first_ms) + "\t" + std::to_string(decode_ms) + "\t" +
           std::to_string(count) + "\n" + answer;
}
}  // namespace

extern "C" JNIEXPORT jbyteArray JNICALL
Java_org_ghumighumi_llm_NativeRunner_run(JNIEnv *env, jobject, jstring model_path, jobject callback) {
    if (!model_path || !callback) return nullptr;
    const char *path = env->GetStringUTFChars(model_path, nullptr);
    if (!path) return nullptr;
    std::string owned_path(path);
    env->ReleaseStringUTFChars(model_path, path);
    try {
        const jmethodID on_text = env->GetMethodID(env->GetObjectClass(callback), "onText", "([B)V");
        if (!on_text) return nullptr;
        const auto emit = [&](const std::string &text) {
            auto bytes = env->NewByteArray(static_cast<jsize>(text.size()));
            if (!bytes) throw std::runtime_error("Could not allocate token output");
            env->SetByteArrayRegion(bytes, 0, text.size(), reinterpret_cast<const jbyte *>(text.data()));
            env->CallVoidMethod(callback, on_text, bytes);
            env->DeleteLocalRef(bytes);
            if (env->ExceptionCheck()) throw std::runtime_error("Token callback failed");
        };
        const std::string result = benchmark(owned_path, emit);
        auto bytes = env->NewByteArray(static_cast<jsize>(result.size()));
        if (bytes) env->SetByteArrayRegion(bytes, 0, result.size(),
            reinterpret_cast<const jbyte *>(result.data()));
        return bytes;
    } catch (const std::exception &e) {
        if (!env->ExceptionCheck()) env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), e.what());
        return nullptr;
    }
}
