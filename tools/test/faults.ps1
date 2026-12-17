# Bharosa fault switches for the emulator or a phone over adb (Windows PowerShell).
# NOT RUN YET. Try each one on the emulator first; see docs/TESTING_TOOLS.md section 4.
#
#   .\faults.ps1 save                 record the device's current settings first
#   .\faults.ps1 datasaver-on         switch a fault on
#   .\faults.ps1 restore              put back what 'save' recorded, and switch every fault off
#   .\faults.ps1 dnd-on -Serial emulator-5554   pick a device when more than one is connected
#
# Every command here is reversible. None installs, uninstalls or clears anything.
# Run with no argument to list the faults.
param([string]$Fault, [string]$Serial)

$adbArgs = @()
if ($Serial) { $adbArgs = @('-s', $Serial) }

# Thermal status codes are android.os.Temperature / PowerManager.THERMAL_STATUS_*:
# 0 none, 1 light, 2 moderate, 3 severe, 4 critical, 5 emergency, 6 shutdown.
# override-status LOCKS the reported status until 'cool' or a reboot. Never use 5 or 6.
$faults = [ordered]@{
  'datasaver-on'  = 'shell cmd netpolicy set restrict-background true'
  'datasaver-off' = 'shell cmd netpolicy set restrict-background false'
  'dnd-on'        = 'shell cmd notification set_dnd priority'
  'dnd-off'       = 'shell cmd notification set_dnd off'
  'font-small'    = 'shell settings put system font_scale 0.85'
  'font-normal'   = 'shell settings put system font_scale 1.0'
  'dim'           = 'shell settings put system screen_brightness_mode 0;shell settings put system screen_brightness 10'
  'timeout-short' = 'shell settings put system screen_off_timeout 15000'
  'hot'           = 'shell cmd thermalservice override-status 3'
  'critical'      = 'shell cmd thermalservice override-status 4'
  'cool'          = 'shell cmd thermalservice reset'
}

$saveKeys = @('font_scale', 'screen_brightness', 'screen_brightness_mode', 'screen_off_timeout')
$saveFile = Join-Path $PSScriptRoot 'saved-settings.txt'

function Invoke-Adb([string]$line) {
  foreach ($part in $line.Split(';')) {
    Write-Host "adb $($adbArgs -join ' ') $part"
    & adb @adbArgs $part.Split(' ')
  }
}

if ($Fault -eq 'save') {
  $lines = foreach ($k in $saveKeys) { "$k=$((& adb @adbArgs shell settings get system $k).Trim())" }
  $lines | Set-Content $saveFile
  Write-Host "Saved to $saveFile"; $lines | ForEach-Object { Write-Host "  $_" }; exit 0
}

if ($Fault -eq 'restore') {
  foreach ($f in 'datasaver-off', 'dnd-off', 'cool') { Invoke-Adb $faults[$f] }
  if (Test-Path $saveFile) {
    foreach ($l in Get-Content $saveFile) {
      $k, $v = $l.Split('=', 2)
      if ($v -and $v -ne 'null') { Invoke-Adb "shell settings put system $k $v" }
    }
  } else {
    Write-Host "No $saveFile, so font, brightness and timeout were not restored. Set them by hand."
  }
  exit 0
}

if (-not $Fault -or -not $faults.Contains($Fault)) {
  Write-Host 'Faults (run save first, restore after):'; $faults.Keys | ForEach-Object { Write-Host "  $_" }; exit 1
}
Invoke-Adb $faults[$Fault]
