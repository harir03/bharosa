import { ExternalLink } from "lucide-react"
import { Accordion, AccordionContent, AccordionItem, AccordionTrigger } from "@/components/ui/accordion"
import { Section, StatusTag, Swatch, useInView } from "./common"
import { CHECKLIST, LINKS, STATUS_LABEL, type Status } from "@/content"
import { cn } from "@/lib/utils"

type Row = [string, Status, string]

// Rows summarised from docs/FEATURE_CHECKLIST.md on build/prototype-1 (0518da3).
const GROUPS: { title: string; rows: Row[] }[] = [
  {
    title: "Fix the phone",
    rows: [
      ["Calls not ringing: Do Not Disturb, silent, vibrate, ring volume 0", "tested", "Decision and undo order tested; applying it needs a phone"],
      ["WhatsApp messages stopped: presses the notification switch after the yes", "phone", "Accessibility service; the switch is found by its label, never by position"],
      ["Messages come late: battery optimisation", "phone", "Opens the app's battery page; guided mode shows where to tap Unrestricted"],
      ["No internet: airplane mode, mobile data, Data Saver", "phone", "Detected first; guided mode points at the right switch"],
      ["No internet: slow mobile network (2G only)", "phone", "Speed check; guided mode points at Preferred network type"],
      ["Phone full: old videos to the bin", "phone", "Android asks again in its own dialog; the bin keeps them about 30 days"],
      ["Text too small, screen too dim, torch", "phone", "Settings writes with undo"],
    ],
  },
  {
    title: "Everyday tasks",
    rows: [
      ["Daily medicine alarm from one sentence", "phone", "Times in three languages tested; the alarm intent needs a phone"],
      ["Doctor's visit in the calendar, then read back", "phone", "Day rules tested; reads the calendar after Save"],
      ["Asks only what's missing (“What time on Friday?”)", "tested", "Follow-up logic tested"],
      ["Two requests in one sentence, each with its own yes", "tested", "Parsing tested in all three languages"],
      ["Route to the nearest hospital", "phone", "Opens a maps app; asks a yes first"],
    ],
  },
  {
    title: "Voice and understanding",
    rows: [
      ["Keyword matcher, Telugu, Hindi and English, script and Roman", "tested", `${CHECKLIST.requests.passed} of ${CHECKLIST.requests.total} test requests right, written by the team, not by elders`],
      ["Speech to text: Silero VAD + IndicConformer via sherpa-onnx", "phone", "Telugu quality with elders not tested yet"],
      ["Spoken replies and big captions", "phone", "Android text-to-speech"],
      ["Gemma 4 E2B picks the recipe", "phone", "Engine built; the 2.58 GB model goes on by cable, so it has not run yet"],
      ["The model's answer is checked before use", "tested", "Known recipe only, allowed details only, keywords win on a clash"],
      ["Meaning match with a small embedding model", "notbuilt", ""],
      ["Backup offline voice (Piper)", "notbuilt", ""],
    ],
  },
  {
    title: "Screens, guidance and ways in",
    rows: [
      ["Guided mode: ring, arrow and a spoken step on the right button", "phone", "Battery, Data Saver, airplane mode, and the notification switch if the tap stops"],
      ["Guided mode rules: steps in order, never pay, send or delete, stops on OTP and password screens", "tested", "10 tests on built Settings screens"],
      ["Elder-first home screen on the phone's own theme", "phone", "Mic and Yes/No first, dark mode, Material You colours; not seen on a screen yet"],
      ["Side key / default assistant", "phone", "Answers the assist intent; OriginOS behaviour not checked"],
      ["Quick Settings tile and floating mic", "phone", ""],
      ["Meter: time per stage", "tested", "Battery, temperature and RAM on the meter need a phone"],
      ["Tokens per second, HackTracker side by side", "notbuilt", "Needs the model and the iQOO 16"],
      ["Recipes as AppFunctions for vivo's agent", "notbuilt", ""],
    ],
  },
]

const TOOLS = [
  ["Kotlin", "Android 10 to 16"],
  ["sherpa-onnx", "Apache-2.0"],
  ["Silero VAD", "MIT"],
  ["IndicConformer (AI4Bharat)", "speech to text"],
  ["Gemma 4 E2B on LiteRT-LM", "Apache-2.0"],
  ["Android TextToSpeech", "spoken replies"],
  ["Maestro", "test flows"],
  ["droidpilot, one file", "MIT"],
]

export function Built() {
  const [ref, inView] = useInView<HTMLDivElement>()
  const parts: { s: Status; n: number; c: string }[] = [
    { s: "tested", n: CHECKLIST.tested, c: "bg-primary" },
    { s: "phone", n: CHECKLIST.phoneOnly, c: "bg-[repeating-linear-gradient(135deg,var(--ink)_0_3px,var(--stripe)_3px_7px)]" },
    { s: "notbuilt", n: CHECKLIST.notBuilt, c: "bg-(--grey)" },
    { s: "plan", n: CHECKLIST.claim, c: "bg-[repeating-linear-gradient(90deg,var(--grey)_0_2px,transparent_2px_5px)]" },
  ]
  return (
    <Section
      id="built"
      no="05"
      eyebrow="What's built"
      title="What works today, and what doesn't yet"
      lead={`Every claim in the deck and on this site has a row in the feature checklist, with the test or file behind it. As of ${CHECKLIST.date}, nothing has run on a phone yet: the cloud build has no Android emulator, so phone tests come next.`}
    >
      <div className="grid gap-14 lg:grid-cols-[minmax(0,0.85fr)_minmax(0,1.15fr)]">
        <div ref={ref}>
          <div className="bp-frame grid grid-cols-2 gap-8 p-5 sm:p-6">
            <div>
              <p className="font-mono text-5xl font-semibold tracking-tight tabular-nums">{CHECKLIST.tests}</p>
              <p className="mt-2 text-sm text-muted-foreground">tests on the app's core logic, 0 failing, 0 skipped</p>
            </div>
            <div>
              <p className="font-mono text-5xl font-semibold tracking-tight tabular-nums">
                {CHECKLIST.requests.passed}<span className="text-2xl text-muted-foreground">/{CHECKLIST.requests.total}</span>
              </p>
              <p className="mt-2 text-sm text-muted-foreground">test requests in three languages picked right by the keywords</p>
            </div>
          </div>

          <p className="spec mt-12 text-cyan">{CHECKLIST.total} features and claims</p>
          <div
            className="mt-3 flex h-4 w-full overflow-hidden rounded-[2px] border border-(--border) bg-muted"
            role="img"
            aria-label={parts.map((p) => `${STATUS_LABEL[p.s]} ${p.n}`).join(", ")}
          >
            {parts.map((p, k) => (
              <div
                key={p.s}
                className={cn(p.c, "h-full transition-[width] duration-1000 ease-out")}
                style={{ width: inView ? `${(p.n / CHECKLIST.total) * 100}%` : "0%", transitionDelay: `${k * 120}ms` }}
              />
            ))}
          </div>
          <ul className="mt-5 grid gap-2.5 text-sm">
            {parts.map((p) => (
              <li key={p.s} className="flex items-center gap-3">
                <Swatch s={p.s} />
                <span className="w-7 font-semibold tabular-nums">{p.n}</span>
                <span className="text-muted-foreground">{STATUS_LABEL[p.s]}</span>
              </li>
            ))}
          </ul>
          <p className="mt-5 text-xs text-muted-foreground">Build branch commit {CHECKLIST.commit}. Tests and the requests file were run again on it for this page.</p>
          <div className="mt-6 flex flex-wrap gap-x-6 gap-y-2 text-sm">
            <a className="inline-flex items-center gap-1 font-medium underline decoration-cyan/60 underline-offset-4 hover:text-cyan" href={LINKS.checklist} target="_blank" rel="noreferrer">
              Full checklist <ExternalLink className="size-3.5" />
            </a>
            <a className="inline-flex items-center gap-1 font-medium underline decoration-cyan/60 underline-offset-4 hover:text-cyan" href={LINKS.testReport} target="_blank" rel="noreferrer">
              Test report <ExternalLink className="size-3.5" />
            </a>
          </div>

          <p className="spec mt-12 text-cyan">Bill of materials · open-source parts, each checked for licence and network use</p>
          <ul className="mt-3 grid grid-cols-1 gap-x-6 text-sm sm:grid-cols-2">
            {TOOLS.map(([t, l]) => (
              <li key={t} className="flex justify-between gap-3 border-b py-2">
                <span>{t}</span>
                <span className="font-mono text-xs text-muted-foreground">{l}</span>
              </li>
            ))}
          </ul>
        </div>

        <Accordion type="single" collapsible defaultValue="Fix the phone" className="w-full border-t">
          {GROUPS.map((g) => (
            <AccordionItem key={g.title} value={g.title}>
              <AccordionTrigger className="py-5 text-base font-semibold hover:no-underline">{g.title}</AccordionTrigger>
              <AccordionContent>
                <ul className="grid">
                  {g.rows.map(([f, s, note]) => (
                    <li key={f} className="grid gap-1 border-t py-3 first:border-t-0 sm:grid-cols-[1fr_auto] sm:gap-6">
                      <div>
                        <p className="font-medium">{f}</p>
                        {note && <p className="text-sm text-muted-foreground">{note}</p>}
                      </div>
                      <StatusTag s={s} className="sm:pt-0.5" />
                    </li>
                  ))}
                </ul>
              </AccordionContent>
            </AccordionItem>
          ))}
        </Accordion>
      </div>
    </Section>
  )
}
