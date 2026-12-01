$ErrorActionPreference = 'Stop'
$base = 'http://127.0.0.1:8080/api'
$pass = 0
$fail = 0

function Assert([string]$name, [bool]$ok, [string]$detail = '') {
  if ($ok) { $script:pass++; Write-Output ("PASS  " + $name) }
  else { $script:fail++; Write-Output ("FAIL  " + $name + "  " + $detail) }
}

function Login([string]$username) {
  $body = @{ username = $username; password = '123456' } | ConvertTo-Json
  $resp = Invoke-RestMethod -Uri "$base/auth/login" -Method Post -ContentType 'application/json' -Body $body
  if ($resp.code -ne 0) { throw "login failed: $username" }
  return $resp.data.token
}

function Headers([string]$token) { return @{ Authorization = "Bearer $token" } }

function Call([string]$method, [string]$path, [string]$token, $body = $null) {
  $args = @{ Uri = "$base$path"; Method = $method; Headers = (Headers $token); ContentType = 'application/json' }
  if ($null -ne $body) { $args.Body = ($body | ConvertTo-Json -Depth 6) }
  try { return Invoke-RestMethod @args }
  catch {
    $status = 0
    if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode }
    $msg = ''
    if ($_.ErrorDetails.Message) { $msg = [string]$_.ErrorDetails.Message }
    return [pscustomobject]@{ code = $status; message = $msg; data = $null }
  }
}

$admin = Login 'admin'
$student = Login '20220020'
$teacher = Login 'T2001'

$r = Call 'GET' '/warnings/batches?pageNum=1&pageSize=10' $admin
Assert 'batch list' ($r.code -eq 0 -and [int]$r.data.total -ge 6) "$($r.code)"

$r = Call 'GET' '/warnings/batches/6' $admin
Assert 'batch detail' ($r.code -eq 0 -and $r.data.batchNo) "$($r.code)"

$r = Call 'GET' '/warnings/summary' $admin
Assert 'warning summary' ($r.code -eq 0 -and [int]$r.data.total -ge 17) "$($r.code)"

$r = Call 'POST' '/warnings/batches/run' $admin @{ termId = 5; batchType = 'SEMESTER' }
Assert 'duplicate batch rejected' ($r.code -eq 42380) "$($r.code) $($r.message)"

$r = Call 'POST' '/warnings/batches/run' $admin @{ termId = 5; batchType = 'BAD' }
Assert 'invalid batch type rejected' ($r.code -eq 42381) "$($r.code)"

$r = Call 'GET' '/warnings/records?pageNum=1&pageSize=10' $admin
Assert 'record list' ($r.code -eq 0 -and [int]$r.data.total -ge 17) "$($r.code)"

$r = Call 'GET' '/warnings/records/34' $admin
Assert 'record detail' ($r.code -eq 0 -and $r.data.studentNo -and $r.data.handles -ne $null) "$($r.code)"

$r = Call 'GET' '/warnings/records/999999' $admin
Assert 'record not found' ($r.code -eq 40456) "$($r.code)"

$r = Call 'POST' '/warnings/records/34/handles' $admin @{ handleType = 'TALK'; content = 'smoke test: counselor talked with the student and made a study plan'; nextFollowDate = '2026-03-01' }
Assert 'add handle' ($r.code -eq 0) "$($r.code) $($r.message)"

$r = Call 'GET' '/warnings/records/34' $admin
Assert 'handle visible in detail' ($r.code -eq 0 -and $r.data.handles.Count -ge 1) "$($r.code)"

$r = Call 'PUT' '/warnings/records/35/status' $admin @{ status = 'HANDLED' }
Assert 'mark handled' ($r.code -eq 0) "$($r.code) $($r.message)"

$r = Call 'PUT' '/warnings/records/36/status' $admin @{ status = 'CLOSED' }
Assert 'close without handle rejected' ($r.code -eq 42382) "$($r.code) $($r.message)"

$r = Call 'POST' '/warnings/records/34/notices' $admin @{ targetType = 'PARENT'; channel = 'PRINT'; remark = 'smoke parent notice' }
Assert 'add notice' ($r.code -eq 0) "$($r.code) $($r.message)"

$r = Call 'GET' '/warnings/records/34/notices' $admin
Assert 'notice list' ($r.code -eq 0 -and $r.data.Count -ge 1) "$($r.code)"

$r = Call 'POST' '/warnings/records/34/notices' $admin @{ targetType = 'BAD'; channel = 'PRINT' }
Assert 'invalid notice target rejected' ($r.code -eq 42384) "$($r.code) $($r.message)"

$r = Call 'GET' '/warnings/my?pageNum=1&pageSize=10' $student
Assert 'student my warnings' ($r.code -eq 0 -and [int]$r.data.total -ge 2) "$($r.code)"

$r = Call 'GET' '/warnings/batches?pageNum=1&pageSize=10' $student
Assert 'student cannot read batches' ($r.code -eq 403) "$($r.code)"

$r = Call 'GET' '/warnings/my?pageNum=1&pageSize=10' $teacher
Assert 'teacher cannot read student warnings' ($r.code -eq 403 -or $r.code -eq 404) "$($r.code)"

$r = Call 'GET' '/warnings/batches?pageNum=1&pageSize=10' ''
Assert 'no token 401' ($r.code -eq 401) "$($r.code)"

$r = Call 'POST' '/warnings/batches/run' $admin 'not-json'
Assert 'malformed json 400' ($r.code -eq 400 -or $r.code -eq 40001) "$($r.code)"

Write-Output "PASS=$pass FAIL=$fail"