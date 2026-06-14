# Compiles src\ against the Searge-named Minecraft + Forge universal jars and
# packages build\dist\rain AC.jar (ready for the mods folder).
#
# Run setup.ps1 once first. Then:  powershell -ExecutionPolicy Bypass -File build.ps1

$ErrorActionPreference = 'Stop'

$root = $PSScriptRoot
$libs = Join-Path $root 'build\libs'
$classes = Join-Path $root 'build\classes'
$dist = Join-Path $root 'build\dist'
$jarName = 'rain AC.jar'

foreach ($required in @('minecraft-1.8.9-srg.jar', 'forge-1.8.9-universal-srg.jar', 'lwjgl-2.9.4.jar')) {
    if (-not (Test-Path (Join-Path $libs $required))) {
        throw "missing $required - run setup.ps1 first"
    }
}

if (Test-Path $classes) { Remove-Item -Recurse -Force $classes }
New-Item -ItemType Directory -Force -Path $classes, $dist | Out-Null

$cp = @(
    (Join-Path $libs 'minecraft-1.8.9-srg.jar'),
    (Join-Path $libs 'forge-1.8.9-universal-srg.jar'),
    (Join-Path $libs 'lwjgl-2.9.4.jar')
) -join ';'

$sources = Get-ChildItem (Join-Path $root 'src') -Recurse -Filter *.java | ForEach-Object { $_.FullName }
Write-Host "compiling $($sources.Count) sources..."

# JDK 9+ uses --release 8; an actual JDK 8 javac needs -source/-target instead.
$javacVersion = cmd /c "javac -version 2>&1"
if ("$javacVersion" -match 'javac 1\.8') {
    $releaseArgs = @('-source', '1.8', '-target', '1.8')
} else {
    $releaseArgs = @('--release', '8')
}

$javacArgs = $releaseArgs + @('-encoding', 'UTF-8', '-classpath', $cp, '-d', $classes) + $sources
& javac @javacArgs
if ($LASTEXITCODE -ne 0) { throw "compile failed (exit $LASTEXITCODE)" }

Copy-Item (Join-Path $root 'resources\*') $classes -Recurse -Force

# Find jar.exe: next to javac, via JAVA_HOME, or by scanning JDK install dirs
# (the Oracle javapath shim exposes javac but not jar).
$jarTool = $null
$candidates = @((Join-Path (Split-Path (Get-Command javac).Source) 'jar.exe'))
if ($env:JAVA_HOME) { $candidates += (Join-Path $env:JAVA_HOME 'bin\jar.exe') }
$candidates += (Get-ChildItem 'C:\Program Files\Java\*\bin\jar.exe' -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName })
foreach ($candidate in $candidates) {
    if ($candidate -and (Test-Path $candidate)) { $jarTool = $candidate; break }
}
if ($null -eq $jarTool) { throw 'could not find jar.exe - install a JDK or set JAVA_HOME' }

$jarPath = Join-Path $dist $jarName
if (Test-Path $jarPath) { Remove-Item -Force $jarPath }
& $jarTool cf $jarPath -C $classes .
if ($LASTEXITCODE -ne 0) { throw "jar packaging failed (exit $LASTEXITCODE)" }

Write-Host ''
Write-Host "built: $jarPath"
Write-Host 'install: copy it into %APPDATA%\.minecraft\mods on a Forge 1.8.9 profile'
