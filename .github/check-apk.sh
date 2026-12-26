#!/usr/bin/env bash
# Fails if a built APK could reach the internet or the location, or lets Android back it up.
# Usage: docker compose run --rm android .github/check-apk.sh <apk>
set -euo pipefail

apk="$1"
aapt2=/opt/android-sdk/build-tools/35.0.0/aapt2

permissions="$("$aapt2" dump permissions "$apk")"
manifest="$("$aapt2" dump xmltree --file AndroidManifest.xml "$apk")"

# Proves that the permissions were really read
if ! grep -q 'android.permission.CAMERA' <<<"$permissions"; then
  echo "Could not read the permissions of $apk" >&2
  exit 1
fi
if grep -E 'INTERNET|LOCATION' <<<"$permissions"; then
  echo "$apk requests a permission this fork must not have" >&2
  exit 1
fi
if ! grep -Eq 'allowBackup\(0x[0-9a-f]+\)=false' <<<"$manifest"; then
  echo "$apk does not turn off Android's backup" >&2
  exit 1
fi
echo "$apk: no internet or location permission, Android backup is off"
