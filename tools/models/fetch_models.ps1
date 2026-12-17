<#
Fetches what Bharosa's offline speech-in needs, on the team laptop (Windows).
Same steps as fetch_models.sh. Nothing it downloads is committed: it all lands
in tools\models\out\, which is git-ignored.

  powershell -ExecutionPolicy Bypass -File tools\models\fetch_models.ps1 -Mode list
  powershell -ExecutionPolicy Bypass -File tools\models\fetch_models.ps1 -Mode get

list: file lists, sizes and licence lines only (small requests).
get:  download, verify sizes and hashes, lay out for adb push.

Needs Windows 10 1803 or later (tar.exe) and PowerShell 5.1 or 7.
NOT RUN on the cloud computer (it has no PowerShell); fetch_models.sh is the tested twin.
#>
param(
    [Parameter(Mandatory = $true)][ValidateSet('list', 'get')][string]$Mode,
    [string]$Out = (Join-Path $PSScriptRoot 'out'),
    [string[]]$Abis = @('arm64-v8a', 'x86_64'),
    [string]$HiRepo = 'ngiftsun/indicconformer-hi-int8-sherpa',
    [string]$TeRepo = 'Gowtham-Docglasses-AI/indic-conformer-600m-sherpa-onnx-int8',
    [string]$HiInclude = '.',
    [string]$TeInclude = '(^|[/_.-])(te|tel|telugu)([/_.-]|$)',
    [int]$HiMaxMB = 450,
    [int]$TeMaxMB = 1200,
    [switch]$SkipTe,
    [switch]$Force
)
$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'   # Invoke-WebRequest is very slow with the progress bar
try { [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12 } catch {}

# sherpa-onnx: submodule pinned at 543a4ad; its copied Kotlin API is identical at v2.0.4
# and sherpa-onnx/jni is unchanged in between, so the v2.0.4 prebuilt libraries match.
$SherpaTag = 'v2.0.4'
$JniAsset = "sherpa-onnx-$SherpaTag-android.tar.bz2"
$JniUrl = "https://github.com/k2-fsa/sherpa-onnx/releases/download/$SherpaTag/$JniAsset"
# Measured 17 Dec 2026 on the cloud computer: 16 KB-aligned libs; the JNI lib needs only libonnxruntime.so.
$JniKnownSize = 53205675
$JniKnownSha = 'f173fd0253aba5a2258816a72dc2789e34f9a7ac27d29994e347adb9bdfe7305'
$VadUrl = 'https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad.onnx'
$VadKnownSize = 643854   # Content-Length on 17 Dec 2026; no published hash

$Failed = $false
$Dl = Join-Path $Out 'downloads'
$Meta = Join-Path $Out 'meta'
New-Item -ItemType Directory -Force -Path $Dl, $Meta | Out-Null

function Get-RemoteSize([string]$Url) {
    try {
        $r = Invoke-WebRequest -Method Head -Uri $Url -UseBasicParsing
        $v = $r.Headers['Content-Length']
        if ($v -is [array]) { $v = $v[0] }
        if ($v) { return [int64]$v }
    } catch {}
    return $null
}

function Get-Sha256([string]$Path) { (Get-FileHash -Algorithm SHA256 -Path $Path).Hash.ToLowerInvariant() }

function Get-File([string]$Url, [string]$Dest, $WantSize, [string]$WantSha) {
    New-Item -ItemType Directory -Force -Path (Split-Path $Dest) | Out-Null
    $name = Split-Path $Dest -Leaf
    if ((Test-Path $Dest) -and $WantSize -and ((Get-Item $Dest).Length -eq [int64]$WantSize)) {
        Write-Host "  have   $name ($WantSize bytes)"
    } else {
        Write-Host "  fetch  $Url"
        Invoke-WebRequest -Uri $Url -OutFile $Dest -UseBasicParsing
    }
    $got = (Get-Item $Dest).Length
    if ($WantSize -and $got -ne [int64]$WantSize) {
        Remove-Item $Dest -Force
        throw "SIZE MISMATCH: $Dest is $got bytes, expected $WantSize. Deleted; run again."
    }
    if ($WantSha) {
        $sha = Get-Sha256 $Dest
        if ($sha -ne $WantSha.ToLowerInvariant()) {
            Remove-Item $Dest -Force
            throw "SHA-256 MISMATCH: $Dest is $sha, expected $WantSha. Deleted; run again."
        }
        Write-Host "  ok     ${name}: $got bytes, sha256 matches"
    } else {
        Write-Host "  ok     ${name}: $got bytes (no published hash; sha256 $(Get-Sha256 $Dest))"
    }
}

# ---- 1. sherpa-onnx native libraries ---------------------------------------
Write-Host "== sherpa-onnx $SherpaTag Android native libraries"
Write-Host '   licence: sherpa-onnx Apache-2.0; bundled ONNX Runtime MIT (Microsoft)'
$jniSize = $null; $jniSha = ''
try {
    $rel = Invoke-RestMethod -Uri "https://api.github.com/repos/k2-fsa/sherpa-onnx/releases/tags/$SherpaTag"
    $a = $rel.assets | Where-Object { $_.name -eq $JniAsset } | Select-Object -First 1
    if ($a) {
        $jniSize = [int64]$a.size
        if ($a.digest -and $a.digest.StartsWith('sha256:')) { $jniSha = $a.digest.Substring(7) }
    }
} catch {}
if (-not $jniSize) {
    Write-Host '   (GitHub API gave no size or hash; using the values measured on 17 Dec 2026)'
    $jniSize = $JniKnownSize; $jniSha = $JniKnownSha
} elseif ($jniSize -ne $JniKnownSize -or ($jniSha -and $jniSha -ne $JniKnownSha)) {
    Write-Warning "The release asset changed since 17 Dec 2026 ($JniKnownSize bytes, sha256 $JniKnownSha)."
}
Write-Host "   $JniUrl"
Write-Host "   size $jniSize bytes$(if ($jniSha) { ", sha256 $jniSha" })"
if ($Mode -eq 'get') {
    $archive = Join-Path $Dl $JniAsset
    Get-File $JniUrl $archive $jniSize $jniSha
    $unpacked = Join-Path $Dl 'unpacked'
    $jniOut = Join-Path $Out 'jniLibs'
    Remove-Item -Recurse -Force $unpacked, $jniOut -ErrorAction SilentlyContinue
    New-Item -ItemType Directory -Force -Path $unpacked, $jniOut | Out-Null
    & tar.exe -xjf $archive -C $unpacked
    if ($LASTEXITCODE -ne 0) { throw "tar.exe could not unpack $archive" }
    foreach ($abi in $Abis) {
        $src = Join-Path $unpacked "jniLibs\$abi"
        if (-not (Test-Path $src)) { throw "Archive has no jniLibs/$abi" }
        $dst = Join-Path $jniOut $abi
        New-Item -ItemType Directory -Force -Path $dst | Out-Null
        # Only these two: the c-api and cxx-api libraries are for apps that don't use JNI.
        foreach ($lib in 'libsherpa-onnx-jni.so', 'libonnxruntime.so') {
            $f = Join-Path $src $lib
            if (-not (Test-Path $f) -or (Get-Item $f).Length -eq 0) { throw "Archive has no jniLibs/$abi/$lib" }
            Copy-Item $f $dst
        }
        Write-Host "  ok     jniLibs/${abi}: $((Get-ChildItem $dst).Name -join ' ')"
    }
    Remove-Item -Recurse -Force $unpacked
}

# ---- 2. Silero VAD ----------------------------------------------------------
Write-Host ''
Write-Host "== Silero VAD (silero_vad.onnx, sherpa-onnx's copy)"
Write-Host '   licence: MIT (snakers4/silero-vad)'
$vadSize = Get-RemoteSize $VadUrl
if (-not $vadSize) { $vadSize = $VadKnownSize }
elseif ($vadSize -ne $VadKnownSize) { Write-Warning "Size changed since 17 Dec 2026 ($VadKnownSize bytes)" }
Write-Host "   $VadUrl"
Write-Host "   size $vadSize bytes"
if ($Mode -eq 'get') { Get-File $VadUrl (Join-Path $Out 'models\vad\silero_vad.onnx') $vadSize '' }

# ---- 3. IndicConformer models -------------------------------------------------
function Show-CardLicence([string]$Readme) {
    $lines = Get-Content -Path $Readme -Encoding UTF8
    $shown = 0; $body = 0
    if ($lines.Count -gt 0 -and $lines[0].Trim() -eq '---') {
        for ($i = 1; $i -lt $lines.Count; $i++) {
            if ($lines[$i].Trim() -eq '---') { $body = $i + 1; break }
            if ($lines[$i] -match '^license') { Write-Host "  front matter: $($lines[$i].Trim())"; $shown++ }
        }
    }
    for ($i = $body; $i -lt $lines.Count -and $shown -lt 8; $i++) {
        if ($lines[$i] -match '(?i)licen[cs]') {
            $t = $lines[$i].Trim(); if ($t.Length -gt 200) { $t = $t.Substring(0, 200) }
            Write-Host "  card text:    $t"; $shown++
        }
    }
    if ($shown -eq 0) { Write-Host '  (the card names no licence: do not ship this model until the owner says what it is)' }
}

function Get-Model([string]$Lang, [string]$Repo, [string]$Include, [int]$MaxMB, [string]$Label) {
    Write-Host ''
    Write-Host "== ${Label}: https://huggingface.co/$Repo"
    try {
        $m = Invoke-RestMethod -Uri "https://huggingface.co/api/models/$Repo"
        $tree = Invoke-RestMethod -Uri "https://huggingface.co/api/models/$Repo/tree/main?recursive=true"
    } catch {
        Write-Warning 'Could not read this repo from Hugging Face (offline, blocked, renamed or private). Skipped.'
        $script:Failed = $true
        return
    }
    $sha = $m.sha
    $lic = ''
    if ($m.cardData -and $m.cardData.license) { $lic = ($m.cardData.license -join ',') }
    Write-Host "   revision $sha"
    Write-Host "   licence (card metadata): $(if ($lic) { $lic } else { 'none given' })"
    $readme = Join-Path $Meta (($Repo -replace '/', '_') + '.README.md')
    try {
        Invoke-WebRequest -Uri "https://huggingface.co/$Repo/resolve/$sha/README.md" -OutFile $readme -UseBasicParsing
        Show-CardLicence $readme
    } catch { Write-Host '  (no README.md model card)' }
    if (-not $lic -or $lic -match '(?i)nc|other') { Write-Warning 'Check this licence before pitching Bharosa as a business.' }

    $files = @($tree | Where-Object { $_.type -eq 'file' } | ForEach-Object {
        $size = if ($_.lfs -and $_.lfs.size) { [int64]$_.lfs.size } else { [int64]$_.size }
        $oid = if ($_.lfs -and $_.lfs.oid) { [string]$_.lfs.oid } else { '' }
        [pscustomobject]@{ Path = [string]$_.path; Size = $size; Sha = $oid; Name = ([string]$_.path).Split('/')[-1] }
    })
    if ($Mode -eq 'list') {
        Write-Host '   files:'
        $files | Sort-Object Path | ForEach-Object { Write-Host ('   {0,9:N1} MB  {1}' -f ($_.Size / 1e6), $_.Path) }
    }
    $chosen = @($files | Where-Object {
        [regex]::IsMatch($_.Path, $Include, 'IgnoreCase') -and ($_.Path.ToLowerInvariant().EndsWith('.onnx') -or $_.Name -eq 'tokens.txt')
    })
    $tokens = @($chosen | Where-Object { $_.Name -eq 'tokens.txt' })
    $onnx = @($chosen | Where-Object { $_.Path.ToLowerInvariant().EndsWith('.onnx') })
    $why = $null
    if ($tokens.Count -ne 1) { $why = "need exactly one tokens.txt under the include pattern, found $($tokens.Count)" }
    elseif ($onnx.Count -eq 0) { $why = 'no .onnx file under the include pattern' }
    elseif ($onnx.Count -gt 1) {
        $trio = $onnx.Count -eq 3
        foreach ($r in 'encoder', 'decoder', 'joiner') {
            if (@($onnx | Where-Object { $_.Name.ToLowerInvariant().Contains($r) }).Count -ne 1) { $trio = $false }
        }
        if (-not $trio) { $why = 'several .onnx files match; narrow the include pattern to one CTC model (or one encoder + decoder + joiner)' }
    }
    if (-not $why -and @($chosen.Name | Select-Object -Unique).Count -ne $chosen.Count) { $why = 'two chosen files have the same name in different folders' }
    $total = ($chosen | Measure-Object -Property Size -Sum).Sum
    if (-not $why -and -not $Force -and $total -gt $MaxMB * 1e6) { $why = ('total {0:N1} MB is over the {1} MB limit (use -Force to allow)' -f ($total / 1e6), $MaxMB) }
    if ($why) {
        Write-Warning $why
        $chosen | ForEach-Object { Write-Host ('   {0,9:N1} MB  {1}' -f ($_.Size / 1e6), $_.Path) }
        Write-Warning "Not fetched. Pass -$((Get-Culture).TextInfo.ToTitleCase($Lang))Include with a regex that picks one model, then run again."
        $script:Failed = $true
        return
    }
    Write-Host "   chosen (include /$Include/):"
    $chosen | ForEach-Object { Write-Host ('   {0,9:N1} MB  {1}' -f ($_.Size / 1e6), $_.Path) }
    if ($Mode -ne 'get') { return }

    $dir = Join-Path $Out "models\asr-$Lang"
    Remove-Item -Recurse -Force $dir -ErrorAction SilentlyContinue
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
    $props = @(
        '# Written by tools/models/fetch_models.ps1; read by the app (core ModelStore).',
        "name=$Label", "source=https://huggingface.co/$Repo", "revision=$sha", "license=$(if ($lic) { $lic } else { 'unknown' })"
    )
    foreach ($f in $chosen) {
        Get-File "https://huggingface.co/$Repo/resolve/$sha/$($f.Path)" (Join-Path $dir $f.Name) $f.Size $f.Sha
        $props += "size.$($f.Name)=$($f.Size)"
    }
    [IO.File]::WriteAllLines((Join-Path $dir 'model.properties'), [string[]]$props, (New-Object Text.UTF8Encoding $false))
}

Get-Model 'hi' $HiRepo $HiInclude $HiMaxMB 'IndicConformer Hindi int8'
if (-not $SkipTe) { Get-Model 'te' $TeRepo $TeInclude $TeMaxMB 'IndicConformer 600M Telugu int8 (trial)' }

# ---- 4. What to do next ------------------------------------------------------
Write-Host ''
if ($Mode -eq 'list') {
    Write-Host 'Nothing big was downloaded. Run with -Mode get to fetch the files chosen above.'
    if ($Failed) { exit 1 } else { exit 0 }
}
$phone = '/sdcard/Android/data/app.bharosa/files/models'
Write-Host "Done. Everything is in $Out (git-ignored)."
Write-Host ''
Write-Host "Native libraries: build the app with jniLibs from $(Join-Path $Out 'jniLibs')"
Write-Host "  (see tools\models\README.md; the app falls back to Android's recognizer without them)."
Write-Host ''
Write-Host 'Install the app and open it once (so Android creates its files folder), then:'
Write-Host "  adb shell mkdir -p $phone"
Get-ChildItem -Directory (Join-Path $Out 'models') -ErrorAction SilentlyContinue | ForEach-Object {
    Write-Host "  adb push `"$($_.FullName)`" $phone/"
}
Write-Host "  adb shell ls -lR $phone"
Write-Host ''
Write-Host "Then in Bharosa pick the language and tap the mic; the readout's 'Voice in' line says which engine and model it used."
if ($Failed) { Write-Warning 'Some models were not fetched (see above).'; exit 1 }
exit 0
