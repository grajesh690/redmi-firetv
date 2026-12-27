#!/bin/bash
# Builds launcher/clean-home.apk using only the SDK files in launcher/sdk and the Mac's Java.
set -euo pipefail
cd "$(dirname "$0")"
BT=sdk/build-tools/android-14; JAR=sdk/platform/android-34/android.jar
rm -rf build; mkdir -p build/classes build/dex
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml --java build/gen -o build/base.apk build/res.zip
javac -nowarn -Xlint:-options -source 8 -target 8 -bootclasspath "$JAR:$BT/core-lambda-stubs.jar" -d build/classes $(find src build/gen -name '*.java')
"$BT/d8" --release --min-api 28 --lib "$JAR" --output build/dex $(find build/classes -name '*.class')
(cd build/dex && zip -q ../base.apk classes.dex)
"$BT/zipalign" -f 4 build/base.apk build/aligned.apk
# Local signing key. Keep it: updates must be signed with the same key.
[ -f signing.keystore ] || keytool -genkeypair -keystore signing.keystore -storepass android -keypass android -alias key \
  -dname "CN=Clean Home" -keyalg RSA -keysize 2048 -validity 10000 2>/dev/null
"$BT/apksigner" sign --ks signing.keystore --ks-pass pass:android --out clean-home.apk build/aligned.apk
"$BT/apksigner" verify clean-home.apk && ls -la clean-home.apk
