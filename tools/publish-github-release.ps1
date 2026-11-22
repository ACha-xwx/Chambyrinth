[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)] [string]$Tag,
    [Parameter(Mandatory = $true)] [string]$Name,
    [Parameter(Mandatory = $true)] [string]$TargetCommit,
    [string]$Body = '',
    [string]$AssetPath
)

$ErrorActionPreference = 'Stop'
$repository = 'ACha-xwx/Chambyrinth'

$credentialProcess = [Diagnostics.ProcessStartInfo]::new()
$credentialProcess.FileName = (Get-Command git.exe).Source
$credentialProcess.Arguments = 'credential fill'
$credentialProcess.UseShellExecute = $false
$credentialProcess.RedirectStandardInput = $true
$credentialProcess.RedirectStandardOutput = $true
$credentialProcess.RedirectStandardError = $true
$credentialProcess.CreateNoWindow = $true
$credentialProcess.EnvironmentVariables['GIT_TERMINAL_PROMPT'] = '0'
$process = [Diagnostics.Process]::new()
$process.StartInfo = $credentialProcess
[void]$process.Start()
$process.StandardInput.Write("protocol=https`nhost=github.com`n`n")
$process.StandardInput.Close()
$credentialText = $process.StandardOutput.ReadToEnd()
$process.WaitForExit()
$credential = @{}
foreach ($line in ($credentialText -split "`n")) {
    if ($line -match '^([^=]+)=(.*)$') { $credential[$matches[1]] = $matches[2].Trim() }
}
if (-not $credential.password) { throw 'GitHub credentials are unavailable through Git Credential Manager.' }

$headers = @{
    Authorization = "Bearer $($credential.password)"
    'User-Agent' = 'Chambyrinth-release-publisher'
    Accept = 'application/vnd.github+json'
    'X-GitHub-Api-Version' = '2022-11-28'
}
$releaseUri = "https://api.github.com/repos/$repository/releases/tags/$Tag"
try {
    $release = Invoke-RestMethod -Headers $headers -Uri $releaseUri
} catch {
    $status = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode } else { 0 }
    if ($status -ne 404) { throw }
    $releaseBody = @{
        tag_name = $Tag
        name = $Name
        target_commitish = $TargetCommit
        body = $Body
        draft = $false
        prerelease = $false
    } | ConvertTo-Json
    $release = Invoke-RestMethod -Method Post -Headers $headers -ContentType 'application/json' `
        -Body $releaseBody -Uri "https://api.github.com/repos/$repository/releases"
}

if ($AssetPath) {
    $asset = (Resolve-Path -LiteralPath $AssetPath).Path
    $assetName = [IO.Path]::GetFileName($asset)
    $existingAsset = $release.assets | Where-Object name -eq $assetName | Select-Object -First 1
    if (-not $existingAsset) {
        $uploadBase = $release.upload_url -replace '\{.*$', ''
        $uploadUri = "$uploadBase`?name=$([uri]::EscapeDataString($assetName))"
        $assetHeaders = @{
            Authorization = $headers.Authorization
            'User-Agent' = $headers['User-Agent']
            Accept = 'application/vnd.github+json'
            'X-GitHub-Api-Version' = '2022-11-28'
            'Content-Type' = 'application/octet-stream'
        }
        $uploadedAsset = Invoke-RestMethod -Method Post -Headers $assetHeaders -InFile $asset `
            -Uri $uploadUri
        $release.assets += $uploadedAsset
    }
}

[pscustomobject]@{
    Tag = $release.tag_name
    Name = $release.name
    Url = $release.html_url
    Draft = $release.draft
    Assets = @($release.assets | Select-Object name, size, browser_download_url)
} | ConvertTo-Json -Depth 4
