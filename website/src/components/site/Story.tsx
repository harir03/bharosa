import type { ReactNode } from "react"
import { ActDiagram, LadderDiagram, PipelineDiagram, ProblemDiagram } from "./Diagrams"
import { Figure, Legend, Reveal, Section } from "./common"

export function Problem() {
  return (
    <Section
      id="problem"
      no="02"
      eyebrow="The problem"
      title="A small phone problem shouldn't mean waiting for family"
      lead="Lakshmi, 67, a retired teacher in Vijayawada, speaks Telugu and reads little English. Her son in Bengaluru fixes her phone on video calls. (An illustrative persona, not a real user.)"
    >
      <div className="grid gap-12 lg:grid-cols-[1fr_480px] lg:items-start">
        <Reveal className="grid max-w-xl gap-8">
          <Point t="The fix is buried">When messages stop or calls go quiet, the fix is a switch several screens deep, in English menus.</Point>
          <Point t="Daily tasks take many apps">A repeating medicine alarm or a doctor's visit in the calendar means several apps and steps.</Point>
          <Point t="Help pages only explain">Help pages and chatbots say where to tap, mostly in English, and need the internet, which is often what's broken.</Point>
          <ul className="grid gap-2 border-l-2 border-cyan/50 pl-5 text-[15px]">
            <li><span className="text-muted-foreground">Monday:</span> “My WhatsApp messages stopped coming.”</li>
            <li><span className="text-muted-foreground">Every night:</span> “Did I take my BP tablet?”</li>
            <li><span className="text-muted-foreground">Friday:</span> “When is my eye doctor?”</li>
          </ul>
        </Reveal>
        <Figure tag="Fig. 2.1 · One fix, two ways" caption="One fix, two ways. On the right, the elder says “my WhatsApp messages aren't coming” in Telugu.">
          <ProblemDiagram />
        </Figure>
      </div>
    </Section>
  )
}

function Point({ t, children }: { t: string; children: ReactNode }) {
  return (
    <div>
      <h3 className="text-lg font-semibold">{t}</h3>
      <p className="mt-1 text-muted-foreground">{children}</p>
    </div>
  )
}

export function HowItWorks() {
  return (
    <Section
      id="how"
      no="03"
      eyebrow="How it works"
      title="Listen, pick, ask, act, check, speak. All on the phone."
      lead="Bharosa never invents steps. It picks one recipe from a fixed list of tested fixes, asks a spoken yes, carries it out, then reads the phone again to make sure it worked."
    >
      <Legend className="mb-10" />
      <div className="grid gap-x-16 gap-y-20 lg:grid-cols-2">
        <Block
          n="1"
          tag="Fig. 3.1 · Request pipeline"
          t="One request, seven steps"
          d="The app asks for no INTERNET permission, so nothing the elder says leaves the phone through Bharosa. Speech falls back to Android's own recognizer only when Bharosa's speech model isn't on the phone, and the screen says so."
        >
          <PipelineDiagram />
        </Block>
        <div className="grid content-start gap-20">
          <Block
            n="2"
            tag="Fig. 3.2 · Understanding ladder"
            t="Recipes first, model second"
            d="Four ways to understand the request, tried in order. The small Gemma model only picks a known recipe and fills its details; its answer is checked before use and the keywords win on a clash. The Gemma engine is built but has not run on a phone yet: the 2.58 GB model goes on by cable, and the APK on this site leaves it out."
          >
            <LadderDiagram />
          </Block>
        </div>
        <Block
          n="3"
          tag="Fig. 3.3 · How it acts"
          t="The gentlest way that works"
          d="Bharosa opens a page or changes a setting where Android allows it, and presses a screen switch only where Android has no other way. Where it can't or mustn't press, guided mode puts a pulsing ring and an arrow on the right button and says the step aloud. Guided mode never points at pay, send or delete, and stops on lock, OTP and password screens (those rules are tested)."
        >
          <ActDiagram />
        </Block>
        <Reveal className="bp-frame self-center p-6 sm:p-8">
          <p className="spec text-cyan">Rev. 18 Dec · New</p>
          <h3 className="mt-2 text-2xl font-semibold tracking-tight">An elder-first home screen</h3>
          <p className="mt-3 text-muted-foreground">
            The mic and the Yes and No buttons come first, with the question right above them. The app follows the phone's own light or dark theme and its
            Material You colours on Android 12 and later. Buttons are at least 64 dp, the chosen language is shown large with English under it, and the test
            numbers sit in a Details card at the end.
          </p>
          <p className="mt-3 text-sm text-muted-foreground">Built with Android's own widgets; not seen on a real screen yet.</p>
        </Reveal>
      </div>
    </Section>
  )
}

function Block({ n, t, d, tag, children }: { n: string; t: string; d: string; tag: string; children: ReactNode }) {
  return (
    <div>
      <Reveal>
        <p className="spec text-cyan tabular-nums">3.{n}</p>
        <h3 className="mt-1 text-2xl font-semibold tracking-tight">{t}</h3>
        <p className="mt-3 max-w-xl text-muted-foreground">{d}</p>
      </Reveal>
      <Figure tag={tag} className="mt-8 max-w-[480px]">
        {children}
      </Figure>
    </div>
  )
}
