# Module 2 API smoke test (ASCII only, Windows PowerShell 5.1 safe).
# Run: powershell -ExecutionPolicy Bypass -File tools\module2-smoke-test.ps1
# Preconditions: backend on 8080, MySQL jwc seeded, admin/123456 available.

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
$student = Login '20220001'

$r = Call-Api 'Get' '/api/base/depts/tree' $admin $null
Check 'dept tree' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.Count -ge 1) $r.Text

$r = Call-Api 'Get' '/api/base/categories/tree' $admin $null
Check 'category tree' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.Count -ge 1) $r.Text

$r = Call-Api 'Get' '/api/base/grades?pageNum=1&pageSize=10' $admin $null
Check 'grade page' ($r.Status -eq 200 -and $r.Body.code -eq 0) $r.Text

$stamp = [DateTimeOffset]::Now.ToUnixTimeSeconds()
$testYear = 2200 + ([int]($stamp % 700))
$gradeBody = @{ gradeYear = $testYear; gradeName = ('M2-test-' + $stamp); enrollmentYear = $testYear }
$r = Call-Api 'Post' '/api/base/grades' $admin $gradeBody
$newId = $null
if ($r.Body -and $r.Body.data) { $newId = $r.Body.data.id }
Check 'create grade' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $newId) $r.Text

if ($newId) {
    $r = Call-Api 'Put' ('/api/base/grades/' + $newId) $admin @{ gradeName = ('M2-test-updated-' + $stamp) }
    Check 'update grade' ($r.Status -eq 200 -and $r.Body.code -eq 0) $r.Text
    $r = Call-Api 'Delete' ('/api/base/grades/' + $newId) $admin $null
    Check 'delete grade' ($r.Status -eq 200 -and $r.Body.code -eq 0) $r.Text
}

$r = Call-Api 'Get' '/api/base/options/course' $admin $null
Check 'course options' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.Count -ge 1) $r.Text

$r = Call-Api 'Get' '/api/base/terms/current' $admin $null
Check 'current term' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.id) $r.Text

$r = Call-Api 'Post' '/api/base/calendars/generate' $admin @{ termId = 1 }
Check 'generate calendar' ($r.Status -eq 200 -and $r.Body.code -eq 0) $r.Text

$r = Call-Api 'Get' '/api/base/calendars?pageNum=1&pageSize=5&termId=1' $admin $null
Check 'calendar page' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [int]$r.Body.data.total -gt 0) $r.Text

$r = Call-Api 'Get' '/api/plan/programs?pageNum=1&pageSize=10' $admin $null
Check 'program page' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.total -ge 1) $r.Text
$programId = $r.Body.data.records[0].id

$r = Call-Api 'Get' ('/api/plan/programs/' + $programId) $admin $null
Check 'program detail' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.programCode) $r.Text

$r = Call-Api 'Get' ('/api/plan/programs/' + $programId + '/courses') $admin $null
Check 'program courses' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.Count -ge 1) $r.Text

$r = Call-Api 'Get' ('/api/plan/programs/' + $programId + '/requirements') $admin $null
Check 'program requirements' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.Count -ge 6) $r.Text

$r = Call-Api 'Post' ('/api/plan/programs/' + $programId + '/validate') $admin @{}
Check 'program validate' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.valid -eq $true) $r.Text

$r = Call-Api 'Post' ('/api/plan/programs/' + $programId + '/copy') $admin $null
$copyId = $null
if ($r.Body -and $r.Body.data) { $copyId = $r.Body.data.id }
Check 'program copy' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $copyId) $r.Text

if ($copyId) {
    $r = Call-Api 'Post' ('/api/plan/programs/' + $copyId + '/validate') $admin @{}
    Check 'copied program validate' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.valid -eq $true) $r.Text
    $r = Call-Api 'Delete' ('/api/plan/programs/' + $copyId) $admin $null
    Check 'delete draft program' ($r.Status -eq 200 -and $r.Body.code -eq 0) $r.Text
}

$r = Call-Api 'Get' '/api/base/depts?pageNum=1&pageSize=5' '' $null
Check 'no token rejected' ($r.Status -eq 401 -and $r.Body.code -eq 40101) $r.Text

$r = Call-Api 'Get' '/api/base/depts?pageNum=1&pageSize=5' $student $null
Check 'student forbidden' ($r.Status -eq 403 -and $r.Body.code -eq 40301) $r.Text

$r = Call-Api 'Get' '/api/base/not-exists?pageNum=1&pageSize=5' $admin $null
Check 'unknown resource' ($r.Status -eq 200 -and $r.Body.code -eq 40401) $r.Text

$r = Call-Api 'Post' '/api/base/depts' $student @{ deptCode = ('S' + $stamp); deptName = 'student-denied' }
Check 'student create dept forbidden' ($r.Status -eq 403 -and $r.Body.code -eq 40301) $r.Text

$r = Call-Api 'Post' '/api/base/grades' $admin @{ gradeName = ('missing-year-' + $stamp) }
Check 'missing required field rejected' ($r.Status -eq 200 -and $r.Body.code -eq 40001) $r.Text

$r = Call-Api 'Delete' '/api/base/depts/1' $admin $null
Check 'referenced dept delete blocked' ($r.Status -eq 200 -and $r.Body.code -eq 42236) $r.Text

$r = Call-Api 'Put' ('/api/plan/programs/' + $programId) $admin @{ remark = 'published-plan-should-not-change' }
Check 'published plan edit blocked' ($r.Status -eq 200 -and $r.Body.code -eq 42241) $r.Text

Write-Host ''
Write-Host ('Module 2 smoke result: PASS=' + $pass + ' FAIL=' + $fail)
if ($fail -gt 0) { exit 1 }