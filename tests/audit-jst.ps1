$ErrorActionPreference='Stop'; $base='http://127.0.0.1:18080';$session=New-Object Microsoft.PowerShell.Commands.WebRequestSession
function GetApi($path){Invoke-WebRequest -UseBasicParsing "$base$path" -WebSession $session}
function SendApi($path,$method,$body,$form=$false){
 $csrf=(GetApi '/api/csrf').Content | ConvertFrom-Json;$h=@{};$h[$csrf.headerName]=$csrf.token
 $o=@{Uri="$base$path";Method=$method;WebSession=$session;Headers=$h;UseBasicParsing=$true}
 if($null -ne $body){if($form){$o.ContentType='application/x-www-form-urlencoded';$o.Body=$body}else{$o.ContentType='application/json';$o.Body=[Text.Encoding]::UTF8.GetBytes(($body | ConvertTo-Json -Compress))}}
 Invoke-WebRequest @o
}
$date=[DateTimeOffset]::UtcNow.ToOffset([TimeSpan]::FromHours(9)).AddDays(4).ToString('yyyy-MM-dd')
$d=(SendApi '/api/reservations/confirm' 'POST' @{workshopId=1;date=$date;time='13:00';people=1;name='JST Audit';email='audit@example.com'}).Content | ConvertFrom-Json
$created=(SendApi '/api/reservations' 'POST' @{draftToken=$d.draftToken}).Content | ConvertFrom-Json
$null=SendApi '/api/admin/login' 'POST' 'username=InitialTestAdmin&password=initial-test-password' $true
Start-Sleep -Seconds 2
$u=(SendApi "/api/admin/reservations/$($created.id)" 'PUT' @{date=$date;time='13:00';people=2;name='JST Audit';email='audit@example.com';version=$created.version}).Content | ConvertFrom-Json
$sql="SELECT @@session.time_zone,DATE_FORMAT(created_at,'%Y-%m-%dT%H:%i:%s'),DATE_FORMAT(updated_at,'%Y-%m-%dT%H:%i:%s'),ABS(TIMESTAMPDIFF(SECOND,updated_at,NOW())) FROM reservations WHERE id=$([long]$created.id)"
$result=& docker exec -e MYSQL_PWD=mapper_test_password inimu-test-test-db-1 mysql -u mapper_test inimu_db -N -B -e $sql
if($LASTEXITCODE -ne 0){throw 'SQL failed'}; $p=$result -split "`t"
if($p[0] -ne '+09:00' -or $created.createdAt -ne ($p[1]+'+09:00') -or $u.updatedAt -ne ($p[2]+'+09:00') -or $p[2] -le $p[1] -or [int]$p[3] -gt 30){throw 'JST timestamps did not match'}
Write-Output 'TC-072 PASS: MySQL JST, API +09:00, update timestamp advances and matches DB'
