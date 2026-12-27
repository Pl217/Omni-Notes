#!/usr/bin/env bash
# Runs the emulator tests and repeats those that fail once, since some depend on timing. A fault
# that is always there fails twice. Tests that needed the repeat are shown on the run page.
# Usage: .github/emulator-tests.sh, with an emulator running
set -euo pipefail

results=omniNotes/build/outputs/androidTest-results
reports=omniNotes/build/reports/androidTests
log="$(mktemp)"
arguments=-Pandroid.testInstrumentationRunnerArguments

run() {
  ./gradlew "$arguments.notAnnotation=androidx.test.filters.FlakyTest,androidx.test.filters.LargeTest" \
    "$@" :omniNotes:connectedAlphaDebugAndroidTest --stacktrace 2>&1 | tee "$log"
}
# Prints how many tests were started, how many ran, and then each failed test
summary() {
  sed -nE 's/.*Starting ([0-9]+) tests on .*/\1/p' "$log" | tail -n 1 | grep . || echo unknown
  find "$results" -name 'TEST-*.xml' -print0 | xargs -0 --no-run-if-empty awk '
    function attribute(name) {
      return match($0, " " name "=\"[^\"]*\"") \
        ? substr($0, RSTART + length(name) + 3, RLENGTH - length(name) - 4) : ""
    }
    /<testcase / { ran++; test = attribute("classname") "#" attribute("name") }
    /<skipped/ { ran-- }
    /<(failure|error)[ >]/ && !(test in seen) { seen[test]; failed = failed "\n" test }
    END { print ran + 0 failed }'
}

rm -rf "$results" "$reports"
if run; then
  exit 0
fi

mkdir -p "$results"
mapfile -t first < <(summary)
failed=("${first[@]:2}")
# After a crash of the app or the emulator, the missing tests must not count as passed
if [[ "${first[0]}" != "${first[1]:-}" ]]; then
  echo "Not repeated: ${first[0]} tests started, but ${first[1]:-none} ran"
  exit 1
fi
if [[ ${#failed[@]} -eq 0 ]]; then
  echo "Not repeated: no test failed, so it was something else"
  exit 1
fi
for test in "${failed[@]}"; do
  if [[ ! "$test" =~ ^[A-Za-z0-9_.$]+#[A-Za-z0-9_]+$ ]]; then
    echo "Not repeated: $test can't be run on its own"
    exit 1
  fi
done

.github/show-failures.sh "$results" "Failed on the first try"
echo "Repeating ${#failed[@]} failed tests"
first_reports="$(mktemp -d)"
if [[ -d "$reports" ]]; then
  mv "$reports" "$first_reports/first-try"
fi
rm -rf "$results"
status=0
run "$arguments.class=$(IFS=,; echo "${failed[*]}")" || status=$?
mkdir -p "$reports" "$results"
if [[ -d "$first_reports/first-try" ]]; then
  mv "$first_reports/first-try" "$reports/first-try"
fi

mapfile -t second < <(summary)
if [[ $status -eq 0 && ( "${second[0]}" != "${#failed[@]}" || "${second[1]:-}" != "${#failed[@]}" ) ]]; then
  echo "::error title=Repeat incomplete::${#failed[@]} tests had to be repeated, but ${second[1]:-none} ran"
  exit 1
fi
exit "$status"
