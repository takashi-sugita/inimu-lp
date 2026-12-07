$ErrorActionPreference = 'Stop'
$projectName = 'inimu-test-init-check'
$composeFile = 'compose.init-test.yaml'
function Snapshot {
    $sql = "SELECT COUNT(*),COUNT(DISTINCT draft_token),SHA2(GROUP_CONCAT(CONCAT_WS('|',id,workshop_id,``date``,``time``,people,name,email,draft_token) ORDER BY id SEPARATOR '#'),256) FROM reservations"
    $result = docker compose -p $projectName -f $composeFile exec -T -e MYSQL_PWD=init_test_root_password init-db mysql -uroot inimu_db -N -B -e $sql
    if ($LASTEXITCODE -ne 0) { throw 'MySQL snapshot failed' }
    return $result.Trim()
}
$before = Snapshot
$parts = $before -split "`t"
if ($parts.Count -ne 3 -or $parts[0] -ne '5' -or $parts[1] -ne '5') { throw "Expected five distinct initial reservations: $before" }
docker compose -p $projectName -f $composeFile restart init-db
if ($LASTEXITCODE -ne 0) { throw 'Dedicated test DB restart failed' }
$after = $null
for ($i = 0; $i -lt 30; $i++) {
    try { $after = Snapshot; break } catch { Start-Sleep -Seconds 2 }
}
if ($null -eq $after) { throw 'Dedicated test DB did not become ready' }
if ($before -ne $after) { throw "Initial reservations changed after restart: $before -> $after" }
Write-Output 'PASS: five distinct initial reservations and their contents are unchanged after dedicated MySQL restart'
