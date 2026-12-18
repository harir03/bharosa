#!/usr/bin/env bash
# Builds a debug APK of Bharosa with no Android Studio, no Android SDK download
# and no Google Maven: Ubuntu's aapt2, dx (dalvik-exchange), zipalign and
# apksigner, plus Robolectric's android-all jars from Maven Central.
#   sudo apt-get install aapt dalvik-exchange zipalign apksigner
#   tools/apk-nosdk/build.sh [keystore]     -> tools/apk-nosdk/out/bharosa-debug.apk
# Same Kotlin sources as android/app; differences from a Gradle/AGP build:
# dx instead of d8 (Java 8 bytecode, lambdas as classes), resources linked
# against API 31 (aapt2 2.19 can't read the API 35 table), no sherpa .so files
# (voice falls back to the phone's recognizer). The Gradle build stays the
# real one; this is the fallback when GitHub Actions or a laptop isn't there.
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"; app="$here/../../android/app/src/main"; out="$here/out"
ks="${1:-$HOME/.android/debug.keystore}"
aa31_url=https://repo1.maven.org/maven2/org/robolectric/android-all/12-robolectric-7732740/android-all-12-robolectric-7732740.jar
rm -rf "$out"; mkdir -p "$out/stdlib"
cd "$here"
gradle --no-daemon -q compileKotlin runtimeJars
(cd "$out/stdlib" && unzip -q "$here"/build/rt/kotlin-stdlib-*.jar -x 'META-INF/*')
dalvik-exchange --dex --min-sdk-version=26 --output="$out/classes.dex" "$here/build/classes/kotlin/main" "$out/stdlib"
[ -f "$here/build/aa31.jar" ] || curl -fsSL -o "$here/build/aa31.jar" "$aa31_url"
python3 - "$app/AndroidManifest.xml" "$out/AndroidManifest.xml" <<'PY'
import sys; s=open(sys.argv[1]).read()
tag='xmlns:tools="http://schemas.android.com/tools">'
assert tag in s
s=s.replace(tag, tag[:-1]+'\n    package="app.bharosa" android:versionCode="1" android:versionName="0.1-round2">\n'
  '    <uses-sdk android:minSdkVersion="29" android:targetSdkVersion="36" />',1)
import re; s=re.sub(r'\n[^\n]*tools:node="remove"[^\n]*', '', s)  # aapt2 has no manifest merger: drop removal markers
open(sys.argv[2],'w').write(s)
PY
aapt2 compile --dir "$app/res" -o "$out/res.zip"
aapt2 link -I "$here/build/aa31.jar" --manifest "$out/AndroidManifest.xml" -o "$out/unsigned.apk" "$out/res.zip" --min-sdk-version 29 --target-sdk-version 36
(cd "$out" && zip -q -0 unsigned.apk classes.dex)
if [ ! -f "$ks" ]; then mkdir -p "$(dirname "$ks")"; keytool -genkeypair -keystore "$ks" -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"; fi
zipalign -f -p 4 "$out/unsigned.apk" "$out/aligned.apk"
apksigner sign --ks "$ks" --ks-pass pass:android --key-pass pass:android --v2-signing-enabled true --v3-signing-enabled true --out "$out/bharosa-debug.apk" "$out/aligned.apk"
apksigner verify "$out/bharosa-debug.apk"
if aapt2 dump permissions "$out/bharosa-debug.apk" | grep -q android.permission.INTERNET; then echo "INTERNET permission found" >&2; exit 1; fi
sha256sum "$out/bharosa-debug.apk"
