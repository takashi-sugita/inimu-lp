$ErrorActionPreference='Stop'
$project='inimu-test-init'; $file='compose.audit-init.yaml'; $db='inimu-test-init-test-db-1'
function Snapshot {
 $sql="SELECT (SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='inimu_db'), (SELECT COUNT(*) FROM workshops), (SELECT COUNT(*) FROM reservations), (SELECT COUNT(*) FROM admins), (SELECT SHA2(GROUP_CONCAT(CONCAT_WS('|',id,name,price,duration_minutes,fragrance_choices,selected_fragrances,take_home,location,active,created_at,updated_at) ORDER BY id),256) FROM workshops), (SELECT SHA2(GROUP_CONCAT(CONCAT_WS('|',id,workshop_id,``date``,``time``,people,name,email,draft_token,version,created_at,updated_at) ORDER BY id),256) FROM reservations), (SELECT SHA2(GROUP_CONCAT(CONCAT_WS('|',id,username,password_hash,role,enabled,created_at,updated_at) ORDER BY id),256) FROM admins)"
 $r=& docker exec -e MYSQL_PWD=mapper_test_root_password $db mysql -uroot inimu_db -N -B -e $sql
 if ($LASTEXITCODE -ne 0) { throw 'snapshot failed' }; return $r.Trim()
}
for($i=0;$i -lt 30;$i++) { try { if((Invoke-WebRequest -UseBasicParsing 'http://127.0.0.1:18082/api/workshops' -TimeoutSec 2).StatusCode -eq 200) { break } } catch { }; Start-Sleep -Seconds 1 }
$before=Snapshot; $p=$before -split "`t"; if($p[0] -ne '3' -or $p[1] -ne '1' -or $p[2] -ne '5' -or $p[3] -ne '1') { throw 'Unexpected initial table or row counts' }
Write-Output 'TC-065 PASS: 3 tables, 1 workshop, 5 reservations, 1 admin'
& docker compose -p $project -f $file restart test-app | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'App restart failed' }
for($i=0;$i -lt 40;$i++) { try { if((Invoke-WebRequest -UseBasicParsing 'http://127.0.0.1:18082/api/workshops' -TimeoutSec 2).StatusCode -eq 200) { break } } catch { }; Start-Sleep -Seconds 1 }
$after=Snapshot; if($before -ne $after) { throw 'Tables or data changed after app restart' }
Write-Output 'TC-066 PASS: app restart leaves all three table snapshots unchanged'
