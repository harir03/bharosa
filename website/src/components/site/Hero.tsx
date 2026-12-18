import { useEffect, useState } from "react"
import { Code2, Download, PlayCircle, WifiOff, ShieldCheck, Languages } from "lucide-react"
import { Button } from "@/components/ui/button"
import { Badge } from "@/components/ui/badge"
import { DotPattern } from "@/components/magicui/dot-pattern"
import { WordRotate } from "@/components/magicui/word-rotate"
import { ShimmerButton } from "@/components/magicui/shimmer-button"
import { AnimatedShinyText } from "@/components/magicui/animated-shiny-text"
import { BlurFade } from "@/components/magicui/blur-fade"
import { NumberTicker } from "@/components/magicui/number-ticker"
import { CHECKLIST, LINKS } from "@/content"
import { cn } from "@/lib/utils"

const NAV = [
  ["Problem", "#problem"],
  ["How it works", "#how"],
  ["Try it", "#demo"],
  ["What's built", "#built"],
  ["Safety", "#safety"],
  ["Business", "#business"],
  ["Download", "#download"],
] as const

export function Nav() {
  const [scrolled, setScrolled] = useState(false)
  useEffect(() => {
    const on = () => setScrolled(window.scrollY > 12)
    on()
    window.addEventListener("scroll", on, { passive: true })
    return () => window.removeEventListener("scroll", on)
  }, [])
  return (
    <header
      className={cn(
        "fixed inset-x-0 top-0 z-50 transition-all",
        scrolled ? "border-b bg-background/85 backdrop-blur-md" : "bg-transparent",
      )}
    >
      <div className="mx-auto flex h-16 max-w-6xl items-center justify-between px-5 sm:px-8">
        <a href="#top" className="flex items-center gap-2 font-bold tracking-tight">
          <img src="/favicon.svg" alt="" className="size-8" />
          <span className="text-lg">Bharosa</span>
          <span className="hidden font-indic text-sm font-normal text-muted-foreground sm:inline">భరోసా · भरोसा</span>
        </a>
        <nav className="hidden items-center gap-1 lg:flex" aria-label="Sections">
          {NAV.map(([label, href]) => (
            <a key={href} href={href} className="rounded-full px-3 py-1.5 text-sm text-muted-foreground transition hover:bg-muted hover:text-foreground">
              {label}
            </a>
          ))}
        </nav>
        <Button asChild size="sm" className="rounded-full">
          <a href="#download"><Download className="size-4" /> Get the app</a>
        </Button>
      </div>
    </header>
  )
}

export function Hero() {
  return (
    <section id="top" className="relative overflow-hidden pt-28 pb-16 sm:pt-36 sm:pb-24">
      <DotPattern className="text-primary/15 [mask-image:radial-gradient(640px_circle_at_30%_30%,white,transparent)]" />
      <div className="relative mx-auto grid max-w-6xl items-center gap-12 px-5 sm:px-8 lg:grid-cols-[1.15fr_0.85fr]">
        <div>
          <BlurFade>
            <Badge variant="outline" className="rounded-full border-primary/25 bg-card px-3 py-1">
              <AnimatedShinyText className="mx-0 text-xs font-medium text-ink-2">
                iQOO Builders Cup 2026 · Smart Living track · Round 2 prototype
              </AnimatedShinyText>
            </Badge>
          </BlurFade>
          <BlurFade delay={0.08}>
            <h1 className="mt-6 text-4xl leading-[1.05] font-extrabold tracking-tight text-balance sm:text-6xl">
              The phone that fixes itself when an elder asks.
            </h1>
          </BlurFade>
          <BlurFade delay={0.16}>
            <div className="mt-5 flex flex-wrap items-baseline gap-x-2 text-xl text-ink-2 sm:text-2xl">
              <span>Say what's wrong</span>
              <WordRotate
                className="font-indic font-semibold text-primary"
                words={["in Telugu.", "हिंदी में।", "in English.", "తెలుగులో.", "in Hindi."]}
                duration={2200}
              />
            </div>
            <p className="mt-4 max-w-xl text-lg text-pretty text-muted-foreground">
              Bharosa finds why the phone broke and fixes it, offline, after a spoken yes. Silent calls, missing WhatsApp
              messages, a full phone, a nightly BP tablet alarm, the eye doctor on Friday.
            </p>
          </BlurFade>
          <BlurFade delay={0.24}>
            <div className="mt-8 flex flex-wrap items-center gap-3">
              <a href="#download">
                <ShimmerButton background="#0e7c6b" shimmerColor="#ffe4a8" className="h-12 px-6 text-base font-semibold">
                  <Download className="mr-2 size-5" /> Download the APK
                </ShimmerButton>
              </a>
              <Button asChild variant="outline" size="lg" className="h-12 rounded-full bg-card px-5 text-base">
                <a href="#demo"><PlayCircle className="size-5" /> Try the walkthrough</a>
              </Button>
              <Button asChild variant="ghost" size="lg" className="h-12 rounded-full px-4 text-base">
                <a href={LINKS.repo} target="_blank" rel="noreferrer"><Code2 className="size-5" /> Code</a>
              </Button>
            </div>
          </BlurFade>
          <BlurFade delay={0.32}>
            <ul className="mt-10 grid max-w-xl grid-cols-3 gap-3 text-sm">
              {[
                [WifiOff, "No internet permission"],
                [ShieldCheck, "A spoken yes before every change"],
                [Languages, "Telugu, Hindi, English"],
              ].map(([Icon, t]) => {
                const I = Icon as typeof WifiOff
                return (
                  <li key={t as string} className="flex flex-col gap-2 rounded-xl border bg-card/70 p-3">
                    <I className="size-5 text-primary" aria-hidden />
                    <span className="leading-snug font-medium">{t as string}</span>
                  </li>
                )
              })}
            </ul>
          </BlurFade>
        </div>
        <BlurFade delay={0.2} className="relative mx-auto w-full max-w-sm">
          <div className="absolute -inset-6 -z-10 rounded-[3rem] bg-gradient-to-br from-secondary via-transparent to-accent blur-2xl" />
          <img
            src="/img/phone_fix.png"
            alt="Concept screen: Bharosa finds that WhatsApp notifications are off and offers to turn them on"
            className="w-full drop-shadow-2xl"
            width={1307}
            height={2560}
          />
          <p className="mt-2 text-center text-xs text-muted-foreground">Concept screen from the deck, not a photo of the app</p>
        </BlurFade>
      </div>
    </section>
  )
}

export function Stats() {
  const items = [
    { n: 149, suf: " million", label: "Indians aged 60 and over in 2022", src: "UNFPA India Ageing Report 2023" },
    { n: 347, suf: " million", label: "projected by 2050, about 1 in 5 Indians", src: "UNFPA India Ageing Report 2023" },
    { n: CHECKLIST.tests, suf: "", label: "automated tests passing on the app's core logic", src: `build/prototype-1, ${CHECKLIST.date}` },
    { n: 0, suf: "", label: "network permissions in the app", src: "checked in the app manifest" },
  ]
  return (
    <div className="border-y bg-card/60">
      <div className="mx-auto grid max-w-6xl grid-cols-2 gap-px px-5 sm:px-8 lg:grid-cols-4">
        {items.map((it) => (
          <div key={it.label} className="py-8 pr-4">
            <div className="text-3xl font-extrabold tracking-tight text-foreground tabular-nums sm:text-4xl">
              {it.n === 0 ? "0" : <NumberTicker value={it.n} className="text-foreground" />}
              <span className="text-xl font-bold sm:text-2xl">{it.suf}</span>
            </div>
            <p className="mt-1 text-sm font-medium">{it.label}</p>
            <p className="mt-1 text-xs text-muted-foreground">{it.src}</p>
          </div>
        ))}
      </div>
    </div>
  )
}
