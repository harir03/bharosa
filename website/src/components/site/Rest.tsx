import { QRCodeSVG } from "qrcode.react"
import { useEffect, useState } from "react"
import { Download, Info } from "lucide-react"
import { Button } from "@/components/ui/button"
import { Figure, Reveal, Section, StatusTag } from "./common"
import { ValueDiagram, YesGateDiagram } from "./Diagrams"
import { LINKS, TEAM, type Status } from "@/content"

function fmtBytes(n: number) {
  return `${(n / 1024 / 1024).toFixed(1)} MB`
}

export function DownloadSection() {
  const apk = __APK__
  const [origin, setOrigin] = useState("")
  useEffect(() => setOrigin(window.location.origin), [])
  const qrTarget = origin ? `${origin}/#download` : ""
  const steps = [
    ["Download", "Scan the code with the phone's camera, or tap the button on the phone, and download bharosa-debug.apk."],
    ["Allow this source", "Open the file. When Android asks, allow installs from this source (your browser or Files app), then tap Install."],
    ["Allow restricted settings", "Android 13 and later: Settings › Apps › Bharosa › the three dots at the top › Allow restricted settings."],
    ["Turn on Bharosa", "Settings › Accessibility › Bharosa › turn it on. This lets it press the one switch it needs and show guided steps. It works without it, with fewer fixes."],
    ["Ask", "Open Bharosa, tap the big mic, and say what's wrong in Telugu, Hindi or English."],
  ]
  return (
    <section id="download" className="border-t bg-secondary/60">
      <div className="mx-auto grid max-w-6xl gap-12 px-5 py-16 sm:px-8 sm:py-20 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.15fr)] lg:items-center">
        <Reveal>
          <p className="text-sm font-semibold text-primary">Download</p>
          <h2 className="mt-2 text-3xl font-semibold tracking-tight text-balance sm:text-[2.5rem] sm:leading-[1.12]">Put Bharosa on an Android phone</h2>
          <p className="mt-4 max-w-md text-lg text-muted-foreground">Scan the code with an Android phone. It opens this part of the page there, with the download button.</p>
          <div className="mt-8 flex flex-col items-start gap-6 sm:flex-row sm:items-center">
            <div className="rounded-2xl border bg-white p-4 shadow-[0_20px_50px_-30px_rgba(29,91,216,0.5)]">
              {qrTarget ? (
                <QRCodeSVG value={qrTarget} size={176} level="M" fgColor="#0b1b33" marginSize={0} title="QR code: open the Bharosa download on your phone" />
              ) : (
                <div className="size-[176px]" />
              )}
            </div>
            <div className="grid gap-3">
              {apk.url ? (
                <>
                  <Button asChild size="lg" className="h-12 rounded-full px-6 text-base">
                    <a href={apk.url} download="bharosa-debug.apk">
                      <Download className="size-5" /> Download APK{apk.bytes ? ` · ${fmtBytes(apk.bytes)}` : ""}
                    </a>
                  </Button>
                  {apk.sha256 && (
                    <p className="max-w-xs text-[11px] leading-snug text-muted-foreground">
                      SHA-256 <span className="font-mono break-all">{apk.sha256}</span>
                    </p>
                  )}
                </>
              ) : (
                <p className="max-w-xs rounded-xl border border-primary/20 bg-white p-3 text-sm text-secondary-foreground">
                  The download link isn't on this version of the site yet.
                </p>
              )}
              <p className="max-w-xs text-xs break-all text-muted-foreground">{qrTarget}</p>
            </div>
          </div>
        </Reveal>
        <Reveal>
          <ol className="grid gap-5">
            {steps.map(([t, d], k) => (
              <li key={t} className="grid grid-cols-[2rem_1fr] gap-4">
                <span className="grid size-8 place-items-center rounded-full border border-primary text-sm font-semibold text-primary tabular-nums">{k + 1}</span>
                <div>
                  <p className="font-semibold">{t}</p>
                  <p className="text-sm text-muted-foreground">{d}</p>
                </div>
              </li>
            ))}
          </ol>
          <p className="mt-8 flex gap-3 border-t border-primary/15 pt-5 text-sm text-muted-foreground">
            <Info className="mt-0.5 size-4 shrink-0 text-primary" aria-hidden />
            <span>
              A debug build for the prototype round, signed with a test key, not from the Play Store. Android 10 or later, no internet permission. It understands
              requests with the keyword matcher; the Gemma model is not in this build. Menu names differ a little on iQOO and vivo phones.
            </span>
          </p>
        </Reveal>
      </div>
    </section>
  )
}

export function Safety() {
  const rules: [string, string, Status][] = [
    ["No internet permission", "The app manifest has no INTERNET permission and the code has no network library.", "tested"],
    ["It never deletes", "For a full phone it moves old videos to the bin, and Android asks again in its own dialog.", "phone"],
    ["Taps only one known switch", "Found by its label inside Settings. It refuses two look-alike rows, and pay, send or delete labels.", "tested"],
    ["Guided mode stays out of the way", "It never points at pay, send or delete, or at a doubled label, and stops on lock, OTP and password screens.", "tested"],
  ]
  return (
    <Section id="safety" eyebrow="Safety" title="It acts in someone's name, so it asks first" lead="Elders trust a helper that never surprises them. These rules live in the code and have tests.">
      <div className="grid gap-14 lg:grid-cols-[440px_1fr] lg:items-start">
        <Figure caption="Every recipe waits for a yes. Only the Undo button acts without one.">
          <YesGateDiagram />
        </Figure>
        <Reveal>
          <ul className="grid">
            {rules.map(([t, d, s]) => (
              <li key={t} className="grid gap-1 border-t py-5 first:border-t-0 first:pt-0">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <p className="text-lg font-semibold">{t}</p>
                  <StatusTag s={s} />
                </div>
                <p className="text-muted-foreground">{d}</p>
              </li>
            ))}
          </ul>
        </Reveal>
      </div>
    </Section>
  )
}

export function Business() {
  const road = [
    ["16 to 20 Dec", "Round 2 prototype", "Fixes and tasks end to end in code, tested on the computer; first phone build; Gemma on Telugu and Hindi requests."],
    ["26 to 27 Dec", "Finale build", "Tuned to the iQOO 16 and its Settings screens; a battery and heat run beside HackTracker."],
    ["After the cup", "Toward OriginOS", "Offer the recipe library to vivo as AppFunctions; add Tamil, Kannada and Marathi; pilot with senior groups."],
  ]
  return (
    <Section
      id="business"
      eyebrow="Business"
      title="Who it helps, and who pays"
      lead="The value to iQOO and vivo is our hypothesis, not validated yet. We plan to try Bharosa with a few elders and track fixes done without help and the time each took."
    >
      <div className="grid gap-14 lg:grid-cols-[440px_1fr] lg:items-start">
        <Figure caption="The dotted box is a hypothesis we still have to test.">
          <ValueDiagram />
        </Figure>
        <Reveal>
          <p className="text-sm font-medium">Roadmap</p>
          <ol className="mt-5 grid gap-7 border-l border-primary/30 pl-6">
            {road.map(([when, t, d]) => (
              <li key={t} className="relative">
                <span className="absolute top-1.5 -left-[1.85rem] size-2.5 rounded-full bg-primary ring-4 ring-white" />
                <p className="text-sm text-primary">{when}</p>
                <p className="font-semibold">{t}</p>
                <p className="text-muted-foreground">{d}</p>
              </li>
            ))}
          </ol>
          <p className="mt-10 border-t pt-5 text-sm text-muted-foreground">
            Why not the Play Store: Google Play does not allow an AI that plans and acts through accessibility on its own. Bharosa's model only picks a tested
            recipe, and built-in access through AppFunctions avoids the problem.
          </p>
        </Reveal>
      </div>
    </Section>
  )
}

export function Team() {
  return (
    <Section id="team" eyebrow="Team" title={TEAM.name}>
      <ul className="grid gap-8 sm:grid-cols-3">
        {TEAM.members.map((m) => (
          <li key={m.name} className="border-t pt-5">
            <p className="font-semibold">{m.name}</p>
            <p className="text-sm text-primary">{m.role}</p>
            <p className="mt-1 text-sm text-muted-foreground">{m.line}</p>
          </li>
        ))}
      </ul>
    </Section>
  )
}

export function Footer() {
  return (
    <footer className="border-t">
      <div className="mx-auto flex max-w-6xl flex-col gap-8 px-5 py-14 sm:px-8 md:flex-row md:items-end md:justify-between">
        <div>
          <p className="flex items-center gap-2.5 text-2xl font-semibold tracking-tight">
            <img src="/favicon.svg" alt="" className="size-8" /> Bharosa means trust.
          </p>
          <p className="mt-2 max-w-md text-muted-foreground">Say what's wrong, in your own language, and the phone fixes itself.</p>
          <p className="mt-3 text-sm text-muted-foreground">iQOO Builders Cup 2026 · Smart Living</p>
        </div>
        <nav className="flex flex-wrap gap-x-6 gap-y-2 text-sm" aria-label="Links">
          {(
            [
              ["Code", LINKS.repo],
              ["Pitch deck", LINKS.deck],
              ["Feature checklist", LINKS.checklist],
              ["Concept demo", LINKS.conceptDemo],
            ] as const
          ).map(([t, href]) => (
            <a key={t} href={href} target="_blank" rel="noreferrer" className="font-medium text-primary hover:underline">
              {t}
            </a>
          ))}
        </nav>
      </div>
      <p className="mx-auto max-w-6xl px-5 pb-8 text-xs text-muted-foreground sm:px-8">
        Illustrations are designs, not photos of a device. Figures marked as targets are not measured yet. {TEAM.contact}
      </p>
    </footer>
  )
}
