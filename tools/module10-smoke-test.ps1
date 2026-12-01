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
    return [pscustomobject]@{ code = $status; message = $_.ErrorDetails.Message; data = $null }
  }
}

function Download([string]$path, [string]$token) {
  try {
    $r = Invoke-WebRequest -Uri "$base$path" -Headers (Headers $token) -UseBasicParsing
    return @{ ok = ($r.StatusCode -eq 200 -and $r.RawContentLength -gt 0); detail = "$($r.StatusCode)/$($r.RawContentLength)" }
  } catch {
    $status = 0
    if ($_.Exception.Response) { $status = [int]$_.Exception.Response.StatusCode }
    return @{ ok = $false; detail = "$status" }
  }
}

$admin = Login 'admin'
$student = Login '20220001'
$teacher = Login 'T2001'

$r = Call 'GET' '/students?pageNum=1&pageSize=10' $admin
Assert 'admin student list' ($r.code -eq 0 -and [int]$r.data.total -ge 60) "$($r.code)"

$r = Call 'GET' '/students/1/360' $admin
Assert 'student 360' ($r.code -eq 0 -and $r.data.student -and $r.data.registrations) "$($r.code)"

$r = Call 'GET' '/students/999999/360' $admin
Assert 'student 360 not found' ($r.code -eq 40450) "$($r.code)"

$r = Call 'GET' '/students/me' $student
Assert 'student self profile' ($r.code -eq 0 -and $r.data.student.studentNo) "$($r.code)"

$r = Call 'GET' '/students?pageNum=1&pageSize=10' $teacher
Assert 'teacher forbidden student list' ($r.code -eq 403) "$($r.code)"

$r = Call 'GET' '/students/registrations?pageNum=1&pageSize=10' $admin
Assert 'registration list' ($r.code -eq 0 -and [int]$r.data.total -ge 60) "$($r.code)"

$r = Call 'POST' '/students/registrations' $admin @{ studentId = 1; termId = 7 }
Assert 'duplicate registration rejected' ($r.code -eq 42218) "$($r.code) $($r.message)"

$r = Call 'POST' '/students/registrations/batch' $admin @{ termId = 7; studentIds = @() }
Assert 'empty batch rejected' ($r.code -eq 400) "$($r.code)"

$r = Call 'GET' '/students/status-changes?pageNum=1&pageSize=10' $admin
Assert 'status change list' ($r.code -eq 0 -and [int]$r.data.total -ge 2) "$($r.code)"

$r = Call 'GET' '/students/status-changes/1' $admin
Assert 'status change detail' ($r.code -eq 0) "$($r.code)"

$r = Call 'POST' '/students/status-changes' $admin @{ studentId = 1; changeType = 'RETENTION'; reason = 'smoke test'; effectiveDate = '2025-12-01' }
Assert 'submit status change' ($r.code -eq 0 -and [int]$r.data.id -gt 0) "$($r.code) $($r.message)"
$changeId = $r.data.id

$r = Call 'POST' "/students/status-changes/$changeId/dept-audit" $admin @{ opinion = 'smoke dept pass' }
Assert 'status change dept audit' ($r.code -eq 0) "$($r.code) $($r.message)"

$r = Call 'POST' "/students/status-changes/$changeId/academic-audit?pass=false" $admin @{ opinion = 'smoke reject' }
Assert 'status change academic reject' ($r.code -eq 0) "$($r.code) $($r.message)"

$r = Call 'POST' "/students/status-changes/$changeId/withdraw" $admin
Assert 'status change withdrar rejected state' ($r.code -eq 42363 -or $r.code -eq 42362) "$($r.code)"

$r = Download '/students/status-changes/export' $admin
Assert 'status change export' $r.ok $r.detail

$r = Call 'GET' '/students/major-histories?pageNum=1&pageSize=10' $admin
Assert 'major history list' ($r.code -eq 0 -and [int]$r.data.total -ge 60) "$($r.code)"

$r = Call 'GET' '/students/credit-recognitions?pageNum=1&pageSize=10' $admin
Assert 'credit recognition list' ($r.code -eq 0 -and [int]$r.data.total -ge 4) "$($r.code)"

$r = Call 'POST' '/students/credit-recognitions/999999/audit' $admin @{ pass = $true; opinion = 'x' }
Assert 'recognition audit not found' ($r.code -eq 42365 -or $r.code -eq 40451) "$($r.code)"

$r = Download '/students/credit-recognitions/export' $admin
Assert 'recognition export' $r.ok $r.detail

$r = Call 'GET' '/students/disciplines?pageNum=1&pageSize=10' $admin
Assert 'discipline list' ($r.code -eq 0 -and [int]$r.data.total -ge 1) "$($r.code)"

$r = Call 'POST' '/students/disciplines' $admin @{ studentId = 1; disciplineType = 'WARNING'; reason = 'smoke test'; decisionNo = 'SMOKE-001'; decisionDate = '2025-12-01' }
Assert 'create discipline' ($r.code -eq 0 -and [int]$r.data.id -gt 0) "$($r.code) $($r.message)"
$disciplineId = $r.data.id

$r = Call 'DELETE' "/students/disciplines/$disciplineId" $admin
Assert 'delete discipline' ($r.code -eq 0) "$($r.code) $($r.message)"

$r = Call 'GET' '/students/study-duration?pageNum=1&pageSize=10' $admin
Assert 'study duration list' ($r.code -eq 0 -and [int]$r.data.total -ge 60) "$($r.code)"

$r = Call 'POST' '/students/study-duration/recalculate' $admin @{}
Assert 'recalculate study duration' ($r.code -eq 0) "$($r.code)"

$r = Call 'GET' '/students/graduation-audits?pageNum=1&pageSize=10' $admin
Assert 'graduation audit list' ($r.code -eq 0 -and [int]$r.data.total -ge 60) "$($r.code)"

$r = Call 'GET' '/students/graduation-audits/1' $admin
Assert 'graduation audit detail' ($r.code -eq 0 -and $r.data.details.Count -eq 7) "$($r.code)"

$r = Call 'POST' '/students/graduation-audits/run' $admin @{ gradeYear = 2022; majorId = 1 }
Assert 'graduation audit run' ($r.code -eq 0 -and [int]$r.data.total -ge 60) "$($r.code) $($r.message)"

$r = Download '/students/graduation-audits/export' $admin
Assert 'graduation audit export' $r.ok $r.detail

$r = Call 'GET' '/students/certificates?pageNum=1&pageSize=10' $admin
Assert 'certificate list' ($r.code -eq 0) "$($r.code)"

$r = Call 'GET' '/students/certificates?type=ENROLLMENT&pageNum=1&pageSize=10' $admin
Assert 'certificate filtered by type' ($r.code -eq 0) "$($r.code)"

$r = Call 'POST' '/students/certificates' $admin @{ studentId = 999999; certificateType = 'ENROLLMENT' }
Assert 'issue certificate student not found' ($r.code -eq 40450 -or $r.code -eq 42215) "$($r.code)"

$r = Download '/students/export' $admin
Assert 'student export' $r.ok $r.detail

$r = Call 'GET' '/students/registrations?pageNum=1&pageSize=10' ''
Assert 'no token 401' ($r.code -eq 401) "$($r.code)"

$r = Call 'POST' '/students/status-changes' $admin 'not-json'
Assert 'malformed json 400' ($r.code -eq 400 -or $r.code -eq 40001) "$($r.code)"

Write-Output "PASS=$pass FAIL=$fail"
if ($fail -gt 0) { exit 1 }