import { useEffect, useState } from "react"
import { ArrowDown, Check, Code2, Download, Mic, Plane, X } from "lucide-react"
import { Button } from "@/components/ui/button"
import { CHECKLIST, LINKS } from "@/content"
import { cn } from "@/lib/utils"
import { Mark } from "./common"

const NAV = [
  ["Download", "#download"],
  ["Problem", "#problem"],
  ["How it works", "#how"],
  ["Try it", "#demo"],
  ["What's built", "#built"],
  ["Safety", "#safety"],
  ["Business", "#business"],
] as const

export function Nav() {
  const [scrolled, setScrolled] = useState(false)
  useEffect(() => {
    const on = () => setScrolled(window.scrollY > 8)
    on()
    window.addEventListener("scroll", on, { passive: true })
    return () => window.removeEventListener("scroll", on)
  }, [])
  return (
    <header className={cn("fixed inset-x-0 top-0 z-50 bg-background/85 backdrop-blur transition-[border-color]", scrolled ? "border-b" : "border-b border-transparent")}>
      <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-5 sm:px-8">
        <a href="#top" className="flex items-center gap-2.5 font-semibold tracking-tight">
          <Mark className="size-7" />
          <span className="text-[17px]">Bharosa</span>
        </a>
        <nav className="hidden items-center gap-6 lg:flex" aria-label="Sections">
          {NAV.map(([label, href]) => (
            <a key={href} href={href} className="text-sm text-muted-foreground transition-colors hover:text-cyan">
              {label}
            </a>
          ))}
        </nav>
        <div className="flex items-center gap-4">
          <a href={LINKS.repo} target="_blank" rel="noreferrer" className="hidden items-center gap-1.5 text-sm text-muted-foreground transition-colors hover:text-cyan sm:inline-flex">
            <Code2 className="size-4" /> Code
          </a>
          <Button asChild size="sm" className="px-4">
            <a href="#download">
              <Download className="size-4" /> Get the app
            </a>
          </Button>
        </div>
      </div>
    </header>
  )
}

export function Hero() {
  return (
    <section id="top" className="sheet relative">
      <div className="mx-auto max-w-6xl px-5 sm:px-8">
      <div className="relative grid items-center gap-12 pt-28 pb-20 lg:min-h-[100svh] lg:grid-cols-[1.1fr_0.9fr] lg:pt-24 lg:pb-16">
        <div className="hero-in">
          <p className="spec text-cyan">iQOO Builders Cup 2026 · Smart Living · Round 2 prototype</p>
          <h1 className="mt-5 text-[2.6rem] leading-[1.05] font-semibold tracking-tight text-balance sm:text-6xl">
            The phone that fixes itself when an elder asks.
          </h1>
          <p className="mt-7 max-w-xl text-lg text-pretty text-muted-foreground sm:text-xl">
            Say what's wrong in <span className="font-indic text-foreground">తెలుగు</span>, <span className="font-indic text-foreground">हिंदी</span> or
            English. Bharosa finds the cause, asks for a spoken yes, fixes it, then checks the fix held. It all runs on the phone, with no internet.
          </p>
          <div className="mt-9 flex flex-wrap items-center gap-3">
            <Button asChild size="lg" className="h-12 px-6 text-base">
              <a href="#download">
                <Download className="size-5" /> Download the APK
              </a>
            </Button>
            <Button asChild variant="outline" size="lg" className="h-12 border-foreground/60 bg-transparent px-5 text-base">
              <a href="#film">Watch the 30-second intro</a>
            </Button>
          </div>
          <dl className="mt-14 grid max-w-xl grid-cols-2 gap-x-6 gap-y-5 border-t border-(--border) pt-6 text-sm sm:grid-cols-4">
            {[
              ["0", "internet permissions"],
              ["1", "spoken yes before every change"],
              [String(CHECKLIST.tests), "tests passing, none skipped"],
              [`${CHECKLIST.requests.passed}/${CHECKLIST.requests.total}`, "test requests understood in Telugu, Hindi and English"],
            ].map(([n, t]) => (
              <div key={t}>
                <dt className="font-mono text-2xl font-semibold tabular-nums">{n}</dt>
                <dd className="mt-1 text-[13px] leading-snug text-muted-foreground">{t}</dd>
              </div>
            ))}
          </dl>
        </div>
        <PhoneMock />
        <a href="#download" className="absolute bottom-4 left-1/2 hidden -translate-x-1/2 text-muted-foreground transition-colors hover:text-cyan lg:block" aria-label="Scroll to download">
          <ArrowDown className="size-5" />
        </a>
      </div>
      <IntroFilm />
      </div>
    </section>
  )
}

/** The 30-second intro film, right under the opening screen. Plays only when pressed. */
function IntroFilm() {
  return (
    <figure id="film" className="hero-in scroll-mt-20 pb-20 [animation-delay:200ms]">
      <div className="bp-frame p-2 sm:p-3">
        <div className="mb-2 flex items-center justify-between px-1 sm:mb-3">
          <span className="spec text-cyan">Intro film · 0:30</span>
          <span className="text-xs text-muted-foreground">Sound on</span>
        </div>
        <video
          className="aspect-video w-full bg-black"
          src="/video/bharosa-intro.mp4"
          poster="/video/bharosa-intro-poster.jpg"
          controls
          playsInline
          preload="none"
          aria-label="Bharosa intro film, 30 seconds"
        />
      </div>
      <figcaption className="mt-3 text-center text-xs text-muted-foreground">
        A 30-second intro to Bharosa. The phone screens in it are a prototype preview, not recordings of the app.
      </figcaption>
    </figure>
  )
}

/** An illustration of one fix, built in HTML so it matches the site's colours. */
function PhoneMock() {
  const [step, setStep] = useState(0)
  useEffect(() => {
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
      setStep(5)
      return
    }
    // Starts once the loading screen fades (main.tsx adds "ready"), then one beat per row.
    let ts: number[] = []
    const start = () => {
      ts = [700, 1300, 1900, 2600, 3500].map((t, k) => window.setTimeout(() => setStep(k + 1), t))
    }
    const root = document.documentElement
    let mo: MutationObserver | undefined
    if (root.classList.contains("ready")) start()
    else {
      mo = new MutationObserver(() => {
        if (root.classList.contains("ready")) {
          mo?.disconnect()
          start()
        }
      })
      mo.observe(root, { attributes: true, attributeFilter: ["class"] })
    }
    return () => {
      mo?.disconnect()
      ts.forEach(clearTimeout)
    }
  }, [])
  const checks: [string, boolean][] = [
    ["Airplane mode: off", true],
    ["Do Not Disturb: off", true],
    ["WhatsApp notifications: off", false],
  ]
  return (
    <figure className="hero-in mx-auto hidden w-full max-w-[21rem] lg:block [animation-delay:120ms]">
      <div className="relative rounded-[2.6rem] border-[1.5px] border-foreground/80 p-2.5">
        <div className="paper rounded-[2.1rem] bg-white">
          <div className="flex items-center justify-between px-6 pt-4 text-xs text-muted-foreground">
            <span className="font-medium text-foreground">8:02</span>
            <span className="h-5 w-20 rounded-full bg-foreground" />
            <span className="inline-flex items-center gap-1">
              <Plane className="size-3.5" /> Offline
            </span>
          </div>
          <div className="px-5 pt-5 pb-5">
            <div className="flex items-center gap-2.5">
              <img src="/favicon.svg" alt="" className="size-8" />
              <div>
                <p className="text-sm leading-tight font-semibold">Bharosa</p>
                <p className="text-xs text-muted-foreground">Fix my phone</p>
              </div>
            </div>
            <div className={cn("relative mt-5 ml-8 rounded-2xl rounded-tr-md bg-primary px-4 py-3 text-white transition-all duration-500", step >= 1 ? "opacity-100" : "translate-y-2 opacity-0")}>
              <p className="text-[11px] font-medium tracking-wide text-white/75 uppercase">You said · Telugu</p>
              <p className="mt-1 font-indic text-[17px] leading-snug font-semibold">నా వాట్సాప్ మెసేజులు రావట్లేదు</p>
              <p className="mt-1 text-xs text-white/80">My WhatsApp messages stopped coming</p>
            </div>
            <p className={cn("mt-5 text-[11px] font-semibold tracking-wide text-muted-foreground uppercase transition-opacity duration-500", step >= 2 ? "opacity-100" : "opacity-0")}>
              Reading the phone
            </p>
            <ul className="relative mt-2 grid gap-2">
              {checks.map(([t, ok], k) => (
                <li key={t} className={cn("flex items-center gap-2.5 text-sm transition-all duration-500", step >= (k < 2 ? 2 : 3) ? "opacity-100" : "translate-x-2 opacity-0")}>
                  <span className={cn("grid size-5 place-items-center rounded-full", ok ? "bg-secondary text-primary" : "bg-primary text-white")}>
                    {ok ? <Check className="size-3.5" strokeWidth={3} /> : <X className="size-3.5" strokeWidth={3} />}
                  </span>
                  <span className={ok ? "text-muted-foreground" : "font-medium"}>{t}</span>
                </li>
              ))}
            </ul>
            <div className={cn("relative mt-5 rounded-2xl border border-primary/20 bg-secondary p-4 transition-all duration-500", step >= 4 ? "opacity-100" : "translate-y-2 opacity-0")}>
              <p className="text-[15px] leading-snug font-semibold">WhatsApp notifications are off. Shall I turn them on?</p>
              <div className="mt-3 grid grid-cols-2 gap-2">
                <span className={cn("rounded-xl py-2.5 text-center text-sm font-semibold transition-colors duration-300", step >= 5 ? "bg-primary text-white" : "border border-primary bg-white text-primary")}>
                  Yes
                </span>
                <span className="rounded-xl border bg-white py-2.5 text-center text-sm font-semibold text-muted-foreground">No</span>
              </div>
            </div>
            <div className="mt-5 flex justify-center">
              <span className="grid size-14 place-items-center rounded-full bg-primary text-white">
                <Mic className="size-6" />
              </span>
            </div>
            <p className="relative mt-4 text-center text-[11px] text-muted-foreground">
              Bharosa network calls: 0
            </p>
          </div>
        </div>
      </div>
      <figcaption className="mt-4 grid gap-1.5 text-xs text-muted-foreground">
        <span className="text-center">An illustration of the steps, not a screenshot of the app</span>
      </figcaption>
    </figure>
  )
}
