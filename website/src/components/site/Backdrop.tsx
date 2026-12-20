/**
 * Faint drafting drawings behind the page, so the whole site reads as one
 * blueprint sheet: a drafted mic, an exploded phone outline, a protractor,
 * a section cut and registration marks. Decorative only (aria-hidden),
 * pointer-events off, and very low contrast so text stays readable.
 */
const ink = { fill: "none", stroke: "#ffffff", strokeWidth: 1 } as const
const cy = { fill: "none", stroke: "#8fd3ff", strokeWidth: 0.9 } as const
const center = { ...cy, strokeDasharray: "14 4 2 4" } as const
const label = { fill: "#8fd3ff", fontFamily: '"JetBrains Mono Variable", ui-monospace, monospace', fontSize: 10, letterSpacing: "0.14em" } as const

function Mic() {
  return (
    <svg viewBox="0 0 320 320" width="320" height="320">
      <circle cx="160" cy="160" r="128" {...ink} />
      <circle cx="160" cy="160" r="96" {...ink} strokeDasharray="4 4" />
      <path d="M8 160H312M160 8V312" {...center} />
      <rect x="132" y="92" width="56" height="96" rx="28" {...ink} />
      <path d="M116 160a44 44 0 0 0 88 0M160 204v26M138 230h44" {...ink} />
      <path d="M160 32a128 128 0 0 1 110.8 64" {...cy} markerEnd="url(#bd-a)" />
      <text x="232" y="44" {...label}>R 128</text>
      <text x="96" y="306" {...label}>DETAIL A · MIC</text>
    </svg>
  )
}

function Phone() {
  return (
    <svg viewBox="0 0 300 460" width="300" height="460">
      <rect x="60" y="40" width="180" height="370" rx="30" {...ink} />
      <rect x="72" y="60" width="156" height="330" rx="18" {...ink} strokeDasharray="5 4" />
      <rect x="128" y="50" width="44" height="10" rx="5" {...ink} />
      <path d="M240 130v44M240 196v28" {...ink} strokeWidth={3} />
      <path d="M150 20V430M40 225H260" {...center} />
      <path d="M60 440H240M60 434v12M240 434v12" {...cy} />
      <text x="128" y="456" {...label}>W</text>
      <path d="M22 40V410M16 40h12M16 410h12" {...cy} />
      <text x="6" y="230" {...label} transform="rotate(-90 12 230)">H</text>
      <circle cx="240" cy="152" r="22" {...cy} />
      <path d="M262 152h30" {...cy} />
      <text x="248" y="146" {...label}>B</text>
      <text x="70" y="24" {...label}>FIG. 0 · ELEVATION</text>
    </svg>
  )
}

function Protractor() {
  const ticks = Array.from({ length: 37 }, (_, i) => {
    const a = (Math.PI * i) / 36
    const r1 = 150
    const r2 = i % 6 === 0 ? 132 : 142
    return `M${180 - r1 * Math.cos(a)} ${170 - r1 * Math.sin(a)}L${180 - r2 * Math.cos(a)} ${170 - r2 * Math.sin(a)}`
  }).join("")
  return (
    <svg viewBox="0 0 360 200" width="360" height="200">
      <path d="M30 170a150 150 0 0 1 300 0Z" {...ink} />
      <path d="M90 170a90 90 0 0 1 180 0" {...ink} strokeDasharray="4 4" />
      <path d={ticks} {...ink} />
      <path d="M180 170L286 64" {...cy} />
      <path d="M240 170a60 60 0 0 0-17.6-42.4" {...cy} />
      <text x="246" y="150" {...label}>45°</text>
      <path d="M10 170H350M180 10V190" {...center} />
    </svg>
  )
}

function Section() {
  return (
    <svg viewBox="0 0 300 200" width="300" height="200">
      <defs>
        <pattern id="bd-h" width="8" height="8" patternUnits="userSpaceOnUse" patternTransform="rotate(45)">
          <path d="M0 0V8" stroke="#ffffff" strokeWidth="0.8" />
        </pattern>
      </defs>
      <path d="M40 60H260V140H40Z" {...ink} />
      <path d="M40 60H120V140H40Z" fill="url(#bd-h)" stroke="none" />
      <path d="M200 60H260V140H200Z" fill="url(#bd-h)" stroke="none" />
      <path d="M150 20V180" {...center} />
      <path d="M130 24h40M130 176h40" {...ink} strokeWidth={2} />
      <path d="M130 24l-10 8M130 176l-10-8" {...ink} strokeWidth={2} />
      <text x="174" y="30" {...label}>A</text>
      <text x="174" y="186" {...label}>A</text>
      <text x="80" y="164" {...label}>SECTION A–A</text>
    </svg>
  )
}

function Reg() {
  return (
    <svg viewBox="0 0 60 60" width="60" height="60">
      <circle cx="30" cy="30" r="14" {...ink} />
      <path d="M0 30H60M30 0V60" {...ink} />
    </svg>
  )
}

export function Backdrop() {
  return (
    <div aria-hidden className="bp-backdrop pointer-events-none absolute inset-0 -z-10 overflow-hidden">
      <svg width="0" height="0" className="absolute">
        <defs>
          <marker id="bd-a" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">
            <path d="M0 0L10 5L0 10Z" fill="#8fd3ff" />
          </marker>
        </defs>
      </svg>
      <div className="absolute top-[2%] -left-24 hidden md:block"><Mic /></div>
      <div className="absolute top-[14%] -right-16"><Protractor /></div>
      <div className="absolute top-[30%] -left-20"><Phone /></div>
      <div className="absolute top-[47%] -right-10 hidden md:block"><Mic /></div>
      <div className="absolute top-[62%] -left-16"><Section /></div>
      <div className="absolute top-[76%] -right-24 hidden md:block"><Phone /></div>
      <div className="absolute top-[90%] -left-24"><Protractor /></div>
      <div className="absolute top-3 left-3"><Reg /></div>
      <div className="absolute top-3 right-3"><Reg /></div>
      <div className="absolute bottom-3 left-3"><Reg /></div>
      <div className="absolute right-3 bottom-3"><Reg /></div>
    </div>
  )
}
