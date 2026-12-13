#!/bin/bash
# Builds the control app into a signed APK. No gradle: aapt2 + javac + d8 + zipalign + apksigner.
set -e
cd "$(dirname "$0")"

JDK=/home/sandbox/jdk17/bin
SDK=/home/sandbox/android-sdk
BT=$SDK/build-tools/34.0.0
PLAT=$SDK/platforms/android-34/android.jar

rm -rf build
mkdir -p build/gen build/classes build/dex

echo "[1/7] resources"
$BT/aapt2 compile --dir res -o build/res.zip

echo "[2/7] link"
$BT/aapt2 link -o build/base.apk \
  -I "$PLAT" \
  --manifest AndroidManifest.xml \
  -A assets \
  -R build/res.zip \
  --java build/gen \
  --min-sdk-version 21 \
  --target-sdk-version 34 \
  --version-code 1 \
  --version-name 1.0 \
  --auto-add-overlay

echo "[3/7] java"
$JDK/javac -encoding UTF-8 --release 8 -nowarn \
  -classpath "$PLAT" \
  -d build/classes \
  $(find app core build/gen -name '*.java')

echo "[4/7] dex"
$BT/d8 --release --min-api 21 --lib "$PLAT" --output build/dex $(find build/classes -name '*.class')

echo "[5/7] package"
cp build/base.apk build/app.apk
(cd build && zip -q -j app.apk dex/classes.dex)

echo "[6/7] align"
$BT/zipalign -f -p 4 build/app.apk build/app-aligned.apk

echo "[7/7] sign"
$BT/apksigner sign \
  --ks keystore.jks \
  --ks-pass file:.ks_pass \
  --key-pass file:.ks_pass \
  --v1-signing-enabled true --v2-signing-enabled true \
  --out najashi-control.apk \
  build/app-aligned.apk

$BT/apksigner verify --print-certs najashi-control.apk | head -5
ls -l najashi-control.apk
