import { useEffect, useState } from "react"
import { ArrowDown, Check, Code2, Download, Mic, X } from "lucide-react"
import { Button } from "@/components/ui/button"
import { LINKS } from "@/content"
import { cn } from "@/lib/utils"
import { Mark } from "./common"
import { FixedScreen, IPhone, ListenScreen } from "./Phone"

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
    <header className={cn("fixed inset-x-0 top-0 z-50 bg-black/70 backdrop-blur-xl backdrop-saturate-150 transition-[border-color]", scrolled ? "border-b" : "border-b border-transparent")}>
      <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-5 sm:px-8">
        <a href="#top" className="flex items-center gap-2.5 font-semibold tracking-tight">
          <Mark className="size-7" />
          <span className="text-[17px]">Bharosa</span>
        </a>
        <nav className="hidden items-center gap-6 lg:flex" aria-label="Sections">
          {NAV.map(([label, href]) => (
            <a key={href} href={href} className="text-sm text-muted-foreground transition-colors hover:text-foreground">
              {label}
            </a>
          ))}
        </nav>
        <div className="flex items-center gap-4">
          <a href={LINKS.repo} target="_blank" rel="noreferrer" className="hidden items-center gap-1.5 text-sm text-muted-foreground transition-colors hover:text-foreground sm:inline-flex">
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
    <section id="top" className="sheet relative overflow-hidden">
      <div className="hero-glow" aria-hidden />
      <div className="mx-auto max-w-6xl px-5 pt-32 pb-20 text-center sm:px-8 sm:pt-40 sm:pb-28">
        <div className="hero-in">
          <p className="inline-flex items-center gap-2 rounded-full border border-white/10 bg-white/[0.04] px-4 py-1.5 text-[13px] text-muted-foreground backdrop-blur">
            <span className="size-1.5 rounded-full bg-(--cyan)" aria-hidden />
            iQOO Builders Cup 2026 · Smart Living · Round 2 prototype
          </p>
          <h1 className="text-shine mx-auto mt-7 max-w-4xl text-[2.9rem] leading-[1.02] font-semibold tracking-[-0.035em] text-balance sm:text-7xl lg:text-[5.5rem]">
            The phone that fixes itself when an elder asks.
          </h1>
          <p className="mx-auto mt-7 max-w-2xl text-lg text-pretty text-muted-foreground sm:text-xl">
            Say what's wrong in <span className="font-indic text-foreground">తెలుగు</span>, <span className="font-indic text-foreground">हिंदी</span> or
            English. Bharosa finds the cause on the phone, asks a spoken yes, fixes it and checks that it held. <span className="text-foreground">No internet needed.</span>
          </p>
          <div className="mt-10 flex flex-wrap items-center justify-center gap-3">
            <Button asChild size="lg" className="h-12 px-7 text-base shadow-[0_0_40px_-8px_rgba(106,168,255,0.7)]">
              <a href="#download">
                <Download className="size-5" /> Download the APK
              </a>
            </Button>
            <Button asChild variant="ghost" size="lg" className="h-12 px-6 text-base text-(--cyan) hover:bg-white/5 hover:text-white">
              <a href="#how">See how it works ›</a>
            </Button>
          </div>
        </div>
        <div className="relative mx-auto mt-20 flex max-w-5xl items-start justify-center sm:mt-24">
          <figure className="hero-in hidden w-[17.5rem] shrink-0 translate-x-10 translate-y-12 -rotate-[5deg] opacity-90 lg:block [animation-delay:260ms]">
            <IPhone time="8:01"><ListenScreen /></IPhone>
          </figure>
          <PhoneMock />
          <figure className="hero-in hidden w-[17.5rem] shrink-0 -translate-x-10 translate-y-12 rotate-[5deg] opacity-90 lg:block [animation-delay:380ms]">
            <IPhone time="8:03"><FixedScreen /></IPhone>
          </figure>
        </div>
        <p className="hero-in mt-8 text-xs text-muted-foreground">Illustrations of the app's steps, not screenshots of the app</p>
        <dl className="hero-in mx-auto mt-16 grid max-w-3xl grid-cols-3 gap-4 border-t border-white/10 pt-10">
          {[
            ["0", "network permissions"],
            ["1", "spoken yes before each change"],
            ["3", "languages, in script or Roman"],
          ].map(([n, t]) => (
            <div key={t}>
              <dt className="text-4xl font-semibold tracking-tight tabular-nums sm:text-5xl">{n}</dt>
              <dd className="mt-2 text-[13px] leading-snug text-muted-foreground sm:text-sm">{t}</dd>
            </div>
          ))}
        </dl>
        <a href="#download" className="mt-14 inline-block text-muted-foreground transition-colors hover:text-(--cyan)" aria-label="Scroll to download">
          <ArrowDown className="size-5" />
        </a>
      </div>
    </section>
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
    <figure className="hero-in relative z-10 w-full max-w-[20rem] shrink-0 text-left [animation-delay:120ms]">
      <IPhone time="8:02">
          <div className="flex h-[36rem] flex-col px-5 pt-6 pb-8">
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
            <div className="mt-auto flex justify-center pt-5">
              <span className="grid size-14 place-items-center rounded-full bg-primary text-white">
                <Mic className="size-6" />
              </span>
            </div>
            <p className="relative mt-4 text-center text-[11px] text-muted-foreground">
              Bharosa network calls: 0
            </p>
          </div>
      </IPhone>
    </figure>
  )
}
