#!/bin/bash
# Buduje smieci.apk z ../index.html. Potrzebne: Java 17+, ANDROID_HOME z platforms/android-34 i build-tools/34.0.0.
# Klucz podpisu: zmienne KLUCZ (plik) i KLUCZ_HASLO. Bez tego samego klucza telefon nie zaktualizuje aplikacji, trzeba ja odinstalowac.
set -euo pipefail
cd "$(dirname "$0")"
B="$ANDROID_HOME/build-tools/34.0.0"; J="$ANDROID_HOME/platforms/android-34/android.jar"
W=$(mktemp -d); trap 'rm -rf "$W"' EXIT
mkdir -p "$W"/{assets,gen,cls,dex}
cp ../index.html "$W/assets/"
"$B/aapt2" compile --dir res -o "$W/res.zip"
"$B/aapt2" link -I "$J" --manifest AndroidManifest.xml -A "$W/assets" --java "$W/gen" -o "$W/a.apk" "$W/res.zip"
javac --release 11 -cp "$J" -d "$W/cls" $(find src "$W/gen" -name '*.java')
"$B/d8" --release --min-api 26 --lib "$J" --output "$W/dex" $(find "$W/cls" -name '*.class')
(cd "$W/dex" && zip -q ../a.apk classes.dex)
"$B/zipalign" -f 4 "$W/a.apk" "$W/b.apk"
"$B/apksigner" sign --ks "$KLUCZ" --ks-pass env:KLUCZ_HASLO --out "${1:-smieci.apk}" "$W/b.apk"
