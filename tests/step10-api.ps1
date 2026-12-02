$ErrorActionPreference = 'Stop'
$base = 'http://127.0.0.1:18080'
$session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
function Get-Api($path) {
    Invoke-WebRequest -UseBasicParsing -Uri "$base$path" -WebSession $session
}
function Send-Api($path, $method, $payload) {
    $csrf = (Get-Api '/api/csrf').Content | ConvertFrom-Json
    $headers = @{}; $headers[$csrf.headerName] = $csrf.token
    $options = @{ Uri = "$base$path"; Method = $method; Headers = $headers; WebSession = $session; UseBasicParsing = $true }
    if ($null -ne $payload) {
        $options.ContentType = 'application/json; charset=utf-8'
        $options.Body = [System.Text.Encoding]::UTF8.GetBytes(($payload | ConvertTo-Json -Compress))
    }
    Invoke-WebRequest @options
}
function Require($condition, $message) { if (-not $condition) { throw $message } }
$workshops = @((Get-Api '/api/workshops').Content | ConvertFrom-Json)
Require ($workshops.Count -gt 0) 'No active workshop'
$date = [DateTimeOffset]::UtcNow.ToOffset([TimeSpan]::FromHours(9)).AddDays(40).ToString('yyyy-MM-dd')
$data = @{ workshopId = $workshops[0].id; date = $date; time = '23:59'; people = 10; name = 'Sample Test'; email = 'sample@example.com' }
$draft = (Send-Api '/api/reservations/confirm' 'POST' $data).Content | ConvertFrom-Json
Require ($draft.date -eq $date -and $draft.time -eq '23:59' -and $draft.name -eq $data.name) 'Draft mismatch'
$restored = (Get-Api '/api/reservations/draft').Content | ConvertFrom-Json
Require ($restored.draftToken -eq $draft.draftToken) 'Draft was not restored'
$first = Send-Api '/api/reservations' 'POST' @{ draftToken = $draft.draftToken }
$again = Send-Api '/api/reservations' 'POST' @{ draftToken = $draft.draftToken }
$reservation = $first.Content | ConvertFrom-Json
$replay = $again.Content | ConvertFrom-Json
Require ($first.StatusCode -eq 201 -and $again.StatusCode -eq 200 -and $reservation.id -eq $replay.id) 'Idempotent registration failed'
$completed = (Get-Api '/api/reservations/completed').Content | ConvertFrom-Json
Require ($completed.id -eq $reservation.id -and $completed.email -eq $data.email) 'Completion mismatch'
Require ((Send-Api '/api/reservations/draft' 'DELETE' $null).StatusCode -eq 204) 'Clear failed'
try { Get-Api '/api/reservations/completed' | Out-Null; throw 'Completion was not cleared' }
catch { if (-not $_.Exception.Response -or [int]$_.Exception.Response.StatusCode -ne 404) { throw } }
$sampleDate = [DateTimeOffset]::UtcNow.ToOffset([TimeSpan]::FromHours(9)).AddDays(1).ToString('yyyy-MM-dd')
$sample = @{ workshopId = $workshops[0].id; date = $sampleDate; time = '10:30'; people = 1; name = 'Sample Person'; email = 'demo-00000000@example.com' }
$original = (Send-Api '/api/reservations/confirm' 'POST' $sample).Content | ConvertFrom-Json
$sample.name = 'Modified Sample'
$revised = (Send-Api '/api/reservations/confirm' 'POST' $sample).Content | ConvertFrom-Json
Require ($revised.draftToken -ne $original.draftToken -and $revised.name -eq 'Modified Sample') 'Revision was not saved'
try { Send-Api '/api/reservations' 'POST' @{draftToken=$original.draftToken} | Out-Null; throw 'Old token was accepted' }
catch { if (-not $_.Exception.Response -or [int]$_.Exception.Response.StatusCode -ne 409) { throw } }
$sampleFirst = (Send-Api '/api/reservations' 'POST' @{draftToken=$revised.draftToken}).Content | ConvertFrom-Json
$duplicateDraft = (Send-Api '/api/reservations/confirm' 'POST' $sample).Content | ConvertFrom-Json
$sampleSecond = (Send-Api '/api/reservations' 'POST' @{draftToken=$duplicateDraft.draftToken}).Content | ConvertFrom-Json
Require ($sampleFirst.id -ne $sampleSecond.id -and $sampleFirst.email -eq $sampleSecond.email) 'Separate duplicate reservation was rejected'
Write-Output 'PASS: draft restore, unrestricted input, generated-format input, revision, old token rejection, registration, replay, duplicate input, completion, clear'
