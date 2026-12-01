$ErrorActionPreference = 'Stop'
$base = 'http://127.0.0.1:8080/api'
$pass = 0
$fail = 0

function Assert([string]$name, [bool]$ok, [string]$detail = '') {
  if ($ok) {
    $script:pass++
    Write-Output ("PASS  " + $name)
  } else {
    $script:fail++
    Write-Output ("FAIL  " + $name + "  " + $detail)
  }
}

function Login([string]$username) {
  $body = @{ username = $username; password = '123456' } | ConvertTo-Json
  $resp = Invoke-RestMethod -Uri "$base/auth/login" -Method Post -ContentType 'application/json' -Body $body
  if ($resp.code -ne 0) { throw "login failed: $username" }
  return $resp.data.token
}

function Headers([string]$token) {
  return @{ Authorization = "Bearer $token" }
}

function Call([string]$method, [string]$path, [string]$token, $body = $null) {
  $args = @{ Uri = "$base$path"; Method = $method; Headers = (Headers $token); ContentType = 'application/json' }
  if ($null -ne $body) { $args.Body = ($body | ConvertTo-Json -Depth 6) }
  try {
    return Invoke-RestMethod @args
  } catch {
    $status = 0
    if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode }
    $message = $_.ErrorDetails.Message
    return [pscustomobject]@{ code = $status; message = $message; data = $null }
  }
}

$admin = Login 'admin'
$student = Login '20220001'
$secretary = Login 'secretary'
$academic = Login 'jwc'

$r = Call 'GET' '/workflow/definitions?pageNum=1&pageSize=20' $admin
Assert 'admin definitions >= 10' ($r.code -eq 0 -and [int]$r.data.total -ge 10) "$($r.code) $($r.data.total)"

$r = Call 'GET' '/applications/types' $student
Assert 'application types = 10' ($r.code -eq 0 -and $r.data.Count -eq 10) "$($r.code) $($r.data.Count)"

$r = Call 'GET' '/applications/statistics' $admin
Assert 'admin statistics' ($r.code -eq 0 -and [int]$r.data.total -ge 10) "$($r.code) $($r.data.total)"

$mine = Call 'GET' '/applications/my?limit=100' $student
if ($mine.code -eq 0) {
  foreach ($item in $mine.data) {
    if ($item.type -eq 'CERTIFICATE_PRINT' -and $item.status -eq 'PENDING') {
      Call 'POST' ("/applications/CERTIFICATE_PRINT/$($item.id)/withdraw") $student @{ reason = 'smoke cleanup' } | Out-Null
    }
  }
}

$r = Call 'POST' '/applications/CERTIFICATE_PRINT' $student @{ certificateType = 'ENROLLMENT'; language = 'ZH'; copies = 1; purpose = 'smoke test' }
Assert 'student submit certificate' ($r.code -eq 0 -and [int]$r.data.id -gt 0) "$($r.code) $($r.message)"
$applyId = $r.data.id
$wfId = $r.data.wfInstanceId

$r = Call 'GET' '/applications/my?limit=50' $student
Assert 'student my applications' ($r.code -eq 0 -and $r.data.Count -ge 1) "$($r.code)"

$r = Call 'GET' '/workflow/instances?pageNum=1&pageSize=10' $admin
Assert 'admin instances >= 1' ($r.code -eq 0 -and [int]$r.data.total -ge 1) "$($r.code) $($r.data.total)"

$r = Call 'GET' '/workflow/instances' $student
Assert 'student instances scoped' ($r.code -eq 0) "$($r.code)"

$r = Call 'GET' "/applications/CERTIFICATE_PRINT/$applyId" $student
Assert 'application detail owner' ($r.code -eq 0 -and "$($r.data.status)" -eq 'PENDING') "$($r.code)"

$r = Call 'POST' "/applications/CERTIFICATE_PRINT/$applyId/withdraw" $student @{ reason = 'smoke withdraw' }
Assert 'withdraw pending application' ($r.code -eq 0) "$($r.code) $($r.message)"

$r = Call 'POST' '/applications/CERTIFICATE_PRINT' $student @{ certificateType = 'STUDENT_STATUS'; language = 'ZH'; copies = 1; purpose = 'smoke flow' }
Assert 'student submit second certificate' ($r.code -eq 0) "$($r.code) $($r.message)"
$applyId2 = $r.data.id
$wfId2 = $r.data.wfInstanceId

$r = Call 'GET' '/workflow/tasks/todo' $secretary
Assert 'secretary todo >= 1' ($r.code -eq 0 -and $r.data.Count -ge 1) "$($r.code) $($r.data.Count)"
$task = $r.data | Where-Object { "$($_.instanceId)" -eq "$wfId2" } | Select-Object -First 1
Assert 'secretary has target task' ($null -ne $task) "$wfId2"

if ($task) {
  $r = Call 'POST' "/workflow/tasks/$($task.taskId)/approve" $secretary @{ comment = 'dept ok' }
  Assert 'dept approve' ($r.code -eq 0) "$($r.code) $($r.message)"
}

$r = Call 'GET' '/workflow/tasks/todo' $academic
Assert 'academic todo >= 1' ($r.code -eq 0 -and $r.data.Count -ge 1) "$($r.code) $($r.data.Count)"
$task2 = $r.data | Where-Object { "$($_.instanceId)" -eq "$wfId2" } | Select-Object -First 1
if ($task2) {
  $r = Call 'POST' "/workflow/tasks/$($task2.taskId)/approve" $academic @{ comment = 'academic ok' }
  Assert 'academic approve final' ($r.code -eq 0) "$($r.code) $($r.message)"
}

$r = Call 'GET' "/applications/CERTIFICATE_PRINT/$applyId2" $student
Assert 'application approved' ($r.code -eq 0 -and ("$($r.data.status)" -eq 'APPROVED' -or "$($r.data.status)" -eq 'COMPLETED')) "$($r.code) $($r.data.status)"

try {
  $file = Invoke-WebRequest -UseBasicParsing -Uri "$base/applications/CERTIFICATE_PRINT/$applyId2/file" -Headers (Headers $student)
  Assert 'certificate pdf generated' ($file.StatusCode -eq 200 -and $file.RawContentLength -gt 5000 -and "$($file.Headers['Content-Type'])" -like 'application/pdf*') "$($file.StatusCode) $($file.RawContentLength)"
} catch {
  Assert 'certificate pdf generated' $false $_.Exception.Message
}

$r = Call 'GET' "/workflow/instances/$wfId2/records" $student
Assert 'workflow records >= 2' ($r.code -eq 0 -and $r.data.Count -ge 2) "$($r.code) $($r.data.Count)"

$r = Call 'GET' '/workflow/definitions' $student
Assert 'student cannot manage definitions (403)' ($r.code -eq 403) "$($r.code)"

$r = Call 'GET' '/workflow/definitions/99999' $admin
Assert 'unknown definition 40440' ($r.code -eq 40440) "$($r.code)"

try {
  Invoke-WebRequest -UseBasicParsing -Uri "$base/applications/my" -Headers @{} | Out-Null
  Assert 'no token 401' $false 'no error'
} catch {
  $status = [int]$_.Exception.Response.StatusCode
  Assert 'no token 401' ($status -eq 401) "$status"
}

$r = Call 'GET' '/applications/unknown' $admin
Assert 'unknown application type rejected' ($r.code -ne 0) "$($r.code)"

Write-Output ""
Write-Output ("RESULT PASS=" + $pass + " FAIL=" + $fail)
if ($fail -gt 0) { exit 1 }