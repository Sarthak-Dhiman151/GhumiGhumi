# Voice chat foundation — experimental

The user has explicitly requested voice, superseding the original MVP documents' exclusion of voice input and speech output. The original PDFs remain unchanged. Offline-first, privacy, safety, source-label and release-gate requirements still apply.

**This is not uninterrupted LLM voice chat.** The LLM and verified retrieval are not connected; the preview only speaks the same fixed emergency, check-online or unknown responses as typed chat. Never use this preview for travel or emergency decisions.

## What is implemented

In Chat, the user chooses **Start voice preview** and grants microphone permission. The app uses Android's explicit on-device recognition service on Android 12+ only. It never falls back to the general cloud-capable recognizer. Android 10 and 11, or a device without an on-device recognizer, show unavailable; typing still works. The requested language is English or Hindi based on the app language; Hinglish currently requests Hindi and accuracy is unverified.

After each recognized utterance, the microphone is stopped, the existing conservative router chooses the fixed response, and Android text-to-speech speaks it using an installed voice the engine reports as not requiring a network. Listening restarts after speech finishes and a short delay. This is **half-duplex turn-taking**, not simultaneous listening and speaking, true interruption/barge-in, or guaranteed continuous recognition. An emergency response ends the session. The preview stops after eight turns, three silence failures, three minutes, when the user taps Stop, or when Chat leaves the foreground. It does not record audio or write transcripts to app storage; recognized questions are held in the in-memory chat view model.

The platform recognizer and TTS are separate system services. The app asks for the platform's on-device recognizer and filters out TTS voices reported as network-dependent or not installed, but it cannot independently prove a third-party system service's internal privacy behavior. Users should review their device speech-service settings and provider policies. No cloud fallback, background microphone or automatic language-pack download is implemented. Language packs and voices may be missing or inaccurate. Android documents that `SpeechRecognizer` is not intended for continuous recognition; this bounded preview must not be described as uninterrupted or always-on.

## How to try it

1. Build and install a current debug APK using the commands in the README; this work is not included in earlier published alpha releases.
2. Use Android 12+ with an installed on-device recognizer and a compatible installed offline system voice. Open the app, select Chat and tap **Start voice preview**. Allow the microphone if asked.
3. Speak one question, wait for the fixed response, then speak again. The card displays listening, waiting and speaking states. Tap **Stop voice** to end immediately. If unavailable or permission is denied, type instead. The system service may still need device-specific configuration; the app does not download speech models for you.

## Architecture and remaining gates

`VoiceCoordinator` is a bounded state machine with input, output and timer interfaces. `AndroidVoiceInput` wraps only the on-device `SpeechRecognizer`; `AndroidVoiceOutput` chooses an installed, non-network system TTS voice; `VoiceControls` owns the UI permission, creates the coordinator and stops it on lifecycle exit. Repeated callbacks from old turns are ignored. Speech input is stopped before output to reduce speaker-to-microphone feedback; this is not acoustic echo cancellation.

To deliver the requested uninterrupted voice conversation, choose and audit an on-device streaming ASR/TTS stack with English, Hindi and Hinglish coverage; obtain licences and model packs; add audio-focus handling, headset/Bluetooth support, voice activity detection, echo cancellation, barge-in, low-latency streaming and recovery. Connect only **validated** model responses to speech after real pack retrieval, provenance, output safety, emergency routing and the 150-question evaluation pass. Test microphone permission changes, language/voice installation, process death, backgrounding, long sessions, noise and battery on actual Android 10+ and 6 GB phones. Continuous listening has important privacy, battery and OS restrictions. None of these device tests or LLM voice interactions has been performed.
