#!/bin/bash
# Everything a change must pass, on a developer's machine as in the CI.
#   scripts/check.sh                   format, then build and tests
#   scripts/check.sh format            format only (fixes the files it can, and fails if it changed any)
#   scripts/check.sh build [options]   debug build and unit tests, options go to Gradle
set -uo pipefail
cd "$(dirname "$0")/.." || exit 1

# Android Studio's Java when the machine has no other
STUDIO_JAVA="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
if [ -z "${JAVA_HOME:-}" ] && [ -d "$STUDIO_JAVA" ]; then
  export JAVA_HOME="$STUDIO_JAVA"
fi
[ -n "${JAVA_HOME:-}" ] && export PATH="$JAVA_HOME/bin:$PATH"

check_format() {
  if command -v pre-commit > /dev/null; then
    pre-commit run --all-files
  else
    pipx run pre-commit==4.7.0 run --all-files
  fi
}

check_build() {
  ./gradlew assembleDefaultDebug testDefaultDebugUnitTest --continue "$@"
}

failed=0
case "${1:-all}" in
  format) check_format || failed=1 ;;
  build) shift; check_build "$@" || failed=1 ;;
  all)
    check_format || failed=1
    check_build || failed=1
    ;;
  *) echo "Usage: scripts/check.sh [format | build [gradle options]]" >&2; exit 2 ;;
esac

if [ "$failed" -eq 0 ]; then echo "All checks passed"; else echo "Checks failed" >&2; fi
exit "$failed"
