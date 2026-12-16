#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
umask 077
: "${ANDROID_HOME:?Set ANDROID_HOME to the Android SDK directory}"
test -s .signing/upload.properties && test -s .signing/upload.p12 || {
  echo "Restore the original Ark-Link upload key and properties first." >&2
  exit 1
}
./gradlew "$@" --console=plain :app:testDebugUnitTest :app:lintRelease :app:assembleRelease :app:validatePlayBundle
mkdir -p release-output
aab=app/build/outputs/bundle/release/app-release.aab
apk=app/build/outputs/apk/release/app-release.apk
sdk="$ANDROID_HOME/build-tools/36.0.0"
export LC_ALL=C
jarsigner -verify "$aab" > release-output/verification.log
grep -F 'jar verified.' release-output/verification.log
"$sdk/apksigner" verify --print-certs "$apk" >> release-output/verification.log
"$sdk/aapt" dump badging "$apk" > release-output/manifest.txt
export ARK_PASSWORD="$(sed -n 's/^password=//p' .signing/upload.properties)"
keytool -exportcert -alias upload -keystore .signing/upload.p12 -storepass:env ARK_PASSWORD \
  -rfc -file release-output/ark-link-upload-certificate.pem
unset ARK_PASSWORD
java tools/VerifyUpload.java "$aab" release-output/ark-link-upload-certificate.pem
"$sdk/zipalign" -c -P 16 4 "$apk"
python3 tools/policy.py
python3 tools/package-release.py
