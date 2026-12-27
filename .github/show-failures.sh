#!/usr/bin/env bash
# Prints failed tests as GitHub annotations, which the run page shows without opening the log.
# Usage: .github/show-failures.sh <directory with JUnit XML results> [title for warnings]
# With a title, the failed tests are shown as warnings under it instead of as errors.
set -euo pipefail

kind="error title=Failed test"
if [[ -n "${2:-}" ]]; then
  kind="warning title=$2"
fi

failures="$(find "$1" -name 'TEST-*.xml' -print0 | xargs -0 --no-run-if-empty awk -v kind="$kind" '
  function attribute(name) {
    return match($0, " " name "=\"[^\"]*\"") \
      ? substr($0, RSTART + length(name) + 3, RLENGTH - length(name) - 4) : ""
  }
  function show() {
    gsub(/&#10;.*/, "", reason); gsub(/&lt;/, "<", reason); gsub(/&gt;/, ">", reason)
    gsub(/&quot;/, "\"", reason); gsub(/&apos;/, "\047", reason); gsub(/&#9;/, " ", reason)
    gsub(/&amp;/, "\\&", reason); gsub(/%/, "%25", reason); gsub(/\r/, "", reason)
    print "::" kind "::" test ": " substr(reason, 1, 500) place
    failing = 0
  }
  /<testcase / { test = attribute("classname") "." attribute("name") }
  /<(failure|error)[ >]/ {
    failing = 1
    place = ""
    reason = $0
    sub(/.*<(failure|error)[^>]*>/, "", reason)
    sub(/<\/(failure|error)>.*/, "", reason)
  }
  # The first line of our own code in the stack trace
  failing && place == "" && /^[ \t]*at it\.feio\.android\.omninotes\./ {
    place = $0
    sub(/^[ \t]*/, " ", place); gsub(/&lt;/, "<", place); gsub(/&gt;/, ">", place)
    sub(/<\/(failure|error)>.*/, "", place)
  }
  failing && /<\/(failure|error)>/ { show() }' || true)"

if [[ -n "$failures" ]]; then
  echo "$failures"
else
  echo "::error title=No failed test::No test result reports a failure, so it was something else, such as the build or the emulator. See the log."
fi
