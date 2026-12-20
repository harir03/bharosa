# Speech models for Bharosa (laptop only)

Bharosa's INTERNET permission is for the labelled cloud AI only, so Bharosa itself never downloads these files. These scripts run on the team laptop: they fetch sherpa-onnx's Android native libraries, Silero VAD and the IndicConformer models, check them, and print the `adb push` commands that copy the models onto the phone. Everything lands in `tools/models/out/`, which git ignores. Never commit anything from it.

```bash
tools/models/fetch_models.sh list     # what would be fetched: files, sizes, licence lines
tools/models/fetch_models.sh get      # fetch, verify, lay out
```

```powershell
powershell -ExecutionPolicy Bypass -File tools\models\fetch_models.ps1 -Mode list
powershell -ExecutionPolicy Bypass -File tools\models\fetch_models.ps1 -Mode get
```

Run `list` first. The model repos are community uploads and their file names were not visible from the cloud computer (Hugging Face is blocked there), so the default file choice may need narrowing; the script stops and says so rather than guessing.

## What it fetches

| What | From | Size | Licence | Verified by |
|---|---|---|---|---|
| sherpa-onnx v2.0.4 jniLibs (`libsherpa-onnx-jni.so`, `libonnxruntime.so`; arm64-v8a and x86_64 kept) | github.com/k2-fsa/sherpa-onnx release `v2.0.4`, `sherpa-onnx-v2.0.4-android.tar.bz2` | 53,205,675 bytes (archive) | Apache-2.0; ONNX Runtime MIT | size + SHA-256 `f173fd02…dfe7305`, measured 17 Dec 2026 |
| `silero_vad.onnx` | same project, release `asr-models` | 643,854 bytes | MIT (snakers4/silero-vad) | size only (no published hash) |
| IndicConformer Hindi int8 | huggingface.co/ngiftsun/indicconformer-hi-int8-sherpa | about 140 to 198 MB | printed from its card | size + SHA-256 from Hugging Face's file list |
| IndicConformer 600M Telugu int8 (trial) | huggingface.co/Gowtham-Docglasses-AI/indic-conformer-600m-sherpa-onnx-int8 | about 659 MB | printed from its card | same |

Why v2.0.4 libraries with the pinned source (543a4ad, 16 Dec): the seven Kotlin API files copied into the app are byte-identical at the v2.0.4 tag, and `sherpa-onnx/jni` didn't change between the two. On the cloud computer the arm64 archive was opened once to check: every `external` function in the copied Kotlin has a matching symbol in `libsherpa-onnx-jni.so`, the libraries are 16 KB-page aligned, and the JNI library needs only `libonnxruntime.so`. Nothing was run.

Model choice comes from stack.md section 1: Hindi 120M int8 (14.2% word error, all-int8 file; 12.7%, MatMul-only int8 file, both on 25 FLEURS clips per its card), Telugu 600M int8 because the 120M Telugu export scored 45% on real field clips. Those numbers are the cards' own claims; nobody on the team has measured them yet.

### Choosing files

- `HI_INCLUDE` / `-HiInclude`: a regex on repo paths. The script keeps `tokens.txt` and `.onnx` files under it and needs exactly one `tokens.txt` and either one `.onnx` (CTC) or an encoder + decoder + joiner set. If the Hindi repo has both the all-int8 and the MatMul-only file, `list` shows both: pick one, for example `HI_INCLUDE='tokens|matmul'` (use the real name `list` prints).
- `TE_INCLUDE` / `-TeInclude`: defaults to paths that contain a `te`, `tel` or `telugu` part, since that repo is split per language.
- Size limits (`HI_MAX_MB=450`, `TE_MAX_MB=1200`) stop a wrong pattern from pulling every language; `FORCE=1` / `-Force` lifts them.
- `SKIP_TE=1` / `-SkipTe` skips Telugu.

## Layout on the phone

```
/sdcard/Android/data/app.bharosa/files/models/
  asr-hi/   tokens.txt, <model>.onnx, model.properties
  asr-te/   tokens.txt, <model>.onnx, model.properties
  vad/      silero_vad.onnx
```

`model.properties` is written by the script: the model's name for the readout, its source and revision, the card licence, and `size.<file>=<bytes>` for every file. The app refuses a folder whose files don't match those sizes (a half-finished `adb push`), because a truncated model can crash the app inside native code instead of failing politely. It may also hold `type=ctc|transducer`, `model=`, `encoder=`, `decoder=`, `joiner=`, `tokens=` to name files by hand, and `feature_dim=` (default 80).

The app also looks in its internal files folder (`/data/data/app.bharosa/files/models/`, same layout) after the external one. Getting files there needs `adb push` to `/data/local/tmp` and then `adb shell run-as app.bharosa cp ...` on a debug build.

Install the app and open it once before pushing, so Android creates `Android/data/app.bharosa/files` with the app as owner. Then:

```bash
adb shell mkdir -p /sdcard/Android/data/app.bharosa/files/models
adb push tools/models/out/models/asr-hi /sdcard/Android/data/app.bharosa/files/models/
adb push tools/models/out/models/asr-te /sdcard/Android/data/app.bharosa/files/models/
adb push tools/models/out/models/vad    /sdcard/Android/data/app.bharosa/files/models/
adb shell ls -lR /sdcard/Android/data/app.bharosa/files/models
```

Whether every Android 13+ build (OriginOS included) lets the app read files that adb pushed into its `Android/data` folder is **not tested**. If the readout says it can't read the folder, use the `run-as` route.

## What the app does with them

`android/app/src/main/java/app/bharosa/voice/`: `Voices.create()` gives an `AutoSpeechIn` that, at every listen, uses sherpa-onnx (`SherpaSpeechIn`) when the language's folder is complete, the native libraries are in the APK and the last load didn't fail, and Android's own recognizer (`Ear`) otherwise. The readout says which engine and model and why, then the time from end of speech to text, from mic open to text, decode time and model load time. The pure decisions (folder layout, which files, sizes, when to stop listening, engine choice) are in `android/core/.../voice/` and are unit-tested on the JVM.

**Phone-only, untested:** recording, VAD, model loading and decoding have only been compiled, never run. No recognition quality, speed or memory figure for Bharosa exists yet; measure them on the phone before quoting any.

## Native libraries in the APK

The app looks for `libsherpa-onnx-jni.so` and `libonnxruntime.so` in its own APK. They are not committed. The overseer points the app's jniLibs at `tools/models/out/jniLibs` in `android/app/build.gradle.kts` (see the voice builder's report); until then, or if the script was never run, the app uses Android's recognizer and the readout says why.
