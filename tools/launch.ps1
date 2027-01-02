param(
    [switch]$Rebuild,
    [switch]$Console,
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]]$ExtraArgs
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

function Resolve-Jdk25Home {
    $candidates = @()
    if ($env:ProgramFiles) {
        $candidates += Join-Path $env:ProgramFiles "Zulu\zulu-25"
        $candidates += Get-ChildItem -Path (Join-Path $env:ProgramFiles "Java") -Directory -Filter "jdk-25*" -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName }
        $candidates += Get-ChildItem -Path (Join-Path $env:ProgramFiles "Eclipse Adoptium") -Directory -Filter "jdk-25*" -ErrorAction SilentlyContinue | ForEach-Object { $_.FullName }
    }
    if ($env:JAVA_HOME) { $candidates += $env:JAVA_HOME }
    foreach ($dir in $candidates) {
        if ($dir -and (Test-Path (Join-Path $dir "bin\javac.exe"))) {
            return $dir
        }
    }
    return $null
}

$jdkHome = Resolve-Jdk25Home
if ($jdkHome) {
    $env:JAVA_HOME = $jdkHome
    $env:PATH = "$(Join-Path $jdkHome 'bin');$env:PATH"
}

$classFile = Join-Path $root "target\classes\com\chambyrinth\ChambyrinthApp.class"
$cpFile = Join-Path $root "target\run-cp.txt"
$argFile = Join-Path $root "target\run.argfile"

$needsBuild = $Rebuild -or -not (Test-Path $classFile) -or -not (Test-Path $cpFile) -or -not (Test-Path $argFile)
if (-not $needsBuild) {
    $stamp = (Get-Item $argFile).LastWriteTimeUtc
    if ((Get-Item (Join-Path $root "pom.xml")).LastWriteTimeUtc -gt $stamp) {
        $needsBuild = $true
    } else {
        $newer = Get-ChildItem -Path (Join-Path $root "src\main") -Recurse -File -ErrorAction SilentlyContinue |
            Where-Object { $_.LastWriteTimeUtc -gt $stamp } |
            Select-Object -First 1
        if ($newer) { $needsBuild = $true }
    }
}

if ($needsBuild) {
    Write-Host "[Chambyrinth] Preparing build and runtime classpath..." -ForegroundColor Cyan
    $env:MAVEN_OPTS = "--enable-native-access=ALL-UNNAMED"
    & (Join-Path $root "mvnw.cmd") -q compile org.apache.maven.plugins:maven-dependency-plugin:3.8.1:build-classpath -DincludeScope=runtime "-Dmdep.outputFile=target\run-cp.txt"
    if ($LASTEXITCODE -ne 0) {
        exit $LASTEXITCODE
    }
    $deps = (Get-Content -Path $cpFile -Raw).Trim()
    $classpath = if ($deps) { "target/classes;$deps" } else { "target/classes" }
    $escaped = $classpath.Replace('\', '/').Replace('"', '\"')
    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($argFile, "-cp`n`"$escaped`"`n", $utf8NoBom)
}

$exeName = if ($Console) { "java.exe" } else { "javaw.exe" }
$launcher = if ($jdkHome -and (Test-Path (Join-Path $jdkHome "bin\$exeName"))) {
    Join-Path $jdkHome "bin\$exeName"
} else {
    $cmd = Get-Command $exeName -ErrorAction SilentlyContinue
    if ($cmd) { $cmd.Source } else { $exeName }
}

$jvmArgs = @("--enable-native-access=ALL-UNNAMED", "@target/run.argfile")
$appArgs = @()
foreach ($arg in $ExtraArgs) {
    if ($arg -eq "--rebuild") { continue }
    if ($arg -eq "--console") { continue }
    if ($arg.StartsWith("-D") -or $arg.StartsWith("-X") -or $arg.StartsWith("--")) {
        $jvmArgs += $arg
    } else {
        $appArgs += $arg
    }
}
$jvmArgs += "com.chambyrinth.ChambyrinthApp"
if ($appArgs.Count -gt 0) {
    $jvmArgs += $appArgs
}

if ($Console) {
    & $launcher @jvmArgs
    exit $LASTEXITCODE
}

Start-Process -FilePath $launcher -ArgumentList $jvmArgs -WorkingDirectory $root
exit 0
