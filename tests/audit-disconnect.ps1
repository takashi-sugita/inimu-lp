$ErrorActionPreference='Stop'
$network='inimu-test_default'
$db='inimu-test-test-db-1'
try {
    & docker network disconnect $network $db
    if ($LASTEXITCODE -ne 0) { throw 'Disconnect failed' }
    try {
        $r=Invoke-WebRequest -UseBasicParsing -Uri 'http://127.0.0.1:18080/api/workshops' -TimeoutSec 45
        throw "Expected 500; got $($r.StatusCode)"
    } catch {
        if (-not $_.Exception.Response -or [int]$_.Exception.Response.StatusCode -ne 500) { throw }
        Write-Output 'TC-003: isolated DB network failure returned 500'
    }
} finally {
    & docker network connect --alias test-db $network $db
    if ($LASTEXITCODE -ne 0) { throw 'Reconnect failed; restore dedicated DB network manually' }
}
for($i=0;$i -lt 30;$i++) {
    try { $r=Invoke-WebRequest -UseBasicParsing -Uri 'http://127.0.0.1:18080/api/workshops' -TimeoutSec 5; if ($r.StatusCode -eq 200) { Write-Output 'TC-003: DB network restored and HTTP 200'; return } } catch { }
    Start-Sleep -Seconds 1
}
throw 'Dedicated app did not recover after reconnect'
