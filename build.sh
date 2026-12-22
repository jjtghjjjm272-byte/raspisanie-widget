#!/usr/bin/env bash
# SDK-only release build. Set SIGN_STORE, SIGN_ALIAS and SIGN_PASS for a repeatable signing key.
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:=${ANDROID_SDK_ROOT:-}}"
: "${ANDROID_HOME:?Install Android SDK with platform 35 and build-tools 35.0.0}"
SDK="$ANDROID_HOME/build-tools/35.0.0"
PLATFORM="$ANDROID_HOME/platforms/android-35/android.jar"
export PATH="$SDK:$PATH"
test -x "$SDK/aapt2" && test -f "$PLATFORM" || { echo 'Missing SDK 35' >&2; exit 1; }
bash tools/dependencies.sh
OUT=build/release
rm -rf "$OUT"
mkdir -p "$OUT"/{assets,gen,classes,dex,native}
cp assets/* .deps/{rus,eng}.traineddata "$OUT/assets/"
aapt2 compile --dir res -o "$OUT/res.zip"
aapt2 link -I "$PLATFORM" --manifest AndroidManifest.xml --java "$OUT/gen" --min-sdk-version 26 --target-sdk-version 35 --version-code 1 --version-name 1.0.0 -A "$OUT/assets" "$OUT/res.zip" -o "$OUT/base.apk"
java -m jdk.compiler/com.sun.tools.javac.Main -source 8 -target 8 -Xlint:-options -encoding UTF-8 -bootclasspath "$PLATFORM" -cp ".deps/tess.jar:$SDK/core-lambda-stubs.jar" -d "$OUT/classes" $(find src "$OUT/gen" -name '*.java' -print)
java -m jdk.jartool/sun.tools.jar.Main cf "$OUT/app.jar" -C "$OUT/classes" .
d8 --release --min-api 26 --lib "$PLATFORM" --output "$OUT/dex" "$OUT/app.jar" .deps/tess.jar
unzip -qo .deps/ocr.aar 'jni/*/*.so' -d "$OUT/native"
mv "$OUT/native/jni" "$OUT/native/lib"
(cd "$OUT/dex"; zip -q -0 ../base.apk classes*.dex)
(cd "$OUT/native"; zip -q -r ../base.apk lib)
zipalign -P 16 -f 4 "$OUT/base.apk" "$OUT/aligned.apk"
: "${SIGN_ALIAS:=zvonok}"
if [[ -z "${SIGN_STORE:-}" ]]; then
    SIGN_STORE=".deps/local.p12"
    if [[ ! -s "$SIGN_STORE" ]]; then
        umask 077
        openssl rand -hex 24 > .deps/local.pass
        keytool -genkeypair -keystore "$SIGN_STORE" -storetype PKCS12 -storepass:file .deps/local.pass -alias "$SIGN_ALIAS" -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Zvonok, O=Zvonok Android"
    fi
    export SIGN_PASS="$(cat .deps/local.pass)"
fi
: "${SIGN_PASS:?Set SIGN_PASS in the environment}"
apksigner sign --ks "$SIGN_STORE" --ks-key-alias "$SIGN_ALIAS" --ks-pass env:SIGN_PASS --v4-signing-enabled false --out "$OUT/Zvonok.apk" "$OUT/aligned.apk"
apksigner verify --verbose "$OUT/Zvonok.apk"
zipalign -c -P 16 4 "$OUT/Zvonok.apk"
sha256sum "$OUT/Zvonok.apk"
