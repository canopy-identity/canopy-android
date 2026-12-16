#!/bin/sh
# Draws every state of the embedded forms on the JVM, with Robolectric's native graphics on a
# 375 dp phone at twice its density, and either checks the images against the approved ones or
# records new ones.
#
#   snapshots.sh check
#       Compares against the snapshots repository at the commit in canopy-ui/snapshots/pin,
#       fetched into canopy-ui/build/snapshots, or against the checkout CANOPY_SNAPSHOTS_REFERENCE
#       names. Exits non-zero when any state differs, with each one's images under
#       canopy-ui/build/snapshots/failures.
#
#   snapshots.sh record <checkout of canopy-mobile-snapshots>
#       Replaces the checkout's android folder with every state drawn now, and writes
#       android/rendered-with.txt. Commits nothing.
#
# The brand variant is drawn with the look in the fixtures folder of the same checkout.

set -eu

root=$(cd "$(dirname "$0")/../.." && pwd)
work="$root/canopy-ui/build/snapshots"
repository=https://github.com/canopy-identity/canopy-mobile-snapshots.git

usage() {
  echo "usage: $0 check | record <checkout of canopy-mobile-snapshots>" >&2
  exit 64
}

# The fixtures folder of a checkout of the snapshots repository: what the brand variant is drawn
# with on every platform.
fixtures() {
  if [ ! -f "$1/fixtures/brand-theme.json" ] || [ ! -f "$1/fixtures/brand-logo.png" ]; then
    echo "$1/fixtures has no brand-theme.json and brand-logo.png to draw the brand variant." >&2
    exit 1
  fi

  echo "$1/fixtures"
}

# Runs the snapshot tests in a mode, with the images directory, the fixtures one, the file the
# tools are written to and, comparing, the failures one. Only these tests run.
run_tests() {
  "$root/gradlew" -p "$root" --quiet :canopy-ui:testDebugUnitTest \
    -Pcanopy.snapshots.mode="$1" \
    -Pcanopy.snapshots.images="$2" \
    -Pcanopy.snapshots.fixtures="$3" \
    -Pcanopy.snapshots.renderedWith="$4" \
    -Pcanopy.snapshots.failures="${5:-}"
}

check() {
  if [ -n "${CANOPY_SNAPSHOTS_REFERENCE:-}" ]; then
    reference=$(cd "$CANOPY_SNAPSHOTS_REFERENCE" && pwd)
  else
    pin=$(tr -d '[:space:]' <"$root/canopy-ui/snapshots/pin")
    reference="$work/reference"
    mkdir -p "$reference"
    git -C "$reference" init -q
    git -C "$reference" fetch -q --depth 1 "$repository" "$pin"
    git -C "$reference" checkout -q --force FETCH_HEAD
    git -C "$reference" clean -q -f -d -x
  fi

  if [ ! -d "$reference/android" ]; then
    echo "$reference has no android folder of approved images." >&2
    exit 1
  fi

  brand=$(fixtures "$reference")
  failures="$work/failures"
  rendered="$work/rendered-with.txt"
  rm -rf "$failures"
  rm -f "$rendered"
  mkdir -p "$failures"

  if run_tests compare "$reference/android" "$brand" "$rendered" "$failures" >"$work/gradle.log" 2>&1; then
    status=0
  else
    status=1
  fi

  if [ -f "$rendered" ] && ! cmp -s "$rendered" "$reference/android/rendered-with.txt"; then
    echo "Note: the approved images were drawn with other tools or another device" \
      "(android/rendered-with.txt). Differences may come from them, not the change."
  fi

  if [ "$status" -eq 0 ]; then
    echo "Every state matches its approved image."
  elif [ -s "$failures/failures.txt" ]; then
    echo "States differ from their approved images:" >&2
    sed 's/^/  /' "$failures/failures.txt" >&2
    echo "Each differing state's actual, expected and diff images are in $failures" >&2
    exit 1
  else
    echo "The snapshot tests failed before comparing (Gradle's output: $work/gradle.log):" >&2
    tail -n 30 "$work/gradle.log" >&2
    exit 1
  fi
}

record() {
  [ -d "$1" ] || usage
  checkout=$(cd "$1" && pwd)
  target="$checkout/android"
  brand=$(fixtures "$checkout")
  rm -rf "$target"
  mkdir -p "$target"
  run_tests record "$target" "$brand" "$target/rendered-with.txt"
  echo "Recorded every state into $target."
}

[ $# -ge 1 ] || usage

case $1 in
check)
  [ $# -eq 1 ] || usage
  check
  ;;
record)
  [ $# -eq 2 ] || usage
  record "$2"
  ;;
*)
  usage
  ;;
esac
