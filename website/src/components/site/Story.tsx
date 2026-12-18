import { forwardRef, useRef, type ReactNode } from "react"
import { Layers, ListChecks, MessageCircleQuestion, Mic, Ear, Route, ShieldCheck, Hand, ScanSearch, Volume2 } from "lucide-react"
import { Card, CardContent, CardHeader, CardTitle, CardDescription } from "@/components/ui/card"
import { AnimatedBeam } from "@/components/magicui/animated-beam"
import { BlurFade } from "@/components/magicui/blur-fade"
import { Section, StatusBadge } from "./common"
import type { Status } from "@/content"
import { cn } from "@/lib/utils"

export function Problem() {
  const cards = [
    { icon: Layers, t: "The fix is buried", d: "When messages stop or calls go quiet, the fix is a switch several screens deep, in English menus." },
    { icon: ListChecks, t: "Daily tasks take many apps", d: "A repeating medicine alarm or a doctor's visit in the calendar means several apps and steps." },
    { icon: MessageCircleQuestion, t: "Help pages only explain", d: "Help pages and chatbots say where to tap, mostly in English, and need the internet, which is often what's broken." },
  ]
  return (
    <Section
      id="problem"
      eyebrow="The problem"
      title="A small phone problem shouldn't mean waiting for family"
      lead="Lakshmi, 67, a retired teacher in Vijayawada, speaks Telugu and reads little English. Her son in Bengaluru fixes her phone on video calls. (An illustrative persona, not a real user.)"
    >
      <div className="grid gap-8 lg:grid-cols-[1fr_1.1fr] lg:items-center">
        <div className="grid gap-4">
          {cards.map((c, i) => (
            <BlurFade key={c.t} inView delay={i * 0.06}>
              <Card className="flex-row items-start gap-4 p-5">
                <div className="grid size-11 shrink-0 place-items-center rounded-xl bg-accent text-accent-foreground">
                  <c.icon className="size-5" aria-hidden />
                </div>
                <div>
                  <h3 className="font-semibold">{c.t}</h3>
                  <p className="mt-1 text-sm text-muted-foreground">{c.d}</p>
                </div>
              </Card>
            </BlurFade>
          ))}
          <div className="grid grid-cols-3 gap-3 pt-2">
            {[
              ["Monday", "“My WhatsApp messages stopped coming.”"],
              ["Every night", "“Did I take my BP tablet?”"],
              ["Friday", "“When is my eye doctor?”"],
            ].map(([d, q]) => (
              <div key={d} className="rounded-xl border border-dashed bg-card/60 p-3">
                <p className="text-xs font-semibold tracking-wide text-primary uppercase">{d}</p>
                <p className="mt-1 text-sm leading-snug">{q}</p>
              </div>
            ))}
          </div>
        </div>
        <BlurFade inView delay={0.1}>
          <figure>
            <img src="/img/maze.png" alt="Four stacked settings screens: Settings, Apps, WhatsApp, Notifications" className="w-full" width={1867} height={1627} />
            <figcaption className="mt-2 text-center text-sm text-muted-foreground">One fix, four screens deep: Settings › Apps › WhatsApp › Notifications</figcaption>
          </figure>
        </BlurFade>
      </div>
    </Section>
  )
}

const Node = forwardRef<HTMLDivElement, { icon: typeof Mic; label: string; sub: string; s: Status; className?: string }>(
  ({ icon: Icon, label, sub, s, className }, ref) => (
    <div className={cn("relative z-10 flex w-full flex-col items-center text-center", className)}>
      <div ref={ref} className="grid size-14 place-items-center rounded-2xl border-2 bg-card shadow-sm sm:size-16">
        <Icon className="size-6 text-primary" aria-hidden />
      </div>
      <p className="mt-3 text-sm font-semibold">{label}</p>
      <p className="mt-0.5 min-h-10 text-xs leading-snug text-muted-foreground">{sub}</p>
      <StatusBadge s={s} className="mt-2 scale-90" />
    </div>
  ),
)
Node.displayName = "Node"

export function HowItWorks() {
  const box = useRef<HTMLDivElement>(null)
  const r = [useRef<HTMLDivElement>(null), useRef<HTMLDivElement>(null), useRef<HTMLDivElement>(null), useRef<HTMLDivElement>(null), useRef<HTMLDivElement>(null), useRef<HTMLDivElement>(null), useRef<HTMLDivElement>(null)]
  const steps: { icon: typeof Mic; label: string; sub: string; s: Status }[] = [
    { icon: Mic, label: "Listen", sub: "Side key, tile or floating mic", s: "phone" },
    { icon: Ear, label: "Hear", sub: "Silero VAD + IndicConformer, offline", s: "phone" },
    { icon: Route, label: "Pick a recipe", sub: "Keywords tested; Gemma built, not run yet", s: "tested" },
    { icon: ShieldCheck, label: "Ask a yes", sub: "Reads the plan back first", s: "tested" },
    { icon: Hand, label: "Act", sub: "Intents, settings, then one tap", s: "phone" },
    { icon: ScanSearch, label: "Check", sub: "Reads the setting again", s: "tested" },
    { icon: Volume2, label: "Speak", sub: "Android voice + big captions", s: "phone" },
  ]
  const ladder: { t: string; d: string; s: Status }[] = [
    { t: "1. A small Gemma model on the phone", d: "Gemma 4 E2B (Apache-2.0) on LiteRT-LM picks one tested recipe and fills its details. Its answer is checked before use, and keywords win on a clash (tested). The engine has not run on a phone yet.", s: "phone" },
    { t: "2. Meaning match", d: "A small embedding model finds the closest recipe without a language model.", s: "notbuilt" },
    { t: "3. Keyword matcher in three scripts", d: `Telugu, Hindi and English, written in their own script or in Roman letters. 91 of 92 test requests pick the right recipe.`, s: "tested" },
    { t: "4. Big buttons", d: "If nothing matches, the elder taps the problem from a short list. The logic is tested; the screen needs a phone.", s: "tested" },
  ]
  return (
    <Section
      id="how"
      eyebrow="How it works"
      title="Listen, pick, ask, act, check, speak. All on the phone."
      lead="Bharosa never invents steps. It only picks one recipe from a fixed list of tested fixes, asks a spoken yes, carries it out, then reads the phone again to make sure it worked."
    >
      <div ref={box} className="relative rounded-3xl border bg-card/60 p-6 sm:p-10">
        <div className="grid grid-cols-2 gap-y-10 sm:grid-cols-4 lg:grid-cols-7 lg:gap-x-2">
          {steps.map((st, i) => (
            <Node key={st.label} ref={r[i]} {...st} />
          ))}
        </div>
        <div className="hidden lg:block">
          {r.slice(0, -1).map((from, i) => (
            <AnimatedBeam
              key={i}
              containerRef={box}
              fromRef={from}
              toRef={r[i + 1]}
              pathColor="#0e7c6b"
              pathOpacity={0.15}
              gradientStartColor="#0e7c6b"
              gradientStopColor="#f2a516"
              duration={4}
              delay={i * 0.35}
              curvature={0}
            />
          ))}
        </div>
        <p className="mt-8 text-center text-sm text-muted-foreground">
          The app asks for no INTERNET permission, so nothing the elder says leaves the phone through Bharosa.
          The badges show what is true today, from the build branch's feature checklist.
        </p>
      </div>

      <div className="mt-12 grid gap-6 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle>Recipes first, model second</CardTitle>
            <CardDescription>Four ways to understand the request, tried in order. A hot phone skips the model.</CardDescription>
          </CardHeader>
          <CardContent className="grid gap-3">
            {ladder.map((l) => (
              <div key={l.t} className="rounded-xl border p-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <p className="font-medium">{l.t}</p>
                  <StatusBadge s={l.s} />
                </div>
                <p className="mt-1 text-sm text-muted-foreground">{l.d}</p>
              </div>
            ))}
          </CardContent>
        </Card>
        <Card>
          <CardHeader>
            <CardTitle>How it acts on the phone</CardTitle>
            <CardDescription>The gentlest way that works, and a screen tap only where Android has no other way.</CardDescription>
          </CardHeader>
          <CardContent className="grid gap-3">
            {(
              [
                ["Android intents and Settings pages", "Alarm, calendar, maps, the right Settings page", "phone"],
                ["Settings writes", "Do Not Disturb, ringer, volume, text size, brightness", "phone"],
                ["Accessibility tap, one switch", "Presses WhatsApp's notification switch after the yes, found by its label, never by position", "phone"],
                ["Guided mode", "Where it can't act, a pointer and a spoken step show which button to press", "notbuilt"],
                ["AppFunctions for vivo's agent", "Every recipe callable by the phone's own assistant", "notbuilt"],
              ] as [string, string, Status][]
            ).map(([t, d, s]) => (
              <Row key={t} t={t} d={d}>
                <StatusBadge s={s} />
              </Row>
            ))}
          </CardContent>
        </Card>
      </div>
    </Section>
  )
}

function Row({ t, d, children }: { t: string; d: string; children: ReactNode }) {
  return (
    <div className="rounded-xl border p-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <p className="font-medium">{t}</p>
        {children}
      </div>
      <p className="mt-1 text-sm text-muted-foreground">{d}</p>
    </div>
  )
}
