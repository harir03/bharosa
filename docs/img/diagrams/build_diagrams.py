#!/usr/bin/env python3
"""Builds the two README diagrams (architecture, user flow) as self-contained HTML.

Each figure is a stack of flat planes seen from the front and above, drawn on near-black with
thin white line-work, small uppercase mono labels, boxes with small type tags, one orange
accent for the key path and dashed vertical lines joining the planes' corners.

Run:  python3 docs/img/diagrams/build_diagrams.py
Then check and export each HTML with the diagram-design skill's scripts (MIT, see
THIRD_PARTY_NOTICES.md): scripts/self_check.py and scripts/verify_geometry.py on the HTML,
scripts/export_svg.py for the SVG. The PNGs (1600 px wide) were drawn from the SVGs with
resvg and the Geist fonts, because the skill's PNG export needs a Playwright browser.
"""
from __future__ import annotations

from pathlib import Path

OUT = Path(__file__).resolve().parent

# ---------------------------------------------------------------- skin
PAPER = "#0a0a0c"          # page
FACE = "#121216"           # top face of a plane (opaque)
SIDE = "#0e0e11"           # thickness faces
INK = "#f2f2f2"
MUTED = "#b4b4ba"
SOFT = "#8a8a92"
LINE = "rgba(242,242,242,0.55)"   # plane outlines
TRACE = "rgba(242,242,242,0.28)"  # dashed corner lines
ACCENT = "#ff6a2b"
ACCENT_TINT = "rgba(255,106,43,0.10)"
SANS = "'Geist', 'Inter', system-ui, sans-serif"
MONO = "'Geist Mono', 'DejaVu Sans Mono', ui-monospace, monospace"

W = 1200
CX = W / 2
HB = 440          # half-width of a plane's back edge
SLOPE = 0.36      # half-width gained per pixel of depth
T = 8             # plane thickness


def f(v: float) -> str:
    r = round(v, 2)
    return str(int(r)) if r == int(r) else f"{r:g}"


def esc(s: str) -> str:
    return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")


def mono_w(text: str, size: float, track: float = 0.08) -> float:
    """Width of Geist Mono text: 0.6 em per glyph plus tracking."""
    return len(text) * size * (0.6 + track)


class Plane:
    def __init__(self, yb: float, h: float, label: str, lx: float = 96):
        self.yb, self.h, self.label, self.lx = yb, h, label, lx
        self.yf = yb + h
        self.hf = HB + SLOPE * h

    def hw(self, y: float) -> float:
        return HB + SLOPE * (y - self.yb)

    def contains(self, x: float, y: float) -> bool:
        return self.yb <= y <= self.yf and abs(x - CX) <= self.hw(y)

    def corners(self):
        return ((CX - HB, self.yb), (CX + HB, self.yb), (CX + self.hf, self.yf), (CX - self.hf, self.yf))

    def svg(self) -> str:
        bl, br, fr, fl = self.corners()
        pts = lambda ps: " ".join(f"{f(x)},{f(y)}" for x, y in ps)
        down = lambda p: (p[0], p[1] + T)
        out = [f'<g data-plane="{esc(self.label)}">']
        out.append(f'<polygon points="{pts([bl, fl, down(fl), down(bl)])}" fill="{SIDE}" stroke="{LINE}" stroke-width="0.8"/>')
        out.append(f'<polygon points="{pts([br, fr, down(fr), down(br)])}" fill="{SIDE}" stroke="{LINE}" stroke-width="0.8"/>')
        out.append(f'<polygon points="{pts([fl, fr, down(fr), down(fl)])}" fill="{SIDE}" stroke="{LINE}" stroke-width="0.8"/>')
        out.append(f'<polygon points="{pts([bl, br, fr, fl])}" fill="{FACE}" stroke="{LINE}" stroke-width="1"/>')
        out.append(text(CX - HB + self.lx, self.yb + 30, self.label, 12, MUTED, mono=True, anchor="start", track=0.16))
        out.append("</g>")
        return "\n".join(out)


def text(x, y, s, size, fill, mono=False, anchor="middle", weight=None, track=None):
    fam = MONO if mono else SANS
    attrs = f'x="{f(x)}" y="{f(y)}" fill="{fill}" font-size="{f(size)}" font-family="{fam}" text-anchor="{anchor}"'
    if weight:
        attrs += f' font-weight="{weight}"'
    if track:
        attrs += f' letter-spacing="{track}em"'
    return f"<text {attrs}>{esc(s)}</text>"


def node(x, y, w, h, name, subs=(), tag=None, focal=False, oval=False, you=False):
    """A box: opaque mask, styled box, tag chip, name, up to two sublabels."""
    rx = 20 if oval else 4
    stroke = ACCENT if focal else ("rgba(242,242,242,0.85)" if not you else MUTED)
    fill = ACCENT_TINT if focal else "rgba(242,242,242,0.03)"
    dash = ' stroke-dasharray="4,3"' if you else ""
    out = [f'<g data-node="{esc(name)}">',
           f'<rect x="{f(x)}" y="{f(y)}" width="{f(w)}" height="{f(h)}" rx="{rx}" fill="{PAPER}"/>',
           f'<rect x="{f(x)}" y="{f(y)}" width="{f(w)}" height="{f(h)}" rx="{rx}" fill="{fill}" stroke="{stroke}" stroke-width="{1.4 if focal else 1}"{dash}/>']
    lines = len(subs)
    name_y = y + (h / 2) + 5 - (8 * lines)
    if tag:
        tw = mono_w(tag, 10) + 10
        tx = x + (16 if oval else 8)
        ty = y + 8
        out.append(f'<rect x="{f(tx)}" y="{f(ty)}" width="{f(tw)}" height="14" rx="2" fill="none" stroke="{ACCENT if focal else "rgba(242,242,242,0.45)"}" stroke-width="0.8"/>')
        out.append(text(tx + tw / 2, ty + 10.8, tag, 10, ACCENT if focal else MUTED, mono=True, track=0.08))
        name_y = max(name_y, ty + 14 + 18)
    out.append(text(x + w / 2, name_y, name, 16, INK, weight=600))
    for i, s in enumerate(subs):
        out.append(text(x + w / 2, name_y + 18 + 16 * i, s, 12, MUTED, mono=True))
    out.append("</g>")
    return "\n".join(out)


def diamond(cx, cy, hw, hh, name, sub, focal=True):
    pts = f"{f(cx)},{f(cy - hh)} {f(cx + hw)},{f(cy)} {f(cx)},{f(cy + hh)} {f(cx - hw)},{f(cy)}"
    stroke = ACCENT if focal else INK
    fill = ACCENT_TINT if focal else "rgba(242,242,242,0.03)"
    return "\n".join([
        f'<g data-node="{esc(name)}">',
        f'<polygon points="{pts}" fill="{PAPER}"/>',
        f'<polygon points="{pts}" fill="{fill}" stroke="{stroke}" stroke-width="1.4"/>',
        text(cx, cy - 2, name, 16, INK, weight=600),
        text(cx, cy + 17, sub, 12, ACCENT if focal else MUTED, mono=True),
        "</g>"])


def path_d(points, r=8):
    """Orthogonal polyline with rounded r=8 elbows (quadratic corners)."""
    d = [f"M {f(points[0][0])},{f(points[0][1])}"]
    for i in range(1, len(points) - 1):
        (x0, y0), (x1, y1), (x2, y2) = points[i - 1], points[i], points[i + 1]
        def toward(ax, ay, bx, by, dist):
            if ax == bx:
                return ax, ay + (dist if by > ay else -dist)
            return ax + (dist if bx > ax else -dist), ay
        px, py = toward(x1, y1, x0, y0, r)
        qx, qy = toward(x1, y1, x2, y2, r)
        d.append(f"L {f(px)},{f(py)} Q {f(x1)},{f(y1)} {f(qx)},{f(qy)}")
    d.append(f"L {f(points[-1][0])},{f(points[-1][1])}")
    return " ".join(d)


def arrow(points, accent=False, dashed=False, both=False):
    color = ACCENT if accent else MUTED
    mk = "arrow-accent" if accent else "arrow"
    extra = ' stroke-dasharray="5,4"' if dashed else ""
    start = f' marker-start="url(#{mk}-start)"' if both else ""
    if len(points) == 2 and (points[0][0] == points[1][0] or points[0][1] == points[1][1]):
        (x1, y1), (x2, y2) = points
        return (f'<line x1="{f(x1)}" y1="{f(y1)}" x2="{f(x2)}" y2="{f(y2)}" stroke="{color}" '
                f'stroke-width="{1.4 if accent else 1.1}"{extra}{start} marker-end="url(#{mk})"/>')
    return (f'<path d="{path_d(points)}" fill="none" stroke="{color}" stroke-width="{1.4 if accent else 1.1}"'
            f'{extra}{start} marker-end="url(#{mk})"/>')


def label(cx, cy, s, planes, accent=False):
    """Arrow label on an opaque mask that matches what is under it (plane face or page)."""
    w = mono_w(s, 11) + 10
    bg = FACE if any(p.contains(cx, cy) for p in planes) else PAPER
    return "\n".join([
        f'<rect x="{f(cx - w / 2)}" y="{f(cy - 7)}" width="{f(w)}" height="14" rx="2" fill="{bg}"/>',
        text(cx, cy + 4, s, 11, ACCENT if accent else MUTED, mono=True, track=0.08)])


def traces(planes):
    """Dashed vertical lines from each plane's corners down to the next plane."""
    out = []
    for a, b in zip(planes, planes[1:]):
        for x in (CX - HB, CX + HB):
            out.append(f'<line x1="{f(x)}" y1="{f(a.yb)}" x2="{f(x)}" y2="{f(b.yb)}" stroke="{TRACE}" stroke-width="0.8" stroke-dasharray="4,3" data-role="trace"/>')
        for x in (CX - a.hf, CX + a.hf):
            out.append(f'<line x1="{f(x)}" y1="{f(a.yf + T)}" x2="{f(x)}" y2="{f(b.yf)}" stroke="{TRACE}" stroke-width="0.8" stroke-dasharray="4,3" data-role="trace"/>')
    return "\n".join(out)


def legend(y, items):
    """Horizontal legend strip under the figure. items: (kind, text)."""
    out = [f'<line x1="60" y1="{f(y - 22)}" x2="{W - 60}" y2="{f(y - 22)}" stroke="rgba(242,242,242,0.14)" stroke-width="0.8"/>',
           text(60, y + 4, "LEGEND", 10, SOFT, mono=True, anchor="start", track=0.16)]
    x = 150
    for kind, s in items:
        if kind == "line":
            out.append(f'<line x1="{x}" y1="{y}" x2="{x + 34}" y2="{y}" stroke="{MUTED}" stroke-width="1.1" marker-end="url(#arrow)"/>')
        elif kind == "dash":
            out.append(f'<line x1="{x}" y1="{y}" x2="{x + 34}" y2="{y}" stroke="{MUTED}" stroke-width="1.1" stroke-dasharray="5,4" marker-end="url(#arrow)"/>')
        elif kind == "accent":
            out.append(f'<line x1="{x}" y1="{y}" x2="{x + 34}" y2="{y}" stroke="{ACCENT}" stroke-width="1.4" marker-end="url(#arrow-accent)"/>')
        elif kind == "tag":
            out.append(f'<rect x="{x}" y="{y - 7}" width="34" height="14" rx="2" fill="none" stroke="rgba(242,242,242,0.45)" stroke-width="0.8"/>')
            out.append(text(x + 17, y + 3.5, "TAG", 9, MUTED, mono=True, track=0.08))
        elif kind == "you":
            out.append(f'<rect x="{x}" y="{y - 7}" width="34" height="14" rx="2" fill="none" stroke="{MUTED}" stroke-width="1" stroke-dasharray="4,3"/>')
        elif kind == "oval":
            out.append(f'<rect x="{x}" y="{y - 7}" width="34" height="14" rx="7" fill="none" stroke="rgba(242,242,242,0.85)" stroke-width="1"/>')
        elif kind == "diamond":
            out.append(f'<polygon points="{x + 17},{y - 8} {x + 34},{y} {x + 17},{y + 8} {x},{y}" fill="none" stroke="{ACCENT}" stroke-width="1.2"/>')
        out.append(text(x + 44, y + 4, s, 11, MUTED, mono=True, anchor="start", track=0.06))
        x += 44 + mono_w(s, 11, 0.06) + 34
    return "\n".join(out)


def defs():
    m = []
    for mid, col in (("arrow", MUTED), ("arrow-accent", ACCENT)):
        m.append(f'<marker id="{mid}" markerWidth="8" markerHeight="6" refX="7" refY="3" orient="auto"><polygon points="0 0, 8 3, 0 6" fill="{col}"/></marker>')
        m.append(f'<marker id="{mid}-start" markerWidth="8" markerHeight="6" refX="1" refY="3" orient="auto"><polygon points="8 0, 0 3, 8 6" fill="{col}"/></marker>')
    return "<defs>\n" + "\n".join(m) + "\n</defs>"


def page(slug, title, eyebrow, desc, h, body):
    return f"""<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <title>{esc(title)}</title>
  <link href="https://fonts.googleapis.com/css2?family=Instrument+Serif:ital@0;1&family=Geist:wght@400;500;600&family=Geist+Mono:wght@400;500;600&display=swap" rel="stylesheet">
  <style>
    *, *::before, *::after {{ box-sizing: border-box; margin: 0; padding: 0; }}
    :root {{
      --color-paper:   {PAPER};
      --color-ink:     {INK};
      --color-muted:   {MUTED};
      --color-accent:  {ACCENT};
      --font-sans:     'Geist', system-ui, sans-serif;
      --font-serif:    'Instrument Serif', serif;
      --font-mono:     'Geist Mono', ui-monospace, monospace;
    }}
    body {{
      font-family: var(--font-sans);
      background: var(--color-paper);
      color: var(--color-ink);
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 3rem 2rem;
    }}
    .frame {{ max-width: {W + 40}px; width: 100%; }}
    .diagram-container {{ width: 100%; overflow-x: auto; }}
    .eyebrow {{
      font-family: var(--font-mono);
      font-size: 0.66rem;
      font-weight: 500;
      letter-spacing: 0.18em;
      text-transform: uppercase;
      color: var(--color-muted);
      margin-bottom: 0.5rem;
    }}
    h1 {{
      font-family: var(--font-serif);
      font-size: clamp(1.5rem, 2.4vw + 0.75rem, 2rem);
      font-weight: 400;
      letter-spacing: -0.02em;
      line-height: 1.15;
      color: var(--color-ink);
      margin-bottom: 1.5rem;
    }}
    svg {{ width: 100%; min-width: {W}px; display: block; }}
    @media print {{
      .diagram-container {{ overflow-x: visible; }}
      svg {{ min-width: 0; }}
    }}
  </style>
</head>
<body>
  <div class="frame">
    <p class="eyebrow">{esc(eyebrow)}</p>
    <h1>{esc(title)}</h1>
    <div class="diagram-container">
      <svg viewBox="0 0 {W} {h}" xmlns="http://www.w3.org/2000/svg" role="img" aria-labelledby="{slug}-title {slug}-desc">
        <title id="{slug}-title">{esc(title)}</title>
        <desc id="{slug}-desc">{esc(desc)}</desc>
        {defs()}
        <rect width="100%" height="100%" fill="{PAPER}"/>
{body}
      </svg>
    </div>
  </div>
</body>
</html>
"""


# ---------------------------------------------------------------- architecture
def architecture() -> str:
    web = Plane(64, 300, "01 · WEBSITE · VERCEL PROJECT BHAROSA-SITE")
    app = Plane(444, 300, "02 · PHONE APP · BHAROSA")
    droid = Plane(824, 300, "03 · ANDROID · THE PHONE")
    planes = [web, app, droid]
    A, D = app.yb, droid.yb            # rows are placed relative to their plane
    gap1 = (web.yf + T + app.yb) / 2   # middle of the gap between planes
    gap2 = (app.yf + T + droid.yb) / 2
    b = [text(60, 36, "BHAROSA · ARCHITECTURE", 11, SOFT, mono=True, anchor="start", track=0.16),
         text(W - 60, 36, "MAIN · 20 DEC 2026", 11, SOFT, mono=True, anchor="end", track=0.16),
         traces(planes)]
    b += [p.svg() for p in planes]

    # notes on the planes (flat text, before arrows and boxes, clear of every connector)
    for i, s in enumerate(("· /API/AI ASKS OPENROUTER FIRST WHEN ITS KEY IS SET,",
                           "THEN GEMINI: SEVERAL KEYS × SEVERAL MODELS",
                           "· A BUSY OR SLOW ONE HANDS OVER TO THE NEXT",
                           "· KEYS STAY ON VERCEL, NEVER IN THE APK")):
        b.append(text(644 if s.startswith("·") else 660, 270 + 20 * i, s, 11, SOFT, mono=True, anchor="start", track=0.06))
    for i, s in enumerate(("· BHAROSA NEVER PRESSES PAY, SEND, DELETE OR CALL · IT STOPS ON OTP, PASSWORD, BANK AND LOCK SCREENS",
                           "· MESSAGES ARE ONLY PREPARED: THE PERSON PRESSES SEND")):
        b.append(text(CX - HB + 36, D + 210 + 20 * i, s, 11, SOFT, mono=True, anchor="start", track=0.06))

    def side(x, y, s, accent=False, left=False):
        dx = 8 + mono_w(s, 11) / 2 + 5
        return label(x - dx if left else x + dx, y, s, planes, accent=accent)

    r1, r2, rd = A + 56, A + 204, D + 76   # row tops
    # ---- arrows (before boxes)
    a = []
    a.append(arrow([(700, 192), (800, 192)], accent=True, both=True))       # /api/ai <-> models
    a.append(label(750, 178, "ASK · ANSWER", planes, accent=True))
    a.append(arrow([(300, 234), (300, A)], dashed=True))                    # site -> app (APK)
    a.append(side(300, gap1, "APK · QR"))
    a.append(arrow([(600, r1), (600, 234)], accent=True, both=True))        # brain <-> /api/ai
    a.append(side(600, gap1, "CLOUD AI ON", accent=True))
    a.append(arrow([(410, r1 + 42), (480, r1 + 42)]))
    a.append(label(445, r1 + 28, "TEXT", planes))
    a.append(arrow([(720, r1 + 42), (790, r1 + 42)]))
    a.append(label(755, r1 + 28, "PICK", planes))
    a.append(arrow([(850, r1 + 84), (850, r1 + 116), (640, r1 + 116), (640, r2)]))
    a.append(label(760, r1 + 102, "ON YES", planes))
    a.append(arrow([(420, r2 + 42), (350, r2 + 42)]))
    a.append(label(385, r2 + 28, "SAY", planes))
    a.append(arrow([(720, r2 + 42), (820, r2 + 42)]))
    a.append(label(770, r2 + 28, "SCAM / AI", planes))
    a.append(arrow([(235, r2 + 84), (235, rd)]))                            # voice out -> speech services
    a.append(side(235, gap2, "BACKUP"))
    a.append(arrow([(520, r2 + 84), (520, rd)]))
    a.append(side(520, gap2, "OPEN"))
    a.append(arrow([(680, r2 + 84), (680, rd)]))
    a.append(side(680, gap2, "TAP"))
    a.append(arrow([(860, r2 + 84), (860, gap2 - 10), (790, gap2 - 10), (790, rd)]))
    a.append(side(790, D + 36, "YOU PRESS SEND"))
    a.append(arrow([(980, rd), (980, r2 + 84)]))
    a.append(side(980, gap2, "REPLY"))
    b += a

    # ---- boxes
    b.append(node(160, 150, 280, 84, "bharosa-site", ("film · QR · download", "/bharosa.apk"), tag="WEB"))
    b.append(node(500, 150, 200, 84, "/api/ai", ("cloud AI endpoint", "keys on Vercel"), tag="API", focal=True))
    b.append(node(800, 150, 240, 84, "Cloud models", ("1 · OpenRouter", "2 · Gemini"), tag="EXT"))

    b.append(node(170, r1, 240, 84, "Voice in", ("on-phone speech", "or phone's service"), tag="EAR"))
    b.append(node(480, r1, 240, 84, "Brain", ("Gemma on the phone", "→ cloud AI → keywords"), tag="AI"))
    b.append(node(790, r1, 240, 84, "Recipes", ("tested fixes only", "asks first · no wins"), tag="FIX"))
    b.append(node(120, r2, 230, 84, "Voice out", ("offline voices in APK", "phone TTS as backup"), tag="VOICE"))
    b.append(node(420, r2, 300, 84, "Actions + overlays", ("accessibility · intents", "pointer · bar · tour · sheets"), tag="DO"))
    b.append(node(820, r2, 260, 84, "Trusted people", ("prepares WhatsApp / SMS", "reply shown over the app"), tag="ASK"))

    b.append(node(170, rd, 230, 84, "Speech services", ("speech-to-text · TTS",), tag="SYS"))
    b.append(node(440, rd, 170, 84, "Settings", ("Wi-Fi · sound · …",), tag="SYS"))
    b.append(node(650, rd, 180, 84, "Other apps", ("WhatsApp · SMS · …",), tag="APP"))
    b.append(node(870, rd, 170, 84, "Notifications", ("replies arrive",), tag="SYS"))

    ly = droid.yf + T + 52
    b.append(legend(ly, [("line", "CALL / DATA"), ("dash", "DOWNLOAD"),
                         ("accent", "CLOUD AI PATH · ONLY WITH THE SWITCH ON"), ("tag", "KIND OF PART")]))
    desc = ("Three stacked planes: the website on Vercel with the cloud AI endpoint, the Bharosa phone app "
            "with voice, brain, recipes, actions and trusted people, and Android underneath.")
    return page("architecture", "How Bharosa fits together", "Architecture · layered planes", desc, ly + 34, "\n".join(b))


# ---------------------------------------------------------------- user flow
def user_flow() -> str:
    fix = Plane(64, 330, "A · FIX SOMETHING ON THE PHONE")
    scam = Plane(484, 330, "B · IS THIS A SCAM, OR MADE BY AI?")
    planes = [fix, scam]
    b = [text(60, 36, "BHAROSA · USER FLOW", 11, SOFT, mono=True, anchor="start", track=0.16),
         text(W - 60, 36, "WHAT ONE REQUEST LOOKS LIKE", 11, SOFT, mono=True, anchor="end", track=0.16),
         traces(planes)]
    b += [p.svg() for p in planes]

    a = []
    a.append(arrow([(330, 182), (390, 182)]))
    a.append(arrow([(630, 182), (670, 182)]))
    a.append(arrow([(850, 182), (910, 182)]))
    a.append(label(880, 168, "NO", planes))
    a.append(arrow([(760, 238), (760, 290)], accent=True))
    a.append(label(760 + 8 + mono_w("YES", 11) / 2 + 5, 264, "YES", planes, accent=True))
    a.append(arrow([(660, 332), (600, 332)]))
    a.append(arrow([(400, 332), (340, 332)]))
    # branch to plane B
    a.append(arrow([(170, 182), (130, 182), (130, 602), (170, 602)]))
    a.append(label(130 + 8 + mono_w("SCAM / AI?", 11) / 2 + 5, 452, "SCAM / AI?", planes))
    a.append(arrow([(410, 602), (480, 602)]))
    a.append(arrow([(720, 602), (790, 602)]))
    a.append(label(755, 588, "ASK", planes))
    a.append(arrow([(915, 644), (915, 710)]))
    a.append(arrow([(790, 752), (720, 752)]))
    a.append(label(755, 738, "REPLY", planes))
    b += a

    b.append(node(170, 140, 160, 84, "You speak", ("“calls don't ring”",), tag="YOU", oval=True, you=True))
    b.append(node(390, 140, 240, 84, "Bharosa hears", ("finds the cause", "says what it found"), tag="HEAR"))
    b.append(diamond(760, 182, 90, 56, "Ask first", "yes or no?"))
    b.append(node(910, 140, 140, 84, "Stop", ("no always wins", "nothing changes"), oval=True))
    b.append(node(660, 290, 200, 84, "Fix it", ("tested recipe only", "setting · intent · tap"), tag="FIX"))
    b.append(node(400, 290, 200, 84, "Check it held", ("reads it again", "says if it didn't"), tag="CHECK"))
    b.append(node(150, 290, 190, 84, "Says the result", ("in your language", "Undo for 30 min"), oval=True))

    for i, n in enumerate(("· THE SCAM CHECK NEVER USES", "  THE CLOUD AI", "· NOTHING GOES TO YOUR PERSON", "  UNTIL YOU PRESS SEND")):
        b.append(text(CX - HB + 36 if n.startswith("·") else CX - HB + 50, 720 + 20 * i, n.strip(), 11, SOFT, mono=True, anchor="start", track=0.06))
    b.append(node(170, 560, 240, 84, "Reads the screen", ("message, photo, video", "mic or side key"), tag="READ"))
    b.append(node(480, 560, 240, 84, "Verdict sheet", ("scam? made by AI?", "said in plain words"), tag="SHEET"))
    b.append(node(790, 560, 250, 84, "Ask a trusted person", ("prepares WhatsApp / SMS", "screen picture, codes hidden"), tag="ASK"))
    b.append(node(790, 710, 250, 84, "You press Send", ("Bharosa never sends", "it only prepares"), tag="YOU", you=True))
    b.append(node(470, 710, 250, 84, "Their reply", ("shows over the app", "and is read aloud"), oval=True))

    b.append(legend(866, [("oval", "START / END"), ("tag", "STEP"), ("diamond", "DECISION"),
                          ("you", "WHAT THE PERSON DOES"), ("accent", "ONLY AFTER A YES")]))
    desc = ("Two planes: fixing something (speak, Bharosa says what it found, asks first, fixes, checks, "
            "speaks the result with Undo) and checking a scam or AI picture with a trusted person.")
    return page("user-flow", "What happens when you ask Bharosa", "User flow · flowchart on planes", desc, 900, "\n".join(b))


if __name__ == "__main__":
    (OUT / "architecture.html").write_text(architecture(), encoding="utf-8")
    (OUT / "user-flow.html").write_text(user_flow(), encoding="utf-8")
    print("wrote", OUT / "architecture.html", OUT / "user-flow.html")
