# Compiles and runs the pure-math unit tests (test\) against RotationMath ONLY,
# with no Minecraft/Forge on the classpath — proving the aim geometry is
# decoupled and testable with just a JDK + the single JUnit jar.
#
# Run setup.ps1 once first (it downloads junit-console-standalone.jar). Then:
#   powershell -ExecutionPolicy Bypass -File test.ps1

$ErrorActionPreference = 'Stop'

$root = $PSScriptRoot
$libs = Join-Path $root 'build\libs'
$testClasses = Join-Path $root 'build\test-classes'
$junit = Join-Path $libs 'junit-console-standalone.jar'

if (-not (Test-Path $junit)) {
    throw "missing junit-console-standalone.jar - run setup.ps1 first"
}

if (Test-Path $testClasses) { Remove-Item -Recurse -Force $testClasses }
New-Item -ItemType Directory -Force -Path $testClasses | Out-Null

# Only the dependency-free pure-math sources are needed to compile the tests.
# Listing them explicitly keeps Minecraft-dependent sources off the classpath.
$mainSources = @(
    (Join-Path $root 'src\first\rain\anticheat\util\RotationMath.java'),
    (Join-Path $root 'src\first\rain\anticheat\util\ScaffoldStats.java'),
    (Join-Path $root 'src\first\rain\anticheat\util\anticheat\EvidenceLedger.java'),
    (Join-Path $root 'src\first\rain\anticheat\util\calibration\AimHeuristics.java'),
    (Join-Path $root 'src\first\rain\anticheat\util\calibration\RotationSample.java'),
    (Join-Path $root 'src\first\rain\anticheat\util\calibration\CalibrationReport.java'),
    (Join-Path $root 'src\first\rain\anticheat\util\calibration\ReplayHarness.java')
)
$testSources = Get-ChildItem (Join-Path $root 'test') -Recurse -Filter *.java | ForEach-Object { $_.FullName }
$sources = $mainSources + $testSources
Write-Host "compiling $($sources.Count) test sources..."

# JDK 9+ uses --release 8; an actual JDK 8 javac needs -source/-target instead.
$javacVersion = cmd /c "javac -version 2>&1"
if ("$javacVersion" -match 'javac 1\.8') {
    $releaseArgs = @('-source', '1.8', '-target', '1.8')
} else {
    $releaseArgs = @('--release', '8')
}

$javacArgs = $releaseArgs + @('-encoding', 'UTF-8', '-classpath', $junit, '-d', $testClasses) + $sources
& javac @javacArgs
if ($LASTEXITCODE -ne 0) { throw "test compile failed (exit $LASTEXITCODE)" }

Write-Host ''
Write-Host 'running tests...'
& java -jar $junit execute --class-path $testClasses --scan-class-path --details=tree
if ($LASTEXITCODE -ne 0) { throw "tests failed (exit $LASTEXITCODE)" }

Write-Host ''
Write-Host 'all tests passed'
