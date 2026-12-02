$ErrorActionPreference = 'Stop'
$base = 'http://127.0.0.1:18081'
$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
function Request($path) { Invoke-WebRequest -UseBasicParsing -Uri "$base$path" -WebSession $session }
$csrf = (Request '/api/csrf').Content | ConvertFrom-Json
$headers = @{}; $headers[$csrf.headerName] = $csrf.token
$null = Invoke-WebRequest -UseBasicParsing -Uri "$base/api/admin/login" -Method POST -WebSession $session -Headers $headers -ContentType 'application/x-www-form-urlencoded' -Body 'username=PerformanceTestAdmin&password=performance-test-password'
$list = (Request '/api/admin/reservations').Content | ConvertFrom-Json
if ($list.Count -ne 100) { throw "Expected 100 reservations; actual: $($list.Count)" }
$paths = @('/api/workshops', '/api/admin/reservations', '/api/admin/reservations?sort=date&direction=asc', '/api/admin/reservations/1')
foreach ($path in $paths) {
    $null = Request $path
    $measurements = foreach ($i in 1..20) {
        $clock = [Diagnostics.Stopwatch]::StartNew()
        $response = Request $path
        $clock.Stop()
        if ($response.StatusCode -ne 200) { throw "Unexpected status for $path" }
        $clock.Elapsed.TotalMilliseconds
    }
    $average = ($measurements | Measure-Object -Average).Average
    $maximum = ($measurements | Measure-Object -Maximum).Maximum
    Write-Output ("{0} count=20 average_ms={1:N1} max_ms={2:N1} target_ms=2000" -f $path, $average, $maximum)
    if ($maximum -ge 2000) { throw "Performance target not reached: $path" }
}
$csrf = (Request '/api/csrf').Content | ConvertFrom-Json
$headers = @{}; $headers[$csrf.headerName] = $csrf.token
$date = [DateTimeOffset]::UtcNow.ToOffset([TimeSpan]::FromHours(9)).AddDays(1).ToString('yyyy-MM-dd')
$payload = [Text.Encoding]::UTF8.GetBytes((@{workshopId=1; date=$date; time='13:00'; people=1; name='Performance Sample'; email='demo@example.com'} | ConvertTo-Json -Compress))
$confirmOptions = @{UseBasicParsing=$true; Uri="$base/api/reservations/confirm"; Method='POST'; WebSession=$session; Headers=$headers; ContentType='application/json; charset=utf-8'; Body=$payload}
$null = Invoke-WebRequest @confirmOptions
$measurements = foreach ($i in 1..20) {
    $clock = [Diagnostics.Stopwatch]::StartNew()
    $response = Invoke-WebRequest @confirmOptions
    $clock.Stop()
    if ($response.StatusCode -ne 200) { throw 'Unexpected confirmation status' }
    $clock.Elapsed.TotalMilliseconds
}
$average = ($measurements | Measure-Object -Average).Average
$maximum = ($measurements | Measure-Object -Maximum).Maximum
Write-Output ("POST /api/reservations/confirm count=20 average_ms={0:N1} max_ms={1:N1} target_ms=2000" -f $average, $maximum)
if ($maximum -ge 2000) { throw 'Performance target not reached: confirmation' }
