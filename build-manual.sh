#!/usr/bin/env bash
# Jalur build langsung dengan alat resmi Android SDK (aapt2, javac, d8,
# zipalign, apksigner). Proyek Gradle-nya tetap utuh di folder ini; skrip
# ini ada karena daemon Gradle di VM tidak bisa menerima pesan dari kliennya
# pada 19 Desember 2026 ("Could not dispatch a message to the daemon",
# broken pipe ke 127.0.0.1), padahal daemon-nya sendiri hidup.
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME=$HOME/workspace/toolchain/jdk-21.0.13.1+2
export PATH=$JAVA_HOME/bin:$PATH
SDK=$HOME/workspace/toolchain/android-sdk
BT=$SDK/build-tools/37.0.0
ANDROID_JAR=$SDK/platforms/android-35/android.jar
rm -rf build/manual && mkdir -p build/manual/classes build/manual/gen
"$BT/aapt2" compile --dir app/src/main/res -o build/manual/res.zip
# AGP mengambil package dari namespace; aapt2 langsung butuh atributnya.
sed 's|<manifest |<manifest package="id.ulil.terupload" |' \
  app/src/main/AndroidManifest.xml > build/manual/AndroidManifest.xml
"$BT/aapt2" link -o build/manual/base.apk -I "$ANDROID_JAR" \
  --manifest build/manual/AndroidManifest.xml \
  --java build/manual/gen \
  --version-code 2 --version-name 1.1.0 \
  --min-sdk-version 26 --target-sdk-version 35 \
  build/manual/res.zip
find app/src/main/java build/manual/gen -name '*.java' > build/manual/sources.txt
javac -source 17 -target 17 -cp "$ANDROID_JAR" -d build/manual/classes @build/manual/sources.txt
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output build/manual \
  $(find build/manual/classes -name '*.class')
cd build/manual && zip -q base.apk classes.dex && cd ../..
"$BT/zipalign" -f 4 build/manual/base.apk build/manual/aligned.apk
# Keystore debug tidak ikut di repo. Build pertama membuat keystore dan
# kata sandi acaknya sendiri di berkas lokal yang diabaikan git.
if [ ! -f .debug-keystore-pass ]; then
  if [ -f terupload-debug.keystore ]; then
    echo "Keystore ada tapi .debug-keystore-pass tidak ada; tulis kata sandinya ke berkas itu." >&2; exit 1
  fi
  umask 077; head -c 24 /dev/urandom | base64 | tr -d '\n' > .debug-keystore-pass
fi
KS_PASS=$(cat .debug-keystore-pass)
if [ ! -f terupload-debug.keystore ]; then
  keytool -genkeypair -keystore terupload-debug.keystore -alias terupload \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$KS_PASS" -keypass "$KS_PASS" \
    -dname "CN=TerUpload, O=Ulil, C=ID" >/dev/null 2>&1
fi
mkdir -p ~/workspace/your_files
"$BT/apksigner" sign --ks terupload-debug.keystore --ks-pass "pass:$KS_PASS" \
  --key-pass "pass:$KS_PASS" \
  --out ~/workspace/your_files/TerUpload-v1.1.0-debug.apk build/manual/aligned.apk
echo BUILD_OK
