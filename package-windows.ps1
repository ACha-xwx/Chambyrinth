# Build a single-file Windows x64 self-extracting game executable.
[CmdletBinding()]
param(
    [switch]$Offline,
    [string]$ReleaseVersion = 'V1.1',
    [switch]$KeepFailedStage
)

$ErrorActionPreference = 'Stop'
$workspace = Split-Path -Parent $PSScriptRoot
$outputs = Join-Path $workspace 'outputs'
$name = 'Chambyrinth'
if ($ReleaseVersion -notmatch '^V?(\d+)\.(\d+)$') { throw 'ReleaseVersion must look like V1.1.' }
$appVersion = "$($Matches[1]).$($Matches[2])"
$releaseName = "${name}_V$appVersion"
$releaseExe = Join-Path $outputs "$releaseName.exe"
$buildId = [Guid]::NewGuid().ToString('N')
$stage = Join-Path $env:TEMP "chambyrinth-package-$buildId"
$partialExe = Join-Path $env:TEMP "$releaseName-$buildId.exe"
$outputPartial = Join-Path $outputs ".$releaseName-$buildId.exe"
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
    $mainJar = 'chambyrinth.jar'
    & $jar --create --file (Join-Path $inputDir.FullName $mainJar) -C (Join-Path $stage 'target/classes') .
    if ($LASTEXITCODE -ne 0) { throw 'Could not assemble the game JAR.' }
    $jars = (Get-Content -Raw -LiteralPath $runtimePath).Trim() -split ';'
    foreach ($dependency in $jars) { Copy-Item -LiteralPath $dependency -Destination $inputDir.FullName }

    $imageDir = Join-Path $stage 'image'
    & $jpackage --type app-image --name $name --app-version $appVersion --input $inputDir.FullName `
        --dest $imageDir --main-jar $mainJar --main-class com.chambyrinth.ChambyrinthApp `
        --java-options '--enable-native-access=ALL-UNNAMED'
    if ($LASTEXITCODE -ne 0) { throw 'jpackage failed to build the application image.' }

    $sevenZip = Join-Path ${env:ProgramFiles} '7-Zip\7z.exe'
    $csc = Join-Path $env:WINDIR 'Microsoft.NET\Framework64\v4.0.30319\csc.exe'
    if (-not (Test-Path -LiteralPath $sevenZip) -or -not (Test-Path -LiteralPath $csc)) {
        throw '7-Zip and the Windows .NET Framework 4.x C# compiler are required for a single-file executable.'
    }
    $archivePath = Join-Path $stage "$releaseName.zip"
    Push-Location $imageDir
    try {
        & $sevenZip a -tzip -mx=5 -mmt=on -y $archivePath $name | Out-Null
        if ($LASTEXITCODE -ne 0) { throw '7-Zip failed to compress the application image.' }
        & $sevenZip t $archivePath | Out-Null
        if ($LASTEXITCODE -ne 0) { throw 'The compressed application image failed its integrity check.' }
    } finally {
        Pop-Location
    }

    $stubPath = Join-Path $stage 'ChambyrinthLauncher.exe'
    $launcherSource = Join-Path $PSScriptRoot 'tools\ChambyrinthLauncher.cs'
    & $csc /nologo /target:winexe /platform:x64 /optimize+ "/out:$stubPath" `
        /reference:System.IO.Compression.dll /reference:System.IO.Compression.FileSystem.dll `
        /reference:System.Windows.Forms.dll $launcherSource
    if ($LASTEXITCODE -ne 0) { throw 'Could not compile the single-file launcher.' }

    $stubBytes = [IO.File]::ReadAllBytes($stubPath)
    $archiveBytes = [IO.File]::ReadAllBytes($archivePath)
    $packageStream = [IO.File]::Open($partialExe, [IO.FileMode]::CreateNew, [IO.FileAccess]::Write, [IO.FileShare]::None)
    try {
        $packageStream.Write($stubBytes)
        $archiveOffset = [long]$packageStream.Position
        $packageStream.Write($archiveBytes)
        $footer = [IO.BinaryWriter]::new($packageStream, [Text.Encoding]::ASCII, $true)
        $footer.Write($archiveOffset)
        $footer.Write([long]$archiveBytes.Length)
        $footer.Write([Text.Encoding]::ASCII.GetBytes('CHAMB001'))
        $footer.Dispose()
    } finally {
        $packageStream.Dispose()
    }

    New-Item -Force -Type Directory -Path $outputs | Out-Null
    Copy-Item -LiteralPath $partialExe -Destination $outputPartial
    if (Test-Path -LiteralPath $releaseExe) {
        [IO.File]::Replace($outputPartial, $releaseExe, [System.Management.Automation.Language.NullString]::Value)
    } else {
        [IO.File]::Move($outputPartial, $releaseExe)
    }
    Get-FileHash -LiteralPath $releaseExe -Algorithm SHA256
} finally {
    Pop-Location
    if (Test-Path -LiteralPath $partialExe) { Remove-Item -LiteralPath $partialExe }
    if (Test-Path -LiteralPath $outputPartial) { Remove-Item -LiteralPath $outputPartial }
    $actualStage = (Resolve-Path -LiteralPath $stage).Path
    $keepStage = $KeepFailedStage -and $global:Error.Count -gt 0
    if (-not $keepStage -and (Split-Path -Parent $actualStage) -eq $env:TEMP -and (Split-Path -Leaf $actualStage) -eq "chambyrinth-package-$buildId") {
        Remove-Item -Recurse -Force -LiteralPath $actualStage
    }
}
