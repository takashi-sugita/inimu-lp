$ErrorActionPreference = 'Stop'
$projectName = 'inimu-test'
$composeFile = 'compose.test.yaml'
function DatabaseSnapshot {
    $sql = "SET SESSION group_concat_max_len=1048576; SELECT COUNT(*),SHA2(COALESCE(GROUP_CONCAT(CONCAT_WS('|',id,workshop_id,``date``,``time``,people,name,email,draft_token,version,created_at,updated_at) ORDER BY id SEPARATOR '#'),''),256) FROM reservations"
    $result = docker compose -p $projectName -f $composeFile exec -T -e MYSQL_PWD=mapper_test_password test-db mysql -umapper_test inimu_db -N -B -e $sql
    if ($LASTEXITCODE -ne 0) { throw 'Dedicated database snapshot failed' }
    return $result.Trim()
}
$before = DatabaseSnapshot
$mount = "type=bind,source=$((Get-Location).Path),target=/workspace,readonly"
docker run --label com.inimu.test-purpose=f003 --network inimu-test_default --mount $mount -w /workspace node:22 node tests/f003-live-integration.cjs
if ($LASTEXITCODE -ne 0) { throw 'Sample button integration test failed' }
$after = DatabaseSnapshot
if ($before -ne $after) { throw "Database content changed: $before -> $after" }
$count = ($after -split "`t")[0]
Write-Output "PASS F003-10: $count database rows and full stored reservation contents unchanged"
