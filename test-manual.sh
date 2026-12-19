#!/usr/bin/env bash
# Perintah tes TerUpload yang tersimpan, tanpa Gradle dan tanpa jaringan.
#
#   ./test-manual.sh
#
# Skrip ini mengompilasi logika inti (core/, murni Java) dan seluruh tes
# JUnit di app/src/test, lalu menjalankannya. Tes penjaga membaca berkas
# sungguhan di repo ini (manifest, app/build.gradle, build-manual.sh),
# jadi tes dijalankan dari akar proyek.
#
# Yang dibutuhkan: JDK 17+ dan jar JUnit 4 + Hamcrest. Urutan pencarian:
#   JDK    : $JAVA_HOME, lalu toolchain lokal VM, lalu java di PATH
#   JUnit  : $JUNIT_JAR/$HAMCREST_JAR, lalu toolchain lokal VM,
#            lalu cache Gradle di ~/.gradle bila pernah terunduh
# Kalau jar-nya tidak ada, skrip berhenti dan bilang terus terang; ia tidak
# mengunduh apa pun sendiri. Repo ini juga tidak membawa Gradle wrapper,
# karena jar wrapper itu biner dan jalur dorong kode hanya menerima teks;
# proyek Gradle-nya tetap utuh untuk dibuka di Android Studio.
set -euo pipefail
cd "$(dirname "$0")"

if [ -z "${JAVA_HOME:-}" ] && [ -x "$HOME/workspace/toolchain/jdk-21.0.13.1+2/bin/javac" ]; then
  JAVA_HOME="$HOME/workspace/toolchain/jdk-21.0.13.1+2"
fi
if [ -n "${JAVA_HOME:-}" ]; then export JAVA_HOME; PATH="$JAVA_HOME/bin:$PATH"; fi
command -v javac >/dev/null || { echo "javac tidak ditemukan; pasang JDK 17+ atau set JAVA_HOME." >&2; exit 1; }

find_jar() { # $1 nama berkas, $2 nilai env yang mungkin sudah diset
  if [ -n "${2:-}" ] && [ -f "$2" ]; then echo "$2"; return; fi
  for d in "$HOME/workspace/toolchain/gradle-8.11.1/lib" "$HOME/workspace/toolchain/gradle-9.3.1/lib"; do
    [ -f "$d/$1" ] && { echo "$d/$1"; return; }
  done
  if [ -d "$HOME/.gradle/caches" ]; then
    find "$HOME/.gradle/caches" -name "$1" -print -quit 2>/dev/null
  fi
}
JUNIT=$(find_jar junit-4.13.2.jar "${JUNIT_JAR:-}")
HAMCREST=$(find_jar hamcrest-core-1.3.jar "${HAMCREST_JAR:-}")
if [ -z "$JUNIT" ] || [ -z "$HAMCREST" ]; then
  echo "Jar JUnit 4.13.2 / Hamcrest 1.3 tidak ditemukan di mesin ini." >&2
  echo "Set JUNIT_JAR dan HAMCREST_JAR ke jar yang sudah ada, atau jalankan tes lewat Android Studio." >&2
  exit 1
fi
echo "JUnit: $JUNIT"

rm -rf build/test && mkdir -p build/test/classes
find app/src/main/java/id/ulil/terupload/core app/src/test/java -name '*.java' > build/test/sources.txt
javac -encoding UTF-8 -source 17 -target 17 -cp "$JUNIT:$HAMCREST" \
  -d build/test/classes @build/test/sources.txt

# Semua kelas *Test di app/src/test ikut; kelas tes baru tidak bisa terlupa.
CLASSES=()
while IFS= read -r f; do
  c="${f#app/src/test/java/}"; c="${c%.java}"; CLASSES+=("${c//\//.}")
done < <(find app/src/test/java -name '*Test.java' | sort)
echo "Kelas tes: ${CLASSES[*]}"
java -cp "build/test/classes:$JUNIT:$HAMCREST" org.junit.runner.JUnitCore "${CLASSES[@]}"
