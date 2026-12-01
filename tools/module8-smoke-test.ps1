# Module 8 minor/micro-program smoke test (ASCII only for PowerShell 5.1)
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

function Send($method, $url, $token, $json) {
    $req = New-Object System.Net.Http.HttpRequestMessage($method, $url)
    if ($token) { $req.Headers.Authorization = New-Object System.Net.Http.Headers.AuthenticationHeaderValue("Bearer", $token) }
    if ($json) { $req.Content = New-Object System.Net.Http.StringContent($json, [Text.Encoding]::UTF8, "application/json") }
    $resp = $client.SendAsync($req).Result
    $text = $resp.Content.ReadAsStringAsync().Result
    $body = $null
    if ($text) { try { $body = $text | ConvertFrom-Json } catch { $body = $null } }
    return @{ status = [int]$resp.StatusCode; body = $body }
}

$admin = Login "admin" "123456"
$student = Login "20220002" "123456"
$student7 = Login "20220007" "123456"
$teacher = Login "T2001" "123456"

Check "admin token" ($admin.Length -gt 20) $true
Check "student token" ($student.Length -gt 20) $true

$r = Send "GET" "$base/api/minor/programs?pageNum=1&pageSize=10" $admin $null
Check "program page code" $r.body.code 0
Check "program total" ($r.body.data.total -ge 3) $true

$r = Send "GET" "$base/api/minor/programs/1" $admin $null
Check "program detail code" $r.body.code 0
Check "program course count" ($r.body.data.courses.Count -ge 3) $true

$r = Send "POST" "$base/api/minor/programs/1/validate" $admin $null
Check "program validate code" $r.body.code 0
Check "program validate valid" $r.body.data.valid $true

$r = Send "GET" "$base/api/minor/programs/options" $admin $null
Check "program options code" $r.body.code 0
Check "program options count" ($r.body.data.Count -ge 3) $true

$r = Send "GET" "$base/api/minor/applications/admin?pageNum=1&pageSize=10" $admin $null
Check "admin apply page code" $r.body.code 0
Check "admin apply total" ($r.body.data.total -ge 3) $true

$r = Send "GET" "$base/api/minor/applications/stats" $admin $null
Check "apply stats code" $r.body.code 0
Check "apply stats programs" ($r.body.data.programCount -eq 3) $true

$r = Send "GET" "$base/api/minor/extends/admin?pageNum=1&pageSize=10" $admin $null
Check "extend page code" $r.body.code 0
Check "extend total" ($r.body.data.total -ge 1) $true

$r = Send "GET" "$base/api/minor/applications/available" $student $null
Check "available programs code" $r.body.code 0
Check "available programs count" ($r.body.data.Count -ge 3) $true

$r = Send "GET" "$base/api/minor/applications/my-programs" $student $null
Check "my programs code" $r.body.code 0
Check "my programs count" ($r.body.data.Count -ge 1) $true
Check "my program approved" $r.body.data[0].status "APPROVED"

$r = Send "GET" "$base/api/minor/courses/program?applyId=1" $student $null
Check "project course code" $r.body.code 0
Check "project course count" ($r.body.data.Count -ge 3) $true

$r = Send "GET" "$base/api/minor/courses/selectable?applyId=1" $student $null
Check "selectable class code" $r.body.code 0
Check "selectable class count" ($r.body.data.Count -ge 1) $true
$classId = $r.body.data[0].id

$r = Send "POST" "$base/api/minor/courses/select" $student (@{ applyId = 1; classId = $classId } | ConvertTo-Json)
Check "duplicate select code" $r.body.code 40902

$r = Send "GET" "$base/api/minor/courses/my-selections" $student $null
Check "my selections code" $r.body.code 0
Check "my selections count" ($r.body.data.Count -ge 1) $true
$selectionId = $r.body.data[0].id

$r = Send "GET" "$base/api/minor/courses/progress?applyId=1" $student $null
Check "progress code" $r.body.code 0
Check "progress required" $r.body.data.requiredCredits "6.0"
Check "progress studying" $r.body.data.studyingCredits "2.0"

$r = Send "DELETE" "$base/api/minor/courses/selections/$selectionId" $student $null
Check "drop code" $r.body.code 0
$r = Send "POST" "$base/api/minor/courses/select" $student (@{ applyId = 1; classId = $classId } | ConvertTo-Json)
Check "reselect code" $r.body.code 0

$r = Send "POST" "$base/api/minor/extends" $student (@{ requestedEndDate = "2029-06-30"; reason = "smoke test" } | ConvertTo-Json)
Check "extend duplicate code" $r.body.code 42339

$r = Send "POST" "$base/api/minor/extends" $student (@{ requestedEndDate = "bad-date"; reason = "smoke test" } | ConvertTo-Json)
Check "extend bad date code" $r.body.code 40001

$r = Send "POST" "$base/api/minor/courses/select" $student7 (@{ applyId = 2; classId = $classId } | ConvertTo-Json)
Check "not approved select code" $r.body.code 42336

$r = Send "GET" "$base/api/minor/applications/2" $student $null
Check "other student apply forbidden code" $r.body.code 40301

$r = Send "GET" "$base/api/minor/programs/99999" $admin $null
Check "unknown program code" $r.body.code 40434

$r = Send "GET" "$base/api/minor/programs?pageNum=1&pageSize=10" $student $null
Check "student admin forbidden" $r.status 403

$r = Send "GET" "$base/api/minor/programs?pageNum=1&pageSize=10" $teacher $null
Check "teacher admin forbidden" $r.status 403

$r = Send "GET" "$base/api/minor/programs?pageNum=1&pageSize=10" $null $null
Check "no token status" $r.status 401
Check "no token code" $r.body.code 40101

Write-Host ""
Write-Host ("RESULT: PASS={0} FAIL={1}" -f $pass, $fail)
if ($fail -gt 0) { exit 1 }