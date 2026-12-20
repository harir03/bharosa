#!/usr/bin/env bash
# Builds a debug APK of Bharosa with no Android Studio, no Android SDK download
# and no Google Maven: Ubuntu's aapt2, dx (dalvik-exchange), zipalign and
# apksigner, plus Robolectric's android-all jars from Maven Central.
#   sudo apt-get install aapt dalvik-exchange zipalign apksigner
#   tools/apk-nosdk/build.sh [keystore]     -> tools/apk-nosdk/out/bharosa-debug.apk
# Same Kotlin sources as android/app; differences from a Gradle/AGP build:
# dx instead of d8 (Java 8 bytecode, lambdas as classes), resources linked
# against API 31 (aapt2 2.19 can't read the API 35 table), no sherpa .so files
# (voice falls back to the phone's recognizer), and Gemma runs through
# LiteRT-LM's C library (liblitert-lm.so from its GitHub release) and JNA
# (Maven Central) instead of the Kotlin AAR on Google's Maven: both .so files
# go under lib/arm64-v8a (about 20 MB more; phones only, no x86_64 emulator).
# They are fetched into build/ and checked by SHA-256, never committed. The
# Gradle build stays the real one; this is the fallback when GitHub Actions
# or a laptop isn't there.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"; app="$here/../../android/app/src/main"; out="$here/out"
ks="${1:-$HOME/.android/debug.keystore}"
aa31_url=https://repo1.maven.org/maven2/org/robolectric/android-all/12-robolectric-7732740/android-all-12-robolectric-7732740.jar
# LiteRT-LM v0.21.0 C API 1.2.0 (Apache-2.0, Google): lib/android_arm64/liblitert-lm.so, plain C exports.
litert_url=https://github.com/google-ai-edge/LiteRT-LM/releases/download/v0.21.0/litert_lm_c_api-1.2.0.zip
litert_zip_sha=798d425d570e70a2d505e64e22658cd7791cbc449259e2b40b15c0268faf03b7
litert_so_sha=d2b3a55166ccb14c81ce8042b713abf4f53d471fc6eb7e95fa71a919dda6a11b
# JNA 5.19.1 (Apache-2.0 or LGPL-2.1): classes.jar (Java 8 bytecode) and jni/arm64-v8a/libjnidispatch.so.
jna_url=https://repo1.maven.org/maven2/net/java/dev/jna/jna/5.19.1/jna-5.19.1.aar
jna_aar_sha=b57125cb7d16253f0d65a80f7d3a4c3664effa711b8bdbb7f87fb572ce1624ed
nat="$here/build/native"
rm -rf "$out"; mkdir -p "$out/stdlib"
cd "$here"
gradle --no-daemon -q compileKotlin runtimeJars
(cd "$out/stdlib" && unzip -q "$here"/build/rt/kotlin-stdlib-*.jar -x 'META-INF/*')
# The model engine's native parts (cached in build/native; the 136 MB zip is dropped once the .so is out).
mkdir -p "$nat"
if [ ! -f "$nat/liblitert-lm.so" ] || [ ! -d "$nat/licenses" ]; then
  [ -f "$nat/litert_lm_c_api.zip" ] || curl -fsSL -o "$nat/litert_lm_c_api.zip" "$litert_url"
  echo "$litert_zip_sha  $nat/litert_lm_c_api.zip" | sha256sum -c --quiet -
  unzip -q -o -j "$nat/litert_lm_c_api.zip" lib/android_arm64/liblitert-lm.so LICENSE -d "$nat"
  unzip -q -o "$nat/litert_lm_c_api.zip" 'licenses/*' -d "$nat"   # the bundled components' licences (THIRD_PARTY_NOTICES.md)
  mv "$nat/LICENSE" "$nat/LICENSE.litert-lm"; rm "$nat/litert_lm_c_api.zip"
fi
echo "$litert_so_sha  $nat/liblitert-lm.so" | sha256sum -c --quiet -
[ -f "$nat/jna.aar" ] || curl -fsSL -o "$nat/jna.aar" "$jna_url"
echo "$jna_aar_sha  $nat/jna.aar" | sha256sum -c --quiet -
unzip -q -o -p "$nat/jna.aar" classes.jar > "$nat/jna-classes.jar"
unzip -q -o -p "$nat/jna.aar" jni/arm64-v8a/libjnidispatch.so > "$nat/libjnidispatch.so"
# Every C function the engine maps (app/model/LiteRtLm.kt) must be exported by this liblitert-lm.so.
missing=$(comm -23 <(grep -o 'fun litert_lm_[a-z_0-9]*' "$app/java/app/bharosa/model/LiteRtLm.kt" | cut -c5- | sort -u) \
  <(nm -D --defined-only "$nat/liblitert-lm.so" | awk '{sub(/@.*/, "", $3); print $3}' | sort -u))
if [ -n "$missing" ]; then echo "liblitert-lm.so lacks: $missing" >&2; exit 1; fi
dalvik-exchange --dex --min-sdk-version=26 --output="$out/classes.dex" "$here/build/classes/kotlin/main" "$out/stdlib" "$nat/jna-classes.jar"
[ -f "$here/build/aa31.jar" ] || curl -fsSL -o "$here/build/aa31.jar" "$aa31_url"
python3 - "$app/AndroidManifest.xml" "$out/AndroidManifest.xml" <<'PY'
import sys; s=open(sys.argv[1]).read()
tag='xmlns:tools="http://schemas.android.com/tools">'
assert tag in s
s=s.replace(tag, tag[:-1]+'\n    package="app.bharosa" android:versionCode="1" android:versionName="0.1-round2">\n'
  '    <uses-sdk android:minSdkVersion="29" android:targetSdkVersion="36" />',1)
import re; s=re.sub(r'\n[^\n]*tools:node="remove"[^\n]*', '', s)  # aapt2 has no manifest merger: drop removal markers
# The installer unpacks the .so files: this zipalign pages them at 4 KB only, and 16 KB-page phones would refuse them in place.
assert s.count('<application')==1; s=s.replace('<application','<application android:extractNativeLibs="true"',1)
open(sys.argv[2],'w').write(s)
PY
aapt2 compile --dir "$app/res" -o "$out/res.zip"
aapt2 link -I "$here/build/aa31.jar" --manifest "$out/AndroidManifest.xml" -o "$out/unsigned.apk" "$out/res.zip" --min-sdk-version 29 --target-sdk-version 36
(cd "$out" && zip -q -0 unsigned.apk classes.dex)
mkdir -p "$out/apk/lib/arm64-v8a"; cp "$nat/liblitert-lm.so" "$nat/libjnidispatch.so" "$out/apk/lib/arm64-v8a/"
(cd "$out/apk" && zip -q -0 -r ../unsigned.apk lib)   # stored, so zipalign -p can page-align them
if [ ! -f "$ks" ]; then mkdir -p "$(dirname "$ks")"; keytool -genkeypair -keystore "$ks" -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"; fi
zipalign -f -p 4 "$out/unsigned.apk" "$out/aligned.apk"
apksigner sign --ks "$ks" --ks-pass pass:android --key-pass pass:android --v2-signing-enabled true --v3-signing-enabled true --out "$out/bharosa-debug.apk" "$out/aligned.apk"
apksigner verify "$out/bharosa-debug.apk"
aapt2 dump permissions "$out/bharosa-debug.apk" | grep -q android.permission.INTERNET || { echo "INTERNET permission missing (cloud AI needs it since 20 Dec)" >&2; exit 1; }
zipalign -c -p 4 "$out/bharosa-debug.apk"
for so in liblitert-lm.so libjnidispatch.so; do unzip -l "$out/bharosa-debug.apk" "lib/arm64-v8a/$so" >/dev/null || { echo "lib/arm64-v8a/$so missing" >&2; exit 1; }; done
sha256sum "$out/bharosa-debug.apk"
