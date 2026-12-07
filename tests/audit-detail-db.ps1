$ErrorActionPreference='Stop'; $base='http://127.0.0.1:18082'; $session=New-Object Microsoft.PowerShell.Commands.WebRequestSession
$csrf=(Invoke-WebRequest -UseBasicParsing "$base/api/csrf" -WebSession $session).Content | ConvertFrom-Json
$headers=@{}; $headers[$csrf.headerName]=$csrf.token
$login=Invoke-WebRequest -UseBasicParsing "$base/api/admin/login" -Method POST -WebSession $session -Headers $headers -ContentType 'application/x-www-form-urlencoded' -Body 'username=InitialTestAdmin&password=initial-test-password'
if($login.StatusCode -ne 204){throw 'login failed'}
$r=Invoke-WebRequest -UseBasicParsing "$base/api/admin/reservations/1" -WebSession $session
$data=[Text.Encoding]::UTF8.GetString($r.RawContentStream.ToArray()) | ConvertFrom-Json
$sql="SELECT r.id,r.workshop_id,HEX(w.name),DATE_FORMAT(r.``date``,'%Y-%m-%d'),TIME_FORMAT(r.``time``,'%H:%i'),r.people,HEX(r.name),HEX(r.email),DATE_FORMAT(r.created_at,'%Y-%m-%dT%H:%i:%s'),DATE_FORMAT(r.updated_at,'%Y-%m-%dT%H:%i:%s'),r.version FROM reservations r JOIN workshops w ON r.workshop_id=w.id WHERE r.id=1"
$v=& docker exec -e MYSQL_PWD=mapper_test_root_password inimu-test-init-test-db-1 mysql -uroot inimu_db -N -B -e $sql
if($LASTEXITCODE -ne 0){throw 'SQL failed'}; $p=$v -split "`t"
function Hex($x){([BitConverter]::ToString([Text.Encoding]::UTF8.GetBytes($x))).Replace('-','')}
if($r.StatusCode -ne 200 -or $data.id -ne [long]$p[0] -or $data.workshopId -ne [long]$p[1] -or (Hex $data.workshopName) -ne $p[2] -or $data.date -ne $p[3] -or $data.time -ne $p[4] -or $data.people -ne [int]$p[5] -or (Hex $data.name) -ne $p[6] -or (Hex $data.email) -ne $p[7] -or $data.createdAt -ne ($p[8]+'+09:00') -or $data.updatedAt -ne ($p[9]+'+09:00') -or $data.version -ne [int]$p[10]) { throw 'Detail does not match DB' }
Write-Output 'TC-038 PASS: all public detail fields match DB including JST timestamps'
