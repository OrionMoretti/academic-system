# Module 5 grade / evaluation API smoke test (ASCII only, Windows PowerShell 5.1 safe).
# Run: powershell -ExecutionPolicy Bypass -File tools\module5-smoke-test.ps1
# Preconditions: backend on 8080, MySQL jwc seeded with sql/05_module5_demo.sql,
#                admin/123456, T2010/123456, 20220001/123456 available.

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

$teacher = Login 'T2010'
Check 'teacher login' ($teacher -ne '') 'token empty'

$student = Login '20220001'
Check 'student login' ($student -ne '') 'token empty'

# Teacher grade-entry path for class 27.
$r = Call-Api 'Get' '/api/grades/classes' $teacher $null
Check 'teacher classes' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.Count -ge 1) $r.Text

$r = Call-Api 'Get' '/api/grades/classes/27/students' $teacher $null
Check 'class 27 roster' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and @($r.Body.data.students).Count -ge 10) $r.Text

$r = Call-Api 'Get' '/api/grades/classes/27/components' $teacher $null
Check 'class 27 components' ($r.Status -eq 200 -and $r.Body.code -eq 0) $r.Text

$r = Call-Api 'Get' '/api/grades/assess-config?classId=27' $teacher $null
Check 'assessment config' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.configured -eq $true -and @($r.Body.data.components).Count -eq 4) $r.Text

$r = Call-Api 'Get' '/api/grades/grade-records?termId=7&pageNum=1&pageSize=5' $admin $null
Check 'admin grade records' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [int]$r.Body.data.total -ge 30) $r.Text

$r = Call-Api 'Get' '/api/grades/batches?pageNum=1&pageSize=5' $admin $null
Check 'admin submit batches' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [int]$r.Body.data.total -ge 1) $r.Text

$r = Call-Api 'Get' '/api/grades/change-applies?pageNum=1&pageSize=5' $admin $null
Check 'change apply list' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [int]$r.Body.data.total -ge 1) $r.Text

$gradeId = 1235
$r = Call-Api 'Get' ('/api/grades/grade-records/' + $gradeId) $admin $null
Check 'change applied to grade 1235' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [string]$r.Body.data.total_score -eq '75.00' -and $r.Body.data.logs.Count -ge 3) $r.Text

$r = Call-Api 'Get' '/api/grades/my?pageNum=1&pageSize=10' $student $null
Check 'student my grades' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and @($r.Body.data).Count -ge 10) $r.Text

$r = Call-Api 'Get' '/api/grades/my-gpa' $student $null
Check 'student GPA snapshot' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [decimal]$r.Body.data.cumulativeGpa -gt 0) $r.Text

$r = Call-Api 'Get' '/api/grades/statistics?termId=6' $admin $null
Check 'grade statistics' ($r.Status -eq 200 -and $r.Body.code -eq 0) $r.Text

$r = Call-Api 'Get' '/api/grades/gpa-distribution?termId=6' $admin $null
Check 'GPA distribution' ($r.Status -eq 200 -and $r.Body.code -eq 0) $r.Text

$r = Call-Api 'Get' '/api/eval/results?taskId=2' $admin $null
$evalItems = @($r.Body.data.items)
$evalHasRecord = $false
foreach ($it in $evalItems) { if ([int]$it.recordCount -ge 1) { $evalHasRecord = $true } }
Check 'evaluation results' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $evalItems.Count -ge 1 -and $evalHasRecord) $r.Text

$r = Call-Api 'Get' '/api/eval/teaching-award?taskId=2' $admin $null
Check 'teaching award ranking' ($r.Status -eq 200 -and $r.Body.code -eq 0) $r.Text

$r = Call-Api 'Get' '/api/eval/my-tasks' $student $null
Check 'student evaluation tasks' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.Count -ge 1) $r.Text

# PDF transcript: status / content type / size.
$pdfReq = New-Object System.Net.Http.HttpRequestMessage ([System.Net.Http.HttpMethod]::Get), ($script:base + '/api/grades/transcript/pdf')
$pdfReq.Headers.Authorization = New-Object System.Net.Http.Headers.AuthenticationHeaderValue('Bearer', $student)
$pdfResp = $script:client.SendAsync($pdfReq).Result
$pdfBytes = $pdfResp.Content.ReadAsByteArrayAsync().Result
Check 'transcript PDF' ($pdfResp.StatusCode -eq 200 -and $pdfResp.Content.Headers.ContentType.MediaType -eq 'application/pdf' -and $pdfBytes.Length -gt 10000) ("status=" + [int]$pdfResp.StatusCode + ", bytes=" + $pdfBytes.Length)

# AuthN / AuthZ negative cases.
$r = Call-Api 'Get' '/api/grades/my' '' $null
Check 'no token returns 401' ($r.Status -eq 401) ('status=' + $r.Status)

$r = Call-Api 'Get' '/api/grades/batches?pageNum=1&pageSize=5' $student $null
Check 'student denied admin batch' ($r.Status -eq 403) ('status=' + $r.Status)

$r = Call-Api 'Get' '/api/grades/classes' $student $null
Check 'student denied grade entry' ($r.Status -eq 403) ('status=' + $r.Status)

$r = Call-Api 'Get' '/api/grades/grade-records/999999' $admin $null
Check 'unknown grade 404' ($r.Status -eq 200 -and $r.Body.code -ne 0) $r.Text

Write-Host ''
Write-Host ("RESULT: PASS=" + $pass + " FAIL=" + $fail)
if ($fail -gt 0) { exit 1 }