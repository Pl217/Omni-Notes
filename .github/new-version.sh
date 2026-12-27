#!/usr/bin/env bash
# Tells whether the version in gradle.properties still has to be released, as GitHub step outputs.
# Usage: .github/new-version.sh <repository url>
set -euo pipefail

property() {
  sed -n "s/^$1=//p" gradle.properties
}
release="$(property FORK_RELEASE)"
version="$(property VERSION_NAME)-$release"
if [[ ! "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+-[1-9][0-9]?$ ]]; then
  echo "$version is not a version such as 6.5.2-1, up to 6.5.2-99" >&2
  exit 1
fi
# Not --exit-code: failing to reach the repository must not look like a missing tag
tag="$(git ls-remote --tags "$1" "refs/tags/v$version")"
echo "version=$version"
if [[ -z "$tag" ]]; then
  echo "new=true"
else
  echo "new=false"
fi
