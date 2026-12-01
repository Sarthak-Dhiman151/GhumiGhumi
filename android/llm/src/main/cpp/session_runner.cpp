// Experimental session API. No application answer is released through this bridge yet.
#include <jni.h>
#include "llama.h"
#include "backend_init.h"
#include <algorithm>
#include <atomic>
#include <cstdint>
#include <limits>
#include <memory>
#include <mutex>
#include <stdexcept>
#include <string>
#include <unordered_map>
#include <vector>

namespace {
using Model = std::unique_ptr<llama_model, decltype(&llama_model_free)>;
using Context = std::unique_ptr<llama_context, decltype(&llama_free)>;
using Sampler = std::unique_ptr<llama_sampler, decltype(&llama_sampler_free)>;
using Batch = std::unique_ptr<llama_batch_ext, decltype(&llama_batch_ext_free)>;
constexpr int kContext = 1024, kReply = 120, kMaxBytes = 16384;
struct Session {
    std::atomic<bool> cancelled{false};
    int profile = 0;
    std::mutex generation;
    Model model{nullptr, llama_model_free};
    Context ctx{nullptr, llama_free};
};
std::mutex registry_mutex;
std::unordered_map<jlong, std::shared_ptr<Session>> registry;
std::atomic<jlong> next_id{1};

bool aborted(void *data) { return static_cast<Session *>(data)->cancelled.load(); }
std::shared_ptr<Session> get(jlong id) {
    std::lock_guard<std::mutex> guard(registry_mutex);
    auto item = registry.find(id);
    if (item == registry.end()) throw std::runtime_error("Inference session is closed");
    return item->second;
}
void fail(JNIEnv *env, const char *message) {
    if (!env->ExceptionCheck()) env->ThrowNew(env->FindClass("java/lang/IllegalStateException"), message);
}
void set_batch(llama_batch_ext *batch, const std::vector<llama_token> &tokens, int pos) {
    llama_batch_ext_clear(batch);
    for (size_t i = 0; i < tokens.size(); ++i) {
        const int index = llama_batch_ext_add_token(batch, 0, tokens[i]);
        const llama_pos position = pos + static_cast<int>(i);
        if (index < 0 || !llama_batch_ext_set_pos(batch, index, &position)) throw std::runtime_error("Invalid token batch");
    }
    if (tokens.empty() || !llama_batch_ext_set_output_logits(batch, static_cast<int>(tokens.size()) - 1, true))
        throw std::runtime_error("Could not request logits");
}
std::string format_prompt(const llama_model *model, const std::string &content) {
    const char *tmpl = llama_model_chat_template(model, nullptr);
    if (!tmpl || !*tmpl) throw std::runtime_error("GGUF has no supported embedded chat template");
    const llama_chat_message message{"user", content.c_str()};
    std::vector<char> buffer(std::min<size_t>(65536, content.size() * 3 + 4096));
    int count = llama_chat_apply_template(tmpl, &message, 1, true, buffer.data(), buffer.size());
    if (count <= 0 || count > 65536) throw std::runtime_error("Unsupported chat template");
    if (count > static_cast<int>(buffer.size())) {
        buffer.resize(static_cast<size_t>(count) + 1);
        const int second = llama_chat_apply_template(tmpl, &message, 1, true, buffer.data(), buffer.size());
        if (second != count) throw std::runtime_error("Chat template formatting failed");
    }
    return std::string(buffer.data(), static_cast<size_t>(count));
}
}

extern "C" JNIEXPORT jlong JNICALL
Java_org_ghumighumi_llm_NativeSessions_nativeOpen(JNIEnv *env, jobject, jstring path, jint profile) {
    if (profile < 0 || profile > 2) { fail(env, "Invalid inference profile"); return 0; }
    if (!path) { fail(env, "Missing model path"); return 0; }
    const char *chars = env->GetStringUTFChars(path, nullptr);
    if (!chars) return 0;
    std::string model_path(chars);
    env->ReleaseStringUTFChars(path, chars);
    try {
        ghumi_initialize_backend();
        auto session = std::make_shared<Session>();
        session->profile = profile;
        auto model_params = llama_model_default_params();
        model_params.n_gpu_layers = 0;
        session->model.reset(llama_model_load_from_file(model_path.c_str(), model_params));
        if (!session->model) throw std::runtime_error("Model could not be loaded");
        if (!llama_model_chat_template(session->model.get(), nullptr)) throw std::runtime_error("GGUF lacks a chat template");
        auto params = llama_context_default_params();
        params.n_ctx = kContext;
        params.n_batch = kContext;
        params.abort_callback = aborted;
        params.abort_callback_data = session.get();
        session->ctx.reset(llama_init_from_model(session->model.get(), params));
        if (!session->ctx) throw std::runtime_error("Model context could not be created");
        const jlong id = next_id.fetch_add(1);
        if (id <= 0) throw std::runtime_error("Session identifier exhausted");
        std::lock_guard<std::mutex> guard(registry_mutex);
        registry.emplace(id, session);
        return id;
    } catch (const std::exception &e) { fail(env, e.what()); return 0; }
}

extern "C" JNIEXPORT jboolean JNICALL
Java_org_ghumighumi_llm_NativeSessions_nativeGenerate(JNIEnv *env, jobject, jlong id, jbyteArray bytes, jobject callback) {
    if (!bytes || !callback) { fail(env, "Missing inference input"); return JNI_FALSE; }
    const jsize size = env->GetArrayLength(bytes);
    if (size <= 0 || size > kMaxBytes) { fail(env, "Invalid input size"); return JNI_FALSE; }
    try {
        auto session = get(id); // Shared ownership prevents close/cancel from freeing a live context.
        std::lock_guard<std::mutex> lock(session->generation);
        if (session->cancelled.load()) return JNI_FALSE;
        std::string content(static_cast<size_t>(size), '\0');
        env->GetByteArrayRegion(bytes, 0, size, reinterpret_cast<jbyte *>(&content[0]));
        if (env->ExceptionCheck()) return JNI_FALSE;
        if (content.find('\0') != std::string::npos) throw std::runtime_error("NUL in input");
        auto formatted = format_prompt(session->model.get(), content);
        // llama.cpp detects the Qwen3 template as ChatML; explicitly request non-thinking output.
        if (session->profile == 1) formatted += "<think>\n\n</think>\n\n";
        const llama_vocab *vocab = llama_model_get_vocab(session->model.get());
        const int result = llama_tokenize(vocab, formatted.data(), formatted.size(), nullptr, 0, true, true);
        if (result >= 0 || result == std::numeric_limits<int>::min()) throw std::runtime_error("Tokenization failed");
        const int n = -result;
        if (n <= 0 || n + kReply > kContext) throw std::runtime_error("Context exceeds token budget");
        std::vector<llama_token> tokens(n);
        if (llama_tokenize(vocab, formatted.data(), formatted.size(), tokens.data(), n, true, true) != n)
            throw std::runtime_error("Tokenization failed");
        const jmethodID on_text = env->GetMethodID(env->GetObjectClass(callback), "onText", "([B)V");
        if (!on_text) return JNI_FALSE;
        llama_memory_clear(llama_get_memory(session->ctx.get()), true);
        Sampler sampler(llama_sampler_chain_init(llama_sampler_chain_default_params()), llama_sampler_free);
        if (!sampler) throw std::runtime_error("Sampler unavailable");
        if (session->profile == 1 || session->profile == 2) {
            // Qwen3 non-thinking and Bharat card defaults; these are not quality/safety guarantees.
            const bool qwen = session->profile == 1;
            llama_sampler_chain_add(sampler.get(), llama_sampler_init_penalties(
                llama_vocab_n_tokens(vocab), 64, qwen ? 1.0f : 1.25f, 0.0f, qwen ? 1.5f : 0.0f));
            llama_sampler_chain_add(sampler.get(), llama_sampler_init_top_k(20));
            llama_sampler_chain_add(sampler.get(), llama_sampler_init_top_p(qwen ? 0.8f : 0.85f, 1));
            llama_sampler_chain_add(sampler.get(), llama_sampler_init_temp(qwen ? 0.7f : 0.3f));
            llama_sampler_chain_add(sampler.get(), llama_sampler_init_dist(LLAMA_DEFAULT_SEED));
        } else {
            llama_sampler_chain_add(sampler.get(), llama_sampler_init_greedy());
        }
        Batch batch(llama_batch_ext_init(session->ctx.get()), llama_batch_ext_free);
        if (!batch) throw std::runtime_error("Batch unavailable");
        set_batch(batch.get(), tokens, 0);
        std::string answer;
        int position = n;
        for (int i = 0; i < kReply && !session->cancelled.load(); ++i) {
            const int status = llama_process(session->ctx.get(), LLAMA_PROCESS_TYPE_DECODE, batch.get());
            if (session->cancelled.load()) return JNI_FALSE;
            if (status != 0) throw std::runtime_error("Inference failed");
            const llama_token token = llama_sampler_sample(sampler.get(), session->ctx.get(), -1);
            if (llama_vocab_is_eog(vocab, token)) break;
            char piece[256];
            const int length = llama_token_to_piece(vocab, token, piece, sizeof(piece), 0, false);
            if (length < 0) throw std::runtime_error("Token piece too large");
            answer.append(piece, length);
            auto output = env->NewByteArray(static_cast<jsize>(answer.size()));
            if (!output) return JNI_FALSE;
            env->SetByteArrayRegion(output, 0, answer.size(), reinterpret_cast<const jbyte *>(answer.data()));
            env->CallVoidMethod(callback, on_text, output);
            env->DeleteLocalRef(output);
            if (env->ExceptionCheck()) return JNI_FALSE;
            set_batch(batch.get(), std::vector<llama_token>{token}, position++);
        }
        return session->cancelled.load() ? JNI_FALSE : JNI_TRUE;
    } catch (const std::exception &e) { fail(env, e.what()); return JNI_FALSE; }
}

extern "C" JNIEXPORT void JNICALL
Java_org_ghumighumi_llm_NativeSessions_nativeCancel(JNIEnv *, jobject, jlong id) {
    try { get(id)->cancelled.store(true); } catch (const std::exception &) { }
}
extern "C" JNIEXPORT void JNICALL
Java_org_ghumighumi_llm_NativeSessions_nativeClose(JNIEnv *, jobject, jlong id) {
    std::lock_guard<std::mutex> guard(registry_mutex);
    auto item = registry.find(id);
    if (item != registry.end()) { item->second->cancelled.store(true); registry.erase(item); }
}
