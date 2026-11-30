# Module 6 exam & unified score smoke test (ASCII only for PowerShell 5.1)
$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Net.Http
$base = "http://127.0.0.1:8080"
$client = New-Object System.Net.Http.HttpClient
$pass = 0
$fail = 0

function Check($name, $actual, $expected) {
    if ($actual -eq $expected) {
        $script:pass++
        Write-Host ("PASS {0} = {1}" -f $name, $actual)
    } else {
        $script:fail++
        Write-Host ("FAIL {0} expected {1} actual {2}" -f $name, $expected, $actual)
    }
}

function Login($username, $password) {
    $json = @{ username = $username; password = $password } | ConvertTo-Json
    $content = New-Object System.Net.Http.StringContent($json, [Text.Encoding]::UTF8, "application/json")
    $resp = $client.PostAsync("$base/api/auth/login", $content).Result
    $body = $resp.Content.ReadAsStringAsync().Result | ConvertFrom-Json
    return $body.data.token
}

function GetJson($url, $token) {
    $req = New-Object System.Net.Http.HttpRequestMessage("GET", $url)
    if ($token) { $req.Headers.Authorization = New-Object System.Net.Http.Headers.AuthenticationHeaderValue("Bearer", $token) }
    $resp = $client.SendAsync($req).Result
    $text = $resp.Content.ReadAsStringAsync().Result
    return @{ status = [int]$resp.StatusCode; body = ($text | ConvertFrom-Json) }
}

function PostJson($url, $token, $json) {
    $req = New-Object System.Net.Http.HttpRequestMessage("POST", $url)
    if ($token) { $req.Headers.Authorization = New-Object System.Net.Http.Headers.AuthenticationHeaderValue("Bearer", $token) }
    $req.Content = New-Object System.Net.Http.StringContent($json, [Text.Encoding]::UTF8, "application/json")
    $resp = $client.SendAsync($req).Result
    $text = $resp.Content.ReadAsStringAsync().Result
    return @{ status = [int]$resp.StatusCode; body = ($text | ConvertFrom-Json) }
}

$admin = Login "admin" "123456"
$teacher = Login "T2001" "123456"
$student = Login "20220001" "123456"

$r = GetJson "$base/api/exams?termId=7" $admin
Check "exam page code" $r.body.code 0
Check "exam page total" ($r.body.data.total -ge 5) $true
$examId = $r.body.data.records[0].id

$r = GetJson "$base/api/exams/$examId" $admin
Check "exam detail code" $r.body.code 0
Check "exam detail rooms" $r.body.data.rooms.Count 1
Check "exam detail invigilators" $r.body.data.invigilators.Count 2

$r = GetJson "$base/api/exams/statistics?termId=7" $admin
Check "exam stats code" $r.body.code 0
Check "exam stats published" ($r.body.data.published -ge 5) $true

$r = GetJson "$base/api/exams/options/classrooms" $admin
Check "classroom options" $r.body.data.Count 20

$r = GetJson "$base/api/exams/options/teachers" $admin
Check "teacher options" $r.body.data.Count 20

$r = PostJson "$base/api/exams/conflicts" $admin '{"examId":1,"classId":23,"examDate":"2026-12-22","startTime":"09:00","endTime":"11:00","classroomIds":[8],"invigilatorIds":[5]}'
Check "conflict code" $r.body.code 0
Check "conflict field" ($r.body.data.conflict -ne $null) $true

$r = GetJson "$base/api/exams/my" $student
Check "student my exams code" $r.body.code 0
Check "student my exams count" ($r.body.data.Count -ge 4) $true

$r = GetJson "$base/api/exams/my-invigilation" $teacher
Check "teacher invigilation code" $r.body.code 0
Check "teacher invigilation count" ($r.body.data.Count -ge 1) $true

$r = GetJson "$base/api/exams/specials/eligible?applyType=DELAY" $student
Check "delay eligible code" $r.body.code 0
Check "delay eligible count" ($r.body.data.Count -ge 1) $true

$r = GetJson "$base/api/exams/specials?applyType=DELAY" $admin
Check "special page code" $r.body.code 0
Check "special page total" ($r.body.data.total -ge 1) $true

$r = GetJson "$base/api/exams/specials/statistics?termId=7" $admin
Check "special stats code" $r.body.code 0

$r = GetJson "$base/api/exams/unified-scores?examType=COMPUTER_LEVEL" $admin
Check "unified page code" $r.body.code 0
Check "unified page total" ($r.body.data.total -ge 2) $true

$r = GetJson "$base/api/exams/unified-scores/my" $student
Check "unified my code" $r.body.code 0
Check "unified my count" ($r.body.data.Count -ge 1) $true

$r = GetJson "$base/api/exams/1/students?pageNum=1&pageSize=5" $admin
Check "exam students code" $r.body.code 0

$r = GetJson "$base/api/exams" $null
Check "no token status" $r.status 401

$r = GetJson "$base/api/exams/specials/eligible?applyType=DELAY" $teacher
Check "teacher special status" $r.status 403

$r = GetJson "$base/api/exams/999999" $admin
Check "unknown exam code" $r.body.code 40424

Write-Host ("RESULT PASS={0} FAIL={1}" -f $pass, $fail)
if ($fail -gt 0) { exit 1 }