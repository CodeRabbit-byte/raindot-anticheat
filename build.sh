#!/usr/bin/env bash
# POSIX equivalent of build.ps1. Compiles src/ against the Searge-named jars and
# packages build/dist/rain AC.jar. Run setup.sh once first, then: bash build.sh
set -euo pipefail

root="$(cd "$(dirname "$0")" && pwd)"
libs="$root/build/libs"
classes="$root/build/classes"
dist="$root/build/dist"
jar_name="rain AC.jar"

for req in minecraft-1.8.9-srg.jar forge-1.8.9-universal-srg.jar lwjgl-2.9.4.jar; do
    [ -f "$libs/$req" ] || { echo "missing $req - run setup.sh first"; exit 1; }
done

rm -rf "$classes"
mkdir -p "$classes" "$dist"

cp="$libs/minecraft-1.8.9-srg.jar:$libs/forge-1.8.9-universal-srg.jar:$libs/lwjgl-2.9.4.jar"

mapfile -t sources < <(find "$root/src" -name '*.java')
echo "compiling ${#sources[@]} sources..."

if javac -version 2>&1 | grep -q 'javac 1\.8'; then
    release=(-source 1.8 -target 1.8)
else
    release=(--release 8)
fi

javac "${release[@]}" -encoding UTF-8 -classpath "$cp" -d "$classes" "${sources[@]}"
cp -r "$root/resources/." "$classes/"

jar_path="$dist/$jar_name"
rm -f "$jar_path"
jar cf "$jar_path" -C "$classes" .

echo ""
echo "built: $jar_path"
echo "install: copy it into ~/.minecraft/mods on a Forge 1.8.9 profile"
