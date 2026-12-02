$ErrorActionPreference = 'Stop'
$base = 'http://127.0.0.1:18080'
$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
function Get-Api($path) { Invoke-WebRequest -UseBasicParsing -Uri "$base$path" -WebSession $session }
function Send-Api($path, $method, $payload, $form = $false) {
    $csrf = (Get-Api '/api/csrf').Content | ConvertFrom-Json
    $headers = @{}; $headers[$csrf.headerName] = $csrf.token
    $options = @{ Uri = "$base$path"; Method = $method; Headers = $headers; WebSession = $session; UseBasicParsing = $true }
    if ($null -ne $payload) {
        if ($form) { $options.ContentType = 'application/x-www-form-urlencoded'; $options.Body = $payload }
        else { $options.ContentType = 'application/json; charset=utf-8'; $options.Body = [Text.Encoding]::UTF8.GetBytes(($payload | ConvertTo-Json -Compress)) }
    }
    Invoke-WebRequest @options
}
function Require($condition, $message) { if (-not $condition) { throw $message } }
$date = [DateTimeOffset]::UtcNow.ToOffset([TimeSpan]::FromHours(9)).AddDays(2).ToString('yyyy-MM-dd')
$draft = (Send-Api '/api/reservations/confirm' 'POST' @{ workshopId=1; date=$date; time='11:15'; people=2; name='Sample Step11'; email='step11@example.com' }).Content | ConvertFrom-Json
$created = (Send-Api '/api/reservations' 'POST' @{draftToken=$draft.draftToken}).Content | ConvertFrom-Json
$login = Send-Api '/api/admin/login' 'POST' 'username=InitialTestAdmin&password=initial-test-password' $true
Require ($login.StatusCode -eq 204) 'Login failed'
foreach ($page in @('/admin/reservations', "/admin/reservations/$($created.id)", "/admin/reservations/$($created.id)/edit")) {
    $result = Get-Api $page
    Require ($result.StatusCode -eq 200 -and $result.Content -match 'admin.js') 'Admin page failed'
}
$list = @((Get-Api "/api/admin/reservations?id=$($created.id)&sort=date&direction=asc").Content | ConvertFrom-Json)
Require ($list.Count -eq 1 -and $list[0].id -eq $created.id) 'Search failed'
$updated = (Send-Api "/api/admin/reservations/$($created.id)" 'PUT' @{date=$date; time='23:59'; people=10; name='Updated Sample'; email='updated@example.com'; version=$list[0].version}).Content | ConvertFrom-Json
Require ($updated.version -eq ($list[0].version + 1) -and $updated.name -eq 'Updated Sample') 'Update failed'
try { Send-Api "/api/admin/reservations/$($created.id)?version=$($list[0].version)" 'DELETE' $null | Out-Null; throw 'Conflict not detected' }
catch { if (-not $_.Exception.Response -or [int]$_.Exception.Response.StatusCode -ne 409) { throw } }
Require ((Send-Api "/api/admin/reservations/$($created.id)?version=$($updated.version)" 'DELETE' $null).StatusCode -eq 204) 'Delete failed'
Require ((Send-Api '/api/admin/logout' 'POST' $null).StatusCode -eq 204) 'Logout failed'
try { Get-Api '/api/admin/reservations' | Out-Null; throw 'Authentication not cleared' }
catch { if (-not $_.Exception.Response -or [int]$_.Exception.Response.StatusCode -ne 401) { throw } }
Write-Output 'PASS: login, protected pages, search, update, conflict, delete, logout'
