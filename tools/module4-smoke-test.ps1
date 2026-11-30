# Module 4 enrollment API smoke test (ASCII only, Windows PowerShell 5.1 safe).
# Run: powershell -ExecutionPolicy Bypass -File tools\module4-smoke-test.ps1
# Preconditions: backend on 8080, MySQL jwc seeded with sql/04_module4_demo.sql,
#                admin/123456 and student 20220058/123456 available.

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

$student = Login '20220058'
Check 'student login' ($student -ne '') 'token empty'

$r = Call-Api 'Get' '/api/enrollment/rounds/active' $student $null
Check 'student active rounds' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.Count -ge 1) $r.Text

$r = Call-Api 'Get' '/api/enrollment/rounds?termId=7&pageNum=1&pageSize=20' $admin $null
Check 'admin round page' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [int]$r.Body.data.total -ge 5) $r.Text
$round4 = $null
$round5 = $null
if ($r.Body -and $r.Body.data.records) {
    foreach ($row in $r.Body.data.records) {
        if ($row.roundCode -eq 'R4-DEMO') { $round4 = $row.id }
        if ($row.roundCode -eq 'R5-DEMO') { $round5 = $row.id }
    }
}
Check 'demo rounds found' ($null -ne $round4 -and $null -ne $round5) 'R4/R5 missing'

$r = Call-Api 'Get' ('/api/enrollment/rounds/' + $round4 + '/statistics') $admin $null
Check 'round statistics capacity' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [int]$r.Body.data.totalCapacity -gt 0 -and [int]$r.Body.data.classCount -ge 4) $r.Text

$r = Call-Api 'Get' ('/api/enrollment/offerings?roundId=' + $round4) $student $null
Check 'offerings list' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.Count -ge 4) $r.Text

$candidate = $null
if ($r.Body -and $r.Body.data) {
    foreach ($off in $r.Body.data) {
        $body = @{ roundId = [long]$round4; classId = [long]$off.classId; applyType = 'NORMAL'; choiceNo = 1 }
        $chk = Call-Api 'Post' '/api/enrollment/selections/check' $student $body
        if ($chk.Status -eq 200 -and $chk.Body.code -eq 0 -and $chk.Body.data.pass -eq $true) { $candidate = $off; break }
    }
}
Check 'selection check finds eligible class' ($null -ne $candidate) 'no eligible class'

$selectionId = $null
$withdrawId = $null
if ($candidate) {
    $body = @{ roundId = [long]$round4; classId = [long]$candidate.classId; applyType = 'NORMAL'; choiceNo = 1 }
    $r = Call-Api 'Post' '/api/enrollment/selections' $student $body
    Check 'select eligible class' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.id) $r.Text
    if ($r.Body -and $r.Body.data) { $selectionId = $r.Body.data.id }

    $r = Call-Api 'Post' '/api/enrollment/selections' $student $body
    Check 'duplicate select rejected' ($r.Status -eq 200 -and ($r.Body.code -eq 40902 -or $r.Body.code -eq 42209)) $r.Text

    $r = Call-Api 'Get' '/api/enrollment/selections?termId=7&pageNum=1&pageSize=30' $student $null
    Check 'my selections page' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [int]$r.Body.data.total -ge 1) $r.Text

    if ($selectionId) {
        $r = Call-Api 'Get' ('/api/enrollment/selections/' + $selectionId) $student $null
        Check 'selection detail' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.classId) $r.Text

        $r = Call-Api 'Post' ('/api/enrollment/selections/' + $selectionId + '/withdraw') $student @{ reason = 'smoke test withdraw' }
        Check 'withdraw apply submitted' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.id) $r.Text
        if ($r.Body -and $r.Body.data) { $withdrawId = $r.Body.data.id }

        if ($withdrawId) {
            $r = Call-Api 'Post' ('/api/enrollment/withdraw-applies/' + $withdrawId + '/audit') $admin @{ approved = $true; rejectReason = '' }
            Check 'withdraw approved' ($r.Status -eq 200 -and $r.Body.code -eq 0) $r.Text
        }
    }
}

# Lottery round: only test when R5 is still PUBLISHED (fresh demo import).
$r = Call-Api 'Get' ('/api/enrollment/rounds/' + $round5) $admin $null
$round5Status = $null
if ($r.Body -and $r.Body.data) { $round5Status = $r.Body.data.status }
if ($round5Status -eq 'PUBLISHED') {
    $r = Call-Api 'Get' ('/api/enrollment/offerings?roundId=' + $round5) $student $null
    $lotteryClass = $null
    if ($r.Body -and $r.Body.data -and $r.Body.data.Count -ge 1) {
        foreach ($off in $r.Body.data) {
            $chk = Call-Api 'Post' '/api/enrollment/selections/check' $student @{ roundId = [long]$round5; classId = [long]$off.classId; applyType = 'NORMAL'; choiceNo = 1 }
            if ($chk.Status -eq 200 -and $chk.Body.code -eq 0 -and $chk.Body.data.pass -eq $true) { $lotteryClass = $off; break }
        }
    }
    if ($lotteryClass) {
        $r = Call-Api 'Post' '/api/enrollment/selections' $student @{ roundId = [long]$round5; classId = [long]$lotteryClass.classId; applyType = 'NORMAL'; choiceNo = 1 }
        Check 'lottery volunteer submitted' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.status -eq 'SUBMITTED') $r.Text
    } else {
        Check 'lottery volunteer submitted' $false 'no lottery class'
    }

    $r = Call-Api 'Post' ('/api/enrollment/rounds/' + $round5 + '/lottery') $admin $null
    Check 'lottery draw' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [int]$r.Body.data.win -ge 1) $r.Text
} else {
    Check 'lottery round closed after draw' ($round5Status -eq 'CLOSED') ('status=' + $round5Status)
}

$r = Call-Api 'Get' '/api/enrollment/retake-applies/eligible-courses' $student $null
Check 'retake eligible courses' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and $r.Body.data.Count -ge 1) $r.Text

$r = Call-Api 'Get' '/api/enrollment/retake-applies/fee-preview?courseId=8&retakeType=RETAKE&termId=7' $student $null
Check 'retake fee preview' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [decimal]$r.Body.data.feeAmount -eq 969.70) $r.Text

$r = Call-Api 'Get' '/api/enrollment/fee-bills?pageNum=1&pageSize=5' $admin $null
Check 'admin fee bill page' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [int]$r.Body.data.total -ge 60) $r.Text

$r = Call-Api 'Get' '/api/enrollment/fee-bills/summary?termId=7' $admin $null
Check 'admin fee summary' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [int]$r.Body.data.billCount -ge 60) $r.Text

$r = Call-Api 'Get' '/api/enrollment/fee-bills?pageNum=1&pageSize=5' $student $null
Check 'student fee bill page' ($r.Status -eq 200 -and $r.Body.code -eq 0 -and [int]$r.Body.data.total -ge 1) $r.Text

$r = Call-Api 'Get' '/api/enrollment/textbook-orders' $admin $null
Check 'admin textbook orders' ($r.Status -eq 200 -and $r.Body.code -eq 0) $r.Text

$r = Call-Api 'Get' '/api/enrollment/timetable?termId=7' $student $null
Check 'student timetable' ($r.Status -eq 200 -and $r.Body.code -eq 0) $r.Text

$r = Call-Api 'Get' '/api/enrollment/timetable/export?termId=7' $student $null
Check 'timetable CSV export' ($r.Status -eq 200) ('status=' + $r.Status)

$r = Call-Api 'Get' '/api/enrollment/rounds' $student $null
Check 'student cannot manage rounds' ($r.Status -eq 403 -and $r.Body.code -eq 40301) $r.Text

$r = Call-Api 'Get' '/api/enrollment/rounds' '' $null
Check 'no token returns 401' ($r.Status -eq 401 -and $r.Body.code -eq 40101) $r.Text

$r = Call-Api 'Get' '/api/enrollment/rounds/999999/statistics' $admin $null
Check 'unknown round 40414' ($r.Status -eq 200 -and $r.Body.code -eq 40414) $r.Text

Write-Host ''
Write-Host ('Module 4 smoke result: PASS=' + $pass + ' FAIL=' + $fail)
if ($fail -gt 0) { exit 1 }