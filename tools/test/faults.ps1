# Bharosa fault switches for the emulator or a phone over adb (Windows PowerShell).
# NOT RUN YET. Try each one on the emulator first; see docs/TESTING_TOOLS.md section 4.
# Usage: .\faults.ps1 datasaver-on    (run with no argument to list the faults)
param([string]$Fault)

$faults = [ordered]@{
  'datasaver-on'  = 'shell cmd netpolicy set restrict-background true'
  'datasaver-off' = 'shell cmd netpolicy set restrict-background false'
  'dnd-on'        = 'shell cmd notification set_dnd priority'
  'dnd-off'       = 'shell cmd notification set_dnd off'
  'font-small'    = 'shell settings put system font_scale 0.85'
  'font-normal'   = 'shell settings put system font_scale 1.0'
  'dim'           = 'shell settings put system screen_brightness 10'
  'timeout-short' = 'shell settings put system screen_off_timeout 15000'
  'hot'           = 'shell cmd thermalservice override-status 4'
  'cool'          = 'shell cmd thermalservice reset'
}

if (-not $Fault -or -not $faults.Contains($Fault)) {
  Write-Host 'Faults:'; $faults.Keys | ForEach-Object { Write-Host "  $_" }; exit 1
}
$cmd = $faults[$Fault]
Write-Host "adb $cmd"
& adb $cmd.Split(' ')
