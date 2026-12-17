#!/usr/bin/env bash
# Fetches what Bharosa's offline speech-in needs, on the team laptop (not the phone,
# which has no INTERNET permission). Nothing it downloads is committed: it all
# lands in tools/models/out/, which is git-ignored.
#
#   tools/models/fetch_models.sh list   # file lists, sizes and licence lines only (small requests)
#   tools/models/fetch_models.sh get    # download, verify sizes and hashes, lay out for adb push
#
# Settings (environment variables):
#   OUT=tools/models/out        where everything goes
#   ABIS="arm64-v8a x86_64"     native libraries to keep (phone, emulator)
#   HI_REPO / TE_REPO           Hugging Face repos (defaults: stack.md section 1)
#   HI_INCLUDE / TE_INCLUDE     regex on repo paths choosing the files of one model
#   HI_MAX_MB=450 TE_MAX_MB=1200  refuse bigger selections unless FORCE=1
#   SKIP_TE=1                   skip the Telugu 600M trial model
#
# Needs: bash, curl, tar with bzip2, python3, sha256sum or shasum.
set -euo pipefail

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "$HERE/../.." && pwd)"
OUT="${OUT:-$HERE/out}"
ABIS="${ABIS:-arm64-v8a x86_64}"
PY="python3 -I $HERE/_models.py"

# sherpa-onnx: the submodule is pinned at 543a4ad (16 Dec 2026). Its Kotlin API files
# copied into the app are identical at the v2.0.4 release tag, and sherpa-onnx/jni is
# unchanged between the two, so the v2.0.4 prebuilt libraries match.
SHERPA_VERSION="2.0.4"
SHERPA_TAG="v$SHERPA_VERSION"
JNI_ASSET="sherpa-onnx-$SHERPA_TAG-android.tar.bz2"
JNI_URL="https://github.com/k2-fsa/sherpa-onnx/releases/download/$SHERPA_TAG/$JNI_ASSET"
# Measured on 17 Dec 2026 (downloaded once on the cloud computer to check its layout):
# 16 KB-aligned arm64 libraries; libsherpa-onnx-jni.so needs only libonnxruntime.so.
JNI_KNOWN_SIZE="53205675"
JNI_KNOWN_SHA="f173fd0253aba5a2258816a72dc2789e34f9a7ac27d29994e347adb9bdfe7305"
VAD_URL="https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/silero_vad.onnx"
VAD_KNOWN_SIZE="643854"   # Content-Length on 17 Dec 2026; no published hash

# Models named in stack.md section 1 (community sherpa-onnx exports of AI4Bharat IndicConformer).
HI_REPO="${HI_REPO:-ngiftsun/indicconformer-hi-int8-sherpa}"
TE_REPO="${TE_REPO:-Gowtham-Docglasses-AI/indic-conformer-600m-sherpa-onnx-int8}"
HI_INCLUDE="${HI_INCLUDE:-.}"
TE_INCLUDE="${TE_INCLUDE:-(^|[/_.-])(te|tel|telugu)([/_.-]|$)}"
HI_MAX_MB="${HI_MAX_MB:-450}"
TE_MAX_MB="${TE_MAX_MB:-1200}"

MODE="${1:-}"
FAILED=0
case "$MODE" in list|get) ;; *) sed -n '2,20p' "$0"; exit 2 ;; esac

need() { command -v "$1" >/dev/null 2>&1 || { echo "Missing tool: $1" >&2; exit 1; }; }
need curl; need tar; need python3
if command -v sha256sum >/dev/null 2>&1; then SHA="sha256sum"; else need shasum; SHA="shasum -a 256"; fi

DL="$OUT/downloads"; META="$OUT/meta"
mkdir -p "$DL" "$META"
CURL=(curl -fL --retry 3 --retry-delay 2 --connect-timeout 20 -sS)

size_of() { wc -c <"$1" | tr -d ' '; }
sha_of() { $SHA "$1" | cut -d ' ' -f 1; }

# Content-Length after redirects ("" if the server does not say).
remote_size() { { "${CURL[@]}" -I "$1" 2>/dev/null || true; } | tr -d '\r' | awk 'tolower($1)=="content-length:"{n=$2} END{print n}'; }

# get_file URL DEST EXPECTED_SIZE EXPECTED_SHA256 (either may be empty)
get_file() {
  local url="$1" dest="$2" want_size="$3" want_sha="$4"
  mkdir -p "$(dirname "$dest")"
  if [[ -f "$dest" && -n "$want_size" && "$(size_of "$dest")" == "$want_size" ]]; then
    echo "  have   $(basename "$dest") ($want_size bytes)"
  else
    echo "  fetch  $url"
    "${CURL[@]}" -C - -o "$dest" "$url" || { rm -f "$dest"; "${CURL[@]}" -o "$dest" "$url"; }
  fi
  local got; got="$(size_of "$dest")"
  if [[ -n "$want_size" && "$got" != "$want_size" ]]; then
    echo "SIZE MISMATCH: $dest is $got bytes, expected $want_size. Deleted; run again." >&2
    rm -f "$dest"; exit 1
  fi
  if [[ -n "$want_sha" ]]; then
    local sha; sha="$(sha_of "$dest")"
    if [[ "$sha" != "$want_sha" ]]; then
      echo "SHA-256 MISMATCH: $dest is $sha, expected $want_sha. Deleted; run again." >&2
      rm -f "$dest"; exit 1
    fi
    echo "  ok     $(basename "$dest"): $got bytes, sha256 matches"
  else
    echo "  ok     $(basename "$dest"): $got bytes (no published hash; sha256 $(sha_of "$dest"))"
  fi
}

# ---- 1. sherpa-onnx native libraries ---------------------------------------
echo "== sherpa-onnx $SHERPA_TAG Android native libraries"
echo "   licence: sherpa-onnx Apache-2.0; bundled ONNX Runtime MIT (Microsoft)"
JNI_SIZE=""; JNI_SHA=""
if "${CURL[@]}" -o "$META/release-$SHERPA_TAG.json" "https://api.github.com/repos/k2-fsa/sherpa-onnx/releases/tags/$SHERPA_TAG" 2>/dev/null; then
  read -r JNI_SIZE JNI_SHA < <($PY gh-asset "$META/release-$SHERPA_TAG.json" "$JNI_ASSET")
  [[ "$JNI_SIZE" == "0" ]] && JNI_SIZE=""
fi
if [[ -z "$JNI_SIZE" ]]; then
  echo "   (GitHub API gave no size or hash; using the values measured on 17 Dec 2026)"
  JNI_SIZE="$JNI_KNOWN_SIZE"; JNI_SHA="$JNI_KNOWN_SHA"
elif [[ "$JNI_SIZE" != "$JNI_KNOWN_SIZE" || ( -n "$JNI_SHA" && "$JNI_SHA" != "$JNI_KNOWN_SHA" ) ]]; then
  echo "   WARNING: the release asset changed since 17 Dec 2026 ($JNI_KNOWN_SIZE bytes, sha256 $JNI_KNOWN_SHA)." >&2
fi
echo "   $JNI_URL"
echo "   size ${JNI_SIZE:-unknown} bytes${JNI_SHA:+, sha256 $JNI_SHA}"
if [[ "$MODE" == get ]]; then
  get_file "$JNI_URL" "$DL/$JNI_ASSET" "$JNI_SIZE" "$JNI_SHA"
  rm -rf "$OUT/jniLibs" "$DL/unpacked"; mkdir -p "$OUT/jniLibs" "$DL/unpacked"
  tar -xjf "$DL/$JNI_ASSET" -C "$DL/unpacked"   # members are ./jniLibs/<abi>/*.so
  for abi in $ABIS; do
    [[ -d "$DL/unpacked/jniLibs/$abi" ]] || { echo "Archive has no jniLibs/$abi" >&2; exit 1; }
    mkdir -p "$OUT/jniLibs/$abi"
    # Only these two: the c-api and cxx-api libraries are for apps that don't use JNI.
    for lib in libsherpa-onnx-jni.so libonnxruntime.so; do
      [[ -s "$DL/unpacked/jniLibs/$abi/$lib" ]] || { echo "Archive has no jniLibs/$abi/$lib" >&2; exit 1; }
      cp "$DL/unpacked/jniLibs/$abi/$lib" "$OUT/jniLibs/$abi/"
    done
    echo "  ok     jniLibs/$abi: $(cd "$OUT/jniLibs/$abi" && ls | tr '\n' ' ')"
  done
  rm -rf "$DL/unpacked"
fi

# ---- 2. Silero VAD ----------------------------------------------------------
echo
echo "== Silero VAD (silero_vad.onnx, sherpa-onnx's copy)"
echo "   licence: MIT (snakers4/silero-vad)"
VAD_SIZE="$(remote_size "$VAD_URL")"
if [[ -z "$VAD_SIZE" ]]; then VAD_SIZE="$VAD_KNOWN_SIZE"
elif [[ "$VAD_SIZE" != "$VAD_KNOWN_SIZE" ]]; then echo "   WARNING: size changed since 17 Dec 2026 ($VAD_KNOWN_SIZE bytes)" >&2; fi
echo "   $VAD_URL"
echo "   size ${VAD_SIZE:-unknown} bytes"
[[ "$MODE" == get ]] && get_file "$VAD_URL" "$OUT/models/vad/silero_vad.onnx" "$VAD_SIZE" ""

# ---- 3. IndicConformer models -------------------------------------------------
# model LANG REPO INCLUDE MAX_MB LABEL
model() {
  local lang="$1" repo="$2" include="$3" max_mb="$4" label="$5"
  local m="$META/${repo//\//_}"
  echo
  echo "== $label: https://huggingface.co/$repo"
  if ! "${CURL[@]}" -o "$m.model.json" "https://huggingface.co/api/models/$repo" ||
     ! "${CURL[@]}" -o "$m.tree.json" "https://huggingface.co/api/models/$repo/tree/main?recursive=true"; then
    echo "   Could not read this repo from Hugging Face (offline, blocked, renamed or private). Skipped." >&2
    FAILED=1
    return 0
  fi
  local sha lic
  IFS=$'\t' read -r sha lic < <($PY hf-meta "$m.model.json")
  echo "   revision $sha"
  echo "   licence (card metadata): ${lic:-none given}"
  if "${CURL[@]}" -o "$m.README.md" "https://huggingface.co/$repo/resolve/$sha/README.md"; then
    $PY card-licence "$m.README.md"
  else
    echo "  (no README.md model card)"
  fi
  case "$lic" in *nc*|*NC*|*other*|"") echo "   WARNING: check this licence before pitching Bharosa as a business." ;; esac
  if [[ "$MODE" == list ]]; then
    echo "   files:"; $PY hf-files "$m.tree.json" | awk -F'\t' '{printf "   %9.1f MB  %s\n", $1/1e6, $2}'
  fi
  local limit="$max_mb"; [[ "${FORCE:-}" == 1 ]] && limit=100000
  local sel
  if ! sel="$($PY hf-select "$m.tree.json" "$include" "$limit")"; then
    FAILED=1
    echo "   Not fetched. Set $(echo "$lang" | tr '[:lower:]' '[:upper:]')_INCLUDE to a regex that picks one model, then run again." >&2
    return 0
  fi
  echo "   chosen (include /$include/):"
  echo "$sel" | awk -F'\t' '{printf "   %9.1f MB  %s\n", $2/1e6, $1}'
  [[ "$MODE" == get ]] || return 0

  local dir="$OUT/models/asr-$lang"
  rm -rf "$dir"; mkdir -p "$dir"
  {
    echo "# Written by tools/models/fetch_models.sh; read by the app (core ModelStore)."
    echo "name=$label"
    echo "source=https://huggingface.co/$repo"
    echo "revision=$sha"
    echo "license=${lic:-unknown}"
  } >"$dir/model.properties"
  while IFS=$'\t' read -r path size fsha; do
    local name="${path##*/}"
    get_file "https://huggingface.co/$repo/resolve/$sha/$path" "$dir/$name" "$size" "$fsha"
    echo "size.$name=$size" >>"$dir/model.properties"
  done <<<"$sel"
}

model hi "$HI_REPO" "$HI_INCLUDE" "$HI_MAX_MB" "IndicConformer Hindi int8"
if [[ "${SKIP_TE:-}" != 1 ]]; then
  model te "$TE_REPO" "$TE_INCLUDE" "$TE_MAX_MB" "IndicConformer 600M Telugu int8 (trial)"
fi

# ---- 4. What to do next ------------------------------------------------------
echo
if [[ "$MODE" == list ]]; then
  echo "Nothing big was downloaded. Run '$0 get' to fetch the files chosen above."
  exit "$FAILED"
fi
PHONE=/sdcard/Android/data/app.bharosa/files/models
echo "Done. Everything is in $OUT (git-ignored)."
echo
echo "Native libraries: build the app with jniLibs from $OUT/jniLibs"
echo "  (see tools/models/README.md; the app falls back to Android's recognizer without them)."
echo
echo "Install the app and open it once (so Android creates its files folder), then:"
echo "  adb shell mkdir -p $PHONE"
for d in "$OUT"/models/*/; do
  [[ -d "$d" ]] && echo "  adb push \"${d%/}\" $PHONE/"
done
echo "  adb shell ls -lR $PHONE"
echo
echo "Then in Bharosa pick the language and tap the mic; the readout's 'Voice in' line says which engine and model it used."
[[ "$FAILED" == 0 ]] || echo "Some models were not fetched (see above)." >&2
exit "$FAILED"
