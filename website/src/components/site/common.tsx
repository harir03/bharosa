import { useEffect, useId, useRef, useState, type ReactNode } from "react"
import { cn } from "@/lib/utils"
import { STATUS_LABEL, type Status } from "@/content"

/** True once the element has scrolled into view (then stays true). */
export function useInView<T extends Element>(margin = "0px 0px -10% 0px") {
  const ref = useRef<T>(null)
  const [inView, setInView] = useState(false)
  useEffect(() => {
    const el = ref.current
    if (!el || inView) return
    if (!("IntersectionObserver" in window)) {
      setInView(true)
      return
    }
    const io = new IntersectionObserver(
      (es) => {
        if (es.some((e) => e.isIntersecting)) {
          setInView(true)
          io.disconnect()
        }
      },
      { rootMargin: margin, threshold: 0.1 },
    )
    io.observe(el)
    return () => io.disconnect()
  }, [inView, margin])
  return [ref, inView] as const
}

export function Reveal({ children, className }: { children: ReactNode; className?: string }) {
  const [ref, inView] = useInView<HTMLDivElement>()
  return (
    <div ref={ref} className={cn("reveal", inView && "in", className)}>
      {children}
    </div>
  )
}

export function Section({
  id,
  no,
  eyebrow,
  title,
  lead,
  children,
  className,
}: {
  id: string
  /** Sheet number, shown like a drawing's sheet: "02". */
  no?: string
  eyebrow: string
  title: ReactNode
  lead?: ReactNode
  children: ReactNode
  className?: string
}) {
  return (
    <section id={id} className={cn("scroll-mt-16", className)}>
      <div className="mx-auto max-w-6xl px-3 py-4 sm:px-6 sm:py-6">
        <div className="glass px-5 py-12 sm:px-10 sm:py-16">
          <SheetHead no={no} eyebrow={eyebrow} title={title} lead={lead} />
          <div className="mt-10 sm:mt-14">{children}</div>
        </div>
      </div>
    </section>
  )
}

/** A section heading drawn like a drawing sheet's header: number, name, a dimension rule. */
export function SheetHead({ no, eyebrow, title, lead }: { no?: string; eyebrow: string; title: ReactNode; lead?: ReactNode }) {
  const [ref, inView] = useInView<HTMLDivElement>()
  return (
    <div ref={ref} className={cn("reveal", inView && "in")}>
      <div className="flex items-baseline justify-between gap-4">
        <p className="spec text-cyan">
          {no && <span className="mr-3 text-foreground">{no}</span>}
          {eyebrow}
        </p>
        {no && <p className="spec hidden text-muted-foreground sm:block">Sheet {no} of {SHEETS}</p>}
      </div>
      <div className={cn("bp-dim draw-x mt-3", inView && "in")} aria-hidden />
      <h2 className="mt-5 max-w-3xl text-3xl font-semibold tracking-tight text-balance sm:text-[2.5rem] sm:leading-[1.12]">{title}</h2>
      {lead && <p className="mt-4 max-w-2xl text-lg text-pretty text-muted-foreground">{lead}</p>}
    </div>
  )
}

export const SHEETS = "08"

/** A small square drawn the same way the diagrams draw each status. */
export function Swatch({ s, className }: { s: Status; className?: string }) {
  return (
    <span
      aria-hidden
      className={cn(
        "inline-block size-3 shrink-0 rounded-[2px] border-[1.5px]",
        s === "tested" && "border-foreground bg-foreground",
        s === "phone" && "border-dashed border-foreground",
        s === "notbuilt" && "border-(--grey)",
        s === "plan" && "border-dotted border-(--grey)",
        className,
      )}
    />
  )
}

export function StatusTag({ s, className }: { s: Status; className?: string }) {
  return (
    <span className={cn("inline-flex items-center gap-1.5 text-xs font-medium whitespace-nowrap text-muted-foreground", className)}>
      <Swatch s={s} />
      {STATUS_LABEL[s]}
    </span>
  )
}

export function Legend({ only, className }: { only?: Status[]; className?: string }) {
  const all: Status[] = only ?? ["tested", "phone", "notbuilt"]
  return (
    <div className={cn("flex flex-wrap gap-x-5 gap-y-2", className)}>
      {all.map((s) => (
        <StatusTag key={s} s={s} />
      ))}
    </div>
  )
}

/** A figure whose SVG draws itself in when it scrolls into view, framed like a
 *  drawing: a "FIG." tag above, corner marks around it. */
export function Figure({ children, caption, tag, className }: { children: ReactNode; caption?: ReactNode; tag?: string; className?: string }) {
  const [ref, inView] = useInView<HTMLElement>()
  return (
    <figure ref={ref} className={cn("m-0", inView && "in", className)}>
      <div className="bp-frame px-4 pt-3 pb-5 sm:px-5">
        {tag && (
          <div className="spec mb-4 flex items-center justify-between gap-3 border-b border-dashed border-(--border) pb-2 text-[0.65rem] text-cyan">
            <span>{tag}</span>
            <span className="text-muted-foreground">NTS</span>
          </div>
        )}
        {children}
      </div>
      {caption && <figcaption className="mt-3 text-sm text-pretty text-muted-foreground">{caption}</figcaption>}
    </figure>
  )
}

/* ---------- SVG pieces ---------- */

export type Kind = Status | "key" | "plain"

const boxClass: Record<Kind, string> = {
  tested: "box",
  phone: "box phone",
  notbuilt: "box no",
  plan: "box plan",
  key: "box key",
  plain: "box",
}

export function Box({
  x,
  y,
  w,
  h,
  title,
  sub,
  kind = "plain",
  i = 0,
  align = "middle",
  titleClass,
}: {
  x: number
  y: number
  w: number
  h: number
  title: string
  sub?: string | string[]
  kind?: Kind
  i?: number
  align?: "middle" | "start"
  titleClass?: string
}) {
  const subs = sub === undefined ? [] : Array.isArray(sub) ? sub : [sub]
  const tx = align === "middle" ? x + w / 2 : x + 14
  const top = y + h / 2 - (subs.length * 17) / 2 + 5
  const key = kind === "key"
  return (
    <g className="pop" style={{ ["--i" as string]: i }}>
      <rect className={boxClass[kind]} x={x} y={y} width={w} height={h} rx={3} />
      <text className={cn("t", key && "key-t", titleClass)} x={tx} y={top} textAnchor={align}>
        {title}
      </text>
      {subs.map((s, k) => (
        <text key={k} className={cn("s", key && "key-t")} x={tx} y={top + 17 * (k + 1)} textAnchor={align} style={key ? { opacity: 0.88 } : undefined}>
          {s}
        </text>
      ))}
    </g>
  )
}

export type Markers = { blue: string; grey: string; red: string; cyan: string }

/** One SVG with its own arrowhead markers. */
export function Svg({ w, h, label, children, className }: { w: number; h: number; label: string; children: (m: Markers) => ReactNode; className?: string }) {
  const id = useId().replace(/[^a-zA-Z0-9]/g, "")
  const m: Markers = { blue: `url(#a${id})`, grey: `url(#g${id})`, red: `url(#r${id})`, cyan: `url(#c${id})` }
  return (
    <svg className={cn("dg", className)} viewBox={`0 0 ${w} ${h}`} role="img" aria-label={label}>
      <defs>
        {(
          [
            ["a", "arrowhead"],
            ["g", "arrowhead grey"],
            ["r", "arrowhead red"],
            ["c", "arrowhead cyan"],
          ] as const
        ).map(([p, c]) => (
          <marker key={p} id={`${p}${id}`} viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">
            <path d="M0,0L10,5L0,10z" className={c} />
          </marker>
        ))}
      </defs>
      {children(m)}
    </svg>
  )
}

/** A line that draws itself in. Grey lines are dashed, so they fade in instead. */
export function Line({ d, i = 0, kind = "blue", m, end = true }: { d: string; i?: number; kind?: "blue" | "grey" | "red"; m: Markers; end?: boolean }) {
  const grey = kind === "grey"
  return (
    <path
      d={d}
      pathLength={grey ? undefined : 1}
      className={cn("ln", grey ? "soft pop" : "draw", kind === "red" && "red")}
      style={{ ["--i" as string]: i }}
      markerEnd={end ? m[kind] : undefined}
    />
  )
}

export function Label({
  x,
  y,
  children,
  i = 0,
  anchor = "start",
  className = "lbl",
}: {
  x: number
  y: number
  children: ReactNode
  i?: number
  anchor?: "start" | "middle" | "end"
  className?: string
}) {
  return (
    <text className={cn(className, "pop")} x={x} y={y} textAnchor={anchor} style={{ ["--i" as string]: i }}>
      {children}
    </text>
  )
}

/** A dimension line inside a diagram: thin cyan, arrowheads both ends, end ticks, and a label. */
export function Dim({
  x1,
  y1,
  x2,
  y2,
  label,
  m,
  i = 0,
}: {
  x1: number
  y1: number
  x2: number
  y2: number
  label: string
  m: Markers
  i?: number
}) {
  const vertical = x1 === x2
  const t = 5
  const ticks = vertical ? `M${x1 - t} ${y1}H${x1 + t}M${x2 - t} ${y2}H${x2 + t}` : `M${x1} ${y1 - t}V${y1 + t}M${x2} ${y2 - t}V${y2 + t}`
  const mx = (x1 + x2) / 2
  const my = (y1 + y2) / 2
  return (
    <g className="pop" style={{ ["--i" as string]: i }}>
      <path className="dim" d={ticks} />
      <path className="dim" d={`M${x1} ${y1}L${x2} ${y2}`} markerStart={m.cyan} markerEnd={m.cyan} />
      {vertical ? (
        <g transform={`rotate(-90 ${mx - 7} ${my})`}>
          <rect x={mx - 7 - label.length * 3.6 - 6} y={my - 8} width={label.length * 7.2 + 12} height={14} fill="var(--background)" />
          <text className="xs" x={mx - 7} y={my + 3.5} textAnchor="middle">{label}</text>
        </g>
      ) : (
        <>
          <rect x={mx - label.length * 3.6 - 6} y={my - 8} width={label.length * 7.2 + 12} height={14} fill="var(--background)" />
          <text className="xs" x={mx} y={my + 3.5} textAnchor="middle">{label}</text>
        </>
      )}
    </g>
  )
}

/** A numbered callout bubble with a leader line, drawn like a drawing's balloon. */
export function Balloon({ x, y, n, to, i = 0 }: { x: number; y: number; n: string; to?: [number, number]; i?: number }) {
  return (
    <g className="pop" style={{ ["--i" as string]: i }}>
      {to && <path className="dim" d={`M${x} ${y}L${to[0]} ${to[1]}`} />}
      {to && <circle cx={to[0]} cy={to[1]} r={2} fill="var(--cyan)" />}
      <circle cx={x} cy={y} r={9} fill="var(--background)" stroke="var(--cyan)" strokeWidth={1} />
      <text className="xs" x={x} y={y + 3.5} textAnchor="middle" style={{ letterSpacing: 0 }}>{n}</text>
    </g>
  )
}

/** The Bharosa mark in white ink: a circle with a tick, inside a square frame. */
export function Mark({ className }: { className?: string }) {
  return (
    <svg viewBox="0 0 64 64" className={className} aria-hidden>
      <rect x={1.5} y={1.5} width={61} height={61} rx={6} fill="none" stroke="currentColor" strokeWidth={3} />
      <circle cx={32} cy={32} r={17} fill="none" stroke="currentColor" strokeWidth={4} />
      <path d="M24 32.5l6 6 11-12" fill="none" stroke="currentColor" strokeWidth={4} strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  )
}
