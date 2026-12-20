import { useEffect, useLayoutEffect, useRef, useState, type ReactNode } from "react"
import { QRCodeSVG } from "qrcode.react"
import gsap from "gsap"
import { ScrollTrigger } from "gsap/ScrollTrigger"
import { SplitText } from "gsap/SplitText"
import { DrawSVGPlugin } from "gsap/DrawSVGPlugin"
import Lenis from "lenis"
import { ArrowRight, ArrowUpRight, Check, Hand, Mic, RotateCcw, Route, ScanEye, ScanSearch, ShieldQuestion, Volume2 } from "lucide-react"
import { CHECKLIST, LINKS, STATUS_LABEL, type Status } from "@/content"
import { SCENARIOS } from "@/components/site/Demo"
import { GROUPS } from "@/components/site/Built"
import { FixPlan, IsoPhone, ProblemIcon, Wordmark, type ScreenKind } from "./Art"

gsap.registerPlugin(ScrollTrigger, SplitText, DrawSVGPlugin)

/* ---------------- small building blocks ---------------- */

function Cross({ at }: { at: "tl" | "tr" | "bl" | "br" }) {
  return <span className={`rk-cross ${at}`} aria-hidden="true" />
}

function Label({ n, children, className = "" }: { n?: string; children: ReactNode; className?: string }) {
  return (
    <p className={`rk-mono ${className}`}>
      {n && <span className="rk-blue">[{n}] </span>}
      {children}
    </p>
  )
}

function Btn({ href, children, solid, ext }: { href: string; children: ReactNode; solid?: boolean; ext?: boolean }) {
  return (
    <a className={`rk-btn ${solid ? "solid" : ""}`} href={href} {...(ext ? { target: "_blank", rel: "noreferrer" } : {})}>
      {children}
      <span className="arr">{ext ? <ArrowUpRight className="size-4" /> : <ArrowRight className="size-4" />}</span>
    </a>
  )
}

const TONE: Record<Status, string> = {
  tested: "bg-[var(--blue)] text-white",
  phone: "border border-[var(--ink)] text-[var(--ink)]",
  notbuilt: "border border-dashed border-[var(--ink-3)] text-[var(--ink-3)]",
  plan: "border border-dotted border-[var(--ink-3)] text-[var(--ink-3)]",
}
function Tag({ s }: { s: Status }) {
  return <span className={`rk-mono inline-block shrink-0 px-2 py-1 text-[10px] ${TONE[s]}`}>{STATUS_LABEL[s]}</span>
}

/* ---------------- header ---------------- */

const NAV = [
  ["Film", "#film"],
  ["Download", "#download"],
  ["Links", "#links"],
  ["Problem", "#problem"],
  ["How it works", "#how"],
  ["Try it", "#try"],
  ["Built", "#built"],
  ["Safety", "#safety"],
]

function Header() {
  const [hide, setHide] = useState(false)
  useEffect(() => {
    let last = window.scrollY
    const on = () => {
      const y = window.scrollY
      setHide(y > 400 && y > last)
      last = y
    }
    window.addEventListener("scroll", on, { passive: true })
    return () => window.removeEventListener("scroll", on)
  }, [])
  return (
    <header className={`rk-header ${hide ? "hide" : ""}`}>
      <div className="rk-wrap">
        <div className="bar">
          <a href="#top" className="flex items-center gap-2.5 border-r border-[var(--rule)] px-4" aria-label="Bharosa, back to top">
            <svg viewBox="0 0 24 24" className="size-6" aria-hidden="true">
              <rect x="1" y="1" width="22" height="22" fill="var(--blue)" />
              <path d="M7 12.5l3.2 3.2L17 8.8" stroke="#fff" strokeWidth="2.2" fill="none" />
            </svg>
            <span className="rk-display text-[17px] tracking-[-0.03em]">Bharosa</span>
          </a>
          <nav className="hidden flex-1 items-stretch lg:flex" aria-label="Sections">
            {NAV.map(([t, h]) => (
              <a key={h} href={h} className="navlink">
                {t}
              </a>
            ))}
          </nav>
          <div className="ml-auto flex items-stretch">
            <a href={LINKS.repo} target="_blank" rel="noreferrer" className="navlink hidden border-l border-[var(--rule)] sm:inline-flex">
              Code ↗
            </a>
            <a href="#download" className="rk-mono flex items-center gap-2 bg-[var(--ink)] px-4 whitespace-nowrap sm:px-5 text-[var(--paper)] transition-colors hover:bg-[var(--blue)]">
              Get the APK <ArrowRight className="size-3.5" />
            </a>
          </div>
        </div>
      </div>
    </header>
  )
}

/* ---------------- hero ---------------- */

function Crosshair() {
  const ref = useRef<HTMLDivElement>(null)
  useEffect(() => {
    const el = ref.current
    const host = el?.parentElement
    if (!el || !host) return
    const h = el.querySelector<HTMLElement>(".h")!
    const v = el.querySelector<HTMLElement>(".v")!
    const lab = el.querySelector<HTMLElement>(".lab")!
    const xTo = gsap.quickTo([v, lab], "x", { duration: 0.35, ease: "power3" })
    const yTo = gsap.quickTo([h, lab], "y", { duration: 0.35, ease: "power3" })
    const move = (e: PointerEvent) => {
      const r = host.getBoundingClientRect()
      const x = e.clientX - r.left
      const y = e.clientY - r.top
      xTo(x)
      yTo(y)
      lab.textContent = `[${(x / 10).toFixed(1)}, ${(y / 10).toFixed(1)}]`
    }
    host.addEventListener("pointermove", move)
    return () => host.removeEventListener("pointermove", move)
  }, [])
  return (
    <div ref={ref} className="rk-xh" aria-hidden="true">
      <span className="h" />
      <span className="v" />
      <span className="lab" style={{ marginLeft: 8, marginTop: 8 }} />
    </div>
  )
}

function Hero() {
  const stats: [string, string][] = [
    ["6", "offline voices built in"],
    ["1", "spoken yes before every change"],
    [String(CHECKLIST.tests), "tests passing, none skipped"],
    [`${CHECKLIST.requests.passed}/${CHECKLIST.requests.total}`, "multilingual test requests understood"],
  ]
  return (
    <section id="top" className="rk-hero relative pt-14">
      <div className="rk-wrap">
        <div className="rk-sheet relative">
          <Crosshair />
          <div className="rk-ruler" />
          <div className="grid lg:grid-cols-[1.05fr_1fr]">
            <div className="relative flex flex-col justify-between gap-10 px-5 pt-12 pb-10 sm:px-8 lg:min-h-[calc(100svh-56px-10px-120px)] lg:pt-16">
              <div>
                <Label n="00" className="hero-fade rk-muted">
                  iQOO Builders Cup 2026 · Smart Living · Round 2 prototype
                </Label>
                <h1 className="hero-h1 rk-display rk-h1 mt-7 max-w-[11ch]">The phone that fixes itself when an elder asks.</h1>
              </div>
              <div className="hero-fade grid max-w-xl gap-7">
                <p className="text-[17px] leading-[1.5] text-[var(--ink-2)]">
                  Bharosa is multilingual. Say what's wrong and it finds the cause, asks for a spoken yes, fixes it, then checks the fix held. Fixes and the scam
                  check run on the phone, and cloud AI says when it is on.
                </p>
                <div className="flex flex-wrap gap-3">
                  <Btn href="#download" solid>
                    Get the APK
                  </Btn>
                  <Btn href="#film">Watch the film</Btn>
                </div>
              </div>
            </div>
            <div className="hero-art relative overflow-hidden border-t border-[var(--rule)] lg:border-t-0 lg:border-l">
              <IsoPhone kind="fix" live guides className="h-full max-h-[78svh] w-full" />
              <p className="rk-mono rk-muted absolute bottom-4 left-5">An illustration of the steps, not a screenshot of the app</p>
            </div>
          </div>
          <dl className="hero-fade grid grid-cols-2 border-t border-[var(--rule)] lg:grid-cols-4">
            {stats.map(([n, t], i) => (
              <div key={t} className={`relative border-[var(--rule)] px-5 py-5 sm:px-8 ${i % 2 === 0 ? "border-r" : ""} ${i < 2 ? "border-b lg:border-b-0" : ""} lg:border-r lg:last:border-r-0`}>
                <dt className="rk-display text-[clamp(2rem,3.4vw,3rem)] tracking-[-0.05em]">{n}</dt>
                <dd className="rk-mono rk-muted mt-2 max-w-[24ch]">{t}</dd>
              </div>
            ))}
          </dl>
          <Cross at="bl" />
          <Cross at="br" />
        </div>
      </div>
    </section>
  )
}

/* ---------------- intro: film + statement + ticker ---------------- */

function Intro() {
  const apk = __APK__
  const vid = useRef<HTMLVideoElement>(null)
  const [muted, setMuted] = useState(true)
  const [origin, setOrigin] = useState("")
  useEffect(() => setOrigin(window.location.origin), [])
  // Plays by itself, muted, while at least half of it is on screen; pauses when it leaves.
  useEffect(() => {
    const v = vid.current
    if (!v) return
    const io = new IntersectionObserver(
      ([e]) => {
        if (e.intersectionRatio >= 0.5) v.play().catch(() => {})
        else v.pause()
      },
      { threshold: [0, 0.5, 1] },
    )
    io.observe(v)
    return () => io.disconnect()
  }, [])
  const steps = [
    "Scan the code, or tap Download on the phone.",
    "Open the file and allow installs from this source.",
    "Android 13+: Settings › Apps › Bharosa › ⋮ › Allow restricted settings.",
    "Settings › Accessibility › Bharosa › turn it on.",
    "Open Bharosa, tap the mic and say what's wrong.",
  ]
  return (
    <section id="film" className="scroll-mt-16">
      <div className="rk-wrap">
        <div className="rk-sheet border-t border-[var(--rule)]">
          <div className="grid lg:grid-cols-[1.45fr_1fr]">
            <figure className="border-b border-[var(--rule)] p-3 sm:p-5 lg:border-r lg:border-b-0" data-rv>
              <div className="mb-3 flex items-center justify-between">
                <Label n="01">Intro film · 0:42</Label>
                <button
                  className="rk-mono border border-[var(--ink)] px-2.5 py-1 transition-colors hover:bg-[var(--ink)] hover:text-[var(--paper)]"
                  onClick={() => {
                    const v = vid.current
                    if (!v) return
                    v.muted = !v.muted
                    setMuted(v.muted)
                    if (!v.muted) v.play().catch(() => {})
                  }}
                >
                  {muted ? "Sound on" : "Mute"}
                </button>
              </div>
              <video
                ref={vid}
                className="aspect-video w-full bg-black"
                src={`${import.meta.env.BASE_URL}video/bharosa-intro.mp4?v=2`}
                poster={`${import.meta.env.BASE_URL}video/bharosa-intro-poster.jpg?v=2`}
                muted
                loop
                controls
                playsInline
                preload="metadata"
                aria-label="Bharosa intro film, 42 seconds"
                onVolumeChange={(e) => setMuted(e.currentTarget.muted)}
              />
              <figcaption className="rk-mono rk-muted mt-3">The phone screens in the film are a prototype preview, not recordings of the app.</figcaption>
            </figure>
            <div id="download" className="flex scroll-mt-16 flex-col gap-6 p-5 sm:p-8">
              <div>
                <Label n="02" className="rk-muted">
                  Download
                </Label>
                <h2 className="rk-display mt-4 text-[clamp(1.7rem,2.6vw,2.5rem)] leading-[0.95] tracking-[-0.045em]">Put Bharosa on your phone</h2>
              </div>
              <div className="flex flex-wrap items-start gap-5">
                <div className="border border-[var(--ink)] bg-white p-2.5">
                  {origin ? <QRCodeSVG value={`${origin}/#download`} size={132} level="M" fgColor="#121211" marginSize={0} title="QR code: open the Bharosa download on your phone" /> : <div className="size-[132px]" />}
                </div>
                <div className="grid gap-3">
                  {apk.url && (
                    <a className="rk-btn solid" href={apk.url} download>
                      Download APK · {(apk.bytes / 1024 / 1024).toFixed(1)} MB
                      <span className="arr">
                        <ArrowRight className="size-4 rotate-90" />
                      </span>
                    </a>
                  )}
                  <p className="rk-mono rk-muted max-w-[220px] text-[10px]">Scan with an Android phone · Android 10 or later</p>
                </div>
              </div>
              <ol className="grid gap-2">
                {steps.map((t, i) => (
                  <li key={i} className="flex items-baseline gap-3 text-[13.5px]">
                    <span className="rk-tag shrink-0">0{i + 1}</span>
                    <span className="text-[var(--ink-2)]">{t}</span>
                  </li>
                ))}
              </ol>
              <p className="rk-mono rk-muted mt-auto text-[10px] normal-case">
                Prototype debug build, signed with a test key, not from the Play Store. Voices are built in; the Gemma model is not included.
                {apk.sha256 && <span className="mt-1 block break-all">SHA-256 {apk.sha256}</span>}
              </p>
            </div>
          </div>
        </div>
      </div>
    </section>
  )
}

/* ---------------- submission links ---------------- */

function SubmissionLinks() {
  const items: [string, string, string, string][] = [
    ["Prototype", "This site: the film, the APK and how it works", "bharosa-site.vercel.app", LINKS.prototype],
    ["Demo video", "The 42-second film, on this page", "bharosa-site.vercel.app/#film", "#film"],
    ["Team video", "The team behind Bharosa", "youtube.com", LINKS.teamVideo],
    ["Code", "The full repository, app and site", "github.com/harir03/bharosa", LINKS.repo],
    ["Pitch deck", "The Round 2 slides", "drive.google.com", LINKS.deck],
  ]
  const shown = items.filter(([, , , href]) => href)
  return (
    <section id="links" className="scroll-mt-16">
      <div className="rk-wrap">
        <div className="rk-sheet border-t border-[var(--rule)]">
          <div className="flex flex-wrap items-end justify-between gap-4 px-5 pt-10 pb-6 sm:px-8">
            <div>
              <Label n="02.1" className="rk-muted">Submission</Label>
              <h2 className="rk-display mt-4 text-[clamp(1.6rem,2.6vw,2.4rem)] leading-[0.95] tracking-[-0.04em]">Everything for Round 2, in one place</h2>
            </div>
            <p className="rk-mono rk-muted max-w-[34ch]">iQOO Builders Cup 2026 · Smart Living</p>
          </div>
          <div className={`grid border-t border-[var(--rule)] sm:grid-cols-2 ${shown.length === 5 ? "lg:grid-cols-5" : "lg:grid-cols-4"}`}>
            {shown.map(([t, d, host, href], i) => (
              <a
                key={t}
                href={href}
                {...(href.startsWith("http") ? { target: "_blank", rel: "noreferrer" } : {})}
                className="rk-link group relative flex min-h-[170px] flex-col gap-5 border-[var(--rule)] px-5 py-6 transition-colors hover:bg-[var(--ink)] hover:text-[var(--paper)] sm:px-8 border-b sm:[&:nth-child(odd)]:border-r lg:border-b-0 lg:border-r lg:last:border-r-0"
              >
                <span className="rk-mono text-[var(--blue)] group-hover:text-[var(--paper)]">0{i + 1}</span>
                <span className="flex flex-1 flex-col">
                  <span className="flex items-center justify-between gap-3">
                    <span className="rk-display text-[clamp(1.3rem,1.8vw,1.7rem)] tracking-[-0.035em]">{t}</span>
                    {href.startsWith("http") ? (
                      <ArrowUpRight className="size-5 shrink-0 transition-transform group-hover:translate-x-0.5 group-hover:-translate-y-0.5" />
                    ) : (
                      <ArrowRight className="size-5 shrink-0 rotate-90 transition-transform group-hover:translate-y-0.5" />
                    )}
                  </span>
                  <span className="mt-2 block text-[13.5px] text-[var(--ink-2)] group-hover:text-[var(--paper)]">{d}</span>
                  <span className="rk-mono rk-muted mt-auto block pt-3 text-[10px] group-hover:text-[var(--paper)]">{host}</span>
                </span>
              </a>
            ))}
          </div>
        </div>
      </div>
    </section>
  )
}

/* ---------------- problems ---------------- */

function Problems() {
  const cards: [1 | 2 | 3 | 4, string, string, string][] = [
    [1, "Buried", "The fix is four menus deep", "When messages stop or calls go quiet, the fix is a switch several screens deep, in English menus."],
    [2, "Scattered", "Daily tasks take many apps", "A repeating medicine alarm or a doctor's visit in the calendar means several apps and steps."],
    [3, "Explain-only", "Help pages only explain", "Help pages and chatbots say where to tap, mostly in English, and need the internet, which is often what's broken."],
    [4, "Waiting", "So she waits for family", "Lakshmi, 67, speaks Telugu and reads little English. Her son fixes her phone on video calls. (An illustrative persona.)"],
  ]
  return (
    <section id="problem" className="scroll-mt-16">
      <div className="rk-wrap">
        <div className="rk-sheet border-t border-[var(--rule)]">
          <div className="grid gap-6 px-5 pt-14 pb-10 sm:px-8 lg:grid-cols-[1.4fr_1fr] lg:items-end">
            <div>
              <Label n="03" className="rk-muted">
                Problems
              </Label>
              <h2 className="rk-display rk-h2 split-lines mt-5 max-w-[16ch]">A phone that waits for someone to fix it</h2>
            </div>
            <p className="rk-lead lg:justify-self-end" data-rv>
              Phones can do almost anything, but the fixes hide in menus and the help speaks one language. So small problems turn into days of waiting.
            </p>
          </div>
          <div className="grid border-t border-[var(--rule)] sm:grid-cols-2 lg:grid-cols-4">
            {cards.map(([n, k, t, d], i) => (
              <article key={k} className={`rk-prob flex flex-col border-[var(--rule)] ${i < 3 ? "lg:border-r" : ""} ${i % 2 === 0 ? "sm:border-r" : ""} border-b lg:border-b-0`} data-rv>
                <div className="flex items-center justify-between border-b border-inherit px-5 py-3">
                  <span className="rk-mono">{k}</span>
                  <span className="rk-mono rk-muted">[0{n}]</span>
                </div>
                <div className="grid h-48 place-items-center">
                  <ProblemIcon n={n} />
                </div>
                <div className="mt-auto border-t border-inherit px-5 pt-5 pb-7">
                  <h3 className="rk-display rk-h3 max-w-[12ch]">{t}</h3>
                  <p className="rk-body mt-4">{d}</p>
                </div>
              </article>
            ))}
          </div>
        </div>
      </div>
    </section>
  )
}

/* ---------------- statement + how it works map (pinned) ---------------- */

function HowMap() {
  const steps = [
    ["Heard", "“My WhatsApp messages stopped coming.” Speech to text on the phone, then one recipe from a fixed list."],
    ["Read the phone", "It reads the real settings first: airplane mode, Do Not Disturb, battery, storage, the app's notifications."],
    ["Asks a yes", "“Notifications are off. Shall I turn them on?” A no, a mix of yes and no, or silence changes nothing."],
    ["Checked", "It presses the one switch, found by its label, then reads it again. Undo stays ready for 30 minutes."],
  ]
  return (
    <section id="how" className="map relative scroll-mt-16">
      <div className="rk-wrap">
        <div className="rk-sheet grid border-t border-[var(--rule)] lg:h-[100svh] lg:grid-cols-[1.1fr_1fr]">
          <div className="relative flex items-center justify-center border-b border-[var(--rule)] p-6 lg:border-r lg:border-b-0">
            <div className="h-[min(78svh,640px)] w-full max-w-[420px]">
              <FixPlan />
            </div>
            <p className="rk-mono rk-muted absolute top-4 left-5">Fig. 03 · One fix, as a plan</p>
          </div>
          <div className="flex flex-col">
            <div className="border-b border-[var(--rule)] px-5 py-10 sm:px-8">
              <Label n="04" className="rk-muted">
                How it works
              </Label>
              <h2 className="rk-display rk-h2 mt-5 max-w-[13ch]">Runs a fix on the phone itself</h2>
              <p className="rk-lead mt-5 max-w-[46ch]">
                Bharosa never makes up steps. It picks one tested fix, asks for a spoken yes, does it, then reads the phone again to confirm it worked.
              </p>
            </div>
            <ol className="flex-1">
              {steps.map(([t, d], i) => (
                <li key={t} className="map-step flex gap-5 border-b border-[var(--rule)] px-5 py-5 last:border-b-0 sm:px-8">
                  <span className="rk-tag">0{i + 1}</span>
                  <div>
                    <p className="rk-display text-[19px] tracking-[-0.03em]">{t}</p>
                    <p className="rk-body mt-1.5">{d}</p>
                  </div>
                </li>
              ))}
            </ol>
          </div>
        </div>
      </div>
    </section>
  )
}

/* ---------------- try it: the replay ---------------- */

const STEP_ICON = { heard: Mic, pick: Route, read: ScanSearch, ask: ShieldQuestion, yes: Check, act: Hand, check: ScanEye, say: Volume2 }
const STEP_LABEL = { heard: "Heard", pick: "Picked", read: "Read the phone", ask: "Asks", yes: "Elder says", act: "Did", check: "Checked", say: "Says" }

function Replay() {
  const [sc, setSc] = useState(0)
  const [run, setRun] = useState(0)
  const [shown, setShown] = useState(1)
  const box = useRef<HTMLDivElement>(null)
  const started = useRef(false)
  const steps = SCENARIOS[sc].steps
  useEffect(() => {
    setShown(1)
    if (!started.current) return
    const id = window.setInterval(() => setShown((n) => (n >= steps.length ? n : n + 1)), 1150)
    return () => window.clearInterval(id)
  }, [sc, run, steps.length])
  useEffect(() => {
    const el = box.current
    if (!el) return
    const io = new IntersectionObserver(([e]) => {
      if (e.isIntersecting && !started.current) {
        started.current = true
        setRun((r) => r + 1)
      }
    }, { threshold: 0.35 })
    io.observe(el)
    return () => io.disconnect()
  }, [])
  const text = (t: (typeof steps)[number]["text"]) => (typeof t === "string" ? t : t.en)
  return (
    <section id="try" className="scroll-mt-16">
      <div className="rk-wrap">
        <div className="rk-sheet border-t border-[var(--rule)]">
          <div className="grid gap-6 px-5 pt-14 pb-10 sm:px-8 lg:grid-cols-[1.4fr_1fr] lg:items-end">
            <div>
              <Label n="05" className="rk-muted">
                Try it
              </Label>
              <h2 className="rk-display rk-h2 split-lines mt-5 max-w-[15ch]">Watch one request go through</h2>
            </div>
            <p className="rk-lead lg:justify-self-end">
              Pick a problem. The phone replays the app's steps with its real spoken lines. It's an animation of the logic, not a screen recording.
            </p>
          </div>
          <div ref={box} className="grid border-t border-[var(--rule)] lg:grid-cols-[1fr_1.1fr]">
            <div className="flex flex-col border-b border-[var(--rule)] lg:border-r lg:border-b-0">
              <div role="tablist" aria-label="Problems to replay">
                {SCENARIOS.map((s, i) => (
                  <button
                    key={s.id}
                    role="tab"
                    aria-selected={sc === i}
                    onClick={() => {
                      started.current = true
                      setSc(i)
                      setRun((r) => r + 1)
                    }}
                    className={`flex w-full items-center justify-between border-b border-[var(--rule)] px-5 py-5 text-left transition-colors sm:px-8 ${sc === i ? "bg-[var(--ink)] text-[var(--paper)]" : "hover:bg-[var(--paper-2)]"}`}
                  >
                    <span className="rk-display text-[clamp(1.2rem,1.8vw,1.6rem)] tracking-[-0.035em]">{s.title}</span>
                    <span className="rk-mono opacity-60">[0{i + 1}]</span>
                  </button>
                ))}
              </div>
              <p className="rk-mono rk-muted px-5 py-6 sm:px-8">The app is multilingual; this replay shows its English lines. The requests are examples.</p>
              <div className="mt-auto flex flex-wrap gap-3 border-t border-[var(--rule)] px-5 py-5 sm:px-8">
                <button
                  className="rk-btn"
                  onClick={() => {
                    started.current = true
                    setRun((r) => r + 1)
                  }}
                >
                  Replay
                  <span className="arr">
                    <RotateCcw className="size-4" />
                  </span>
                </button>
                <Btn href={LINKS.conceptDemo} ext>
                  Earlier concept demo
                </Btn>
              </div>
            </div>
            <div className="relative grid place-items-center bg-[var(--paper-2)]/40 px-5 py-12">
              <span className="rk-mono rk-muted absolute top-4 left-5">Fig. 04 · Replay</span>
              <div className="rk-phone w-full max-w-[360px]">
                <div className="scr">
                  <div className="flex items-center justify-between border-b border-[var(--rule)] px-4 py-3">
                    <span className="text-sm font-semibold">Bharosa</span>
                    <span className="rk-mono rk-muted text-[10px]">✈ airplane mode · network calls 0</span>
                  </div>
                  <div className="flex h-[430px] flex-col justify-end gap-2 overflow-hidden p-3" aria-live="polite">
                    {steps.slice(0, shown).map((st, i) => {
                      const Icon = STEP_ICON[st.kind]
                      const big = st.kind === "heard" || st.kind === "ask" || st.kind === "say" || st.kind === "yes"
                      const blue = st.kind === "ask" || st.kind === "say"
                      return (
                        <div key={`${sc}-${run}-${i}`} className={`rk-step border px-3 py-2.5 ${blue ? "border-[var(--blue)] bg-[var(--blue)] text-white" : "border-[var(--rule)] bg-white"}`}>
                          <p className={`rk-mono flex items-center gap-1.5 text-[10px] ${blue ? "text-white/75" : "rk-muted"}`}>
                            <Icon className="size-3" /> {STEP_LABEL[st.kind]}
                          </p>
                          <p className={`mt-1 leading-snug ${big ? "text-[15px] font-medium" : "font-mono text-[11px] text-[var(--ink-2)]"}`}>{text(st.text)}</p>
                        </div>
                      )
                    })}
                  </div>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </section>
  )
}

/* ---------------- what's built ---------------- */

function Built() {
  const [open, setOpen] = useState(0)
  const parts: { s: Status; n: number; style: React.CSSProperties }[] = [
    { s: "tested", n: CHECKLIST.tested, style: { background: "var(--blue)" } },
    { s: "phone", n: CHECKLIST.phoneOnly, style: { background: "repeating-linear-gradient(135deg, var(--ink) 0 2px, transparent 2px 6px)" } },
    { s: "notbuilt", n: CHECKLIST.notBuilt, style: { background: "var(--ink-3)", opacity: 0.45 } },
    { s: "plan", n: CHECKLIST.claim, style: { background: "repeating-linear-gradient(90deg, var(--ink-3) 0 1px, transparent 1px 5px)" } },
  ]
  return (
    <section id="built" className="scroll-mt-16">
      <div className="rk-wrap">
        <div className="rk-sheet border-t border-[var(--rule)]">
          <div className="grid gap-6 px-5 pt-14 pb-10 sm:px-8 lg:grid-cols-[1.4fr_1fr] lg:items-end">
            <div>
              <Label n="06" className="rk-muted">
                What's built
              </Label>
              <h2 className="rk-display rk-h2 split-lines mt-5 max-w-[16ch]">What works today, and what doesn't yet</h2>
            </div>
            <p className="rk-lead lg:justify-self-end">
              Every claim here links to a row in the feature checklist, with the test or file behind it. As of {CHECKLIST.date}, nothing has run on a real phone yet;
              phone tests come next.
            </p>
          </div>
          <div className="grid border-t border-[var(--rule)]">
            <div>
              <div className="grid grid-cols-2 border-b border-[var(--rule)]">
                <div className="border-r border-[var(--rule)] px-5 py-7 sm:px-8" data-rv>
                  <p className="rk-display text-[clamp(3rem,5.5vw,5rem)] tracking-[-0.06em]">{CHECKLIST.tests}</p>
                  <p className="rk-mono rk-muted mt-2">tests on the app's core logic, 0 failing, 0 skipped</p>
                </div>
                <div className="px-5 py-7 sm:px-8" data-rv>
                  <p className="rk-display text-[clamp(3rem,5.5vw,5rem)] tracking-[-0.06em]">
                    {CHECKLIST.requests.passed}
                    <span className="rk-muted text-[0.45em]">/{CHECKLIST.requests.total}</span>
                  </p>
                  <p className="rk-mono rk-muted mt-2">multilingual test requests picked right by the keywords</p>
                </div>
              </div>
              <div className="px-5 py-7 sm:px-8">
                <p className="rk-mono">{CHECKLIST.total} features and claims</p>
                <div className="built-bar mt-4 flex h-9 w-full border border-[var(--ink)]" role="img" aria-label={parts.map((p) => `${STATUS_LABEL[p.s]} ${p.n}`).join(", ")}>
                  {parts.map((p) => (
                    <span key={p.s} className="built-seg h-full border-r border-[var(--ink)] last:border-r-0" style={{ ...p.style, width: `${(p.n / CHECKLIST.total) * 100}%` }} />
                  ))}
                </div>
                <ul className="mt-5 grid grid-cols-2 gap-x-6 gap-y-3">
                  {parts.map((p) => (
                    <li key={p.s} className="flex items-center gap-3">
                      <span className="size-4 shrink-0 border border-[var(--ink)]" style={p.style} />
                      <span className="rk-display text-xl tracking-[-0.04em]">{p.n}</span>
                      <span className="rk-mono rk-muted">{STATUS_LABEL[p.s]}</span>
                    </li>
                  ))}
                </ul>
                <p className="rk-mono rk-muted mt-6">Build branch commit {CHECKLIST.commit}. Tests and the requests file were run again on it for this page.</p>
                <div className="mt-6 flex flex-wrap gap-3">
                  <Btn href={LINKS.checklist} ext>
                    Full checklist
                  </Btn>
                  <Btn href={LINKS.testReport} ext>
                    Test report
                  </Btn>
                </div>
              </div>
            </div>
                      </div>
        </div>
      </div>
    </section>
  )
}

/* ---------------- safety (pinned horizontal cards) ---------------- */

function Safety() {
  const rules: [string, string, Status, ReactNode][] = [
    [
      "It asks first",
      "Every recipe reads the plan back and waits for a spoken yes. A no, a mix like “haan nahin”, or silence stops it, and nothing changes. Only the Undo button acts without a yes.",
      "tested",
      <path key="a" className="ln" d="M20 60h40l14-22 14 44 14-22h38" />,
    ],
    [
      "Cloud AI you can turn off",
      "Only when cloud AI is on, which the home screen shows, do the words Bharosa explains go to its own server and Google Gemini. It can be turned off on the model screen. The scam check never sends anything.",
      "tested",
      <g key="b">
        <circle className="ln" cx="80" cy="60" r="34" />
        <path className="ln blue" d="M52 36l56 48" />
      </g>,
    ],
    [
      "It never deletes",
      "For a full phone it moves old videos to the bin, and Android asks again in its own dialog. The bin keeps them about 30 days.",
      "phone",
      <g key="c">
        <path className="ln" d="M52 34h56M60 34l6 56h28l6-56M72 34v-8h16v8" />
        <path className="ln blue" d="M70 62l8 8 14-16" />
      </g>,
    ],
    [
      "Taps only one known switch",
      "Found by its label inside Settings, never by position. It refuses two look-alike rows, and pay, send or delete labels.",
      "tested",
      <g key="d">
        <rect className="ln" x="44" y="46" width="72" height="28" rx="14" />
        <circle className="fblue" cx="102" cy="60" r="10" />
      </g>,
    ],
    [
      "Guided mode stays out of the way",
      "Where it can't press, it rings the right button, points an arrow at it and says the step aloud. It never points at pay, send or delete, and stops on lock, OTP and password screens.",
      "tested",
      <g key="e">
        <circle className="ln blue" cx="96" cy="54" r="16" />
        <path className="ln" d="M40 92l30-26M70 66l-12 1M70 66l-1 12" />
      </g>,
    ],
  ]
  return (
    <section id="safety" className="safety relative scroll-mt-16">
      <div className="rk-wrap">
        <div className="rk-sheet overflow-hidden border-t border-[var(--rule)] lg:flex lg:h-[100svh] lg:flex-col">
          <div className="grid gap-6 px-5 pt-14 pb-10 sm:px-8 lg:grid-cols-[1.4fr_1fr] lg:items-end">
            <div>
              <Label n="07" className="rk-muted">
                Safety
              </Label>
              <h2 className="rk-display rk-h2 mt-5 max-w-[14ch]">Built to ask before it acts</h2>
            </div>
            <p className="rk-lead lg:justify-self-end">An elder has to trust a helper that never surprises them. These rules live in the code and have tests.</p>
          </div>
          <div className="safety-track flex flex-col border-t border-[var(--rule)] lg:flex-1 lg:flex-row">
            {rules.map(([t, d, s, art], i) => (
              <article key={t} className="flex shrink-0 flex-col border-b border-[var(--rule)] lg:w-[34vw] lg:max-w-[480px] lg:border-r lg:border-b-0">
                <div className="flex items-center justify-between border-b border-[var(--rule)] px-5 py-3 sm:px-8">
                  <span className="rk-mono rk-muted">[0{i + 1}]</span>
                  <Tag s={s} />
                </div>
                <svg viewBox="0 0 160 120" className="rk-art mx-auto h-36 w-48 lg:my-auto" aria-hidden="true">
                  {art}
                </svg>
                <div className="border-t border-[var(--rule)] px-5 py-6 sm:px-8">
                  <h3 className="rk-display rk-h3">{t}</h3>
                  <p className="rk-body mt-3">{d}</p>
                </div>
              </article>
            ))}
          </div>
        </div>
      </div>
    </section>
  )
}

/* ---------------- who it's for ---------------- */

/* ---------------- download CTA ---------------- */

/* ---------------- footer ---------------- */

function Footer() {
  const cols: [string, [string, string][]][] = [
    ["On this page", [["Film", "#film"], ["How it works", "#how"], ["Try it", "#try"], ["Download", "#download"]]],
    ["Proof", [["Feature checklist", LINKS.checklist], ["Test report", LINKS.testReport], ["Code", LINKS.repo]]],
    ["More", [["Pitch deck", LINKS.deck], ["Team video", LINKS.teamVideo], ["Demo video", "#film"], ["Concept demo", LINKS.conceptDemo]]],
  ]
  return (
    <footer>
      <div className="rk-wrap">
        <div className="rk-sheet border-t border-[var(--rule)]">
          <div className="grid lg:grid-cols-[1.3fr_1fr_1fr_1fr]">
            <div className="border-b border-[var(--rule)] px-5 py-8 sm:px-8 lg:border-r lg:border-b-0">
              <p className="rk-display text-[clamp(1.5rem,2.2vw,2rem)] leading-[0.95] tracking-[-0.04em]">Bharosa means trust.</p>
              <p className="rk-body mt-3 max-w-[30ch]">Say what's wrong, in your own language, and the phone fixes itself.</p>
            </div>
            {cols.map(([h, links]) => (
              <div key={h} className="border-b border-[var(--rule)] px-5 py-8 sm:px-8 lg:border-r lg:border-b-0 lg:last:border-r-0">
                <p className="rk-mono rk-muted">{h}</p>
                <ul className="mt-4 grid gap-2">
                  {links.map(([t, href]) => (
                    <li key={t}>
                      <a href={href} {...(href.startsWith("http") ? { target: "_blank", rel: "noreferrer" } : {})} className="text-[14px] transition-colors hover:text-[var(--blue)]">
                        {t}
                      </a>
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </div>
          <div className="border-t border-[var(--rule)] px-5 pt-10 pb-4 sm:px-8">
            <Wordmark />
          </div>
          <div className="flex flex-wrap items-center justify-between gap-3 border-t border-[var(--rule)] px-5 py-4 sm:px-8">
            <p className="rk-mono rk-muted">Bharosa · iQOO Builders Cup 2026 · Smart Living · Rev G · 20 Dec 2026</p>
            <p className="rk-mono rk-muted normal-case">Illustrations are drawings, not photos of a device. Figures marked as targets are not measured yet.</p>
          </div>
        </div>
      </div>
    </footer>
  )
}


/* ---------------- loading screen (drafting sheet that draws itself) ---------------- */

// Shared between the loading screen and the page's motion: the page's opening
// timeline waits, paused, until the loading screen has wiped away.
const M: { lenis?: Lenis; hero?: gsap.core.Timeline; loaded?: boolean } = {}
function startPage() {
  M.loaded = true
  M.lenis?.start()
  M.hero?.play()
  ;(window as unknown as { __rkStarted?: boolean }).__rkStarted = true
  window.dispatchEvent(new Event("rk:start"))
}

function Loader() {
  const ref = useRef<HTMLDivElement>(null)
  const [gone, setGone] = useState(false)
  const steps = ["Load the sheet", "Draw the phone", "List the tested fixes", "Mark what is tested", "Set the yes gate", "Label the cloud AI", "Ready"]
  useLayoutEffect(() => {
    const el = ref.current
    if (!el) return
    const reduced = window.matchMedia("(prefers-reduced-motion: reduce)").matches
    const finish = () => {
      setGone(true)
      startPage()
    }
    if (reduced) {
      const id = window.setTimeout(finish, 400)
      return () => window.clearTimeout(id)
    }
    const fonts = Promise.race([document.fonts.ready, new Promise((r) => window.setTimeout(r, 2500))])
    const ctx = gsap.context(() => {
      const pct = el.querySelector<HTMLElement>(".ld-pct")!
      const xs = el.querySelector<HTMLElement>(".ld-x")!
      const ys = el.querySelector<HTMLElement>(".ld-y")!
      const counter = { v: 0 }
      const title = SplitText.create(el.querySelector(".ld-title"), { type: "lines", mask: "lines" })
      const strokes = el.querySelectorAll(".ld-art .ln:not(.dash), .ld-art .ln2, .ld-art .dim:not(.dash)")
      const fills = el.querySelectorAll(".ld-art .fblue, .ld-art .fink, .ld-art text, .ld-art .hatch, .ld-art [fill^='url']")
      gsap.set(fills, { autoAlpha: 0 })
      const tl = gsap.timeline({ paused: true })
      tl.to(counter, {
        v: 100,
        duration: 2.6,
        ease: "power2.inOut",
        onUpdate: () => {
          const v = Math.round(counter.v)
          pct.textContent = `${v}%`
          xs.textContent = String(Math.round(240 + v * 9.31))
          ys.textContent = String(Math.round(1131 - v * 4.2))
        },
      })
        .fromTo(".ld-bar", { scaleX: 0 }, { scaleX: 1, duration: 2.6, ease: "power2.inOut" }, 0)
        .from(".ld-rule", { scaleX: 0, transformOrigin: "left", duration: 0.9, ease: "expo.out", stagger: 0.08 }, 0)
        .from(".ld-vrule", { scaleY: 0, transformOrigin: "top", duration: 0.9, ease: "expo.out" }, 0.1)
        .from(strokes, { drawSVG: 0, duration: 1.6, ease: "power2.inOut", stagger: { amount: 0.9 } }, 0.15)
        .to(fills, { autoAlpha: 1, duration: 0.5, stagger: { amount: 0.4 } }, 1.7)
        .from(title.lines, { yPercent: 110, duration: 0.9, ease: "expo.out", stagger: 0.08 }, 0.35)
        .from(".ld-spec > *", { autoAlpha: 0, y: 6, duration: 0.3, stagger: 0.06 }, 0.5)
        .from(".ld-step", { autoAlpha: 0, duration: 0.15, stagger: 0.3 }, 0.6)
      tl.play()
      Promise.all([fonts, new Promise((r) => tl.eventCallback("onComplete", r))]).then(() => {
        gsap
          .timeline({ onComplete: finish })
          .to(".ld-fade", { autoAlpha: 0, duration: 0.4, ease: "power2.in" })
          .to(el, { yPercent: -100, duration: 0.9, ease: "expo.inOut" }, "-=0.05")
      })
    }, el)
    return () => ctx.revert()
  }, [])
  if (gone) return null
  return (
    <div ref={ref} className="rk-loader" role="status" aria-label="Loading Bharosa">
      <div className="rk-paper !absolute" aria-hidden="true" />
      <div className="ld-fade absolute inset-0">
        {/* rules and the crosshair */}
        <span className="ld-rule absolute top-[52%] right-0 left-0 h-px bg-[var(--rule)]" />
        <span className="ld-rule absolute top-[18%] right-0 left-0 h-px border-t border-dashed border-[var(--rule)]" />
        <span className="ld-vrule absolute top-0 bottom-0 left-[62%] w-px bg-[var(--rule)]" />
        <span className="ld-bar absolute top-[52%] left-0 h-px w-full origin-left bg-[var(--blue)]" />
        <span className="ld-pct rk-mono absolute top-[52%] left-5 mt-2 text-[var(--blue)]">0%</span>
        <div className="rk-mono rk-muted absolute top-5 left-5 grid gap-1 sm:left-8">
          <span>
            X: <span className="ld-x">240</span> px
          </span>
          <span>
            Y: <span className="ld-y">1131</span> px
          </span>
        </div>
        <span className="rk-mono rk-muted absolute top-5 right-5 sm:right-8">DWG BHR-01 · Sheet 1 of 1</span>

        {/* the drawing */}
        <div className="ld-art absolute inset-x-0 top-[6%] mx-auto h-[62svh] max-w-[760px]">
          <IsoPhone kind="fix" sun={false} className="h-full w-full" />
        </div>

        {/* title and the spec sheet */}
        <div className="absolute right-5 bottom-6 left-5 flex flex-col gap-6 sm:right-8 sm:left-8 lg:flex-row lg:items-end lg:justify-between">
          <p className="ld-title rk-display text-[clamp(1.8rem,3.4vw,3rem)] leading-[0.95] tracking-[-0.045em]">
            Bharosa.
            <br />
            The phone that
            <br />
            fixes itself.
          </p>
          <div className="hidden gap-10 sm:flex">
            <div className="ld-spec rk-mono grid w-[300px] gap-1.5 text-[10px]">
              <p className="border-b border-dashed border-[var(--rule)] pb-1.5">Welcome to Bharosa</p>
              <p className="grid grid-cols-[72px_10px_1fr]"><span className="rk-muted">Type</span><span>:</span><span>Offline voice helper for elders</span></p>
              <p className="grid grid-cols-[72px_10px_1fr]"><span className="rk-muted">Event</span><span>:</span><span>iQOO Builders Cup 2026 · Smart Living</span></p>
              <p className="grid grid-cols-[72px_10px_1fr]"><span className="rk-muted">Focus</span><span>:</span><span>Fixing phone problems after a spoken yes</span></p>
              <p className="grid grid-cols-[72px_10px_1fr]"><span className="rk-muted">Build</span><span>:</span><span>Round 2 prototype, multilingual</span></p>
            </div>
            <ol className="rk-mono grid content-start gap-1 text-[10px]">
              {steps.map((t, i) => (
                <li key={t} className="ld-step">
                  <span className="rk-blue">00{i + 1}</span> {t}
                </li>
              ))}
            </ol>
          </div>
        </div>
      </div>
    </div>
  )
}

/* ---------------- motion ---------------- */

function useMotion(root: React.RefObject<HTMLDivElement | null>) {
  useLayoutEffect(() => {
    const reduced = window.matchMedia("(prefers-reduced-motion: reduce)").matches
    if (reduced || !root.current) return
    const lenis = new Lenis({ duration: 1.1, smoothWheel: true })
    M.lenis = lenis
    if (!M.loaded) lenis.stop()
    lenis.on("scroll", ScrollTrigger.update)
    const raf = (t: number) => lenis.raf(t * 1000)
    gsap.ticker.add(raf)
    gsap.ticker.lagSmoothing(0)
    // Anchor links go through Lenis so the smooth scroll stays in step.
    const onClick = (e: MouseEvent) => {
      const a = (e.target as HTMLElement).closest("a[href^='#']") as HTMLAnchorElement | null
      if (!a) return
      const id = a.getAttribute("href")!
      const el = id === "#top" ? document.body : document.querySelector(id)
      if (!el) return
      e.preventDefault()
      lenis.scrollTo(el as HTMLElement, { offset: id === "#top" ? 0 : -56 })
      history.replaceState(null, "", id)
    }
    document.addEventListener("click", onClick)

    const ctx = gsap.context(() => {
      // Hero: headline rises line by line, the drawing draws itself, the sun grows.
      const h1 = SplitText.create(".hero-h1", { type: "lines", mask: "lines" })
      const tl = gsap.timeline({ paused: !M.loaded, delay: 0.05 })
      M.hero = tl
      tl.from(h1.lines, { yPercent: 110, duration: 1, ease: "expo.out", stagger: 0.08 })
        .from(".hero-fade", { autoAlpha: 0, y: 18, duration: 0.8, ease: "power3.out", stagger: 0.08 }, 0.25)
        .from(".hero-art .rk-draw .dash", { autoAlpha: 0, duration: 1.2 }, 0.6)
        .from(".hero-art .rk-sun", { scale: 0, transformOrigin: "50% 50%", duration: 1.2, ease: "expo.out" }, 0.15)
        .from(".hero-art .rk-draw path:not(.dash), .hero-art .rk-draw circle:not(.dash)", { drawSVG: 0, duration: 1.4, ease: "power2.inOut", stagger: 0.03 }, 0.2)

      // Section headlines rise line by line as they come in.
      gsap.utils.toArray<HTMLElement>(".split-lines").forEach((el) => {
        const s = SplitText.create(el, { type: "lines", mask: "lines" })
        gsap.from(s.lines, { yPercent: 105, duration: 0.9, ease: "expo.out", stagger: 0.07, scrollTrigger: { trigger: el, start: "top 85%" } })
      })
      gsap.utils.toArray<HTMLElement>("[data-rv]").forEach((el) => {
        gsap.from(el, { autoAlpha: 0, y: 24, duration: 0.9, ease: "power3.out", scrollTrigger: { trigger: el, start: "top 88%" } })
      })
      gsap.utils.toArray<SVGElement>(".rk-prob .ico .ln:not(.dash), .rk-prob .ico .ln2").forEach((p) => {
        gsap.from(p, { drawSVG: 0, duration: 1.2, ease: "power2.inOut", scrollTrigger: { trigger: p.closest(".rk-prob")!, start: "top 80%" } })
      })
      gsap.from(".built-seg", { scaleX: 0, transformOrigin: "left", duration: 1, ease: "expo.out", stagger: 0.1, scrollTrigger: { trigger: ".built-bar", start: "top 85%" } })

      const mm = gsap.matchMedia()
      mm.add("(min-width: 1024px)", () => {
        // The fix plan draws itself, then the four steps light up in order.
        gsap.set(".map-tag", { autoAlpha: 0, scale: 0.6, transformOrigin: "50% 50%" })
        gsap.set(".map-step", { opacity: 0.25 })
        const mp = gsap.timeline({ scrollTrigger: { trigger: ".map", start: "top top", end: "+=220%", scrub: 0.6, pin: true } })
        mp.from(".map-draw path:not(.dash), .map-draw rect, .map-draw circle:not(.dash)", { drawSVG: 0, duration: 2, stagger: 0.02, ease: "none" })
        const steps = gsap.utils.toArray<HTMLElement>(".map-step")
        steps.forEach((s, i) => {
          mp.to(`.map-tag.t${i + 1}`, { autoAlpha: 1, scale: 1, duration: 0.4, ease: "back.out(2)" }).to(s, { opacity: 1, duration: 0.4 }, "<")
          if (i > 0) mp.to(steps[i - 1], { opacity: 0.45, duration: 0.4 }, "<")
          mp.to({}, { duration: 0.4 })
        })

        // Safety cards slide sideways while the section is held.
        const track = document.querySelector<HTMLElement>(".safety-track")
        if (track) {
          const dist = () => Math.max(0, track.scrollWidth - track.clientWidth)
          gsap.to(track, {
            x: () => -dist(),
            ease: "none",
            scrollTrigger: { trigger: ".safety", start: "top top", end: () => `+=${dist() + 200}`, scrub: 0.6, pin: true, invalidateOnRefresh: true },
          })
        }
      })
    }, root)

    return () => {
      ctx.revert()
      document.removeEventListener("click", onClick)
      gsap.ticker.remove(raf)
      lenis.destroy()
      M.lenis = undefined
      M.hero = undefined
    }
  }, [root])
}

export default function Remake() {
  const root = useRef<HTMLDivElement>(null)
  useMotion(root)
  return (
    <div ref={root} className="rk">
      <div className="rk-paper" aria-hidden="true" />
      <Loader />
      <Header />
      <main>
        <Hero />
        <Intro />
        <SubmissionLinks />
        <Problems />
        <HowMap />
        <Replay />
        <Built />
        <Safety />
      </main>
      <Footer />
    </div>
  )
}
