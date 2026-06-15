#!/usr/bin/env bash
# POSIX equivalent of setup.ps1 — one-time setup for non-Windows contributors.
# Downloads the compile dependencies and produces a Searge-named Minecraft jar.
# Requires: bash, curl, unzip, a JDK (java/javac), and python3 (to read Mojang's
# version manifest). Run once:  bash setup.sh
set -euo pipefail

root="$(cd "$(dirname "$0")" && pwd)"
libs="$root/build/libs"
mkdir -p "$libs"

get_file() {
    local url="$1" dest="$2"
    if [ -f "$dest" ]; then
        echo "already have: $(basename "$dest")"
        return
    fi
    echo "downloading: $url"
    curl -fSL -o "$dest" "$url"
}

# 1) Vanilla 1.8.9 client jar via Mojang's version manifest
notch="$libs/minecraft-1.8.9-notch.jar"
if [ ! -f "$notch" ]; then
    echo "resolving 1.8.9 client URL from Mojang version manifest..."
    manifest="https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
    ver_url="$(curl -fSL "$manifest" | python3 -c "import sys,json;m=json.load(sys.stdin);print(next(v['url'] for v in m['versions'] if v['id']=='1.8.9'))")"
    client_url="$(curl -fSL "$ver_url" | python3 -c "import sys,json;print(json.load(sys.stdin)['downloads']['client']['url'])")"
    get_file "$client_url" "$notch"
fi

# 2) Forge universal, 3) MCP srg, 4) SpecialSource, 5) LWJGL, 5b) JUnit
get_file 'https://maven.minecraftforge.net/net/minecraftforge/forge/1.8.9-11.15.1.2318-1.8.9/forge-1.8.9-11.15.1.2318-1.8.9-universal.jar' "$libs/forge-1.8.9-universal.jar"

srg_zip="$libs/mcp-1.8.9-srg.zip"
get_file 'https://maven.minecraftforge.net/de/oceanlabs/mcp/mcp/1.8.9/mcp-1.8.9-srg.zip' "$srg_zip"
joined="$libs/mcp-srg/joined.srg"
[ -f "$joined" ] || unzip -o "$srg_zip" -d "$libs/mcp-srg" >/dev/null
[ -f "$joined" ] || { echo "joined.srg not found after extract"; exit 1; }

get_file 'https://repo1.maven.org/maven2/net/md-5/SpecialSource/1.11.4/SpecialSource-1.11.4-shaded.jar' "$libs/SpecialSource-shaded.jar"
get_file 'https://libraries.minecraft.net/org/lwjgl/lwjgl/lwjgl/2.9.4-nightly-20150209/lwjgl-2.9.4-nightly-20150209.jar' "$libs/lwjgl-2.9.4.jar"
get_file 'https://repo1.maven.org/maven2/org/junit/platform/junit-platform-console-standalone/1.10.2/junit-platform-console-standalone-1.10.2.jar' "$libs/junit-console-standalone.jar"

# 6) Remap vanilla obfuscated -> Searge
srg_jar="$libs/minecraft-1.8.9-srg.jar"
if [ ! -f "$srg_jar" ]; then
    echo "remapping vanilla jar to Searge names (takes ~30s)..."
    java -jar "$libs/SpecialSource-shaded.jar" --in-jar "$notch" --out-jar "$srg_jar" --srg-in "$joined"
fi

# 7) Remap forge universal references -> Searge
forge_srg="$libs/forge-1.8.9-universal-srg.jar"
if [ ! -f "$forge_srg" ]; then
    echo "remapping forge universal references to Searge names..."
    java -jar "$libs/SpecialSource-shaded.jar" --in-jar "$libs/forge-1.8.9-universal.jar" --out-jar "$forge_srg" --srg-in "$joined"
fi

echo ""
echo "setup complete - now run: bash build.sh"
