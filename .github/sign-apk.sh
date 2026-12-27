#!/usr/bin/env bash
# Signs an APK with the release key and prints the certificate it was signed with.
# Usage: KEYSTORE_BASE64=... KEYSTORE_PASSWORD=... .github/sign-apk.sh <unsigned apk> <signed apk>
set -euo pipefail

unsigned="$1"
signed="$2"
: "${KEYSTORE_BASE64:?The secret KEYSTORE_BASE64 is not set}"
: "${KEYSTORE_PASSWORD:?The secret KEYSTORE_PASSWORD is not set}"

apksigner="$(find "$ANDROID_HOME/build-tools" -name apksigner | sort -V | tail -n 1)"
umask 077
folder="$(mktemp -d)"
trap 'rm -rf "$folder"' EXIT
base64 -d <<<"$KEYSTORE_BASE64" > "$folder/keystore"
# Only apksigner needs the password from here on, and it reads it from the environment
unset KEYSTORE_BASE64

"$apksigner" sign --ks "$folder/keystore" --ks-pass env:KEYSTORE_PASSWORD \
  --v4-signing-enabled false --out "$signed" "$unsigned"
chmod 644 "$signed"
"$apksigner" verify --print-certs "$signed"
