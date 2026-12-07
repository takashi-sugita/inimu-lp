$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$base = 'http://127.0.0.1:18080'
$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$guest = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$secrets = [Collections.Generic.Dictionary[string,Collections.Generic.List[string]]]::new()
$secrets['admin_password'] = [Collections.Generic.List[string]]::new()
$secrets['db_username'] = [Collections.Generic.List[string]]::new()
$secrets['db_passwords'] = [Collections.Generic.List[string]]::new()
$secrets['csrf'] = [Collections.Generic.List[string]]::new()
$secrets['draft_token'] = [Collections.Generic.List[string]]::new()
$secrets['session_id'] = [Collections.Generic.List[string]]::new()
$secrets['synthetic_personal'] = [Collections.Generic.List[string]]::new()
function Run-Docker([string]$arguments) {
  $p = [Diagnostics.Process]::new()
  $p.StartInfo = [Diagnostics.ProcessStartInfo]::new()
  $p.StartInfo.FileName = 'docker'
  $p.StartInfo.Arguments = $arguments
  $p.StartInfo.UseShellExecute = $false
  $p.StartInfo.CreateNoWindow = $true
  $p.StartInfo.RedirectStandardOutput = $true
  $p.StartInfo.RedirectStandardError = $true
  if (-not $p.Start()) { throw 'docker process failed to start' }
  $out = $p.StandardOutput.ReadToEndAsync()
  $err = $p.StandardError.ReadToEndAsync()
  $p.WaitForExit()
  return @{code=$p.ExitCode; out=$out.Result; err=$err.Result}
}
function Add-Secret([string]$kind, [string]$value) {
  if (-not [string]::IsNullOrWhiteSpace($value)) { $secrets[$kind].Add($value) }
}
function Capture-Cookie($s) {
  foreach ($cookie in $s.Cookies.GetCookies([Uri]$base)) {
    if ($cookie.Name -eq 'JSESSIONID') { Add-Secret 'session_id' $cookie.Value }
  }
}
function Req($s, [string]$path, [string]$method='GET', $body=$null, [bool]$json=$false, [bool]$withCsrf=$true) {
  $s.Headers.Clear()
  $opt = @{Uri="$base$path"; Method=$method; WebSession=$s; UseBasicParsing=$true}
  if ($method -ne 'GET' -and $withCsrf) {
    $c = Invoke-WebRequest -UseBasicParsing "$base/api/csrf" -WebSession $s
    Capture-Cookie $s
    $token = $c.Content | ConvertFrom-Json
    Add-Secret 'csrf' $token.token
    $opt.Headers = @{}; $opt.Headers[$token.headerName] = $token.token
  }
  if ($null -ne $body) {
    if ($json) { $opt.ContentType='application/json; charset=utf-8'; $opt.Body=[Text.Encoding]::UTF8.GetBytes(($body | ConvertTo-Json -Compress)) }
    else { $opt.ContentType='application/x-www-form-urlencoded'; $opt.Body=$body }
  }
  try { $res = Invoke-WebRequest @opt; $status=[int]$res.StatusCode; $content=$res.Content }
  catch {
    if (-not $_.Exception.Response) { throw 'HTTP transport failed' }
    $res=$_.Exception.Response; $status=[int]$res.StatusCode
    $reader=[IO.StreamReader]::new($res.GetResponseStream()); $content=$reader.ReadToEnd(); $reader.Dispose()
  }
  Capture-Cookie $s
  return @{status=$status; content=$content}
}
function Check([string]$name, $response, [int]$expected) {
  if ($response.status -ne $expected) { Write-Output "OP $name FAIL status=$($response.status) expected=$expected"; throw 'operation failed' }
  Write-Output "OP $name PASS status=$expected"
}
function Stats([string]$container, [string]$stream, [string]$value) {
  $lines = @($value -split "`n" | Where-Object { $_.Length -gt 0 })
  $times = @($lines | ForEach-Object { if ($_ -match '^([0-9]{4}-[0-9]{2}-[0-9]{2}T[^ ]+) ') { $Matches[1] } })
  $first='none'; $last='none'
  if ($times.Count -gt 0) { $first=$times[0]; $last=$times[-1] }
  $bytes=[Text.Encoding]::UTF8.GetByteCount($value)
  Write-Output "LOG $container stream=$stream lines=$($lines.Count) utf8_bytes=$bytes first=$first last=$last"
}
try {
  $stage='inspect_app'
  $app='inimu-test-browser-app-1'; $db='inimu-test-test-db-1'
  $inspect=Run-Docker "inspect --format `"{{json .Config.Env}}`" $app"
  if ($inspect.code -ne 0) { throw 'app inspect failed' }
  $envs = $inspect.out | ConvertFrom-Json
  $map = @{}; foreach($line in $envs) { $parts=$line -split '=',2; if($parts.Count -eq 2){$map[$parts[0]]=$parts[1]} }
  if (-not $map.ADMIN_USERNAME -or -not $map.ADMIN_PASSWORD -or -not $map.DB_PASSWORD -or -not $map.DB_USERNAME) { throw 'required test configuration missing' }
  Add-Secret 'admin_password' $map.ADMIN_PASSWORD
  Add-Secret 'db_username' $map.DB_USERNAME; Add-Secret 'db_passwords' $map.DB_PASSWORD
  $stage='inspect_db'
  $dbInspect=Run-Docker "inspect --format `"{{json .Config.Env}}`" $db"
  if ($dbInspect.code -ne 0) { throw 'db inspect failed' }
  foreach($line in ($dbInspect.out | ConvertFrom-Json)) { $parts=$line -split '=',2; if($parts.Count -eq 2 -and $parts[0] -eq 'MYSQL_ROOT_PASSWORD'){ Add-Secret 'db_passwords' $parts[1] } }
  if ($secrets.db_passwords.Count -lt 2 -or $secrets.db_username.Count -lt 1) { throw 'test database credentials missing' }
  $suffix=[guid]::NewGuid().ToString('N'); $name='AuditLog'+$suffix; $mail="log$suffix@example.com"
  $updatedName='AuditUpdated'+$suffix; $updatedMail="updated$suffix@example.com"
  foreach($v in @($name,$mail,$updatedName,$updatedMail)) { Add-Secret 'synthetic_personal' $v }
  $testStart=[DateTimeOffset]::UtcNow
  $stage='operations'
  Write-Output "TEST_START $($testStart.ToString('o'))"
  $bad=Req $session '/api/admin/login' 'POST' ('username='+[uri]::EscapeDataString($map.ADMIN_USERNAME)+'&password='+[uri]::EscapeDataString('wrong-test-password'))
  Check 'login_failure' $bad 401
  $forbidden=Req $guest '/api/admin/reservations'; Check 'unauthenticated' $forbidden 401
  $login=Req $session '/api/admin/login' 'POST' ('username='+[uri]::EscapeDataString($map.ADMIN_USERNAME)+'&password='+[uri]::EscapeDataString($map.ADMIN_PASSWORD)); Check 'login_success' $login 204
  $date=[DateTimeOffset]::UtcNow.ToOffset([TimeSpan]::FromHours(9)).AddDays(5).ToString('yyyy-MM-dd')
  $body=@{workshopId=1;date=$date;time='13:00';people=2;name=$name;email=$mail}
  $invalid=Req $guest '/api/reservations/confirm' 'POST' (@{workshopId=1;date=$date;time='13:00';people=0;name=$name;email=$mail}) $true; Check 'validation_error' $invalid 400
  $draft=Req $guest '/api/reservations/confirm' 'POST' $body $true; Check 'reservation_confirmation' $draft 200
  $draftValue=($draft.content | ConvertFrom-Json).draftToken; if (-not $draftValue) { throw 'missing draft token' }; Add-Secret 'draft_token' $draftValue
  $created=Req $guest '/api/reservations' 'POST' @{draftToken=$draftValue} $true; Check 'reservation_registration' $created 201
  $item=$created.content | ConvertFrom-Json; if (-not $item.id) { throw 'missing reservation id' }
  $list=Req $session '/api/admin/reservations'; Check 'reservation_list' $list 200
  $detail=Req $session "/api/admin/reservations/$($item.id)"; Check 'reservation_detail' $detail 200
  $update=Req $session "/api/admin/reservations/$($item.id)" 'PUT' @{date=$date;time='14:00';people=3;name=$updatedName;email=$updatedMail;version=$item.version} $true; Check 'reservation_update' $update 200
  $denied=Req $session '/admin/reservations.html'; Check 'authorization_error' $denied 403
  $csrfDenied=Req $session '/api/admin/logout' 'POST' $null $false $false; Check 'csrf_denied' $csrfDenied 403
  $logout=Req $session '/api/admin/logout' 'POST'; Check 'logout' $logout 204
  $testEnd=[DateTimeOffset]::UtcNow; Write-Output "TEST_END $($testEnd.ToString('o'))"
  $probe='PUBLIC_SEARCH_SELFTEST_7c93b4'; $negative='PUBLIC_SEARCH_SELFTEST_ABSENT_9042'
  $stage='search_selftest'
  $probeText="alpha $probe omega"
  if (-not $probeText.Contains($probe) -or $probeText.Contains($negative)) { throw 'independent search self-test failed' }
  Write-Output 'SEARCH_SELF_TEST PASS positive=1 negative=0 independent_nonsecret=1'
  $logs=@(); $badLog=$false
  $stage='capture_logs'
  foreach($container in @($app,$db)) {
    $exists=Run-Docker "inspect --format {{.State.Running}} $container"
    $driver=Run-Docker "inspect --format {{.HostConfig.LogConfig.Type}} $container"
    if($exists.code -ne 0 -or $exists.out.Trim() -ne 'true' -or $driver.code -ne 0) { Write-Output "LOG $container EXISTENCE FAIL"; $badLog=$true; continue }
    Write-Output "LOG $container EXISTENCE PASS running=true driver=$($driver.out.Trim())"
    $capture=Run-Docker "logs --timestamps $container"; $capturedAt=[DateTimeOffset]::UtcNow
    Write-Output "LOG $container command_exit=$($capture.code) captured_at=$($capturedAt.ToString('o'))"
    Stats $container 'stdout' $capture.out; Stats $container 'stderr' $capture.err
    if ($capture.code -ne 0 -or ($capture.out.Length+$capture.err.Length) -eq 0) { Write-Output "LOG $container ACQUISITION FAIL"; $badLog=$true; continue }
    $all=$capture.out+"`n"+$capture.err
    $firstTimes=@([regex]::Matches($all,'(?m)^([0-9]{4}-[0-9]{2}-[0-9]{2}T[^ ]+) ') | ForEach-Object { try { [DateTimeOffset]::Parse($_.Groups[1].Value) } catch {} } | Sort-Object)
    if ($firstTimes.Count -eq 0 -or $firstTimes[0] -gt $testStart -or $capturedAt -lt $testEnd) { Write-Output "LOG $container WINDOW FAIL"; $badLog=$true; continue }
    Write-Output "LOG $container WINDOW PASS oldest_before_start=true retrieval_after_end=true latest_entry_not_required=true"
    $logs += @{name=$container; text=$all}
  }
  if ($badLog -or $logs.Count -ne 2) { throw 'log acquisition or coverage failed' }
  $hits=0
  $stage='scan_logs'
  foreach($log in $logs) { foreach($kind in $secrets.Keys) {
    $values=@($secrets[$kind] | Select-Object -Unique); if ($values.Count -eq 0) { throw 'missing search category values' }
    $found=0; foreach($value in $values) { if ($log.text.Contains($value)) { $found++ } }
    $hits += $found; Write-Output "SCAN $($log.name) category=$kind checked=$($values.Count) matched_values=$found"
  } }
  if ($hits -gt 0) { Write-Output "RESULT FINDING matched_values=$hits"; exit 2 }
  Write-Output 'RESULT PASS representative_operations_and_log_canaries'
} catch {
  Write-Output "RESULT INCOMPLETE stage=$stage error_type=$($_.Exception.GetType().Name) see preceding operation and acquisition status; no secret values emitted"
  exit 1
}
