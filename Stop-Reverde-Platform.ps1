$ErrorActionPreference = 'Stop'
$backend = Join-Path $PSScriptRoot 'Backend'
$manifest = Join-Path $backend '.runtime/platform/frontend.json'
if (Test-Path $manifest) {
    $entry = Get-Content -Raw $manifest | ConvertFrom-Json
    $process = Get-Process -Id $entry.Id -ErrorAction SilentlyContinue
    if ($process) {
        $details = Get-CimInstance Win32_Process -Filter "ProcessId=$($entry.Id)"
        $sameStart = [Math]::Abs(($process.StartTime.ToUniversalTime() - ([DateTime]$entry.Started).ToUniversalTime()).TotalSeconds) -lt 2
        $frontend = Join-Path $PSScriptRoot 'Frontend'
        if ($sameStart -and $details.CommandLine -like "*$frontend*" -and $details.CommandLine -like '*web.APP*') {
            Stop-Process -Id $entry.Id
            Write-Output "Stopped managed frontend PID $($entry.Id)."
        } else {
            throw 'Frontend PID no longer matches the recorded process. It was left running.'
        }
    }
    Remove-Item -LiteralPath $manifest
}
& (Join-Path $backend 'scripts/Stop-Reverde.ps1')
Write-Output 'Docker infrastructure remains running. Existing database volumes are preserved.'
