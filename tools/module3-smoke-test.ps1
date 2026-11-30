# Module 3 API smoke test (ASCII only, Windows PowerShell 5.1 safe).
# Run: powershell -ExecutionPolicy Bypass -File tools\module3-smoke-test.ps1
# Preconditions: backend on 8080, MySQL jwc seeded, admin/123456 and T2001/123456 available.

Add-Type -AssemblyName System.Net.Http | Out-Null

$base = 'http://127.0.0.1:8080'
$client = New-Object System.Net.Http.HttpClient
$client.Timeout = [TimeSpan]::FromSeconds(30)
$pass = 0
$fail = 0

function Call-Api {
    param([string]$Method, [string]$Path, [string]$Token, $Body)
    $req = New-Object System.Net.Http.HttpRequestMessage ([System.Net.Http.HttpMethod]::$Method), ($script:base + $Path)
    if ($Token) { $req.Headers.Authorization = New-Object System.Net.Http.Headers.AuthenticationHeaderValue('Bearer', $Token) }
    if ($null -ne $Body) {
        $json = $Body | ConvertTo-Json -Depth 8 -Compress
        $req.Content = New-Object System.Net.Http.StringContent($json, [Text.Encoding]::UTF8, 'application/json')
    }
    $resp = $script:client.SendAsync($req).Result
    $text = $resp.Content.ReadAsStringAsync().Result
    $obj = $null
    try { $obj = $text | ConvertFrom-Json } catch { }
    return [pscustomobject]@{ Status = [int]$resp.StatusCode; Body = $obj; Text = $text }
}

function Check {
    param([string]$Name, [bool]$Ok, [string]$Detail)
    if ($Ok) { $script:pass++; Write-Host ("PASS " + $Name) -ForegroundColor Green }
    else { $script:fail++; Write-Host ("FAIL " + $Name + " :: " + $Detail) -ForegroundColor Red }
}

function Login {
    param([string]$Username)
    $r = Call-Api 'Post' '/api/auth/login' '' @{ username = $Username; password = '123456' }
    if ($r.Status -eq 200 -and $r.Body.code -eq 0) { return $r.Body.data.token }
    return ''
}

$admin = Login 'admin'
Check 'admin login' ($admin -ne '') 'token empty'
$teacher = Login 'T2001'
Check 'teacher login' ($teacher -ne '') 'token empty'
$student = Login '20220001'

$r = Call-Api 'Get' '/api/teaching/plans?pageNum=1&pageSize=5' $admin $null
Check 'plan page has rows' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [int]$r.Body.data.total -ge 8 -and $r.Body.data.records.Count -ge 1) $r.Text
$planId = $null
if ($r.Body -and $r.Body.data.records.Count -ge 1) { $planId = $r.Body.data.records[0].id }

if ($planId) {
    $r = Call-Api 'Get' ('/api/teaching/plans/' + $planId) $admin $null
    Check 'plan detail' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.planCode) $r.Text
}

$r = Call-Api 'Get' '/api/teaching/classes?termId=7&pageNum=1&pageSize=10' $admin $null
Check 'class page has rows' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [int]$r.Body.data.total -ge 12 -and $r.Body.data.records.Count -ge 1) $r.Text
$classId = $null
if ($r.Body -and $r.Body.data.records.Count -ge 1) { $classId = $r.Body.data.records[0].id }

if ($classId) {
    $r = Call-Api 'Get' ('/api/teaching/classes/' + $classId) $admin $null
    Check 'class detail' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.classCode) $r.Text
    $r = Call-Api 'Get' ('/api/teaching/classes/' + $classId + '/teachers') $admin $null
    Check 'class teachers' ($r.Status -eq 200 -and $r.Body.code -eq 0) $r.Text
    $r = Call-Api 'Get' ('/api/teaching/classes/' + $classId + '/scopes') $admin $null
    Check 'class scopes' ($r.Status -eq 200 -and $r.Body.code -eq 0) $r.Text
}

$r = Call-Api 'Get' '/api/teaching/schedules?termId=7&pageNum=1&pageSize=10' $admin $null
Check 'schedule page has rows' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [int]$r.Body.data.total -ge 17 -and $r.Body.data.records.Count -ge 1) $r.Text
$scheduleId = $null
if ($r.Body -and $r.Body.data.records.Count -ge 1) { $scheduleId = $r.Body.data.records[0].id }

if ($scheduleId) {
    $r = Call-Api 'Get' ('/api/teaching/schedules/' + $scheduleId) $admin $null
    Check 'schedule detail' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.classId) $r.Text
}

$conflictBody = @{ termId = 7; classroomId = 1; timeSlotId = 4; weekStart = 1; weekEnd = 18; weekPattern = 'ALL' }
$r = Call-Api 'Post' '/api/teaching/schedules/conflicts' $admin $conflictBody
Check 'conflict detected' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.conflict -eq $true) $r.Text

$r = Call-Api 'Post' '/api/teaching/schedules/auto' $admin @{ termId = 7 }
Check 'auto schedule preview' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [int]$r.Body.data.stats.totalClasses -ge 1) $r.Text

$r = Call-Api 'Get' '/api/teaching/schedules/publish-status?termId=7' $admin $null
Check 'publish status object' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $null -ne $r.Body.data.totalCount) $r.Text

$r = Call-Api 'Post' '/api/teaching/schedules/publish' $admin @{ termId = 7 }
Check 'publish schedules' ($r.Status -eq 200 -and $r.Body.code -eq 0) $r.Text
$r = Call-Api 'Get' '/api/teaching/schedules/publish-status?termId=7' $admin $null
Check 'publish reflected in status' ($r.Body.data.publishedCount -ge 17 -and $r.Body.data.draftCount -eq 0) $r.Text

$r = Call-Api 'Post' '/api/teaching/schedules/unpublish' $admin @{ termId = 7 }
Check 'unpublish blocked after selections' ($r.Status -eq 200 -and $r.Body.code -eq 42255) $r.Text

$r = Call-Api 'Get' '/api/teaching/schedules/weeks?termId=7' $admin $null
Check 'term weeks' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.weeks.Count -eq 18) $r.Text

$r = Call-Api 'Get' '/api/teaching/schedules/export?termId=7' $admin $null
Check 'schedule export csv' ($r.Status -eq 200 -and $r.Text -like '*teaching*' -or $r.Text.Length -gt 50) $r.Text

$r = Call-Api 'Get' '/api/teaching/adjusts?pageNum=1&pageSize=5' $admin $null
Check 'adjust page' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $null -ne $r.Body.data.total) $r.Text

$r = Call-Api 'Get' '/api/teaching/borrows?pageNum=1&pageSize=5' $admin $null
Check 'borrow page has items' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [int]$r.Body.data.total -ge 1 -and $r.Body.data.records[0].items.Count -ge 1) $r.Text
$borrowId = $null
if ($r.Body -and $r.Body.data.records.Count -ge 1) { $borrowId = $r.Body.data.records[0].id }

if ($borrowId) {
    $r = Call-Api 'Get' ('/api/teaching/borrows/' + $borrowId) $admin $null
    Check 'borrow detail' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.items.Count -ge 1) $r.Text
}

$r = Call-Api 'Get' '/api/teaching/borrows/usage?from=2025-10-20&to=2025-10-20' $admin $null
Check 'classroom usage' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.Count -ge 1) $r.Text

$r = Call-Api 'Get' '/api/teaching/borrows/available?date=2025-10-21&startSection=1&endSection=2&people=30' $admin $null
Check 'available classrooms' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.Count -ge 1) $r.Text

$r = Call-Api 'Get' '/api/teaching/classes/my' $teacher $null
Check 'teacher my classes' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.classes.Count -ge 1) $r.Text

$r = Call-Api 'Get' '/api/teaching/adjusts?pageNum=1&pageSize=5' $teacher $null
Check 'teacher my adjusts' ($r.Status -eq 200 -and $r.Body.code -eq 0) $r.Text

$r = Call-Api 'Get' '/api/teaching/plans?pageNum=1&pageSize=5' '' $null
Check 'no token rejected' ($r.Status -eq 401 -and $r.Body.code -eq 40101) $r.Text

$r = Call-Api 'Get' '/api/teaching/plans?pageNum=1&pageSize=5' $student $null
Check 'student forbidden plan list' ($r.Status -eq 403 -and $r.Body.code -eq 40301) $r.Text

$r = Call-Api 'Get' '/api/teaching/plans/999999' $admin $null
Check 'plan not found' ($r.Status -eq 200 -and $r.Body.code -eq 40407) $r.Text

$r = Call-Api 'Get' '/api/teaching/classes/999999' $admin $null
Check 'class not found' ($r.Status -eq 200 -and $r.Body.code -eq 40408) $r.Text

Write-Host ''
Write-Host ("TOTAL PASS=" + $pass + " FAIL=" + $fail)
if ($fail -gt 0) { exit 1 }