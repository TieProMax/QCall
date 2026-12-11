param(
    [Parameter(Mandatory=$true)][string]$Owner,
    [Parameter(Mandatory=$true)][string]$Repo,
    [Parameter(Mandatory=$true)][string]$Token,
    [Parameter(Mandatory=$true)][string]$Tag,
    [Parameter(Mandatory=$true)][string]$Apk
)

$ErrorActionPreference = 'Stop'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$base = "https://gitee.com/api/v5/repos/$Owner/$Repo/releases"

Write-Host "  -> Checking existing release $Tag ..."
$releaseId = $null
try {
    $exists = Invoke-RestMethod -Uri "$base/tags/$Tag" -Method Get `
        -Headers @{ 'Content-Type' = 'application/json;charset=UTF-8' } `
        -Body @{ access_token = $Token } -TimeoutSec 30
    if ($exists -and $exists.id) {
        $releaseId = $exists.id
        Write-Host "  -> Release exists (id=$releaseId), uploading asset to it"
    }
} catch {
    Write-Host "  -> Not found, will create a new release"
}

if (-not $releaseId) {
    Write-Host "  -> Creating release ..."
    $body = @{
        access_token     = $Token
        tag_name         = $Tag
        name             = "QCall $Tag"
        body             = "QCall $Tag published via dual-platform sync. See attached APK."
        target_commitish = "master"
        prerelease       = $false
    }
    $created = Invoke-RestMethod -Uri $base -Method Post `
        -Headers @{ 'Content-Type' = 'application/json;charset=UTF-8' } `
        -Body ($body | ConvertTo-Json) -TimeoutSec 60
    $releaseId = $created.id
    if (-not $releaseId) { throw "Create release failed: $($created | ConvertTo-Json)" }
    Write-Host "  -> Release created (id=$releaseId)"
}

Write-Host "  -> Uploading APK asset ($(Split-Path $Apk -Leaf)) ..."

# PowerShell 5.1 Invoke-RestMethod has no -Form parameter.
# Build multipart/form-data manually to stay compatible with 5.1 and stock Windows.
$fileItem = Get-Item -Path $Apk
$boundary = '----QCallBoundary' + [Guid]::NewGuid().ToString('N')
$fileName = $fileItem.Name
$fileBytes = [System.IO.File]::ReadAllBytes($fileItem.FullName)

$headerLines = @()
$headerLines += "--$boundary"
$headerLines += "Content-Disposition: form-data; name=`"access_token`""
$headerLines += ""
$headerLines += $Token
$headerLines += "--$boundary"
$headerLines += "Content-Disposition: form-data; name=`"file`"; filename=`"$fileName`""
$headerLines += "Content-Type: application/octet-stream"
$headerLines += ""
$headerText = ($headerLines -join "`r`n") + "`r`n"
$footerText = "`r`n--$boundary--`r`n"

$headerBytes = [System.Text.Encoding]::UTF8.GetBytes($headerText)
$footerBytes = [System.Text.Encoding]::UTF8.GetBytes($footerText)

$stream = New-Object System.IO.MemoryStream
try {
    $stream.Write($headerBytes, 0, $headerBytes.Length)
    $stream.Write($fileBytes, 0, $fileBytes.Length)
    $stream.Write($footerBytes, 0, $footerBytes.Length)
    $bodyBytes = $stream.ToArray()
} finally {
    $stream.Dispose()
}

$uploadUri = "$base/$releaseId/attach_files?access_token=$Token"
$result = Invoke-RestMethod -Uri $uploadUri -Method Post `
    -ContentType "multipart/form-data; boundary=$boundary" `
    -Body $bodyBytes -TimeoutSec 300

if (-not $result) { throw "Upload returned empty response" }
Write-Host "  -> Gitee release published: $Tag"
Write-Host "  -> Download page: https://gitee.com/$Owner/$Repo/releases/tag/$Tag"
