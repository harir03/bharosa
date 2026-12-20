import { useEffect, useRef, type ReactNode } from "react"
import gsap from "gsap"

/* Line drawings for the remake, all drawn in code so nothing is borrowed.
   Isometric helpers: x runs down-right, y runs down-left, z runs up. */

const C = 0.866
export function P(x: number, y: number, z = 0): [number, number] {
  return [(x - y) * C, (x + y) * 0.5 - z]
}
const pt = (p: [number, number]) => `${p[0].toFixed(1)} ${p[1].toFixed(1)}`
export function poly(...ps: [number, number][]) {
  return `M${ps.map(pt).join("L")}Z`
}
export function line(...ps: [number, number][]) {
  return `M${ps.map(pt).join("L")}`
}

export function Defs() {
  return (
    <defs>
      <pattern id="rk-hatch" width="5" height="5" patternUnits="userSpaceOnUse" patternTransform="rotate(45)">
        <line x1="0" y1="0" x2="0" y2="5" stroke="#121211" strokeWidth="0.8" />
      </pattern>
      <pattern id="rk-hatch-fine" width="3.5" height="3.5" patternUnits="userSpaceOnUse" patternTransform="rotate(-30)">
        <line x1="0" y1="0" x2="0" y2="3.5" stroke="#121211" strokeWidth="0.5" />
      </pattern>
      <pattern id="rk-dots" width="6" height="6" patternUnits="userSpaceOnUse">
        <circle cx="1" cy="1" r="0.7" fill="#121211" opacity="0.5" />
      </pattern>
    </defs>
  )
}

/* ---------- The phone, facing the viewer, with its depth showing behind ---------- */

export type ScreenKind = "fix" | "ask" | "family" | "recipes"

const WAVE = [6, 12, 20, 9, 26, 14, 22, 8, 16, 10, 5]

function Screen({ kind, live = false }: { kind: ScreenKind; live?: boolean }) {
  // Drawn in the phone's own flat coordinates: 170 wide, 340 tall.
  // Bubbles are light, with their words in a light black (Hari, 21 Dec); a blue edge marks what the elder said.
  const bubble = (x: number, y: number, w: number, h: number, blue = false) => (
    <rect x={x} y={y} width={w} height={h} rx={7} fill={blue ? "#e4eafb" : "none"} stroke={blue ? "var(--blue)" : "var(--ink)"} strokeWidth={blue ? 0.9 : 1.1} vectorEffect="non-scaling-stroke" />
  )
  const LB = "#3d3b37"
  const T = ({ x, y, children, fill = "#121211", size = 7.5, weight = 500, anchor }: { x: number; y: number; children: ReactNode; fill?: string; size?: number; weight?: number; anchor?: "end" | "middle" }) => (
    <text x={x} y={y} style={{ fontFamily: "Inter Variable, sans-serif", fontSize: size, fontWeight: weight, letterSpacing: 0, fill }} textAnchor={anchor}>
      {children}
    </text>
  )
  // In the live hero the fix plays out in a loop (see IsoPhone); still copies show the question.
  const hide = live ? { opacity: 0 } : undefined
  const tick = (cls: string, style?: { opacity: number }) => (
    <g className={cls} style={style}>
      <circle cx={4} cy={-2.5} r={4} className="ln" />
      <path d="M2 -2.5l1.4 1.4 2.6-2.8" className="ln" />
    </g>
  )
  return (
    <g>
      {/* status bar and app bar */}
      <T x={20} y={34} size={6.5}>8:02</T>
      <rect x={66} y={26} width={38} height={9} rx={4.5} className="fink" />
      <circle cx={27} cy={52} r={7} className="fblue" />
      <path d="M23.5 52l2.5 2.5 4.5-5" stroke="#fff" strokeWidth="1.3" fill="none" />
      <T x={39} y={50} size={7} weight={650}>Bharosa</T>
      <T x={39} y={58} size={5.5} fill="#8b877e">Fix my phone</T>
      <line x1={14} x2={156} y1={68} y2={68} className="ln2" />

      {kind === "fix" && (
        <g>
          {live && (
            <g className="ph-listen">
              <T x={85} y={118} size={10} weight={650} anchor="middle">Listening…</T>
              {WAVE.map((h, i) => (
                <rect key={i} className="ph-bar" x={36 + i * 9} y={150 - h / 2} width={4} height={h} rx={2} fill="var(--blue)" />
              ))}
            </g>
          )}
          <g className="ph-heard" style={hide}>
            {bubble(48, 78, 108, 32, true)}
            <T x={56} y={90} size={5} fill="var(--blue)">YOU SAID</T>
            <T x={56} y={102} size={6.6} fill={LB} weight={600}>My WhatsApp messages</T>
            <T x={20} y={128} size={5} fill="#8b877e">READING THE PHONE</T>
          </g>
          {["Airplane mode: off", "Do Not Disturb: off", "WhatsApp notifications: off"].map((t, i) => (
            <g key={i} transform={`translate(20 ${140 + i * 15})`}>
             <g className={`ph-check ph-check-${i}`} style={hide}>
              {i < 2 ? (
                tick("")
              ) : (
                <>
                  <g className="ph-x">
                    <circle cx={4} cy={-2.5} r={4} className="fblue" />
                    <path d="M2.4 -4.1l3.2 3.2M5.6 -4.1l-3.2 3.2" stroke="#fff" strokeWidth="1" />
                  </g>
                  {live && tick("ph-ok", { opacity: 0 })}
                </>
              )}
              <T x={13} y={0} size={6.4} weight={i < 2 ? 400 : 650}>{t}</T>
             </g>
            </g>
          ))}
          <g className="ph-ask" style={hide}>
            <rect x={14} y={190} width={142} height={64} rx={8} className="ln fpaper" />
            <T x={22} y={205} size={6.4} fill={LB} weight={600}>Notifications are off.</T>
            <T x={22} y={215} size={6.4} fill={LB} weight={600}>Shall I turn them on?</T>
            <g className="ph-yes">
              <rect x={22} y={225} width={60} height={20} rx={4} className="fblue" />
              <T x={52} y={238} size={6.6} fill="#fff" weight={650} anchor="middle">Yes</T>
            </g>
            <rect x={88} y={225} width={60} height={20} rx={4} className="ln" />
            <T x={118} y={238} size={6.6} weight={600} anchor="middle">No</T>
          </g>
          {live && (
            <g className="ph-done" style={{ opacity: 0 }}>
              <rect x={14} y={190} width={142} height={64} rx={8} fill="#e4eafb" stroke="var(--blue)" strokeWidth={0.9} vectorEffect="non-scaling-stroke" />
              <circle cx={30} cy={210} r={7} className="fblue" />
              <path d="M26.5 210l2.5 2.5 4.5-5" stroke="#fff" strokeWidth="1.4" fill="none" />
              <T x={42} y={208} size={6.6} fill={LB} weight={650}>Done. Notifications are on.</T>
              <T x={42} y={218} size={5.6} fill={LB}>I checked that the fix held.</T>
              <T x={22} y={240} size={5.6} fill="#8b877e">Undo is one tap away.</T>
            </g>
          )}
        </g>
      )}
      {kind === "ask" && (
        <g>
          <T x={20} y={100} size={13} weight={650}>What's wrong</T>
          <T x={20} y={116} size={13} weight={650}>with the phone?</T>
          <T x={20} y={134} size={6} fill="#8b877e">Say it in your own language</T>
          {WAVE.map((h, i) => (
            <rect key={i} x={36 + i * 9} y={180 - h / 2} width={4} height={h} rx={2} className="fblue" />
          ))}
        </g>
      )}
      {kind === "family" && (
        <g>
          <T x={20} y={88} size={5} fill="#8b877e">FAMILY</T>
          {bubble(14, 96, 116, 30)}
          <T x={22} y={108} size={6.4} fill={LB}>Ravi, my messages are</T>
          <T x={22} y={118} size={6.4} fill={LB}>back. Bharosa fixed it.</T>
          {bubble(56, 136, 100, 22, true)}
          <T x={64} y={150} size={6.4} fill={LB} weight={600}>Amma, you fixed it?</T>
          {bubble(14, 168, 120, 30)}
          <T x={22} y={180} size={6.4} fill={LB}>It asked me first.</T>
          <T x={22} y={190} size={6.4} fill={LB}>Then it did it.</T>
        </g>
      )}
      {kind === "recipes" && (
        <g>
          <T x={20} y={88} size={5} fill="#8b877e">TESTED RECIPES</T>
          {["Calls not ringing", "Messages stopped", "Messages come late", "No internet", "Phone full", "Text too small", "Medicine alarm"].map((t, i) => (
            <g key={t} transform={`translate(14 ${96 + i * 21})`}>
              <rect width={142} height={16} rx={3} className="ln" />
              <T x={8} y={10.5} size={6.2}>{t}</T>
              <rect x={124} y={4} width={12} height={8} rx={1.5} className="fblue" />
            </g>
          ))}
        </g>
      )}

      {/* mic */}
      <circle className="ph-ring" cx={85} cy={290} r={17} fill="none" stroke="var(--blue)" strokeWidth="1" opacity={0} />
      <circle cx={85} cy={290} r={17} className="fblue" />
      <rect x={81.5} y={280} width={7} height={12} rx={3.5} fill="#fff" />
      <path d="M78.5 289a6.5 6.5 0 0 0 13 0M85 295.5v4" stroke="#fff" strokeWidth="1.3" fill="none" />
      <T x={85} y={322} size={5.4} fill="#8b877e" anchor="middle">Say what's wrong</T>
    </g>
  )
}

/** Plays the fix on the hero phone in a loop and lets the phone float. Returns a cleanup. */
function playPhone(svg: SVGSVGElement) {
  const q = (sel: string) => svg.querySelectorAll(sel)
  const ctx = gsap.context(() => {
    gsap.to(svg.querySelector(".ph-body"), { y: -10, rotation: -0.8, svgOrigin: "320 260", duration: 2.6, ease: "sine.inOut", yoyo: true, repeat: -1 })
    gsap.to(svg.querySelector(".ph-shadow"), { scaleX: 0.9, opacity: 0.35, svgOrigin: "340 452", duration: 2.6, ease: "sine.inOut", yoyo: true, repeat: -1 })
    const bars = q(".ph-bar")
    const tl = gsap.timeline({ repeat: -1, repeatDelay: 0.4, defaults: { ease: "power2.out" } })
    tl.set([q(".ph-heard"), q(".ph-check"), q(".ph-ask"), q(".ph-done"), q(".ph-ok")], { opacity: 0, y: 0 })
      .set([q(".ph-listen"), q(".ph-x")], { opacity: 1 })
      // 1. listening
      .fromTo(q(".ph-ring"), { opacity: 0.8, scale: 1, transformOrigin: "50% 50%" }, { opacity: 0, scale: 1.9, duration: 1, repeat: 1, ease: "power1.out" }, 0)
      .fromTo(bars, { scaleY: 0.3, transformOrigin: "50% 50%" }, { scaleY: 1, duration: 0.22, stagger: { each: 0.05, yoyo: true, repeat: 3 }, ease: "sine.inOut" }, 0)
      // 2. what it heard, then reading the phone
      .to(q(".ph-listen"), { opacity: 0, duration: 0.3 }, 1.9)
      .fromTo(q(".ph-heard"), { opacity: 0, y: 8 }, { opacity: 1, y: 0, duration: 0.45 }, 2.0)
      .fromTo(q(".ph-check"), { opacity: 0, x: -6 }, { opacity: 1, x: 0, duration: 0.35, stagger: 0.5 }, 2.6)
      // 3. the question, and a spoken yes
      .fromTo(q(".ph-ask"), { opacity: 0, y: 10 }, { opacity: 1, y: 0, duration: 0.5 }, 4.3)
      .fromTo(q(".ph-ring"), { opacity: 0.8, scale: 1, transformOrigin: "50% 50%" }, { opacity: 0, scale: 1.9, duration: 0.9 }, 5.4)
      .to(q(".ph-yes"), { scale: 0.9, transformOrigin: "50% 50%", duration: 0.14, yoyo: true, repeat: 1, ease: "power1.inOut" }, 5.8)
      // 4. fixed and checked
      .to(q(".ph-ask"), { opacity: 0, duration: 0.25 }, 6.3)
      .fromTo(q(".ph-done"), { opacity: 0, y: 8 }, { opacity: 1, y: 0, duration: 0.45 }, 6.35)
      .to(q(".ph-x"), { opacity: 0, duration: 0.2 }, 6.5)
      .to(q(".ph-ok"), { opacity: 1, duration: 0.3 }, 6.55)
      // hold, then clear for the next round
      .to([q(".ph-heard"), q(".ph-check"), q(".ph-done")], { opacity: 0, duration: 0.4 }, 9.4)
      .to(q(".ph-listen"), { opacity: 1, duration: 0.3 }, 9.8)
  }, svg)
  return () => ctx.revert()
}

export function IsoPhone({ kind = "fix", sun = true, className, dims = true, live = false, guides = false }: { kind?: ScreenKind; sun?: boolean; className?: string; dims?: boolean; live?: boolean; guides?: boolean }) {
  const W = 170
  const H = 340
  const ox = 236
  const oy = 84
  const d: [number, number] = [11, 9] // depth: the back of the phone shows behind, down and right
  const ref = useRef<SVGSVGElement>(null)
  useEffect(() => {
    if (!live || !ref.current) return
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return
    // Start once the loading sheet has gone and the hero has drawn itself, so the drawing is seen first.
    let stop = () => {}
    let id = 0
    const go = () => { id = window.setTimeout(() => { if (ref.current) stop = playPhone(ref.current) }, 1800) }
    if ((window as unknown as { __rkStarted?: boolean }).__rkStarted) go()
    else window.addEventListener("rk:start", go, { once: true })
    return () => { window.removeEventListener("rk:start", go); window.clearTimeout(id); stop() }
  }, [live])
  const tl: [number, number] = [ox, oy], tr: [number, number] = [ox + W, oy], br: [number, number] = [ox + W, oy + H], bl: [number, number] = [ox, oy + H]
  const r = 22
  const face = `M${ox + r} ${oy}H${ox + W - r}A${r} ${r} 0 0 1 ${ox + W} ${oy + r}V${oy + H - r}A${r} ${r} 0 0 1 ${ox + W - r} ${oy + H}H${ox + r}A${r} ${r} 0 0 1 ${ox} ${oy + H - r}V${oy + r}A${r} ${r} 0 0 1 ${ox + r} ${oy}Z`
  const backFace = `M${ox + r + d[0]} ${oy + d[1]}H${ox + W - r + d[0]}A${r} ${r} 0 0 1 ${ox + W + d[0]} ${oy + r + d[1]}V${oy + H - r + d[1]}A${r} ${r} 0 0 1 ${ox + W - r + d[0]} ${oy + H + d[1]}H${ox + r + d[0]}A${r} ${r} 0 0 1 ${ox + d[0]} ${oy + H - r + d[1]}`
  const ground = oy + H + 30
  return (
    <svg ref={ref} viewBox="0 0 640 560" className={`rk-art ${className ?? ""}`} role="img" aria-label="A line drawing of a phone running Bharosa, facing you, in front of a blue circle">
      <Defs />
      {sun && <circle className="fblue rk-sun" cx={455} cy={170} r={118} />}
      {/* construction lines */}
      <g className="rk-draw">
        <path className="dim dash" d={`M40 ${ground}H620`} />
        <path className="dim dash" d={`M${tl[0]} 20V540`} />
        <path className="dim dash" d={line([ox - 200, oy - 115], [ox + 320, oy + 185])} />
        <circle className="dim dash" cx={455} cy={170} r={150} />
      </g>
      {/* ground shadow */}
      <ellipse className="ph-shadow" cx={ox + W / 2 + 14} cy={ground - 6} rx={128} ry={13} fill="url(#rk-hatch-fine)" opacity={0.55} />
      <g className="ph-body">
        {/* thin blue guide lines from the panel's corners in to the phone's corners (Hari, 21 Dec); the panel clips them */}
        {guides && (
          <g className="rk-draw ph-guides">
            {([[tl, [-60, -170]], [tr, [700, -170]], [br, [700, 760]], [bl, [-60, 760]]] as [[number, number], [number, number]][]).map(([c, far], i) => {
              const end: [number, number] = [c[0] + (far[0] - c[0]) * 3, c[1] + (far[1] - c[1]) * 3]
              return (
                <g key={i}>
                  <path className="ln blue" style={{ strokeWidth: 0.8, opacity: 0.85 }} d={line(c, end)} />
                  <path className="ln blue" style={{ strokeWidth: 0.6, opacity: 0.45 }} d={line([c[0] + d[0], c[1] + d[1]], [end[0] + d[0] * 3, end[1] + d[1] * 3])} />
                  <circle cx={c[0]} cy={c[1]} r={2.4} className="fblue" />
                </g>
              )
            })}
          </g>
        )}
        {/* depth: the back edge, hatched, then the face on top */}
        <path d={backFace} className="hatch" />
        <g className="rk-draw">
          <path className="ln" d={backFace} />
          <path className="ln" d={line([tr[0] + d[0], oy + 96], [tr[0] + d[0], oy + 140])} />
          <path className="ln" d={line([br[0] - r + 4, br[1] - 2], [br[0] - r + 4 + d[0], br[1] - 2 + d[1]])} />
          <path className="ln" d={line([bl[0] + r - 4, bl[1] - 2], [bl[0] + r - 4 + d[0], bl[1] - 2 + d[1]])} />
          <path className="ln" d={line([tr[0] - 2, tr[1] + r - 4], [tr[0] - 2 + d[0], tr[1] + r - 4 + d[1]])} />
          {/* face */}
          <path className="ln fpaper" d={face} />
        </g>
        <g transform={`translate(${ox} ${oy})`}>
          <rect x={6} y={6} width={W - 12} height={H - 12} rx={16} className="ln2" />
          <Screen kind={kind} live={live} />
        </g>
      </g>
      {dims && (
        <g className="rk-draw">
          <path className="dim" d={line([tr[0] + d[0] + 24, tr[1]], [br[0] + d[0] + 24, br[1]])} />
          <path className="dim" d={line([tr[0] + d[0] + 18, tr[1]], [tr[0] + d[0] + 30, tr[1]])} />
          <path className="dim" d={line([br[0] + d[0] + 18, br[1]], [br[0] + d[0] + 30, br[1]])} />
          <text x={tr[0] + d[0] + 32} y={(tr[1] + br[1]) / 2}>H 160.8</text>
          <path className="dim" d={line([bl[0] - 40, bl[1] + 44], [bl[0] - 8, bl[1] + 12])} />
          <text x={bl[0] - 160} y={bl[1] + 58}>FIG. 01 · FRONT ELEVATION · NTS</text>
        </g>
      )}
    </svg>
  )
}

/* ---------- Problem icons, 120 x 120, isometric line art ---------- */

const O = (dx: number, dy: number) => (p: [number, number]): [number, number] => [p[0] + dx, p[1] + dy]

export function ProblemIcon({ n }: { n: 1 | 2 | 3 | 4 }) {
  const o = O(60, 52)
  let body: ReactNode = null
  if (n === 1) {
    // four stacked menu planes, the switch buried in the lowest one
    body = (
      <g>
        {[36, 22, 8, -6].map((z, i) => (
          <path key={i} className={i === 3 ? "ln" : "ln2"} d={poly(o(P(0, 0, z)), o(P(46, 0, z)), o(P(46, 46, z)), o(P(0, 46, z)))} />
        ))}
        <path className="ln blue" d={poly(o(P(28, 28, -6)), o(P(38, 28, -6)), o(P(38, 38, -6)), o(P(28, 38, -6)))} />
        <path className="ln blue dash" d={line(o(P(33, 33, -6)), o(P(33, 33, 50)))} />
      </g>
    )
  } else if (n === 2) {
    // tasks spread over separate apps
    const cube = (x: number, y: number, s: number, key: number) => {
      const c = (a: number, b: number, z: number) => o(P(x + a, y + b, z))
      return (
        <g key={key}>
          <path className="ln" d={poly(c(0, 0, s), c(s, 0, s), c(s, s, s), c(0, s, s))} />
          <path className="ln" d={line(c(0, s, s), c(0, s, 0), c(s, s, 0), c(s, 0, 0), c(s, 0, s))} />
          <path className="ln" d={line(c(s, s, s), c(s, s, 0))} />
        </g>
      )
    }
    body = (
      <g>
        {cube(-6, -8, 16, 1)}
        {cube(30, 2, 16, 2)}
        {cube(2, 34, 16, 3)}
        <path className="ln blue dash" d={line(o(P(10, 0, 8)), o(P(38, 10, 8)), o(P(10, 42, 8)))} />
      </g>
    )
  } else if (n === 3) {
    // a page that only explains, at arm's length
    body = (
      <g>
        <path className="ln" d={poly(o(P(0, 0, 30)), o(P(48, 0, 30)), o(P(48, 0, -18)), o(P(0, 0, -18)))} />
        {[20, 12, 4, -4].map((z, i) => (
          <path key={i} className="ln2" d={line(o(P(8, 0, z)), o(P(i === 3 ? 26 : 40, 0, z)))} />
        ))}
        <ellipse cx={o(P(24, 24, 0))[0]} cy={o(P(24, 24, 0))[1] + 14} rx={38} ry={20} className="ln dash" />
        <path className="ln blue" d={line(o(P(38, 30, 0)), o(P(22, 10, 6)))} />
        <path className="ln blue" d={line(o(P(22, 10, 6)), o(P(27, 12, 10)))} />
        <path className="ln blue" d={line(o(P(22, 10, 6)), o(P(25, 15, 2)))} />
      </g>
    )
  } else {
    // a clock over a waiting phone
    const c = o(P(24, 24, 22))
    body = (
      <g>
        <path className="ln" d={poly(o(P(4, 4, 0)), o(P(44, 4, 0)), o(P(44, 44, 0)), o(P(4, 44, 0)))} />
        <path className="ln2" d={poly(o(P(10, 10, 0)), o(P(38, 10, 0)), o(P(38, 38, 0)), o(P(10, 38, 0)))} />
        <ellipse cx={c[0]} cy={c[1] - 6} rx={20} ry={20} className="ln" />
        <path className="ln blue" d={`M${c[0]} ${c[1] - 6}V${c[1] - 20}M${c[0]} ${c[1] - 6}l9 5`} />
        <path className="ln dash" d={`M${c[0]} ${c[1] + 14}V${o(P(24, 24, 0))[1]}`} />
      </g>
    )
  }
  return (
    <svg viewBox="0 0 120 110" className="rk-art ico h-28 w-28" aria-hidden="true">
      {body}
    </svg>
  )
}

/* ---------- The fix, drawn as a plan of the phone's screen ---------- */

export function FixPlan() {
  // 300 x 560 phone, with dimensions. Numbered tags sit on the parts of the
  // screen each step is about.
  const rows = [
    { y: 200, t: "Airplane mode", v: "off" },
    { y: 236, t: "Do Not Disturb", v: "off" },
    { y: 272, t: "Battery saver", v: "off" },
    { y: 308, t: "Storage", v: "ok" },
    { y: 344, t: "WhatsApp notifications", v: "OFF", hot: true },
  ]
  const tag = (x: number, y: number, n: string, cls: string) => (
    <g className={cls} transform={`translate(${x} ${y})`}>
      <rect width={26} height={18} className="fblue" />
      <text x={13} y={12.5} textAnchor="middle" style={{ fill: "#fff", fontSize: 9 }}>
        {n}
      </text>
    </g>
  )
  return (
    <svg viewBox="-70 -40 460 680" className="rk-art h-full w-full" role="img" aria-label="A plan drawing of the phone's screen. Step 1 marks what the elder said, step 2 the settings Bharosa read, step 3 the yes question, step 4 the check after the fix.">
      <Defs />
      <g className="map-draw">
        {/* dimensions */}
        <path className="dim" d="M0 -18H300M0 -24V-12M300 -24V-12" />
        <text x={150} y={-24} textAnchor="middle">72.0</text>
        <path className="dim" d="M-22 0V600M-28 0H-16M-28 600H-16" />
        <text x={-34} y={300} textAnchor="middle" transform="rotate(-90 -34 300)">160.8</text>
        <path className="dim dash" d="M-60 172H360M-60 400H360" />
        {/* body */}
        <rect x={0} y={0} width={300} height={600} rx={38} className="ln" />
        <rect x={12} y={12} width={276} height={576} rx={28} className="ln2" />
        <rect x={112} y={26} width={76} height={18} rx={9} className="fink" />
        <path className="ln" d="M-3 140v50M303 120v34M303 168v34" />
        {/* app bar */}
        <circle cx={44} cy={86} r={12} className="ln" />
        <path className="ln" d="M39 86l4 4 7-8" />
        <rect x={64} y={78} width={70} height={7} className="fink" opacity={0.85} />
        <rect x={64} y={90} width={46} height={5} className="ln2" />
        <path className="ln2" d="M24 116H276" />
        {/* what she said */}
        <rect x={110} y={126} width={166} height={34} rx={10} className="ln blue" />
        <rect x={122} y={138} width={110} height={5} className="fblue" opacity={0.8} />
        <rect x={122} y={148} width={78} height={5} className="fblue" opacity={0.5} />
        {/* settings read */}
        {rows.map((r) => (
          <g key={r.t}>
            <path className="ln2" d={`M24 ${r.y + 16}H276`} />
            <circle cx={36} cy={r.y + 2} r={6} className={r.hot ? "ln blue" : "ln"} />
            <text x={52} y={r.y + 5} style={{ fill: "#121211", fontFamily: "Inter Variable, sans-serif", fontSize: 11, letterSpacing: 0 }}>
              {r.t}
            </text>
            <text x={276} y={r.y + 5} textAnchor="end" style={{ fill: r.hot ? "#1d55e0" : "#8b877e", fontSize: 9 }}>
              {r.v}
            </text>
          </g>
        ))}
        {/* yes card */}
        <rect x={24} y={410} width={252} height={86} rx={12} className="ln" />
        <rect x={40} y={426} width={176} height={6} className="fink" opacity={0.8} />
        <rect x={40} y={438} width={120} height={6} className="fink" opacity={0.5} />
        <rect x={40} y={456} width={102} height={28} rx={6} className="fblue" />
        <rect x={156} y={456} width={102} height={28} rx={6} className="ln" />
        <text x={91} y={474} textAnchor="middle" style={{ fill: "#fff", fontSize: 10 }}>YES</text>
        <text x={207} y={474} textAnchor="middle" style={{ fill: "#121211", fontSize: 10 }}>NO</text>
        {/* mic */}
        <circle cx={150} cy={540} r={24} className="ln blue" />
        <circle cx={150} cy={540} r={34} className="ln2 dash" />
      </g>
      {tag(84, 134, "01", "map-tag t1")}
      {tag(-4, 196, "02", "map-tag t2")}
      {tag(250, 340, "02", "map-tag t2")}
      {tag(8, 402, "03", "map-tag t3")}
      <g className="map-tag t4">
        <path className="ln blue" d="M262 362l8 8 16-18" style={{ strokeWidth: 2.4 }} />
        {tag(294, 352, "04", "")}
      </g>
    </svg>
  )
}

/* ---------- Giant outlined wordmark for the footer ---------- */

export function Wordmark() {
  return (
    <svg viewBox="0 0 1000 180" className="rk-word block w-full" role="img" aria-label="Bharosa">
      <text x="0" y="158" textLength="1000" lengthAdjust="spacingAndGlyphs" style={{ fontSize: 200 }}>
        BHAROSA
      </text>
      <path d="M0 170H1000" stroke="#1d55e0" strokeWidth="1" vectorEffect="non-scaling-stroke" />
    </svg>
  )
}
