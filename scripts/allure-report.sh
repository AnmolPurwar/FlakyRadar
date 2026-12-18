#!/usr/bin/env bash
# Builds a single-file Allure report from e2e-tests/target/allure-results (used in CI; works on macOS/Linux too).
#
# Usage: scripts/allure-report.sh [output-dir]       (default: e2e-tests/target/allure-report)
# Downloads the Java-based Allure 2 CLI from Maven Central (checksum-verified) into .tools/ if it isn't there yet,
# and removes the Google Analytics tag that Allure 2 embeds in its reports (see ADR-0008).
set -euo pipefail

ALLURE_VERSION="2.46.2"
REPO_ROOT="$(cd "$(dirname "$0")/.." && pwd)"
RESULTS="$REPO_ROOT/e2e-tests/target/allure-results"
OUT="${1:-$REPO_ROOT/e2e-tests/target/allure-report}"
TOOLS="$REPO_ROOT/.tools"
ALLURE_HOME="$TOOLS/allure-$ALLURE_VERSION"

[ -d "$RESULTS" ] || { echo "No results in $RESULTS: run the tests first" >&2; exit 1; }

if [ ! -x "$ALLURE_HOME/bin/allure" ]; then
  mkdir -p "$TOOLS"
  url="https://repo.maven.apache.org/maven2/io/qameta/allure/allure-commandline/$ALLURE_VERSION/allure-commandline-$ALLURE_VERSION.zip"
  curl -fsSL "$url" -o "$TOOLS/allure.zip"
  expected="$(curl -fsSL "$url.sha512" | awk '{print $1}')"
  actual="$(sha512sum "$TOOLS/allure.zip" | awk '{print $1}')"
  [ "$expected" = "$actual" ] || { echo "Allure CLI checksum mismatch" >&2; rm -f "$TOOLS/allure.zip"; exit 1; }
  unzip -q -o "$TOOLS/allure.zip" -d "$TOOLS"
  rm "$TOOLS/allure.zip"
fi

"$ALLURE_HOME/bin/allure" generate --single-file --clean "$RESULTS" -o "$OUT"

# Strip the analytics <script> blocks (external gtag loader + inline gtag config)
perl -0pi -e 's#<script async src="https://www\.googletagmanager\.com/[^"]*"></script>##g; s#<script>\s*window\.dataLayer.*?</script>##gs' "$OUT/index.html"
if grep -qE 'googletagmanager|gtag\(' "$OUT/index.html"; then
  echo "Analytics block still present; the report format may have changed" >&2
  exit 1
fi
echo "Report: $OUT/index.html"
