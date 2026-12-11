param(
    [string]$Owner = "TieProMax",
    [string]$Version = "2.27"
)

$ErrorActionPreference = 'Stop'

# Proj = parent of the folder this script lives in (双平台发布\.. = QCall)
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$Proj = Split-Path -Parent $scriptDir

# 1) Gitee owner into dual-source config
$uc = Join-Path $Proj 'app\src\main\java\com\upnp\fakeCall\UpdateChecker.kt'
$t = [IO.File]::ReadAllText($uc, [Text.Encoding]::UTF8)
$t = $t -replace 'private const val GITEE_OWNER = "[^"]*"', ('private const val GITEE_OWNER = "' + $Owner + '"')
[IO.File]::WriteAllText($uc, $t, (New-Object Text.UTF8Encoding $false))

# 2) versionName; only bump versionCode when version actually changed (idempotent)
$b = Join-Path $Proj 'app\build.gradle.kts'
$v = [IO.File]::ReadAllText($b, [Text.Encoding]::UTF8)
$nameMatch = [regex]::Match($v, 'versionName = "([^"]*)"')
$oldName = if ($nameMatch.Success) { $nameMatch.Groups[1].Value } else { '' }
$v = $v -replace 'versionName = "[^"]*"', ('versionName = "' + $Version + '"')
$codeMatch = [regex]::Match($v, 'versionCode = (\d+)')
$code = if ($codeMatch.Success) { [int]$codeMatch.Groups[1].Value } else { 1 }
if ($oldName -ne $Version) { $code = $code + 1 }
$v = $v -replace 'versionCode = \d+', ('versionCode = ' + $code)
[IO.File]::WriteAllText($b, $v, (New-Object Text.UTF8Encoding $false))

Write-Host ("OK: GITEE_OWNER=" + $Owner + "  versionName=" + $Version + "  versionCode=" + $code)
