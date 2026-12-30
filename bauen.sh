#!/usr/bin/env bash
# Baut rauchfrei-plan.apk direkt mit den Werkzeugen des Android-SDK, ohne Gradle.
# Mit KEYSTORE_DATEI und KEYSTORE_PASSWORT wird endgültig signiert, sonst mit einem Wegwerf-Testschlüssel.
set -euo pipefail
trap 'echo "bauen.sh: Fehler in Zeile $LINENO" >&2' ERR
cd "$(dirname "$0")"
BT=$(ls -d "$ANDROID_HOME"/build-tools/[0-9]* | grep -E '/[0-9.]+$' | sort -V | tail -1)
JAR=$(ls -d "$ANDROID_HOME"/platforms/android-[0-9]* | grep -E 'android-[0-9]+$' | sort -V | tail -1)/android.jar
VERSION=${VERSION:-0.0.1}; CODE=${CODE:-1}
echo "build-tools: $BT, android.jar: $JAR, Version $VERSION ($CODE)"
rm -rf bau && mkdir -p bau/klassen bau/gen
"$BT/aapt2" compile --dir app/res -o bau/res.zip
"$BT/aapt2" link -o bau/roh.apk -I "$JAR" --manifest app/AndroidManifest.xml -A app/assets --java bau/gen \
  --min-sdk-version 26 --target-sdk-version 34 --version-code "$CODE" --version-name "$VERSION" bau/res.zip
javac -Xlint:-options -source 11 -target 11 -encoding UTF-8 -classpath "$JAR" -d bau/klassen $(find app/src bau/gen -name '*.java')
"$BT/d8" --release --min-api 26 --lib "$JAR" --output bau $(find bau/klassen -name '*.class')
(cd bau && zip -q roh.apk classes.dex)
"$BT/zipalign" -f 4 bau/roh.apk bau/gerade.apk
if [ -z "${KEYSTORE_DATEI:-}" ]; then
  KEYSTORE_DATEI=bau/test.p12; export KEYSTORE_PASSWORT=testtest
  keytool -genkeypair -keystore "$KEYSTORE_DATEI" -storetype PKCS12 -storepass "$KEYSTORE_PASSWORT" -alias plan -keyalg RSA -keysize 2048 -validity 30 -dname CN=Test 2>/dev/null
fi
"$BT/apksigner" sign --ks "$KEYSTORE_DATEI" --ks-pass env:KEYSTORE_PASSWORT --out bau/rauchfrei-plan.apk bau/gerade.apk
"$BT/apksigner" verify --verbose bau/rauchfrei-plan.apk
"$BT/aapt2" dump badging bau/rauchfrei-plan.apk | grep -E "^package|uses-permission|targetSdk|application-label:"
ls -l bau/rauchfrei-plan.apk
