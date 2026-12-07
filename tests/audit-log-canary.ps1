# Does not print credentials, session IDs, tokens, or the canary personal-data fields.
$ErrorActionPreference='Stop';$base='http://127.0.0.1:18080';$session=New-Object Microsoft.PowerShell.Commands.WebRequestSession
$pw='initial-test-password';$name='AuditCanaryName'+[guid]::NewGuid().ToString('N').Substring(0,8);$email=('canary'+[guid]::NewGuid().ToString('N').Substring(0,8)+'@example.com')
function GetApi($path){Invoke-WebRequest -UseBasicParsing "$base$path" -WebSession $session}
function SendApi($path,$body,$form=$false){
 $csrf=(GetApi '/api/csrf').Content | ConvertFrom-Json;$h=@{};$h[$csrf.headerName]=$csrf.token
 $o=@{Uri="$base$path";Method='POST';WebSession=$session;Headers=$h;UseBasicParsing=$true}
 if($form){$o.ContentType='application/x-www-form-urlencoded';$o.Body=$body}else{$o.ContentType='application/json';$o.Body=[Text.Encoding]::UTF8.GetBytes(($body | ConvertTo-Json -Compress))}
 $result=Invoke-WebRequest @o;return @{response=$result;csrf=$csrf.token}
}
$login=SendApi '/api/admin/login' 'username=InitialTestAdmin&password=initial-test-password' $true
if($login.response.StatusCode -ne 204){throw 'Dedicated admin login failed'}
$date=[DateTimeOffset]::UtcNow.ToOffset([TimeSpan]::FromHours(9)).AddDays(3).ToString('yyyy-MM-dd')
$draft=SendApi '/api/reservations/confirm' @{workshopId=1;date=$date;time='13:00';people=1;name=$name;email=$email}
$token=($draft.response.Content | ConvertFrom-Json).draftToken
$registration=SendApi '/api/reservations' @{draftToken=$token}
if($registration.response.StatusCode -ne 201){throw 'Dedicated canary registration failed'}
$sessionCookie=@($session.Cookies.GetCookies([Uri]$base) | Where-Object Name -eq 'JSESSIONID')[0].Value
$oldPreference=$ErrorActionPreference;$ErrorActionPreference='Continue'
$logs=@()
foreach($container in @('inimu-test-browser-app-1','inimu-test-test-db-1')) {
 $captured=& docker logs $container 2>&1
 if($LASTEXITCODE -ne 0){throw "Dedicated container log retrieval failed: $container"}
 $logs += ($captured | Out-String)
}
$ErrorActionPreference=$oldPreference
foreach($f in @('target/step13-host-output.log','target/step13-host-error.log','debug.log')) {if(Test-Path $f){$logs += [IO.File]::ReadAllText((Resolve-Path $f))}}
$classes=@{'test-password'=@($pw);'test-db-credentials'=@('mapper_test_password','mapper_test_root_password');'token-or-cookie'=@($token,$draft.csrf,$registration.csrf,$sessionCookie);'synthetic-name-or-email'=@($name,$email)}
$configured=@()
foreach($line in [IO.File]::ReadAllLines((Resolve-Path '.env'))) {if($line -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*)$'){ $key=$Matches[1];$value=$Matches[2].Trim().Trim('"').Trim("'");if($key -match '(?i)PASSWORD|SECRET|TOKEN|API_KEY' -and $value.Length -ge 8){$configured += $value} }}
$classes['configured-secret-values']=$configured
$found=0
foreach($class in $classes.Keys){$hit=$false;foreach($candidate in $classes[$class]){if($candidate.Length -ge 8){foreach($log in $logs){if($log.Contains($candidate)){$hit=$true}}}};if($hit){$found++;Write-Output "FINDING $class present in inspected logs"}else{Write-Output "PASS $class canaries absent from inspected logs"}}
$emailPattern='(?i)\b[A-Z0-9._%+\-]+@[A-Z0-9.\-]+\.[A-Z]{2,}\b';$emailMatches=0
foreach($log in $logs){$emailMatches += [regex]::Matches($log,$emailPattern).Count}
Write-Output "SCOPE email-shaped log matches=$emailMatches (values omitted; may include non-personal examples)"
Write-Output "SCOPE two dedicated application/DB container logs and available local host/debug logs; matches=$found; historical and untested data are not exhaustively proven absent"
