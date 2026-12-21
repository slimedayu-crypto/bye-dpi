#!/usr/bin/env bash
# Usage: LUMA_SIGNING_DIR=/private/dir tools/sign-release.sh unsigned.apk signed.apk
set -euo pipefail
: "${LUMA_SIGNING_DIR:?Point to the private signing directory outside this checkout}"
: "${ANDROID_HOME:?Set ANDROID_HOME}"
[[ $# == 2 && -f "$1" && ! -e "$2" ]] || { echo 'Expected input APK and new output path' >&2; exit 1; }
tools="$ANDROID_HOME/build-tools/35.0.0"
if [[ ! -x "$tools/apksigner" ]]; then tools="$ANDROID_HOME/build-tools/36.0.0"; fi
cert=e053ea0c2272868bb34d87d96fa941b8cf8608d166e1fb4271cfcf7fe1e3ee33
store="$LUMA_SIGNING_DIR/Luma-release.p12"
password="$LUMA_SIGNING_DIR/passphrase"
keytool -exportcert -alias luma -storetype PKCS12 -keystore "$store" -storepass:file "$password" |
    sha256sum | grep -F "$cert"
"$tools/aapt" dump badging "$1" | grep "^package: name='dev.slimedayu.luma.fx' "
"$tools/zipalign" -c -P 16 4 "$1"
"$tools/apksigner" sign --ks "$store" --ks-type PKCS12 --ks-key-alias luma --ks-pass "file:$password" \
    --v4-signing-enabled false --out "$2" "$1"
"$tools/apksigner" verify --print-certs "$2" | grep -F "certificate SHA-256 digest: $cert"
sha256sum "$2"
