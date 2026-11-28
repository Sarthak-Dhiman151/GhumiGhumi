# Runtime gate — pending

**Status: NOT PASSED.** This is a benchmark scaffold, not the offline travel guide. The fixed question is not about travel; its output must never be used as travel or safety advice.

## Candidate and implementation

- Default runtime: llama.cpp via JNI, pinned to commit `2881150433e320c3167fd54745d37b993863da2c`. MediaPipe has not been tried; the default has not yet been shown to fail.
- Candidate base: Gemma 3 1B instruction-tuned, QAT Q4_0 GGUF. The suggested `ggml-org/gemma-3-1b-it-qat-GGUF` file is reported by its distributor as 720 MB; its exact bytes, integrity, licence applicability and actual phone performance have not been independently verified here. No model has been selected for release.
- Android target: arm64, Android 10+, CPU inference, 1,024-token context and at most 120 generated tokens. It copies the chosen model temporarily into private cache and runs the fixed prompt in a foreground service on a background dispatcher. The benchmark itself makes no network or location calls. The app now has internet permission for user-started model downloads; location is not yet implemented.

## Measurements

| Item | Measured result | Target |
| --- | --- | --- |
| Device model, Android version, installed RAM | Not measured | Real 6 GB arm64 phone |
| Actual model filename, bytes, checksum | Not measured | 4-bit 1B GGUF, <= 800,000,000 bytes |
| Time to first generated token | Not measured | < 3 s; additionally verify first visible token on screen |
| Generation speed | Not measured | >= 8 tokens/s |
| Maximum sampled process PSS | Not measured | < 2.5 GB while generating |
| Correct fixed-prompt answer | Not tested | Model responds on the real phone |

The app's first-token timer starts after model and context initialization, immediately before prompt evaluation, and ends when the first token is sampled; it excludes file copying and model loading and does **not** include UI rendering. Speed is `(token count - 1) / time from first to last generated token`. PSS is process proportional set size, sampled roughly every 100 ms during copying and inference; this is an observed sample maximum, not a guaranteed instantaneous peak. Use a separate UI trace/stopwatch to verify the on-screen timing, and a proper device profiler to confirm memory. A single-token response cannot measure speed and is treated as a failed run.

## Work still required

The Android project and Kotlin unit tests could not be built in the local sandbox because Android SDK/NDK and Google Maven access are absent. GitHub Actions successfully built the debug APK and ran Kotlin unit tests at commit `468cfbb`; this is not an on-device test. The native JNI library did compile and link on x86-64 Linux against the pinned llama.cpp, which is **not** an Android or inference test. Model load, streamed rendering, runtime speed, PSS and UI first-token latency are all unverified. If the measured model misses the targets, evaluate a smaller model and document the result before changing the fixed model decision.
