$ErrorActionPreference='Stop'
function Snapshot {
 $sql="SET SESSION group_concat_max_len=1000000; SELECT (SELECT SHA2(GROUP_CONCAT(CONCAT_WS('|',id,name,price,duration_minutes,fragrance_choices,selected_fragrances,take_home,location,active,created_at,updated_at) ORDER BY id),256) FROM workshops), (SELECT SHA2(GROUP_CONCAT(CONCAT_WS('|',id,workshop_id,``date``,``time``,people,name,email,draft_token,version,created_at,updated_at) ORDER BY id),256) FROM reservations), (SELECT SHA2(GROUP_CONCAT(CONCAT_WS('|',id,username,password_hash,role,enabled,created_at,updated_at) ORDER BY id),256) FROM admins)"
 $v=& docker exec -e MYSQL_PWD=mapper_test_root_password inimu-test-test-db-1 mysql -uroot inimu_db -N -B -e $sql
 if ($LASTEXITCODE -ne 0) { throw 'Dedicated DB snapshot failed' }; return $v.Trim()
}
$before=Snapshot
$mount="type=bind,source=$((Resolve-Path (Join-Path $PSScriptRoot '..')).Path),target=/workspace,readonly"
$result=& docker run --label com.inimu.test-purpose=sql-input --mount $mount -w /workspace node:22 node tests/audit-sql-input.cjs
if ($LASTEXITCODE -ne 0) { throw 'SQL input test failed' }
$after=Snapshot
if ($before -ne $after) { throw 'Dedicated DB changed during SQL input tests' }
Write-Output $result
Write-Output 'TC-052/063 PASS: all three dedicated DB tables unchanged'
