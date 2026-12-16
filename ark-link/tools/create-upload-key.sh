#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
umask 077
# Refuse to replace even a partial signing setup.
mkdir .signing
export ARK_PASSWORD="$(openssl rand -hex 32)"
printf 'password=%s\n' "$ARK_PASSWORD" > .signing/upload.properties
keytool -genkeypair -alias upload -storetype PKCS12 -keystore .signing/upload.p12 \
  -storepass:env ARK_PASSWORD -keyalg RSA -keysize 4096 -sigalg SHA256withRSA \
  -validity 10950 -dname "CN=Ark-Link, O=Ark-am LLC, C=US"
