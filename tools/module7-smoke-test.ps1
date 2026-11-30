# Module 7 competition smoke test (ASCII only for PowerShell 5.1)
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
$student = Login "20220001" "123456"

$r = GetJson "$base/api/competitions?pageNum=1&pageSize=5" $admin
Check "competition page code" $r.body.code 0
Check "competition total" ($r.body.data.total -ge 4) $true

$r = GetJson "$base/api/competitions/options" $admin
Check "competition options code" $r.body.code 0
Check "competition types count" ($r.body.data.competitionTypes.Count -ge 4) $true

$r = GetJson "$base/api/competitions/1" $admin
Check "competition detail code" $r.body.code 0
Check "competition detail signing" ($r.body.data.status) "SIGNING"

$r = GetJson "$base/api/competitions/1/registrations?pageNum=1&pageSize=10" $admin
Check "registration page code" $r.body.code 0
Check "registration total" ($r.body.data.total -ge 3) $true

$r = GetJson "$base/api/competitions/1/statistics" $admin
Check "competition stats code" $r.body.code 0
Check "competition approved" ($r.body.data.approvedCount -ge 3) $true

$r = GetJson "$base/api/competitions/awards?pageNum=1&pageSize=10" $admin
Check "award page code" $r.body.code 0
Check "award total" ($r.body.data.total -ge 4) $true

$r = GetJson "$base/api/competitions/awards/1" $admin
Check "award detail code" $r.body.code 0
Check "award level" ($r.body.data.awardLevel) "FIRST"

$r = GetJson "$base/api/competitions/credit-rules?pageNum=1&pageSize=10" $admin
Check "rule page code" $r.body.code 0
Check "rule total" ($r.body.data.total -ge 6) $true

$r = GetJson "$base/api/competitions/credit-rules/options" $admin
Check "rule options code" $r.body.code 0

$r = GetJson "$base/api/competitions/credit-rules/calculate?competitionType=MATH_MODEL&level=NATIONAL&awardLevel=FIRST&year=2025" $admin
Check "calculate code" $r.body.code 0
Check "calculate credit" ([decimal]$r.body.data.credit) 4.0

$r = GetJson "$base/api/competitions/my/registrations?pageNum=1&pageSize=10" $student
Check "student my registrations code" $r.body.code 0
Check "student my registrations total" ($r.body.data.total -ge 1) $true

$r = GetJson "$base/api/competitions/my/awards?pageNum=1&pageSize=10" $student
Check "student my awards code" $r.body.code 0
Check "student my awards total" ($r.body.data.page.total -ge 1) $true

$r = GetJson "$base/api/competitions/my/credits?pageNum=1&pageSize=10" $student
Check "student my credits code" $r.body.code 0
Check "student my credits total" ($r.body.data.total -ge 1) $true

$r = GetJson "$base/api/competitions/1/eligible" $student
Check "student eligible code" $r.body.code 0
Check "student already registered" ($r.body.data.eligible) $false
Check "student eligible reason present" ($r.body.data.reason -ne $null) $true

$r = PostJson "$base/api/competitions/1/registrations" $student '{"teamRole":"INDIVIDUAL","contactPhone":"13800000001"}'
Check "duplicate registration code" $r.body.code 42312

$r = PostJson "$base/api/competitions/awards/3/convert" $admin '{}'
Check "award convert idempotent code" $r.body.code 0

$r = GetJson "$base/api/competitions/999" $admin
Check "competition not found code" $r.body.code 40430

$r = GetJson "$base/api/competitions/awards/999" $admin
Check "award not found code" $r.body.code 40432

$r = GetJson "$base/api/competitions/1/registrations" $student
Check "student cannot list registrations" $r.status 403

$r = GetJson "$base/api/competitions" $null
Check "no token status" $r.status 401

$r = GetJson "$base/api/competitions/credit-rules/calculate?competitionType=MATH_MODEL&competitionLevel=NATIONAL&awardLevel=FIRST&year=2025" $admin
Check "calculate alias code" $r.body.code 0

Write-Host ("RESULT PASS={0} FAIL={1}" -f $pass, $fail)
if ($fail -gt 0) { exit 1 }