$ErrorActionPreference='Stop'
$base='http://127.0.0.1:18080';$session=New-Object Microsoft.PowerShell.Commands.WebRequestSession
$r=Invoke-WebRequest -UseBasicParsing "$base/api/csrf" -WebSession $session
$cookie=$r.Headers['Set-Cookie'];$cache=$r.Headers['Cache-Control']
if($r.StatusCode -ne 200 -or $cookie -notmatch '(?i)httponly' -or $cookie -notmatch '(?i)samesite=lax' -or $cache -notmatch '(?i)no-store'){throw 'HTTP cookie or cache attributes did not match'}
Write-Output 'TC-060 partial PASS: HTTP session cookie HttpOnly/SameSite=Lax, CSRF response no-store'
Write-Output 'TC-060 HTTPS Secure attribute not tested: HTTPS environment unavailable'
