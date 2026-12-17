#!/usr/bin/env python3
"""JSON helpers for fetch_models.sh (run as: python3 -I _models.py <command> ...).

Reads only the files it is given; never downloads, never executes their content.
Commands:
  gh-asset <release.json> <asset-name>       -> "<size> <sha256-or-empty>"
  hf-meta <model.json>                       -> "<commit-sha>\t<card licence or empty>"
  hf-files <tree.json>                       -> every file: "<size>\t<path>"
  hf-select <tree.json> <include-regex> <max-mb>
                                             -> chosen files: "<path>\t<size>\t<sha256-or-empty>"
                                                exit 3 with a reason on stderr if the choice is unsafe
  card-licence <README.md>                   -> the card's licence lines (front matter + text)
"""
import json
import re
import sys


def gh_asset(path, name):
    rel = json.load(open(path, encoding="utf-8"))
    for a in rel.get("assets", []):
        if a.get("name") == name:
            digest = a.get("digest") or ""
            sha = digest.split(":", 1)[1] if digest.startswith("sha256:") else ""
            print(a.get("size", 0), sha)
            return 0
    print("0 ")
    return 0


def hf_meta(path):
    m = json.load(open(path, encoding="utf-8"))
    card = m.get("cardData") or {}
    lic = card.get("license") or ""
    if isinstance(lic, list):
        lic = ",".join(lic)
    print(f"{m.get('sha', '')}\t{lic}")
    return 0


def files(tree):
    out = []
    for e in tree:
        if e.get("type") != "file":
            continue
        lfs = e.get("lfs") or {}
        out.append((e["path"], int(lfs.get("size") or e.get("size") or 0), lfs.get("oid") or ""))
    return out


def hf_files(path):
    for p, size, _ in sorted(files(json.load(open(path, encoding="utf-8")))):
        print(f"{size}\t{p}")
    return 0


def base(p):
    return p.rsplit("/", 1)[-1]


def hf_select(path, include, max_mb):
    rx = re.compile(include, re.IGNORECASE)
    chosen = [f for f in files(json.load(open(path, encoding="utf-8")))
              if rx.search(f[0]) and (f[0].lower().endswith(".onnx") or base(f[0]) == "tokens.txt")]
    tokens = [f for f in chosen if base(f[0]) == "tokens.txt"]
    onnx = [f for f in chosen if f[0].lower().endswith(".onnx")]

    def fail(why):
        print(why, file=sys.stderr)
        print("Matched:", file=sys.stderr)
        for p, s, _ in chosen:
            print(f"  {s / 1e6:9.1f} MB  {p}", file=sys.stderr)
        return 3

    if len(tokens) != 1:
        return fail(f"need exactly one tokens.txt under the include pattern, found {len(tokens)}")
    if not onnx:
        return fail("no .onnx file under the include pattern")
    if len(onnx) > 1:
        roles = {r: [f for f in onnx if r in base(f[0]).lower()] for r in ("encoder", "decoder", "joiner")}
        trio = len(onnx) == 3 and all(len(v) == 1 for v in roles.values())
        if not trio:
            return fail("several .onnx files match; narrow the include pattern to one CTC model "
                        "(or one encoder + decoder + joiner)")
    names = [base(p) for p, _, _ in chosen]
    if len(set(names)) != len(names):
        return fail("two chosen files have the same name in different folders")
    total = sum(s for _, s, _ in chosen)
    if total > float(max_mb) * 1e6:
        return fail(f"total {total / 1e6:.1f} MB is over the {max_mb} MB limit (set FORCE=1 to allow)")
    for p, s, sha in chosen:
        print(f"{p}\t{s}\t{sha}")
    return 0


def card_licence(path):
    text = open(path, encoding="utf-8", errors="replace").read()
    lines = text.splitlines()
    shown = 0
    body = 0
    if lines and lines[0].strip() == "---":
        for i, ln in enumerate(lines[1:], start=1):
            if ln.strip() == "---":
                body = i + 1
                break
            if ln.lower().startswith(("license", "license_name", "license_link")):
                print("  front matter: " + ln.strip())
                shown += 1
    for ln in lines[body:]:
        if re.search(r"licen[cs]", ln, re.IGNORECASE):
            print("  card text:    " + ln.strip()[:200])
            shown += 1
            if shown >= 8:
                break
    if shown == 0:
        print("  (the card names no licence: do not ship this model until the owner says what it is)")
    return 0


def main(argv):
    cmd, args = argv[1], argv[2:]
    return {
        "gh-asset": gh_asset, "hf-meta": hf_meta, "hf-files": hf_files,
        "hf-select": hf_select, "card-licence": card_licence,
    }[cmd](*args)


if __name__ == "__main__":
    sys.exit(main(sys.argv))
