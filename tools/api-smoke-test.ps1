# Module 1 API smoke test (PowerShell 5.1+)
# Usage: powershell -ExecutionPolicy Bypass -File tools\api-smoke-test.ps1
# Requires backend at http://127.0.0.1:8080 and demo data imported.
# Uses .NET HttpClient so non-2xx response bodies can be read reliably.

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Net.Http
$base = 'http://127.0.0.1:8080'
$pass = 0
$fail = 0
$client = New-Object System.Net.Http.HttpClient
$client.Timeout = [TimeSpan]::FromSeconds(20)

function Invoke-Api {
    param(
        [string]$Method,
        [string]$Path,
        [string]$Token = $null,
        [string]$Body = $null
    )
    $client.DefaultRequestHeaders.Remove('Authorization') | Out-Null
    if ($Token) {
        $client.DefaultRequestHeaders.Authorization = New-Object System.Net.Http.Headers.AuthenticationHeaderValue('Bearer', $Token)
    }
    $content = $null
    if ($null -ne $Body) {
        $content = New-Object System.Net.Http.StringContent($Body, [Text.Encoding]::UTF8, 'application/json')
    }
    switch ($Method.ToUpper()) {
        'GET'  { $response = $client.GetAsync("$base$Path").Result }
        'POST' { $response = $client.PostAsync("$base$Path", $content).Result }
        'PUT'  { $response = $client.PutAsync("$base$Path", $content).Result }
        default { throw "unsupported method: $Method" }
    }
    $text = ''
    if ($null -ne $response.Content) {
        $text = $response.Content.ReadAsStringAsync().Result
    }
    $json = $null
    if ($text) {
        try { $json = $text | ConvertFrom-Json } catch { $json = $null }
    }
    [pscustomobject]@{ Status = [int]$response.StatusCode; Body = $json; Raw = $text }
}

function Check {
    param([string]$Name, [bool]$Condition, [string]$Detail = '')
    if ($Condition) {
        $script:pass++
        Write-Output "PASS  $Name"
    } else {
        $script:fail++
        Write-Output "FAIL  $Name  $Detail"
    }
}

function Login {
    param([string]$Username, [string]$Password)
    $body = @{ username = $Username; password = $Password } | ConvertTo-Json -Compress
    return Invoke-Api -Method 'POST' -Path '/api/auth/login' -Body $body
}

Write-Output '=== Module 1 smoke test ==='

$login = Login '20220001' '123456'
Check 'student login' ($login.Status -eq 200 -and $login.Body.code -eq 0 -and $login.Body.data.userType -eq 'STUDENT') $login.Raw
$token = $login.Body.data.token

$me = Invoke-Api -Method 'GET' -Path '/api/auth/me' -Token $token
Check 'auth me' ($me.Body.code -eq 0 -and $me.Body.data.username -eq '20220001') $me.Raw

$profile = Invoke-Api -Method 'GET' -Path '/api/portal/profile' -Token $token
$student = $profile.Body.data.student
Check 'profile masked' ($profile.Body.code -eq 0 -and $student.studentNo -eq '20220001' -and $student.idCardMasked -match '\*' -and $student.bankAccountMasked -match '\*') $profile.Raw

$program = Invoke-Api -Method 'GET' -Path '/api/portal/program' -Token $token
$sum = $program.Body.data.summary
Check 'program 47 courses / 165 credits / 8 terms' ($program.Body.code -eq 0 -and $sum.courseCount -eq 47 -and $sum.totalCredits -eq '165.00' -and $program.Body.data.terms.Count -eq 8) $program.Raw

$program3 = Invoke-Api -Method 'GET' -Path '/api/portal/program?termNo=3' -Token $token
Check 'program term filter' ($program3.Body.code -eq 0 -and $program3.Body.data.terms.Count -eq 1 -and $program3.Body.data.terms[0].termNo -eq 3) $program3.Raw

$req = Invoke-Api -Method 'GET' -Path '/api/portal/program/requirements' -Token $token
Check 'requirements 7 categories' ($req.Body.code -eq 0 -and $req.Body.data.consistent -eq $true -and $req.Body.data.categories.Count -eq 7) $req.Raw

$ledger = Invoke-Api -Method 'GET' -Path '/api/portal/credit-ledger' -Token $token
$ls = $ledger.Body.data.summary
Check 'credit ledger values' ($ledger.Body.code -eq 0 -and $ls.requiredCredits -eq '165.00' -and [decimal]$ls.earnedCredits -ge 60 -and [decimal]$ls.studyingCredits -ge 0 -and $ledger.Body.data.categories.Count -eq 7) $ledger.Raw

$summary = Invoke-Api -Method 'GET' -Path '/api/portal/credit-ledger/summary' -Token $token
Check 'credit summary gap' ($summary.Body.code -eq 0 -and $summary.Body.data.graduationRequired -eq '165.00' -and [decimal]$summary.Body.data.totalGap -eq [decimal]$summary.Body.data.graduationGap) $summary.Raw

$pub = Invoke-Api -Method 'GET' -Path '/api/portal/public-elective-requirement' -Token $token
Check 'public elective requirement' ($pub.Body.code -eq 0 -and $pub.Body.data.configured -eq $true -and $pub.Body.data.requiredCredits -eq '8.00') $pub.Raw

$study = Invoke-Api -Method 'GET' -Path '/api/portal/study-progress' -Token $token
Check 'study progress gpa' ($study.Body.code -eq 0 -and [decimal]$study.Body.data.cumulativeGpa -gt 0 -and [decimal]$study.Body.data.cumulativeCredits -gt 0 -and $study.Body.data.termHistory.Count -ge 6) $study.Raw

$contactBody = @{ phone = '13800000001'; email = 'test@example.com'; address = 'Fuzhou' } | ConvertTo-Json -Compress
$contact = Invoke-Api -Method 'PUT' -Path '/api/portal/profile/contact' -Token $token -Body $contactBody
Check 'update contact' ($contact.Body.code -eq 0) $contact.Raw

$badPhone = Invoke-Api -Method 'PUT' -Path '/api/portal/profile/contact' -Token $token -Body '{"phone":"123"}'
Check 'invalid phone 40001' ($badPhone.Status -eq 400 -and $badPhone.Body.code -eq 40001) $badPhone.Raw

$empty = Invoke-Api -Method 'PUT' -Path '/api/portal/profile/contact' -Token $token -Body '{}'
Check 'empty contact 40001' ($empty.Body.code -eq 40001) $empty.Raw

$tlogin = Login 'T2001' '123456'
Check 'teacher login' ($tlogin.Body.code -eq 0 -and $tlogin.Body.data.userType -eq 'TEACHER') $tlogin.Raw
$ttoken = $tlogin.Body.data.token

$teacher = Invoke-Api -Method 'GET' -Path '/api/portal/teacher-profile' -Token $ttoken
Check 'teacher profile' ($teacher.Body.code -eq 0 -and $teacher.Body.data.totalClasses -ge 1 -and $teacher.Body.data.totalStudents -ge 10 -and $teacher.Body.data.teachingClasses.Count -ge 1) $teacher.Raw

$deny1 = Invoke-Api -Method 'GET' -Path '/api/portal/teacher-profile' -Token $token
Check 'student denied teacher endpoint' ($deny1.Status -eq 403 -and $deny1.Body.code -eq 40301) $deny1.Raw

$deny2 = Invoke-Api -Method 'GET' -Path '/api/portal/credit-ledger' -Token $ttoken
Check 'teacher denied student ledger' ($deny2.Status -eq 403 -and $deny2.Body.code -eq 40301) $deny2.Raw

$noToken = Invoke-Api -Method 'GET' -Path '/api/portal/profile'
Check 'no token 401' ($noToken.Status -eq 401 -and $noToken.Body.code -eq 40101) $noToken.Raw

$badPwd = Login '20220001' 'wrong123'
Check 'wrong password 40102' ($badPwd.Body.code -eq 40102) $badPwd.Raw

$shortPwd = Login '20220001' 'bad'
Check 'short password 40001' ($shortPwd.Status -eq 400 -and $shortPwd.Body.code -eq 40001) $shortPwd.Raw

Write-Output ''
Write-Output "=== RESULT: PASS=$pass FAIL=$fail ==="
if ($fail -gt 0) { exit 1 }