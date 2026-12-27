#!/usr/bin/env bash
# Fails (exit 1) when a REAL test's final attempt FAILED in a FlakyRadar run file; synthetic failures are expected.
#
# Usage: scripts/check-real-failures.sh <flakyradar-results directory>
# Used by the nightly workflow, where Maven runs with test failures ignored because the synthetic tests fail on
# purpose. Needs jq (preinstalled on GitHub's Ubuntu runners).
set -euo pipefail

dir="${1:?usage: $0 <flakyradar-results directory>}"
shopt -s nullglob
files=("$dir"/run-*.json)
if [ ${#files[@]} -ne 1 ]; then
  echo "expected exactly 1 run file in $dir, found ${#files[@]}"; exit 1
fi
file="${files[0]}"

# Final attempt per test = the highest attemptNumber for (class, method, parameters)
summary=$(jq -r '
  .executions
  | group_by([.className, .methodName, (.parameters // [])])
  | map(max_by(.attemptNumber))
  | {
      real_failed:  [ .[] | select(.synthetic | not) | select(.status == "FAILED") | "\(.className).\(.methodName)" ],
      real_total:   [ .[] | select(.synthetic | not) ] | length,
      synth_total:  [ .[] | select(.synthetic) ] | length,
      synth_failed: [ .[] | select(.synthetic) | select(.status == "FAILED") ] | length,
      flaky_passed: [ .[] | select(.status == "PASSED" and .attemptNumber > 1) | "\(.methodName)" ]
    }' "$file")

echo "$summary" | jq -r '"real tests: \(.real_total), synthetic tests: \(.synth_total) (\(.synth_failed) failed, as designed)",
                         "passed only after a retry: \(.flaky_passed | join(", "))"'

failed=$(echo "$summary" | jq -r '.real_failed[]')
if [ -n "$failed" ]; then
  echo "REAL test failures (final attempt FAILED):"; echo "$failed" | sed 's/^/  - /'
  exit 1
fi
echo "No real test failed."
