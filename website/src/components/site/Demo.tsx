import { useState } from "react"
import { RotateCcw, Mic, Route, ScanSearch, ShieldQuestion, Check, Hand, ScanEye, Volume2, Video, ExternalLink } from "lucide-react"
import { Tabs, TabsList, TabsTrigger, TabsContent } from "@/components/ui/tabs"
import { Button } from "@/components/ui/button"
import { AnimatedList } from "@/components/magicui/animated-list"
import { Section } from "./common"
import { LINKS, TEST_VIDEO_URL } from "@/content"
import { cn } from "@/lib/utils"

type Lang = "te" | "hi" | "en"
type Tri = Record<Lang, string>
type Step = { kind: "heard" | "pick" | "read" | "ask" | "yes" | "act" | "check" | "say"; ms?: number; text: Tri | string }

const ICON = { heard: Mic, pick: Route, read: ScanSearch, ask: ShieldQuestion, yes: Check, act: Hand, check: ScanEye, say: Volume2 }
const LABEL = { heard: "Heard", pick: "Picked", read: "Read the phone", ask: "Asks", yes: "Elder says", act: "Did", check: "Checked", say: "Says" }

// Spoken lines are copied from the app's Kotlin source (core/fix/Sound.kt,
// AppNotif.kt, DoPlans.kt on build/prototype-1). Readout lines follow the
// app's own readout format. Timings are illustrative, not phone measurements.
const SCENARIOS: { id: string; title: string; steps: Step[] }[] = [
  {
    id: "calls",
    title: "Calls aren't ringing",
    steps: [
      { kind: "heard", text: { te: "నా ఫోన్ మోగట్లేదు", hi: "मेरा फ़ोन नहीं बज रहा", en: "My phone is not ringing" } },
      { kind: "pick", text: "CALLS_SILENT · keyword rung" },
      { kind: "read", text: "Do Not Disturb: ON · Ringer mode: normal · Ring volume: 5 / 7 → Fault: DND_ON" },
      {
        kind: "ask",
        text: {
          en: "Do Not Disturb is on, so calls are not ringing. Shall I turn it off?",
          hi: "डू नॉट डिस्टर्ब चालू है, इसलिए घंटी नहीं बज रही। क्या मैं इसे बंद कर दूँ?",
          te: "డూ నాట్ డిస్టర్బ్ ఆన్‌లో ఉంది, అందుకే కాల్ మోగట్లేదు. ఆఫ్ చేయమంటారా?",
        },
      },
      { kind: "yes", text: { te: "అవును", hi: "हाँ", en: "Yes" } },
      { kind: "act", text: "interruption filter → ALL (undo saved)" },
      { kind: "check", text: "Verify PASS · DND off, ringer normal, ring 5/7" },
      { kind: "say", text: { en: "Done. Calls will ring now.", hi: "हो गया। अब कॉल की घंटी बजेगी।", te: "అయిపోయింది. ఇప్పుడు కాల్ మోగుతుంది." } },
    ],
  },
  {
    id: "whatsapp",
    title: "WhatsApp messages stopped",
    steps: [
      { kind: "heard", text: { te: "నా వాట్సాప్ మెసేజులు రావట్లేదు", hi: "मेरे व्हाट्सऐप मैसेज नहीं आ रहे", en: "My WhatsApp messages stopped coming" } },
      { kind: "pick", text: "APP_NOTIFICATIONS · package com.whatsapp" },
      { kind: "read", text: "App: WhatsApp, installed · Do Not Disturb: off · app's switch: no public API, open its page" },
      {
        kind: "ask",
        text: {
          en: "Shall I turn on WhatsApp notifications? I will open its page and press the switch for you.",
          hi: "क्या मैं WhatsApp के नोटिफिकेशन चालू कर दूँ? मैं उसका पेज खोलकर स्विच दबा दूँगा।",
          te: "WhatsApp నోటిఫికేషన్లు ఆన్ చేయమంటారా? దాని పేజీ తెరిచి నేనే స్విచ్ నొక్కుతాను.",
        },
      },
      { kind: "yes", text: { te: "అవును", hi: "हाँ", en: "Yes" } },
      {
        kind: "act",
        text: {
          en: "I am pressing the switch now. Please don't touch the screen.",
          hi: "मैं अभी स्विच दबा रहा हूँ। कृपया स्क्रीन को न छुएँ।",
          te: "నేను ఇప్పుడు స్విచ్ నొక్కుతున్నాను. దయచేసి స్క్రీన్ తాకకండి.",
        },
      },
      { kind: "check", text: "Switch found by its label 'Allow notifications' · pressed once · read again: ON" },
      { kind: "say", text: { en: "Done. WhatsApp notifications are on.", hi: "हो गया। WhatsApp के नोटिफिकेशन चालू हैं।", te: "అయిపోయింది. WhatsApp నోటిఫికేషన్లు ఆన్ అయ్యాయి." } },
    ],
  },
  {
    id: "alarm",
    title: "A nightly BP tablet alarm",
    steps: [
      { kind: "heard", text: { te: "రోజూ రాత్రి 8కి బీపీ టాబ్లెట్ గుర్తు చేయి", hi: "हर रात 8 बजे BP की गोली याद दिलाना", en: "Remind me to take my BP tablet at 8 every night" } },
      { kind: "pick", text: "SET_ALARM · hour 20 · minute 0 · daily · label 'BP tablet'" },
      { kind: "read", text: "Plan: AlarmClock intent, 7 days, label set" },
      {
        kind: "ask",
        text: {
          en: "Shall I set an alarm for 8 PM every day, for BP tablet?",
          hi: "क्या मैं हर दिन रात 8 बजे का अलार्म लगा दूँ, BP tablet के लिए?",
          te: "ప్రతి రోజు రాత్రి 8 గంటలకు అలారం పెట్టమంటారా, BP tablet కోసం?",
        },
      },
      { kind: "yes", text: { te: "అవును", hi: "हाँ", en: "Yes" } },
      { kind: "act", text: "Alarm sent to the clock app" },
      { kind: "check", text: "Next alarm read back: 20:00, daily" },
      { kind: "say", text: { en: "Alarm set for 8 PM every day.", hi: "हर दिन रात 8 बजे का अलार्म लग गया।", te: "ప్రతి రోజు రాత్రి 8 గంటలకు అలారం పెట్టాను." } },
    ],
  },
]

const LANGS: { id: Lang; label: string }[] = [
  { id: "te", label: "తెలుగు" },
  { id: "hi", label: "हिंदी" },
  { id: "en", label: "English" },
]

function line(t: Tri | string, lang: Lang) {
  return typeof t === "string" ? t : t[lang]
}

function PhoneLog({ steps, lang, run }: { steps: Step[]; lang: Lang; run: number }) {
  return (
    <div className="relative mx-auto w-full max-w-[22rem] rounded-[2.6rem] border-[1.5px] border-foreground/80 p-2.5">
    <div className="paper overflow-hidden rounded-[2.1rem] bg-[#f5f8fd]">
      <div className="mx-auto mt-2 h-5 w-24 rounded-full bg-foreground" />
      <div className="flex items-center justify-between px-5 pt-3 pb-2 text-[11px] text-muted-foreground">
        <span className="font-semibold text-foreground">Bharosa</span>
        <span>✈ airplane mode · network calls 0</span>
      </div>
      <div className="h-[30rem] overflow-hidden px-3 pb-4">
        <AnimatedList key={`${run}-${lang}`} delay={1300} className="items-stretch gap-2">
          {steps.map((st, i) => {
            const Icon = ICON[st.kind]
            const big = st.kind === "ask" || st.kind === "say" || st.kind === "heard"
            return (
              <div
                key={i}
                className={cn(
                  "rounded-2xl border bg-white p-3",
                  st.kind === "ask" && "border-primary bg-white",
                  st.kind === "say" && "border-primary/30 bg-secondary",
                )}
              >
                <div className="flex items-center gap-2 text-[11px] font-semibold tracking-wide text-muted-foreground uppercase">
                  <Icon className="size-3.5 text-primary" aria-hidden />
                  {LABEL[st.kind]}
                  <span className="ml-auto font-mono font-normal normal-case">step {i + 1}</span>
                </div>
                <p className={cn("mt-1 leading-snug", big ? "font-indic text-base font-medium" : "font-mono text-xs text-ink-2")}>
                  {line(st.text, lang)}
                </p>
              </div>
            )
          })}
        </AnimatedList>
      </div>
    </div>
    </div>
  )
}

export function Demo() {
  const [lang, setLang] = useState<Lang>("te")
  const [run, setRun] = useState(0)
  return (
    <Section
      id="demo"
      no="04"
      eyebrow="Try it"
      title="Watch one request go through, in the elder's language"
      lead="Pick a problem and a language. The phone replays the steps the app takes, using the app's own spoken lines and readout. It is an animation of the logic, not a screen recording."
    >
      <Tabs defaultValue="calls" onValueChange={() => setRun((r) => r + 1)} className="gap-8">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <TabsList className="h-auto flex-wrap rounded-none border border-(--border) bg-transparent p-1">
            {SCENARIOS.map((s) => (
              <TabsTrigger key={s.id} value={s.id} className="rounded-none px-4 py-2 text-muted-foreground data-[state=active]:bg-foreground data-[state=active]:text-background">
                {s.title}
              </TabsTrigger>
            ))}
          </TabsList>
          <div className="flex items-center gap-2" role="group" aria-label="Language">
            {LANGS.map((l) => (
              <Button
                key={l.id}
                size="sm"
                variant={lang === l.id ? "default" : "outline"}
                className={cn("font-indic", lang !== l.id && "bg-transparent")}
                onClick={() => setLang(l.id)}
                aria-pressed={lang === l.id}
              >
                {l.label}
              </Button>
            ))}
            <Button size="sm" variant="ghost" onClick={() => setRun((r) => r + 1)}>
              <RotateCcw className="size-4" /> Replay
            </Button>
          </div>
        </div>
        {SCENARIOS.map((s) => (
          <TabsContent key={s.id} value={s.id}>
            <div className="grid items-start gap-10 lg:grid-cols-[1fr_22rem]">
              <div className="grid gap-4">
                <div className="bp-frame p-6">
                  <p className="spec text-cyan">Key</p>
                  <h3 className="mt-1 text-lg font-semibold">What you are seeing</h3>
                  <ol className="mt-3 grid gap-2 text-sm text-muted-foreground">
                    <li><b className="text-foreground">Heard:</b> the request, as speech-to-text gives it.</li>
                    <li><b className="text-foreground">Picked:</b> the one recipe and its details. Bharosa never makes up steps.</li>
                    <li><b className="text-foreground">Read the phone:</b> the real settings, so it fixes the actual cause.</li>
                    <li><b className="text-foreground">Asks:</b> every recipe waits for a spoken yes. “No” wins if the answer mixes both.</li>
                    <li><b className="text-foreground">Checked:</b> it reads the phone again and says so if the fix didn't hold.</li>
                  </ol>
                  <p className="mt-4 text-xs text-muted-foreground">
                    The Hindi and Telugu lines are the app's own, and still need a check by native speakers. The requests are examples.
                  </p>
                </div>
                <TestVideo />
              </div>
              <PhoneLog steps={s.steps} lang={lang} run={run} />
            </div>
          </TabsContent>
        ))}
      </Tabs>
    </Section>
  )
}

function TestVideo() {
  const url = TEST_VIDEO_URL
  const yt = url.match(/(?:youtu\.be\/|v=)([\w-]{11})/)?.[1]
  return (
    <div id="video" className="bp-frame relative overflow-hidden">
      {url ? (
        yt ? (
          <iframe
            className="aspect-video w-full"
            src={`https://www.youtube-nocookie.com/embed/${yt}`}
            title="Bharosa test run on an Android emulator"
            allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture"
            allowFullScreen
          />
        ) : (
          <video className="aspect-video w-full bg-black" src={url} controls preload="metadata" />
        )
      ) : (
        <div className="grid aspect-video place-items-center bg-[repeating-linear-gradient(135deg,color-mix(in_srgb,var(--ink)_6%,transparent)_0_12px,transparent_12px_24px)] p-6 text-center">
          <div>
            <Video className="mx-auto size-10 text-cyan" aria-hidden />
            <p className="mt-3 font-semibold">Test run on an Android emulator</p>
            <p className="mt-1 text-sm text-muted-foreground">The recording goes here once it's made.</p>
          </div>
        </div>
      )}
      <div className="flex items-center justify-between gap-3 border-t px-5 py-3 text-sm">
        <span className="text-muted-foreground">Earlier concept demo, made before the app was built</span>
        <a className="inline-flex items-center gap-1 font-medium underline decoration-cyan/60 underline-offset-4 hover:text-cyan" href={LINKS.conceptDemo} target="_blank" rel="noreferrer">
          Open <ExternalLink className="size-3.5" />
        </a>
      </div>
    </div>
  )
}
