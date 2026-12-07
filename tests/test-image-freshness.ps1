param([switch]$Build)
$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$dockerInputs = @('Dockerfile', '.dockerignore', 'compose.test.yaml', 'tests/test-image-freshness.ps1', 'pom.xml', 'index.html', 'reserve.html', 'confirm.html', 'complete.html', 'src', 'css', 'js', 'assets')
$files = [Collections.Generic.List[string]]::new()
foreach ($relative in $dockerInputs) {
    $path = Join-Path $root $relative
    if (-not (Test-Path -LiteralPath $path)) { throw "Docker build input is missing: $relative" }
    $item = Get-Item -LiteralPath $path
    if ($item.PSIsContainer) {
        Get-ChildItem -LiteralPath $path -File -Recurse | ForEach-Object { $files.Add($_.FullName) }
    } else { $files.Add($item.FullName) }
}
$entries = @($files | ForEach-Object {
    $relative = $_.Substring($root.Length).TrimStart([char[]]@([char]92, [char]47)).Replace([char]92, [char]47)
    $hash = (Get-FileHash -Algorithm SHA256 -LiteralPath $_).Hash.ToLowerInvariant()
    "$relative`:$hash"
})
[Array]::Sort($entries, [StringComparer]::Ordinal)
$digest = [Security.Cryptography.SHA256]::Create()
try { $expected = [BitConverter]::ToString($digest.ComputeHash([Text.Encoding]::UTF8.GetBytes(($entries -join "`n")))).Replace('-', '').ToLowerInvariant() }
finally { $digest.Dispose() }
if ($Build) {
    $old = $env:INIMU_TEST_SOURCE_SHA
    try {
        $env:INIMU_TEST_SOURCE_SHA = $expected
        Push-Location $root
        try { & docker compose -f compose.test.yaml build browser-app; if ($LASTEXITCODE -ne 0) { throw 'Test image build failed' } }
        finally { Pop-Location }
    } finally { $env:INIMU_TEST_SOURCE_SHA = $old }
}
$savedPreference = $ErrorActionPreference
$ErrorActionPreference = 'Continue'
$labelsJson = & docker image inspect --format '{{json .Config.Labels}}' inimu-test-app:local 2>$null
$code = $LASTEXITCODE
$ErrorActionPreference = $savedPreference
if ($code -ne 0) { Write-Output 'IMAGE MISSING: build with tests/test-image-freshness.ps1 -Build'; exit 1 }
$labels = $labelsJson | ConvertFrom-Json
$actual = if ($null -ne $labels) { $labels.'com.inimu.source-sha256' } else { $null }
if ($actual -ne $expected) { Write-Output 'IMAGE STALE OR UNVERIFIED: rebuild with tests/test-image-freshness.ps1 -Build'; exit 1 }
Write-Output "IMAGE FRESH: local Dockerfile inputs match label; files=$($files.Count)"
Write-Output 'BASE IMAGE NOTE: external base-image updates are not checked; review them separately.'
