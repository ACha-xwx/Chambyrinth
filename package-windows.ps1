# Build the Windows x64 app image with JDK 25 and the project's Maven Wrapper.
[CmdletBinding()]
param([switch]$Offline)

$ErrorActionPreference = 'Stop'
$workspace = Split-Path -Parent $PSScriptRoot
$outputs = Join-Path $workspace 'outputs'
$name = 'RefractionWorkshop'
$releaseZip = Join-Path $outputs "$name-Windows-x64.zip"
$buildId = [Guid]::NewGuid().ToString('N')
$stage = Join-Path $workspace ".refraction-package-$buildId"
$partialZip = Join-Path $outputs ".$name-$buildId.zip"
$jdkBin = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin' } else { Split-Path (Get-Command jpackage.exe).Source }
$jpackage = Join-Path $jdkBin 'jpackage.exe'
$jar = Join-Path $jdkBin 'jar.exe'
$version = & $jpackage --version
if ($LASTEXITCODE -ne 0 -or "$version" -notmatch '^25([.]|$)') { throw 'Select a JDK 25 installation using JAVA_HOME.' }
$jdkRelease = Get-Content -Raw -LiteralPath (Join-Path (Split-Path -Parent $jdkBin) 'release')
if ($jdkRelease -notmatch 'OS_ARCH="(amd64|x86_64)"') { throw 'The Windows-x64 release requires a 64-bit x86 JDK.' }

New-Item -Type Directory -Path $stage | Out-Null
Push-Location $PSScriptRoot
try {
    # A sibling project resolves ../Assets exactly as the live project does.
    # Its clean compilation also prevents stale classes and assets entering the release.
    $stagedPom = Join-Path $stage 'pom.xml'
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'pom.xml') -Destination $stagedPom
    $src = New-Item -Type Directory -Path (Join-Path $stage 'src')
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'src/main') -Destination $src.FullName -Recurse
    $runtimePath = Join-Path $stage 'runtime-classpath.txt'
    $mavenArgs = @('-q', '-f', $stagedPom, 'compile', 'org.apache.maven.plugins:maven-dependency-plugin:3.8.1:build-classpath',
        '-DincludeScope=runtime', "-Dmdep.outputFile=$runtimePath")
    if ($Offline) { $mavenArgs = @('-o') + $mavenArgs }
    & (Join-Path $PSScriptRoot 'mvnw.cmd') @mavenArgs
    if ($LASTEXITCODE -ne 0) { throw 'Maven compilation or dependency resolution failed.' }

    $inputDir = New-Item -Type Directory -Path (Join-Path $stage 'input')
    $mainJar = 'refraction-workshop.jar'
    & $jar --create --file (Join-Path $inputDir.FullName $mainJar) -C (Join-Path $stage 'target/classes') .
    if ($LASTEXITCODE -ne 0) { throw 'Could not assemble the game JAR.' }
    $jars = (Get-Content -Raw -LiteralPath $runtimePath).Trim() -split ';'
    foreach ($dependency in $jars) { Copy-Item -LiteralPath $dependency -Destination $inputDir.FullName }

    $imageDir = Join-Path $stage 'image'
    & $jpackage --type app-image --name $name --input $inputDir.FullName --dest $imageDir --main-jar $mainJar `
        --main-class cn.zheguang.demo.RefractionWorkshopApp --java-options '--enable-native-access=ALL-UNNAMED'
    if ($LASTEXITCODE -ne 0) { throw 'jpackage failed to build the native launcher and runtime.' }

    New-Item -Force -Type Directory -Path $outputs | Out-Null
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [IO.Compression.ZipFile]::CreateFromDirectory($imageDir, $partialZip)
    if (Test-Path -LiteralPath $releaseZip) {
        [IO.File]::Replace($partialZip, $releaseZip, [System.Management.Automation.Language.NullString]::Value)
    } else {
        [IO.File]::Move($partialZip, $releaseZip)
    }
    Get-FileHash -LiteralPath $releaseZip -Algorithm SHA256
} finally {
    Pop-Location
    if (Test-Path -LiteralPath $partialZip) { Remove-Item -LiteralPath $partialZip }
    $actualStage = (Resolve-Path -LiteralPath $stage).Path
    if ((Split-Path -Parent $actualStage) -eq $workspace -and (Split-Path -Leaf $actualStage) -eq ".refraction-package-$buildId") {
        Remove-Item -Recurse -Force -LiteralPath $actualStage
    }
}
