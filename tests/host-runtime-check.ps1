# 開発DBを初期化せず、.envを自動読込したWindowsのJavaが同じDBへ接続できることを別ポートで確認する。
$ErrorActionPreference = 'Stop'
if (-not (Test-Path -LiteralPath '.env')) { throw 'Project .env is required.' }
foreach ($key in @('DB_HOST','DB_PORT','DB_NAME','DB_USERNAME','DB_PASSWORD','MYSQL_DATABASE','MYSQL_USER','MYSQL_PASSWORD','ADMIN_USERNAME','ADMIN_PASSWORD')) {
    [Environment]::SetEnvironmentVariable($key, $null, 'Process')
}
$jar = Join-Path (Get-Location).Path 'target/inimu-0.0.1-SNAPSHOT.jar'
if (-not (Test-Path -LiteralPath $jar)) { throw 'Build target/inimu-0.0.1-SNAPSHOT.jar before running this check.' }
$probe = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, 18083)
try { $probe.Start() } catch { throw 'Port 18083 is already in use.' } finally { $probe.Stop() }
$proc = $null
try {
    $proc = Start-Process -FilePath (Get-Command java).Source -ArgumentList @('-jar', "`"$jar`"", '--server.port=18083') -WorkingDirectory (Get-Location).Path -WindowStyle Hidden -RedirectStandardOutput 'target/step13-host-output.log' -RedirectStandardError 'target/step13-host-error.log' -PassThru
    $response = $null
    for ($i = 0; $i -lt 25; $i++) {
        if ($proc.HasExited) { throw 'Windows Java process exited before responding; inspect target/step13-host-output.log and target/step13-host-error.log locally.' }
        try { $response = Invoke-WebRequest -UseBasicParsing 'http://127.0.0.1:18083/api/workshops' -TimeoutSec 2; break } catch { Start-Sleep -Seconds 1 }
    }
    if ($null -eq $response -or $response.StatusCode -ne 200 -or $response.Content -notmatch 'durationMinutes') { throw 'Windows Java application did not return the expected workshop response.' }
    Write-Output 'PASS: Windows Java loaded .env and connected to the existing Docker MySQL on port 18083'
} finally {
    if ($proc -and -not $proc.HasExited) { Stop-Process -Id $proc.Id }
}
