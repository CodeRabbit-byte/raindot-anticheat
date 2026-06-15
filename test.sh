#!/usr/bin/env bash
# POSIX equivalent of test.ps1. Compiles and runs the pure-math unit tests
# against the dependency-free sources only (no Minecraft on the classpath).
# Run setup.sh once first, then: bash test.sh
set -euo pipefail

root="$(cd "$(dirname "$0")" && pwd)"
libs="$root/build/libs"
test_classes="$root/build/test-classes"
junit="$libs/junit-console-standalone.jar"

[ -f "$junit" ] || { echo "missing junit-console-standalone.jar - run setup.sh first"; exit 1; }

rm -rf "$test_classes"
mkdir -p "$test_classes"

# Only the Minecraft-free pure sources are needed to compile the tests.
main_sources=(
    "$root/src/first/rain/anticheat/util/RotationMath.java"
    "$root/src/first/rain/anticheat/util/ScaffoldStats.java"
    "$root/src/first/rain/anticheat/util/anticheat/EvidenceLedger.java"
    "$root/src/first/rain/anticheat/util/calibration/AimHeuristics.java"
    "$root/src/first/rain/anticheat/util/calibration/RotationSample.java"
    "$root/src/first/rain/anticheat/util/calibration/CalibrationReport.java"
    "$root/src/first/rain/anticheat/util/calibration/ReplayHarness.java"
)
mapfile -t test_sources < <(find "$root/test" -name '*.java')
echo "compiling $((${#main_sources[@]} + ${#test_sources[@]})) test sources..."

if javac -version 2>&1 | grep -q 'javac 1\.8'; then
    release=(-source 1.8 -target 1.8)
else
    release=(--release 8)
fi

javac "${release[@]}" -encoding UTF-8 -classpath "$junit" -d "$test_classes" \
    "${main_sources[@]}" "${test_sources[@]}"

echo ""
echo "running tests..."
java -jar "$junit" execute --class-path "$test_classes" --scan-class-path --details=tree

echo ""
echo "all tests passed"
