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
  eyebrow,
  title,
  lead,
  children,
  className,
}: {
  id: string
  eyebrow: string
  title: ReactNode
  lead?: ReactNode
  children: ReactNode
  className?: string
}) {
  return (
    <section id={id} className={cn("border-t", className)}>
      <div className="mx-auto max-w-6xl px-5 py-16 sm:px-8 sm:py-24">
        <Reveal>
          <p className="text-sm font-semibold text-primary">{eyebrow}</p>
          <h2 className="mt-2 max-w-3xl text-3xl font-semibold tracking-tight text-balance sm:text-[2.5rem] sm:leading-[1.12]">{title}</h2>
          {lead && <p className="mt-4 max-w-2xl text-lg text-pretty text-muted-foreground">{lead}</p>}
        </Reveal>
        <div className="mt-10 sm:mt-14">{children}</div>
      </div>
    </section>
  )
}

/** A small square drawn the same way the diagrams draw each status. */
export function Swatch({ s, className }: { s: Status; className?: string }) {
  return (
    <span
      aria-hidden
      className={cn(
        "inline-block size-3 shrink-0 rounded-[3px] border-[1.6px]",
        s === "tested" && "border-primary bg-primary",
        s === "phone" && "border-dashed border-primary bg-white",
        s === "notbuilt" && "border-[#9aa7bd] bg-muted",
        s === "plan" && "border-dotted border-[#9aa7bd] bg-white",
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

/** A figure whose SVG draws itself in when it scrolls into view. */
export function Figure({ children, caption, className }: { children: ReactNode; caption?: ReactNode; className?: string }) {
  const [ref, inView] = useInView<HTMLElement>()
  return (
    <figure ref={ref} className={cn("m-0", inView && "in", className)}>
      {children}
      {caption && <figcaption className="mt-4 text-sm text-pretty text-muted-foreground">{caption}</figcaption>}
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
      <rect className={boxClass[kind]} x={x} y={y} width={w} height={h} rx={9} />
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

export type Markers = { blue: string; grey: string; red: string }

/** One SVG with its own arrowhead markers. */
export function Svg({ w, h, label, children, className }: { w: number; h: number; label: string; children: (m: Markers) => ReactNode; className?: string }) {
  const id = useId().replace(/[^a-zA-Z0-9]/g, "")
  const m: Markers = { blue: `url(#a${id})`, grey: `url(#g${id})`, red: `url(#r${id})` }
  return (
    <svg className={cn("dg", className)} viewBox={`0 0 ${w} ${h}`} role="img" aria-label={label}>
      <defs>
        {(
          [
            ["a", "arrowhead"],
            ["g", "arrowhead grey"],
            ["r", "arrowhead red"],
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
