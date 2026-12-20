param([int]$PortOffset=0)
$ErrorActionPreference = 'Stop'
$backend = Split-Path $PSScriptRoot -Parent
$manifest = Join-Path $backend ".runtime/stack-$PortOffset/processes.json"
if (!(Test-Path $manifest)) { Write-Output 'No managed stack recorded. Stop IDE instances in the IDE.'; return }

# Assign the JSON result first. Windows PowerShell 5.1 can emit a JSON array
# as one pipeline object, so wrapping the pipeline in @() creates a nested array.
$entries = Get-Content -Raw $manifest | ConvertFrom-Json
$remaining = @()
foreach ($entry in $entries) {
    $processIdValue = 0
    if (![int]::TryParse([string]$entry.Id, [ref]$processIdValue) -or $processIdValue -le 0) {
        Write-Warning 'Invalid process ID in the session record. It was left for review.'
        $remaining += $entry
        continue
    }
    $process = Get-Process -Id $processIdValue -ErrorAction SilentlyContinue
    if (!$process) { continue }
    try {
        $details = Get-CimInstance Win32_Process -Filter ("ProcessId={0}" -f $processIdValue)
        $recordedStart = [DateTime]$entry.Started
        $sameStart = [Math]::Abs(($process.StartTime.ToUniversalTime() - $recordedStart.ToUniversalTime()).TotalSeconds) -lt 2
        $sameWorkspace = $details.CommandLine -like "*$backend*" -or ($entry.Name -eq 'analytics-service' -and $details.ExecutablePath -like "$backend*")
        if (!$sameStart -or !$sameWorkspace) {
            Write-Warning "PID $processIdValue no longer matches the recorded application. It was left running."
            $remaining += $entry
            continue
        }
        if ($entry.Name -eq 'analytics-service') {
            foreach ($child in @(Get-CimInstance Win32_Process -Filter ("ParentProcessId={0}" -f $processIdValue))) {
                if ($child.CommandLine -match 'uvicorn main:app' -and $child.ExecutablePath -like "$backend*") {
                    Stop-Process -Id $child.ProcessId -ErrorAction SilentlyContinue
                }
            }
        }
        Stop-Process -Id $processIdValue -ErrorAction Stop
        Write-Output "Stopped $($entry.Name) PID $processIdValue"
    } catch {
        Write-Warning "Could not stop $($entry.Name) PID ${processIdValue}: $($_.Exception.Message)"
        $remaining += $entry
    }
}
if ($remaining.Count) {
    ConvertTo-Json -InputObject @($remaining) -Depth 3 | Set-Content $manifest
    throw "Some recorded processes could not be safely stopped. Review $manifest."
} else { Remove-Item -LiteralPath $manifest }
