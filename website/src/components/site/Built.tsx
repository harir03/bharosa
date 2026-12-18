import { ExternalLink, FlaskConical } from "lucide-react"
import { Accordion, AccordionContent, AccordionItem, AccordionTrigger } from "@/components/ui/accordion"
import { Card } from "@/components/ui/card"
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table"
import { NumberTicker } from "@/components/magicui/number-ticker"
import { Section, StatusBadge } from "./common"
import { CHECKLIST, LINKS, STATUS_LABEL, type Status } from "@/content"

type Row = [string, Status, string]

// Rows summarised from docs/FEATURE_CHECKLIST.md on build/prototype-1.
const GROUPS: { title: string; rows: Row[] }[] = [
  {
    title: "Fix the phone",
    rows: [
      ["Calls not ringing: Do Not Disturb, silent, vibrate, ring volume 0", "tested", "Decision and undo order tested; applying it needs a phone"],
      ["WhatsApp messages stopped: presses the notification switch after the yes", "phone", "Accessibility service built; switch found by label, never by position"],
      ["Messages come late: battery optimisation", "phone", "Opens the app's battery page; the person taps Unrestricted"],
      ["No internet: airplane mode, mobile data, Data Saver", "phone", "Detected first, then the right page is opened"],
      ["No internet: wrong network mode", "notbuilt", ""],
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
    title: "Ways in and the meter",
    rows: [
      ["Side key / default assistant", "phone", "Answers the assist intent; OriginOS behaviour not checked"],
      ["Quick Settings tile and floating mic", "phone", ""],
      ["On-screen meter: time per stage", "tested", ""],
      ["Meter: battery, temperature, RAM", "phone", ""],
      ["Tokens per second, HackTracker side by side", "notbuilt", "Needs the model and the iQOO 16"],
      ["Recipes as AppFunctions for vivo's agent", "notbuilt", ""],
    ],
  },
]

export function Built() {
  const parts: { s: Status; n: number; color: string }[] = [
    { s: "tested", n: CHECKLIST.tested, color: "bg-primary" },
    { s: "phone", n: CHECKLIST.phoneOnly, color: "bg-sky-500" },
    { s: "notbuilt", n: CHECKLIST.notBuilt, color: "bg-stone-300" },
    { s: "plan", n: CHECKLIST.claim, color: "bg-saffron" },
  ]
  return (
    <Section
      id="built"
      eyebrow="What's built"
      title="What works today, and what doesn't yet"
      lead={`Every claim in the deck and on this site has a row in the feature checklist, with the test or file behind it. As of ${CHECKLIST.date}, nothing has run on a phone yet: the cloud build has no Android emulator, so phone tests come next.`}
    >
      <div className="grid gap-6 lg:grid-cols-[1fr_1.4fr]">
        <Card className="p-6">
          <div className="flex items-center gap-3">
            <FlaskConical className="size-6 text-primary" aria-hidden />
            <p className="text-sm font-medium text-muted-foreground">Core logic tests passing</p>
          </div>
          <p className="mt-2 text-5xl font-extrabold tracking-tight tabular-nums">
            <NumberTicker value={CHECKLIST.tests} />
          </p>
          <p className="mt-1 text-sm text-muted-foreground">0 failures, 0 skipped · Kotlin, JVM · commit {CHECKLIST.commit}</p>

          <div className="mt-8">
            <p className="text-sm font-medium">{CHECKLIST.total} features and claims</p>
            <div className="mt-3 flex h-4 w-full overflow-hidden rounded-full bg-muted" role="img" aria-label={parts.map((p) => `${STATUS_LABEL[p.s]} ${p.n}`).join(", ")}>
              {parts.map((p) => (
                <div key={p.s} className={p.color} style={{ width: `${(p.n / CHECKLIST.total) * 100}%` }} />
              ))}
            </div>
            <ul className="mt-4 grid grid-cols-2 gap-3 text-sm">
              {parts.map((p) => (
                <li key={p.s} className="flex items-center gap-2">
                  <span className={`size-3 rounded-full ${p.color}`} />
                  <span className="font-semibold tabular-nums">{p.n}</span>
                  <span className="text-muted-foreground">{STATUS_LABEL[p.s]}</span>
                </li>
              ))}
            </ul>
          </div>
          <div className="mt-8 flex flex-col gap-2 text-sm">
            <a className="inline-flex items-center gap-1 font-medium text-primary hover:underline" href={LINKS.checklist} target="_blank" rel="noreferrer">
              Read the full checklist <ExternalLink className="size-3.5" />
            </a>
            <a className="inline-flex items-center gap-1 font-medium text-primary hover:underline" href={LINKS.testReport} target="_blank" rel="noreferrer">
              Test report <ExternalLink className="size-3.5" />
            </a>
          </div>
        </Card>
        <Card className="p-2 sm:p-4">
          <Accordion type="single" collapsible defaultValue="Fix the phone" className="w-full">
            {GROUPS.map((g) => (
              <AccordionItem key={g.title} value={g.title} className="px-3">
                <AccordionTrigger className="text-base">{g.title}</AccordionTrigger>
                <AccordionContent>
                  <Table>
                    <TableHeader>
                      <TableRow>
                        <TableHead>Feature</TableHead>
                        <TableHead className="w-44">Status</TableHead>
                      </TableRow>
                    </TableHeader>
                    <TableBody>
                      {g.rows.map(([f, s, note]) => (
                        <TableRow key={f}>
                          <TableCell className="whitespace-normal">
                            <p className="font-medium">{f}</p>
                            {note && <p className="text-xs text-muted-foreground">{note}</p>}
                          </TableCell>
                          <TableCell className="align-top">
                            <StatusBadge s={s} />
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </AccordionContent>
              </AccordionItem>
            ))}
          </Accordion>
        </Card>
      </div>
    </Section>
  )
}
