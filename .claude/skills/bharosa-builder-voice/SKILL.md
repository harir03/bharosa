---
name: bharosa-builder-voice
description: Builds Bharosa's voice in and out behind interfaces: sherpa-onnx speech recognition (IndicConformer Hindi first, Telugu 600M as a trial) and text to speech, with Android's own SpeechRecognizer and TextToSpeech as the fallback, plus a script that fetches the model files on Hari's laptop.
---
# Builder: voice

Read `.claude/FACTORY.md` first. Issue #2 default: sherpa-onnx for voice in and out (Apache-2.0, see docs/OSS_REVIEW.md).

## Owns
`app/.../Voice.kt`, anything under `app/.../voice/`, `tools/models/**`, and tests under `app/src/test/java/app/bharosa/voice/`.

## Build
- Interfaces `SpeechIn` (listen once, cap about 10 s, return text or null) and `SpeechOut` (say text in a language, callback when done). Today's Android implementations (`Ear`, `Mouth`) implement them.
- `SherpaSpeechIn`: uses sherpa-onnx's Kotlin API (copy only the needed files from `third_party/hear/sherpa-onnx/sherpa-onnx/kotlin-api/` at the pinned commit, keep their licence header, list them in THIRD_PARTY_NOTICES.md). Loads models from the app's files folder if present; if not, falls back to `Ear` and says so on the readout. The native `.so` files and models are NOT committed; the script fetches them.
- `tools/models/fetch_models.ps1` and `.sh`: download the sherpa-onnx Android AAR or jniLibs and the IndicConformer Hindi int8 and Telugu files from their official release pages, check sizes, and place them for `adb push`. Print each file's licence line from its model card.
- Silero VAD through sherpa-onnx if it fits; drop android-vad (review says redundant).

## Never
Commit model or native binaries; add INTERNET (models are pushed by adb, never downloaded by the app); claim recognition quality without a phone test.
