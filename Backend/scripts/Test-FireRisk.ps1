# End-to-end check of Fire Risk: contracts C15, C16, C17, the business rules and the login roles.
#
# Part 1 calls Fire Risk directly on its own port without user headers, exactly like Incident does (service to
# service): contracts C15 (latest assessment), C16 (zone check in Biodiversity), C17 (prediction from Analytics) and
# the business rules (level follows the score, no future dates, no deleting a weather record that is in use...).
# Part 2 goes through the gateway: no token = 401. With tokens it also checks the roles. Keycloak does not allow
# scripted logins, so copy a token from the browser: sign in at http://localhost:4200, open the browser developer
# tools > Application > Storage, find the key "reverde.session" and copy the value of "accessToken" (it expires
# after a few minutes). Use an account with the role you want to test.
# The gateway now needs a login to create forest zones and to reach Analytics, so this script talks to Biodiversity
# (with the headers the gateway would send after a login, as an ADMIN) and to Analytics directly on their own ports.
# Usage: ./Test-FireRisk.ps1 [-PortOffset 0] [-ReporterToken <t>] [-OfficerToken <t>] [-AdminToken <t>]
param([int]$PortOffset=0,[string]$ReporterToken='',[string]$OfficerToken='',[string]$AdminToken='')
$ErrorActionPreference='Stop'
$gateway="http://localhost:$((18080+$PortOffset))"
$service="http://localhost:$((8082+$PortOffset))"
$biodiversity="http://localhost:$((8081+$PortOffset))"
$analytics="http://localhost:$((8090+$PortOffset))"
$asAdmin=@{'X-User-Id'='smoke-test';'X-User-Role'='ADMIN'}
$results=New-Object System.Collections.Generic.List[object]
function Add-Result($name,$ok,$details){$results.Add([pscustomobject]@{Check=$name;Status=$(if($ok){'PASS'}else{'FAIL'});Details=$details})}
function Get-StatusCode($script){
  try{& $script|Out-Null;return 200}catch{
    if($_.Exception.Response){return [int]$_.Exception.Response.StatusCode}else{return -1}}
}
function Send($method,$uri,$body,$token,$headers){
  $p=@{Method=$method;Uri=$uri;TimeoutSec=15;ContentType='application/json'}
  if($null -ne $body){$p.Body=($body|ConvertTo-Json -Depth 5)}
  if($headers){$p.Headers=$headers}elseif($token){$p.Headers=@{Authorization="Bearer $token"}}
  Invoke-RestMethod @p
}
$now=(Get-Date).ToUniversalTime()
$nowText=$now.ToString('yyyy-MM-ddTHH:mm:ssZ')
$past=$now.AddMinutes(-5).ToString('yyyy-MM-ddTHH:mm:ssZ')
$future=$now.AddDays(1).ToString('yyyy-MM-ddTHH:mm:ssZ')
$suffix=[guid]::NewGuid().ToString('N').Substring(0,6)
$zone=$null;$emptyZone=$null;$weather=$null;$calc=$null;$manual=$null;$viaGateway=$null
function Weather($zoneId,$temp,$humidity,$wind,$rain,$at){@{forestZoneId=$zoneId;temperatureCelsius=$temp;humidityPercent=$humidity;windSpeedKph=$wind;rainfallMm=$rain;recordedAt=$at}}
try{
  # ---- Part 1: as another service (direct, no user headers)
  $zone=Send POST "$biodiversity/api/forest-zones" @{name="Smoke test $suffix";governorate='Jendouba';latitude=36.8;longitude=8.7} $null $asAdmin
  $emptyZone=Send POST "$biodiversity/api/forest-zones" @{name="Smoke empty $suffix";governorate='Bizerte';latitude=37.2;longitude=9.8} $null $asAdmin
  Add-Result 'Biodiversity zone created' ($zone.id -gt 0) "zone $($zone.id)"

  $weather=Send POST "$service/weather-records" (Weather $zone.id 38.5 22 35 0 $past) $null
  Add-Result 'C16 weather record saved for a real zone' ($weather.id -gt 0) "record $($weather.id)"
  $code=Get-StatusCode { Send POST "$service/weather-records" (Weather 999999 20 50 10 0 $past) $null }
  Add-Result 'C16 unknown zone rejected with 404' ($code -eq 404) "HTTP $code"

  $prediction=Send POST "$analytics/predict/fire-risk" @{forestZoneId=$zone.id;latitude=36.8;longitude=8.7;temperatureCelsius=38.5;humidityPercent=22;windSpeedKph=35;rainfallMm=0;recordedAt=$past} $null
  Add-Result 'C17 Analytics prediction' ($prediction.riskScore -eq 81 -and $prediction.riskLevel -eq 'VERY_HIGH') "score $($prediction.riskScore), $($prediction.riskLevel), $($prediction.modelVersion)"
  $calc=Send POST "$service/risk-assessments/calculate" @{weatherRecordId=$weather.id} $null
  Add-Result 'C17 Fire Risk used Analytics' ($calc.source -eq 'ANALYTICS' -and $calc.assessment.riskScore -eq 81) "source $($calc.source), score $($calc.assessment.riskScore), level $($calc.assessment.riskLevel)"
  Add-Result 'A calculated assessment is labelled ANALYTICS' ($calc.assessment.source -eq 'ANALYTICS') "source $($calc.assessment.source)"
  $again=Send POST "$service/risk-assessments/calculate" @{weatherRecordId=$weather.id} $null
  Add-Result 'Calculating twice updates the same assessment' ($again.assessment.id -eq $calc.assessment.id) "assessment $($again.assessment.id)"
  Add-Result 'Assessment is dated with the weather, not with today' ($again.assessment.assessedAt -like "$($past.Substring(0,16))*") "assessedAt $($again.assessment.assessedAt)"
  $code=Get-StatusCode { Send POST "$service/risk-assessments/calculate" @{weatherRecordId=999999} $null }
  Add-Result 'Calculate with unknown weather record gives 404' ($code -eq 404) "HTTP $code"

  $latest=Send GET "$service/risk-assessments/latest?forestZoneId=$($zone.id)" $null $null
  Add-Result 'C15 latest assessment for the zone' ($latest.id -eq $calc.assessment.id -and $latest.riskScore -eq 81) "assessment $($latest.id), $($latest.riskLevel)"
  $code=Get-StatusCode { Send GET "$service/risk-assessments/latest?forestZoneId=$($emptyZone.id)" $null $null }
  Add-Result 'C15 zone without assessment gives 404' ($code -eq 404) "HTTP $code"
  $code=Get-StatusCode { Send GET "$service/risk-assessments/latest?forestZoneId=abc" $null $null }
  Add-Result 'C15 invalid forestZoneId gives 400' ($code -eq 400) "HTTP $code"

  # business rules
  $code=Get-StatusCode { Send POST "$service/risk-assessments" @{forestZoneId=$zone.id;riskScore=95;riskLevel='LOW';assessedAt=$past} $null }
  Add-Result 'A level that contradicts the score is refused (400)' ($code -eq 400) "HTTP $code"
  $manual=Send POST "$service/risk-assessments" @{forestZoneId=$zone.id;riskScore=95;assessedAt=$past} $null
  Add-Result 'A manual assessment is labelled MANUAL' ($manual.source -eq 'MANUAL') "source $($manual.source)"
  Add-Result 'A manual assessment gets its level from the score' ($manual.riskLevel -eq 'VERY_HIGH') "score 95 -> $($manual.riskLevel)"
  $code=Get-StatusCode { Send POST "$service/weather-records" (Weather $zone.id 20 50 10 0 $future) $null }
  Add-Result 'A weather record in the future is refused (400)' ($code -eq 400) "HTTP $code"
  $code=Get-StatusCode { Send POST "$service/weather-records" (Weather $zone.id 20 50 5000 0 $past) $null }
  Add-Result 'An impossible wind speed is refused (400)' ($code -eq 400) "HTTP $code"
  $code=Get-StatusCode { Send DELETE "$service/weather-records/$($weather.id)" $null $null }
  Add-Result 'Deleting a weather record that is in use gives 409' ($code -eq 409) "HTTP $code"

  # ---- Part 2: through the gateway (login)
  $code=Get-StatusCode { Send GET "$gateway/fire-risk/risk-assessments" $null $null }
  Add-Result 'Gateway: no token is refused (401)' ($code -eq 401) "HTTP $code"
  $code=Get-StatusCode { Send GET "$gateway/fire-risk/hello" $null $null }
  Add-Result 'Gateway: /fire-risk/hello stays open' ($code -eq 200) "HTTP $code"
  if($ReporterToken){
    $code=Get-StatusCode { Send GET "$gateway/fire-risk/risk-assessments" $null $ReporterToken }
    Add-Result 'Reporter can view risk (200)' ($code -eq 200) "HTTP $code"
    $code=Get-StatusCode { Send POST "$gateway/fire-risk/weather-records" (Weather $zone.id 20 50 10 0 $past) $ReporterToken }
    Add-Result 'Reporter cannot enter weather data (403)' ($code -eq 403) "HTTP $code"
  }
  if($OfficerToken){
    $viaGateway=Send POST "$gateway/fire-risk/weather-records" (Weather $zone.id 30 40 20 0 $past) $OfficerToken
    Add-Result 'Officer can enter weather data (201)' ($viaGateway.id -gt 0) "record $($viaGateway.id)"
    $code=Get-StatusCode { Send POST "$gateway/fire-risk/risk-thresholds" @{riskLevel='LOW';minimumScore=0;maximumScore=10} $OfficerToken }
    Add-Result 'Officer cannot change thresholds (403)' ($code -eq 403) "HTTP $code"
  }
  if($AdminToken){
    # An invalid body proves the admin got past the role check (400 validation, not 403) without changing any threshold.
    $code=Get-StatusCode { Send POST "$gateway/fire-risk/risk-thresholds" @{riskLevel='LOW';minimumScore=50;maximumScore=10} $AdminToken }
    Add-Result 'Admin may change thresholds (400 for a bad range, not 403)' ($code -eq 400) "HTTP $code"
  }
  if(-not ($ReporterToken -or $OfficerToken -or $AdminToken)){
    Add-Result 'Role checks' $true 'skipped: pass -ReporterToken / -OfficerToken / -AdminToken to test roles (see the top of this script)'
  }
}catch{
  Add-Result 'Unexpected error' $false $_.Exception.Message
}finally{
  # Clean up in dependency order; ignore failures.
  if($manual){try{Send DELETE "$service/risk-assessments/$($manual.id)" $null $null|Out-Null}catch{}}
  if($calc){try{Send DELETE "$service/risk-assessments/$($calc.assessment.id)" $null $null|Out-Null}catch{}}
  if($viaGateway){try{Send DELETE "$service/weather-records/$($viaGateway.id)" $null $null|Out-Null}catch{}}
  if($weather){try{Send DELETE "$service/weather-records/$($weather.id)" $null $null|Out-Null}catch{}}
  if($zone){try{Send DELETE "$biodiversity/api/forest-zones/$($zone.id)" $null $null $asAdmin|Out-Null}catch{}}
  if($emptyZone){try{Send DELETE "$biodiversity/api/forest-zones/$($emptyZone.id)" $null $null $asAdmin|Out-Null}catch{}}
}
$results|Format-Table -AutoSize -Wrap
if(@($results|Where-Object Status -eq 'FAIL').Count){exit 1}
Write-Output 'Fire Risk: contracts C15, C16, C17, the business rules and the login checks passed.'
