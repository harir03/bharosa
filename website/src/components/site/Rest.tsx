import { QRCodeSVG } from "qrcode.react"
import { useEffect, useState } from "react"
import { Download, Info } from "lucide-react"
import { Button } from "@/components/ui/button"
import { Figure, Mark, Reveal, Section, SheetHead, StatusTag } from "./common"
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
    <section id="download" className="sheet scroll-mt-16">
      <div className="mx-auto max-w-6xl px-5 py-20 sm:px-8 sm:py-28">
      <div className="grid gap-14 lg:grid-cols-[minmax(0,1fr)_minmax(0,1.15fr)] lg:items-center">
        <div>
          <SheetHead
            no="01"
            eyebrow="Download"
            title="Put Bharosa on an Android phone"
            lead="Scan the code with an Android phone. It opens this part of the page there, with the download button."
          />
          <Reveal className="mt-8 flex flex-col items-start gap-6 sm:flex-row sm:items-center">
            <div className="bp-frame p-3">
              <div className="paper bg-white p-3">
              {qrTarget ? (
                <QRCodeSVG value={qrTarget} size={176} level="M" fgColor="#0b1b33" marginSize={0} title="QR code: open the Bharosa download on your phone" />
              ) : (
                <div className="size-[176px]" />
              )}
              </div>
              <p className="spec mt-2 text-center text-[0.6rem] text-cyan">Scan · opens #download</p>
            </div>
            <div className="grid gap-3">
              {apk.url ? (
                <>
                  <Button asChild size="lg" className="h-12 px-6 text-base">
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
                <p className="max-w-xs border border-dashed border-cyan/60 p-3 text-sm text-secondary-foreground">
                  The download link isn't on this version of the site yet.
                </p>
              )}
              <p className="max-w-xs font-mono text-[11px] break-all text-muted-foreground">{qrTarget}</p>
            </div>
          </Reveal>
        </div>
        <Reveal>
          <ol className="grid gap-5">
            {steps.map(([t, d], k) => (
              <li key={t} className="grid grid-cols-[2rem_1fr] gap-4">
                <span className="grid size-8 place-items-center border border-cyan font-mono text-sm text-cyan tabular-nums">{String(k + 1).padStart(2, "0")}</span>
                <div>
                  <p className="font-semibold">{t}</p>
                  <p className="text-sm text-muted-foreground">{d}</p>
                </div>
              </li>
            ))}
          </ol>
          <p className="mt-8 flex gap-3 border-t border-dashed pt-5 text-sm text-muted-foreground">
            <Info className="mt-0.5 size-4 shrink-0 text-cyan" aria-hidden />
            <span>
              Prototype debug build, signed with a test key (not from the Play Store). Needs Android 10 or later and has no internet permission. This build
              understands requests with keywords; the Gemma model is not included. Menu names differ slightly on iQOO and vivo phones.
            </span>
          </p>
        </Reveal>
      </div>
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
    <Section id="safety" no="06" eyebrow="Safety" title="It acts in someone's name, so it asks first" lead="An elder has to trust a helper that never surprises them. These rules live in the code and have tests.">
      <div className="grid gap-14 lg:grid-cols-[480px_1fr] lg:items-start">
        <Figure tag="Fig. 6.1 · The yes gate" caption="Every recipe waits for a yes. Only the Undo button acts without one.">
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
      no="07"
      eyebrow="Business"
      title="Who it helps, and who pays"
      lead="The value to iQOO and vivo is our hypothesis, not validated yet. We plan to try Bharosa with a few elders and track fixes done without help and the time each took."
    >
      <div className="grid gap-14 lg:grid-cols-[480px_1fr] lg:items-start">
        <Figure tag="Fig. 7.1 · Who gains, who pays" caption="The dotted box is a hypothesis we still have to test.">
          <ValueDiagram />
        </Figure>
        <Reveal>
          <p className="spec text-cyan">Roadmap</p>
          <ol className="mt-5 grid gap-7 border-l border-dashed border-cyan/60 pl-6">
            {road.map(([when, t, d]) => (
              <li key={t} className="relative">
                <span className="absolute top-1.5 -left-[30px] size-2.5 rotate-45 border border-cyan bg-background" />
                <p className="font-mono text-xs tracking-wider text-cyan uppercase">{when}</p>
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

/** The closing call to action: one primary button, one quiet link. */
export function Close() {
  return (
    <section className="sheet">
      <div className="mx-auto max-w-6xl px-5 py-20 text-center sm:px-8 sm:py-24">
        <Reveal>
          <p className="spec text-cyan">Try it</p>
          <h2 className="mx-auto mt-4 max-w-2xl text-3xl font-semibold tracking-tight text-balance sm:text-[2.5rem] sm:leading-[1.12]">
            Ask your phone for help, in your own language.
          </h2>
          <p className="mx-auto mt-5 max-w-xl text-lg text-pretty text-muted-foreground">
            Install the prototype on any Android 10+ phone, tap the mic and say what's wrong.
          </p>
          <div className="mt-9 flex flex-wrap items-center justify-center gap-3">
            <Button asChild size="lg" className="h-12 px-6 text-base">
              <a href="#download">
                <Download className="size-5" /> Get the APK
              </a>
            </Button>
            <Button asChild variant="outline" size="lg" className="h-12 border-foreground/60 bg-transparent px-5 text-base">
              <a href={LINKS.repo} target="_blank" rel="noreferrer">Read the code</a>
            </Button>
          </div>
        </Reveal>
      </div>
    </section>
  )
}

export function Footer() {
  const cells: [string, string][] = [
    ["Project", "Bharosa"],
    ["Drawing", "Showcase site, 7 sheets"],
    ["Event", "iQOO Builders Cup 2026 · Smart Living"],
    ["Rev", "F · 20 Dec 2026"],
  ]
  return (
    <footer className="sheet">
      <div className="mx-auto max-w-6xl px-5 pt-16 pb-12 sm:px-8">
      <div>
        <div className="grid gap-10 md:grid-cols-[1fr_auto] md:items-end">
          <div>
            <p className="flex items-center gap-3 text-2xl font-semibold tracking-tight">
              <Mark className="size-8" /> Bharosa means trust.
            </p>
            <p className="mt-2 max-w-md text-muted-foreground">Say what's wrong, in your own language, and the phone fixes itself.</p>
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
              <a key={t} href={href} target="_blank" rel="noreferrer" className="font-medium underline decoration-cyan/60 underline-offset-4 hover:text-cyan">
                {t}
              </a>
            ))}
          </nav>
        </div>
        {/* The title block, as in the corner of an engineering drawing. */}
        <dl className="mt-10 grid grid-cols-2 border-t border-l border-(--border) md:grid-cols-4">
          {cells.map(([k, v]) => (
            <div key={k} className="border-r border-b border-(--border) px-4 py-3">
              <dt className="spec text-[0.6rem] text-cyan">{k}</dt>
              <dd className="mt-1 text-sm">{v}</dd>
            </div>
          ))}
        </dl>
        <p className="mt-6 text-xs text-muted-foreground">
          Illustrations are designs, not photos of a device. Figures marked as targets are not measured yet. {TEAM.contact.startsWith("[") ? null : TEAM.contact}
        </p>
      </div>
      </div>
    </footer>
  )
}
