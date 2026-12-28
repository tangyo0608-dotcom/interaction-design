#!/usr/bin/env bash
set -euo pipefail
bt=$(find "$ANDROID_HOME/build-tools" -mindepth 1 -maxdepth 1 -type d | grep -E '/[0-9]+\.[0-9]+\.[0-9]+$' | sort -V | tail -1)
platform=$(find "$ANDROID_HOME/platforms" -mindepth 1 -maxdepth 1 -type d | grep -E '/android-[0-9]+$' | sort -V | tail -1)
jar="$platform/android.jar"
mkdir -p res/drawable-nodpi classes dex
cp fazi-512.png res/drawable-nodpi/fazi.png
node android/package.cjs
"$bt/aapt2" compile --dir res -o resources.zip
"$bt/aapt2" link -o base.apk -I "$jar" --manifest android/AndroidManifest.xml -A assets resources.zip
javac -encoding UTF-8 -source 8 -target 8 -classpath "$jar" -d classes android/Reader.java
"$bt/d8" --min-api 24 --lib "$jar" --output dex classes/tw/fazicreek/reader/*.class
zip -j -q base.apk dex/classes.dex
"$bt/zipalign" -f 4 base.apk aligned.apk
if [[ -z "${FAZI_KEYSTORE:-}" ]]; then
  FAZI_KEYSTORE=$(mktemp -d)/test.jks
  export FAZI_PASS=$(openssl rand -hex 24)
  keytool -genkeypair -keystore "$FAZI_KEYSTORE" -storepass:env FAZI_PASS -keypass:env FAZI_PASS -alias fazi -keyalg RSA -keysize 3072 -validity 7300 -dname "CN=Fazi Creek Android Preview"
fi
"$bt/apksigner" sign --ks "$FAZI_KEYSTORE" --ks-pass env:FAZI_PASS --out FaziRiverAR.apk aligned.apk
"$bt/apksigner" verify --verbose --print-certs FaziRiverAR.apk
"$bt/aapt2" dump badging FaziRiverAR.apk > package.txt
cat package.txt
grep -q "launchable-activity: name='tw.fazicreek.reader.Reader'" package.txt
! grep -q 'android.permission.INTERNET' package.txt || exit 1
unzip -t FaziRiverAR.apk
for f in index story; do unzip -p FaziRiverAR.apk "assets/app/$f.html" | cmp - "assets/app/$f.html"; done
sha256sum FaziRiverAR.apk > FaziRiverAR.apk.sha256
cat FaziRiverAR.apk.sha256
