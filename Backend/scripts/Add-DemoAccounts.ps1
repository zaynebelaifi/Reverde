# Creates the demo accounts of the README in the local Keycloak. Safe to run again: it resets their passwords and roles.
#   .\Backend\scripts\Add-DemoAccounts.ps1
# For local demos only. Never run it on a public server: the passwords are written here.
$ErrorActionPreference = 'Stop'
$container = 'reverde-keycloak'
$kcadm = '/opt/keycloak/bin/kcadm.sh'
$config = '/tmp/reverde-demo.cfg'
# The volunteer has no role yet: "Join the volunteer team" on the website creates the profile and gives the role.
$accounts = @(
  @{ Email = 'officer@reverde.tn'; Password = 'officer123'; First = 'Demo'; Last = 'Officer'; Role = 'OFFICER' },
  @{ Email = 'volunteer@reverde.tn'; Password = 'volunteer123'; First = 'Demo'; Last = 'Volunteer'; Role = '' },
  @{ Email = 'reporter@reverde.tn'; Password = 'reporter123'; First = 'Demo'; Last = 'Reporter'; Role = '' }
)
function Invoke-Kcadm { $answer = docker exec $container $kcadm @args --config $config; if ($LASTEXITCODE -ne 0) { throw "Keycloak refused: $($args[0]) $($args[1])" }; $answer }

docker exec $container sh -c "$kcadm config credentials --config $config --server http://localhost:8180 --realm master --user `$KC_BOOTSTRAP_ADMIN_USERNAME --password `$KC_BOOTSTRAP_ADMIN_PASSWORD"
if ($LASTEXITCODE -ne 0) { throw 'Keycloak is not ready. Start the project first: docker compose --profile web up -d' }
try {
  foreach ($account in $accounts) {
    $known = Invoke-Kcadm get users -r reverde -q "username=$($account.Email)" -q exact=true --fields username --format csv --noquotes
    if (-not $known) {
      Invoke-Kcadm create users -r reverde -s "username=$($account.Email)" -s "email=$($account.Email)" -s emailVerified=true -s enabled=true `
        -s "firstName=$($account.First)" -s "lastName=$($account.Last)" | Out-Null
    }
    Invoke-Kcadm set-password -r reverde --username $account.Email --new-password $account.Password | Out-Null
    if ($account.Role) { Invoke-Kcadm add-roles -r reverde --uusername $account.Email --rolename $account.Role | Out-Null }
    Write-Output "Ready: $($account.Email)"
  }
} finally { docker exec $container rm -f $config }
