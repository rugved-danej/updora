param(
    [Parameter(Mandatory = $true)][string]$Owner,
    [Parameter(Mandatory = $true)][string]$Repo,
    [Parameter(Mandatory = $true)][string]$CurrentVersion,
    [string]$AssetPattern = "*.exe",
    [string]$OutDir = "$env:TEMP\updora"
)

$ErrorActionPreference = "Stop"
$headers = @{ "Accept" = "application/vnd.github+json"; "User-Agent" = "Updora-PS/1.0" }
$releases = Invoke-RestMethod -Uri "https://api.github.com/repos/$Owner/$Repo/releases?per_page=10" -Headers $headers
$latest = $releases | Where-Object { -not $_.draft -and -not $_.prerelease } | Select-Object -First 1
if (-not $latest) { Write-Host "No stable releases found."; exit 0 }

$latestVer = $latest.tag_name.TrimStart('v', 'V')
$curVer = $CurrentVersion.TrimStart('v', 'V')
if ([version]($latestVer -split '-')[0] -le [version]($curVer -split '-')[0]) {
    Write-Host "Up to date ($CurrentVersion)."
    exit 0
}

$asset = $latest.assets | Where-Object { $_.name -like $AssetPattern } | Select-Object -First 1
if (-not $asset) { throw "No asset matching $AssetPattern in $($latest.tag_name)" }

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null
$dest = Join-Path $OutDir $asset.name
Invoke-WebRequest -Uri $asset.browser_download_url -OutFile $dest -Headers $headers

if ($asset.digest -and $asset.digest.StartsWith("sha256:")) {
    $expected = $asset.digest.Substring(7).ToLowerInvariant()
    $actual = (Get-FileHash -Path $dest -Algorithm SHA256).Hash.ToLowerInvariant()
    if ($actual -ne $expected) {
        Remove-Item $dest -Force
        throw "SHA-256 mismatch: expected $expected, got $actual"
    }
}

Write-Host "Downloaded verified update: $dest"
