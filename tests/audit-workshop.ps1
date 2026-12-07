$ErrorActionPreference='Stop'
$container='inimu-test-test-db-1'
function Sql($statement) {
    $result = & docker exec -e MYSQL_PWD=mapper_test_password $container mysql -u mapper_test -N -B -e $statement
    if ($LASTEXITCODE -ne 0) { throw 'Dedicated database command failed' }
    return $result
}
$before=Sql 'SELECT active FROM inimu_db.workshops WHERE id=1'
if ($before -ne '1') { throw 'Expected dedicated workshop to be active; no change made' }
$response=Invoke-WebRequest -UseBasicParsing 'http://127.0.0.1:18080/api/workshops'
$data=@([Text.Encoding]::UTF8.GetString($response.RawContentStream.ToArray()) | ConvertFrom-Json)[0]
$db=Sql 'SELECT id,price,duration_minutes,fragrance_choices,selected_fragrances,HEX(name),HEX(take_home),HEX(location) FROM inimu_db.workshops WHERE id=1'
$parts=$db -split "`t"
if ($response.StatusCode -ne 200 -or $data.id -ne [int]$parts[0] -or $data.price -ne [int]$parts[1] -or $data.durationMinutes -ne [int]$parts[2] -or $data.fragranceChoices -ne [int]$parts[3] -or $data.selectedFragrances -ne [int]$parts[4]) { throw 'TC-001 values differ' }
for ($i=0; $i -lt 3; $i++) {
    $value=@($data.name,$data.takeHome,$data.location)[$i]
    $hex=([BitConverter]::ToString([Text.Encoding]::UTF8.GetBytes($value))).Replace('-','')
    if ($hex -ne $parts[$i+5]) { throw 'TC-001 text differs from DB' }
}
Write-Output 'TC-001 all API fields match DB'
try {
    $null=Sql 'UPDATE inimu_db.workshops SET active=0 WHERE id=1'
    $response=Invoke-WebRequest -UseBasicParsing 'http://127.0.0.1:18080/api/workshops'
    if ($response.StatusCode -ne 200 -or $response.Content.Trim() -ne '[]') { throw 'TC-002 did not return 200 and []' }
    Write-Output 'TC-002 real HTTP 200 and empty array'
    $countBefore=Sql 'SELECT COUNT(*) FROM inimu_db.reservations'
    $session=New-Object Microsoft.PowerShell.Commands.WebRequestSession
    $csrf=(Invoke-WebRequest -UseBasicParsing 'http://127.0.0.1:18080/api/csrf' -WebSession $session).Content | ConvertFrom-Json
    $headers=@{}; $headers[$csrf.headerName]=$csrf.token
    $date=[DateTimeOffset]::UtcNow.ToOffset([TimeSpan]::FromHours(9)).AddDays(2).ToString('yyyy-MM-dd')
    $body=@{workshopId=1; date=$date; time='13:00'; people=1; name='Sample'; email='demo@example.com'} | ConvertTo-Json -Compress
    try { $null=Invoke-WebRequest -UseBasicParsing -Uri 'http://127.0.0.1:18080/api/reservations/confirm' -Method POST -WebSession $session -Headers $headers -ContentType 'application/json' -Body $body; throw 'TC-017 inactive workshop accepted' }
    catch { if (-not $_.Exception.Response -or [int]$_.Exception.Response.StatusCode -ne 400) { throw } }
    $countAfter=Sql 'SELECT COUNT(*) FROM inimu_db.reservations'
    if ($countBefore -ne $countAfter) { throw 'TC-017 reservation count changed' }
    Write-Output 'TC-017 inactive workshop 400 and reservation count unchanged'
} finally {
    $null=Sql 'UPDATE inimu_db.workshops SET active=1 WHERE id=1'
}
$after=Sql 'SELECT active FROM inimu_db.workshops WHERE id=1'
if ($after -ne '1') { throw 'Restoration failed' }
Write-Output 'Dedicated workshop restored active=1'
