# Dedicated test instance only. Never run against a development database.
$ErrorActionPreference = 'Stop'
$base = 'http://127.0.0.1:18080'
$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
function Request($path, $method = 'GET', $body = $null, $raw = $false) {
    $opts = @{Uri="$base$path"; Method=$method; WebSession=$session; UseBasicParsing=$true}
    if ($method -ne 'GET') {
        $csrf = (Invoke-WebRequest -UseBasicParsing -Uri "$base/api/csrf" -WebSession $session).Content | ConvertFrom-Json
        $opts.Headers = @{}; $opts.Headers[$csrf.headerName] = $csrf.token
    }
    if ($null -ne $body) {
        $opts.ContentType='application/json; charset=utf-8'
        if ($raw) { $payload=$body } else { $payload=$body | ConvertTo-Json -Compress }
        $opts.Body=[Text.Encoding]::UTF8.GetBytes($payload)
    }
    try { $response=Invoke-WebRequest @opts; return @{status=[int]$response.StatusCode; body=$response.Content} }
    catch {
        if (-not $_.Exception.Response) { throw }
        $resp=$_.Exception.Response; $reader=[IO.StreamReader]::new($resp.GetResponseStream()); $text=$reader.ReadToEnd(); $reader.Dispose()
        return @{status=[int]$resp.StatusCode; body=$text}
    }
}
function Assert($condition, $message) { if (-not $condition) { throw $message } }
function Case($id, $action) {
    try { & $action; Write-Output "$id PASS" }
    catch { Write-Output "$id FAIL: $($_.Exception.Message)" }
}
$today=[DateTimeOffset]::UtcNow.ToOffset([TimeSpan]::FromHours(9)).Date
function InputData { return @{workshopId=1; date=$today.AddDays(2).ToString('yyyy-MM-dd'); time='13:00'; people=2; name='Sample Person'; email='demo@example.com'} }
function Confirm($data) { Request '/api/reservations/confirm' 'POST' $data }
Case 'TC-006' {
    foreach($field in @('workshopId','date','time','people','name','email')) {
        $v=InputData; $v.Remove($field); $r=Confirm $v
        Assert ($r.status -eq 400) "$field expected 400, got $($r.status)"
        $errorBody=$r.body | ConvertFrom-Json; Assert ($null -ne $errorBody.fieldErrors.$field) "$field missing field error"
    }
}
Case 'TC-007' { foreach($d in @(@(-1,400),@(0,400),@(1,200))) { $v=InputData; $v.date=$today.AddDays($d[0]).ToString('yyyy-MM-dd'); $r=Confirm $v; Assert ($r.status -eq $d[1]) "date offset $($d[0]): $($r.status)" } }
Case 'TC-008' { foreach($p in @(@(0,400),@(1,200),@(10,200),@(11,400))) { $v=InputData; $v.people=$p[0]; $r=Confirm $v; Assert ($r.status -eq $p[1]) "people $($p[0]): $($r.status)" } }
Case 'TC-009' { foreach($p in @(1.5,'abc')) { $v=InputData; $v.people=$p; $r=Confirm $v; Assert ($r.status -eq 400) "people invalid: $($r.status)" } }
Case 'TC-010' { foreach($p in @(@('   ',400),@('A',200),@(('A'*80),200),@(('A'*81),400))) { $v=InputData; $v.name=$p[0]; $r=Confirm $v; Assert ($r.status -eq $p[1]) "name length $($p[0].Length): $($r.status)" } }
Case 'TC-011' { $v=InputData; $v.name='  Sample Person  '; $r=Confirm $v; Assert ($r.status -eq 200) 'confirm failed'; $draft=Request '/api/reservations/draft'; $d=$draft.body | ConvertFrom-Json; Assert ($d.name -eq 'Sample Person') 'trim not retained' }
Case 'TC-012' { foreach($p in @(@('00:00',200),@('23:59',200),@('24:00',400))) { $v=InputData; $v.time=$p[0]; $r=Confirm $v; Assert ($r.status -eq $p[1]) "time $($p[0]): $($r.status)" } }
Case 'TC-013' { $v=InputData; $v.date='2027-02-29'; $a=Confirm $v; $v=InputData; $v.time='25:00'; $b=Confirm $v; $c=Request '/api/reservations/confirm' 'POST' '{' $true; Assert ($a.status -eq 400 -and $b.status -eq 400 -and $c.status -eq 400) "invalid date/time/json statuses: $($a.status)/$($b.status)/$($c.status)"; foreach($r in @($a,$b,$c)) { $parsed=$r.body | ConvertFrom-Json; Assert ($null -ne $parsed.code) 'missing JSON error code' } }
Case 'TC-014' { foreach($email in @('not-an-email','demo@other.com')) { $v=InputData; $v.email=$email; $r=Confirm $v; Assert ($r.status -eq 400) "invalid email accepted: $($r.status)" } }
Case 'TC-015' { $statuses=@(); foreach($length in @(254,255)) { $v=InputData; $v.email=('a'*($length-12))+'@example.com'; $r=Confirm $v; $statuses += $r.status }; Assert ($statuses[0] -eq 200 -and $statuses[1] -eq 400) "length 254/255: $($statuses -join '/')" }
Case 'EXTRA-EMAIL-LOCAL' { $statuses=@(); foreach($length in @(64,65)) { $v=InputData; $v.email=('a'*$length)+'@example.com'; $r=Confirm $v; $statuses += $r.status }; Assert ($statuses[0] -eq 200 -and $statuses[1] -eq 400) "local length 64/65: $($statuses -join '/')" }
Case 'TC-016' { $v=InputData; $v.email='demo@EXAMPLE.COM'; $r=Confirm $v; Assert ($r.status -eq 200) "uppercase domain: $($r.status)" }
Case 'TC-017' { $v=InputData; $v.workshopId=999999999; $r=Confirm $v; Assert ($r.status -eq 400) "unknown workshop: $($r.status)" }
Case 'TC-027' { $v=InputData; $null=Confirm $v; $r=Request '/api/reservations/draft' 'DELETE'; $a=Request '/api/reservations/draft'; $b=Request '/api/reservations/completed'; Assert ($r.status -eq 204 -and $a.status -eq 404 -and $b.status -eq 404) "clear statuses $($r.status)/$($a.status)/$($b.status)" }
