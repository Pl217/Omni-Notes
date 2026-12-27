#!/usr/bin/env bash
# Fails if a built APK is not this fork's app, could reach the internet or the location, would be
# blocked by Play Protect, or lets Android back it up.
# Usage: docker compose run --rm android .github/check-apk.sh <apk>
set -euo pipefail

apk="$1"
aapt2=/opt/android-sdk/build-tools/35.0.0/aapt2

package="$("$aapt2" dump packagename "$apk")"
permissions="$("$aapt2" dump permissions "$apk")"
manifest="$("$aapt2" dump xmltree --file AndroidManifest.xml "$apk")"

# Proves that the permissions were really read
if ! grep -q 'android.permission.CAMERA' <<<"$permissions"; then
  echo "Could not read the permissions of $apk" >&2
  exit 1
fi
if [[ "$package" != improved.omninotes ]]; then
  echo "$apk has the app ID $package" >&2
  exit 1
fi
if grep -E 'INTERNET|LOCATION' <<<"$permissions"; then
  echo "$apk requests a permission this fork must not have" >&2
  exit 1
fi
# Play Protect does not let people install an app with one of these from a browser or file manager
if grep -Eo 'BIND_NOTIFICATION_LISTENER_SERVICE|BIND_ACCESSIBILITY_SERVICE|(READ|RECEIVE)_SMS' <<<"$manifest"; then
  echo "$apk has something Play Protect blocks" >&2
  exit 1
fi
if ! grep -Eq 'allowBackup\(0x[0-9a-f]+\)=false' <<<"$manifest"; then
  echo "$apk does not turn off Android's backup" >&2
  exit 1
fi
echo "$apk: ID $package, no internet or location permission, Android backup is off"
