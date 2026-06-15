# One-time setup: downloads everything needed to compile, then produces a
# Searge-named Minecraft jar to compile against.
#
#   vanilla 1.8.9 client  (Mojang)        - the game itself, obfuscated
#   forge universal jar   (Forge maven)   - Forge/FML API classes
#   mcp srg data          (Forge maven)   - obfuscated -> Searge name mappings
#   SpecialSource         (Maven Central) - jar remapper
#   lwjgl 2.9.4           (Mojang)        - Keyboard/GL11 classes
#
# Run once:  powershell -ExecutionPolicy Bypass -File setup.ps1

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$root = $PSScriptRoot
$libs = Join-Path $root 'build\libs'
New-Item -ItemType Directory -Force -Path $libs | Out-Null

function Get-File($url, $dest) {
    if (Test-Path $dest) {
        Write-Host "already have: $(Split-Path $dest -Leaf)"
        return
    }
    Write-Host "downloading: $url"
    Invoke-WebRequest -Uri $url -OutFile $dest -UseBasicParsing
}

# 1) Vanilla 1.8.9 client jar, resolved through Mojang's version manifest
$notchJar = Join-Path $libs 'minecraft-1.8.9-notch.jar'
if (-not (Test-Path $notchJar)) {
    Write-Host 'resolving 1.8.9 client URL from Mojang version manifest...'
    $manifest = Invoke-RestMethod 'https://piston-meta.mojang.com/mc/game/version_manifest_v2.json' -UseBasicParsing
    $entry = $manifest.versions | Where-Object { $_.id -eq '1.8.9' }
    if ($null -eq $entry) { throw 'could not find 1.8.9 in the Mojang version manifest' }
    $versionJson = Invoke-RestMethod $entry.url -UseBasicParsing
    Get-File $versionJson.downloads.client.url $notchJar
}

# 2) Forge 1.8.9 universal jar (recommended build 11.15.1.2318)
Get-File 'https://maven.minecraftforge.net/net/minecraftforge/forge/1.8.9-11.15.1.2318-1.8.9/forge-1.8.9-11.15.1.2318-1.8.9-universal.jar' (Join-Path $libs 'forge-1.8.9-universal.jar')

# 3) MCP srg mapping data (obfuscated -> Searge names)
$srgZip = Join-Path $libs 'mcp-1.8.9-srg.zip'
Get-File 'https://maven.minecraftforge.net/de/oceanlabs/mcp/mcp/1.8.9/mcp-1.8.9-srg.zip' $srgZip
$srgDir = Join-Path $libs 'mcp-srg'
$joinedSrg = Join-Path $srgDir 'joined.srg'
if (-not (Test-Path $joinedSrg)) {
    Expand-Archive -Path $srgZip -DestinationPath $srgDir -Force
}
if (-not (Test-Path $joinedSrg)) { throw "joined.srg not found after extracting $srgZip" }

# 4) SpecialSource (the remapper ForgeGradle itself is built on)
$specialSource = Join-Path $libs 'SpecialSource-shaded.jar'
Get-File 'https://repo1.maven.org/maven2/net/md-5/SpecialSource/1.11.4/SpecialSource-1.11.4-shaded.jar' $specialSource

# 5) LWJGL (org.lwjgl.input.Keyboard / org.lwjgl.opengl.GL11 at compile time)
Get-File 'https://libraries.minecraft.net/org/lwjgl/lwjgl/lwjgl/2.9.4-nightly-20150209/lwjgl-2.9.4-nightly-20150209.jar' (Join-Path $libs 'lwjgl-2.9.4.jar')

# 5b) JUnit (single self-contained jar) for test.ps1 — runs the pure-math tests
#     with no Minecraft on the classpath. Includes its own console launcher.
Get-File 'https://repo1.maven.org/maven2/org/junit/platform/junit-platform-console-standalone/1.10.2/junit-platform-console-standalone-1.10.2.jar' (Join-Path $libs 'junit-console-standalone.jar')

# 6) Remap vanilla obfuscated -> Searge. The result is what release Forge mods
#    link against at runtime, so code compiled against it needs no reobf step.
$srgJar = Join-Path $libs 'minecraft-1.8.9-srg.jar'
if (-not (Test-Path $srgJar)) {
    Write-Host 'remapping vanilla jar to Searge names (takes ~30s)...'
    & java -jar $specialSource --in-jar $notchJar --out-jar $srgJar --srg-in $joinedSrg
    if ($LASTEXITCODE -ne 0) { throw "SpecialSource remap failed (exit $LASTEXITCODE)" }
}

# 7) The universal jar's own code references vanilla classes by their
#    obfuscated names (FML remaps them at runtime); remap those references
#    to Searge too so javac can resolve Forge method signatures.
$forgeSrgJar = Join-Path $libs 'forge-1.8.9-universal-srg.jar'
if (-not (Test-Path $forgeSrgJar)) {
    Write-Host 'remapping forge universal references to Searge names...'
    & java -jar $specialSource --in-jar (Join-Path $libs 'forge-1.8.9-universal.jar') --out-jar $forgeSrgJar --srg-in $joinedSrg
    if ($LASTEXITCODE -ne 0) { throw "SpecialSource remap of forge universal failed (exit $LASTEXITCODE)" }
}

Write-Host ''
Write-Host 'setup complete - now run: powershell -ExecutionPolicy Bypass -File build.ps1'
