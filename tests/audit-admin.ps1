$ErrorActionPreference='Stop'
$base='http://127.0.0.1:18080'
$session=New-Object Microsoft.PowerShell.Commands.WebRequestSession
function Request($path,$method='GET',$form=$null,$json=$false) {
 $opts=@{Uri="$base$path"; Method=$method; WebSession=$session; UseBasicParsing=$true}
 if ($method -ne 'GET') {
  $csrf=(Invoke-WebRequest -UseBasicParsing "$base/api/csrf" -WebSession $session).Content | ConvertFrom-Json
  $opts.Headers=@{}; $opts.Headers[$csrf.headerName]=$csrf.token
 }
 if ($null -ne $form) {
  if ($json) { $opts.ContentType='application/json; charset=utf-8'; $opts.Body=[Text.Encoding]::UTF8.GetBytes(($form | ConvertTo-Json -Compress)) }
  else { $opts.ContentType='application/x-www-form-urlencoded'; $opts.Body=$form }
 }
 try { $r=Invoke-WebRequest @opts; return @{status=[int]$r.StatusCode; body=$r.Content} }
 catch { if (-not $_.Exception.Response) { throw }; $r=$_.Exception.Response; $reader=[IO.StreamReader]::new($r.GetResponseStream()); $body=$reader.ReadToEnd(); $reader.Dispose(); return @{status=[int]$r.StatusCode;body=$body} }
}
function Assert($condition,$message) { if (-not $condition) { throw $message } }
function Case($id,$action) { try { & $action; Write-Output "$id PASS" } catch { Write-Output "$id FAIL: $($_.Exception.Message)" } }
function Login($name,$password) { Request '/api/admin/login' 'POST' ('username='+[uri]::EscapeDataString($name)+'&password='+[uri]::EscapeDataString($password)) }
Case 'TC-031-PART' {
 $a=Login 'InitialTestAdmin' 'wrong-password'; $b=Login 'no-such-audit-user' 'wrong-password'
 Assert ($a.status -eq 401 -and $b.status -eq 401) "status: $($a.status)/$($b.status)"
 $x=$a.body | ConvertFrom-Json; $y=$b.body | ConvertFrom-Json
 Assert ($x.code -eq $y.code -and $x.message -eq $y.message) 'error messages differ'
 $auth=Request '/api/admin/reservations'; Assert ($auth.status -eq 401) 'unauthenticated session accessed admin data'
}
Case 'TC-032' {
 foreach($p in @(@('','x'),@(('a'*65),'x'),@('audit-empty-pw',''),@('audit-long-pw',('a'*73)))) {
  $r=Login $p[0] $p[1]; Assert ($r.status -in @(400,401)) "invalid credentials status $($r.status)"
 }
 $r=Request '/api/admin/reservations'; Assert ($r.status -eq 401) 'invalid credentials authenticated'
}
Case 'TC-033-PART' {
 $suffix=[guid]::NewGuid().ToString('N').Substring(0,8); $user="audit-rate-$suffix"
 for($i=1;$i -le 5;$i++) { $r=Login $user 'wrong'; Assert ($r.status -eq 401) "failure $i status $($r.status)" }
 $r=Login $user 'wrong'; Assert ($r.status -eq 429) "limit status $($r.status)"
 $r=Login "audit-other-$suffix" 'wrong'; Assert ($r.status -eq 401) "other id status $($r.status)"
}
$auth=Login 'InitialTestAdmin' 'initial-test-password'; if ($auth.status -ne 204) { throw "test admin login failed: $($auth.status)" }
Case 'TC-049-PART' { foreach($query in @('?id=0','?date=2027-02-29')) { $r=Request "/api/admin/reservations$query"; Assert ($r.status -eq 400) "invalid search $query status $($r.status)" } }
Case 'TC-050-PART' { $r=Request '/api/admin/reservations?id=999999999'; Assert ($r.status -eq 200 -and $r.body.Trim() -eq '[]') "empty search status $($r.status)" }
Case 'TC-052' { foreach($query in @('?sort=id','?direction=invalid')) { $r=Request "/api/admin/reservations$query"; Assert ($r.status -eq 400) "invalid sort $query status $($r.status)" } }
Case 'TC-040-and-029' {
 $date=[DateTimeOffset]::UtcNow.ToOffset([TimeSpan]::FromHours(9)).AddDays(3).ToString('yyyy-MM-dd')
 $draft=Request '/api/reservations/confirm' 'POST' @{workshopId=1;date=$date;time='11:30';people=2;name='Audit Sample';email='audit@example.com'} $true
 Assert ($draft.status -eq 200) "draft status $($draft.status)"; $token=($draft.body | ConvertFrom-Json).draftToken
 $created=Request '/api/reservations' 'POST' @{draftToken=$token} $true; Assert ($created.status -eq 201) "create status $($created.status)"
 $item=$created.body | ConvertFrom-Json; $id=$item.id
 $newDate=[DateTimeOffset]::UtcNow.ToOffset([TimeSpan]::FromHours(9)).AddDays(4).ToString('yyyy-MM-dd')
 $updated=Request "/api/admin/reservations/$id" 'PUT' @{date=$newDate;time='14:00';people=3;name='Updated Audit';email='changed@example.com';version=$item.version} $true
 Assert ($updated.status -eq 200) "update status $($updated.status)"; $u=$updated.body | ConvertFrom-Json
 $detail=Request "/api/admin/reservations/$id"; $d=$detail.body | ConvertFrom-Json
 Assert ($detail.status -eq 200 -and $d.date -eq $newDate -and $d.time -eq '14:00' -and $d.people -eq 3 -and $d.name -eq 'Updated Audit' -and $d.email -eq 'changed@example.com' -and $d.version -eq ($item.version+1)) 'updated fields do not match'
 Write-Output 'TC-040 PASS'
 $beforeList=Request '/api/admin/reservations'; $beforeItems=$beforeList.body | ConvertFrom-Json; $beforeCount=$beforeItems.Count
 $deleted=Request "/api/admin/reservations/$id`?version=$($u.version)" 'DELETE'; Assert ($deleted.status -eq 204) "delete status $($deleted.status)"
 $completed=Request '/api/reservations/completed'; $again=Request '/api/reservations' 'POST' @{draftToken=$token} $true
 $missing=Request "/api/admin/reservations?id=$id"
 Assert ($completed.status -eq 404 -and $again.status -eq 409 -and $missing.status -eq 200 -and $missing.body.Trim() -eq '[]') "deleted completion/retry/list status $($completed.status)/$($again.status)/$($missing.status)"
 $afterList=Request '/api/admin/reservations'; $afterItems=$afterList.body | ConvertFrom-Json; $afterCount=$afterItems.Count
 Assert ($afterCount -eq ($beforeCount-1)) "unexpected list count after retry: $beforeCount/$afterCount"
 Write-Output 'TC-029 PASS'
}
