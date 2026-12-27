#!/usr/bin/env bash
# Signs an APK with the release key and prints the certificate it was signed with.
# Usage: KEYSTORE_BASE64=... KEYSTORE_PASSWORD=... .github/sign-apk.sh <unsigned apk> <signed apk>
set -euo pipefail

unsigned="$1"
signed="$2"
if [[ -z "${KEYSTORE_BASE64:-}" ]]; then
  echo "::error::The secret KEYSTORE_BASE64 is not set in the release environment" >&2
  exit 1
fi
if [[ -z "${KEYSTORE_PASSWORD:-}" ]]; then
  echo "::error::The secret KEYSTORE_PASSWORD is not set in the release environment" >&2
  exit 1
fi

apksigner="$(find "$ANDROID_HOME/build-tools" -name apksigner | sort -V | tail -n 1)"
umask 077
folder="$(mktemp -d)"
trap 'rm -rf "$folder"' EXIT
if ! base64 -d <<<"$KEYSTORE_BASE64" > "$folder/keystore"; then
  echo "::error::The secret KEYSTORE_BASE64 is not valid Base64" >&2
  exit 1
fi
# Only apksigner needs the password from here on, and it reads it from the environment
unset KEYSTORE_BASE64

if ! "$apksigner" sign --ks "$folder/keystore" --ks-pass env:KEYSTORE_PASSWORD \
  --v4-signing-enabled false --out "$signed" "$unsigned"; then
  echo "::error::Signing failed. KEYSTORE_PASSWORD or KEYSTORE_BASE64 is probably wrong." >&2
  exit 1
fi
chmod 644 "$signed"
"$apksigner" verify --print-certs "$signed"
