import { QRCodeSVG } from "qrcode.react"
import { useEffect, useState } from "react"
import {
  ShieldCheck, Ban, Undo2, WifiOff, Trash2, Eye, Building2, Users, HeartHandshake, Download, Smartphone, AlertTriangle,
  Code2, FileText, ExternalLink,
} from "lucide-react"
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from "@/components/ui/card"
import { Badge } from "@/components/ui/badge"
import { Button } from "@/components/ui/button"
import { Separator } from "@/components/ui/separator"
import { Marquee } from "@/components/magicui/marquee"
import { BorderBeam } from "@/components/magicui/border-beam"
import { BlurFade } from "@/components/magicui/blur-fade"
import { Section, StatusBadge } from "./common"
import { LINKS, TEAM, type Status } from "@/content"

export function Safety() {
  const items: { icon: typeof ShieldCheck; t: string; d: string; s: Status }[] = [
    { icon: ShieldCheck, t: "A spoken yes before every recipe", d: "Every fix and every task is read back first. A yes is a short whitelist of words; anything else, or silence, cancels.", s: "tested" },
    { icon: Ban, t: "“No” always wins", d: "If the answer mixes yes and no, like “haan nahin”, Bharosa stops.", s: "tested" },
    { icon: Undo2, t: "Undo", d: "One tap within 30 minutes, or say “undo” and confirm. Sound and display changes put back in the right order. Alarms and calendar entries are removed by hand.", s: "phone" },
    { icon: WifiOff, t: "No internet permission", d: "The app manifest has no INTERNET permission and the code has no network library. Speech falls back to Android's recognizer only when Bharosa's own model isn't on the phone, and the screen says so.", s: "tested" },
    { icon: Trash2, t: "It never deletes", d: "For a full phone it moves old videos to the bin, and Android asks again in its own dialog.", s: "phone" },
    { icon: Eye, t: "Taps only one known switch", d: "The accessibility service presses a switch found by its label inside Settings, refuses two look-alike rows, and refuses pay, send or delete labels.", s: "tested" },
  ]
  return (
    <Section id="safety" eyebrow="Safety" title="It acts in someone's name, so it asks first" lead="Elders trust a helper that never surprises them. These rules live in the code and have tests.">
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
        {items.map((it, i) => (
          <BlurFade key={it.t} inView delay={i * 0.05}>
            <Card className="h-full p-6">
              <div className="flex items-start justify-between gap-3">
                <div className="grid size-11 place-items-center rounded-xl bg-secondary text-secondary-foreground">
                  <it.icon className="size-5" aria-hidden />
                </div>
                <StatusBadge s={it.s} />
              </div>
              <h3 className="mt-4 font-semibold">{it.t}</h3>
              <p className="mt-1 text-sm text-muted-foreground">{it.d}</p>
            </Card>
          </BlurFade>
        ))}
      </div>
    </Section>
  )
}

export function Business() {
  const who = [
    { icon: Users, t: "Elders", d: "Fix small phone problems and handle daily tasks without waiting for family or a service centre." },
    { icon: HeartHandshake, t: "Families", d: "Fewer “can you fix my phone” calls, and a parent who keeps their medicine reminders." },
    { icon: Building2, t: "iQOO and vivo", d: "Common problems fixed on the phone before a support call or a visit, and a reason families buy the same phone for their parents." },
  ]
  const models = [
    ["System feature", "iQOO ships Bharosa's recipe library as part of OriginOS, as AppFunctions its own assistant can call. A feature that sets the phone apart for older buyers."],
    ["Licence the agent and recipes", "A fee per active device for other phone makers and support apps."],
    ["Lower support costs", "Each fix on the phone is a support call or service-centre visit avoided."],
  ]
  const road = [
    ["16 to 20 Dec", "Round 2 prototype", "5 fixes and 5 tasks end to end, tested on the emulator; first phone build; Gemma on 30 Telugu and Hindi requests."],
    ["26 to 27 Dec", "Finale build", "Tuned to the iQOO 16 and its Settings screens; 10 fixes and 10 tasks; a 20-task battery and heat run beside HackTracker."],
    ["After the cup", "Toward OriginOS", "Offer the recipe library to vivo as AppFunctions; add Tamil, Kannada and Marathi; pilot with senior groups."],
  ]
  return (
    <Section
      id="business"
      eyebrow="Business"
      title="Who it helps, and who pays"
      lead="The value to iQOO and vivo is our hypothesis, not validated yet. We plan to try Bharosa with a few elders and track fixes done without help and the time each took."
    >
      <div className="grid gap-4 md:grid-cols-3">
        {who.map((w) => (
          <Card key={w.t} className="p-6">
            <w.icon className="size-6 text-primary" aria-hidden />
            <h3 className="mt-3 font-semibold">{w.t}</h3>
            <p className="mt-1 text-sm text-muted-foreground">{w.d}</p>
          </Card>
        ))}
      </div>
      <div className="mt-6 grid gap-6 lg:grid-cols-2">
        <Card>
          <CardHeader>
            <CardTitle>How it makes money</CardTitle>
            <CardDescription>Three routes, in the order we would try them</CardDescription>
          </CardHeader>
          <CardContent className="grid gap-4">
            {models.map(([t, d], i) => (
              <div key={t} className="flex gap-4">
                <span className="grid size-8 shrink-0 place-items-center rounded-full bg-accent text-sm font-bold text-accent-foreground">{i + 1}</span>
                <div>
                  <p className="font-medium">{t}</p>
                  <p className="text-sm text-muted-foreground">{d}</p>
                </div>
              </div>
            ))}
            <p className="rounded-xl bg-muted p-3 text-xs text-muted-foreground">
              Why not the Play Store: Google Play does not allow an AI that plans and acts through accessibility on its own. Bharosa's model only picks a tested recipe, and built-in access through AppFunctions avoids the problem.
            </p>
          </CardContent>
        </Card>
        <Card>
          <CardHeader>
            <CardTitle>Roadmap</CardTitle>
            <CardDescription>A narrow first version, then the iQOO 16</CardDescription>
          </CardHeader>
          <CardContent>
            <ol className="relative grid gap-6 border-l pl-6">
              {road.map(([when, t, d]) => (
                <li key={t} className="relative">
                  <span className="absolute top-1.5 -left-[1.95rem] size-3 rounded-full border-2 border-primary bg-background" />
                  <p className="text-xs font-semibold tracking-wide text-primary uppercase">{when}</p>
                  <p className="font-medium">{t}</p>
                  <p className="text-sm text-muted-foreground">{d}</p>
                </li>
              ))}
            </ol>
          </CardContent>
        </Card>
      </div>
    </Section>
  )
}

const TOOLS = [
  ["Kotlin", "Android 10 to 16"],
  ["sherpa-onnx", "Apache-2.0"],
  ["Silero VAD", "MIT"],
  ["IndicConformer (AI4Bharat)", "speech to text"],
  ["Gemma 4 E2B, via LiteRT-LM", "Apache-2.0"],
  ["Android TextToSpeech", "spoken replies"],
  ["Accessibility service", "one switch, by label"],
  ["Maestro", "test flows"],
  ["droidpilot (one file)", "MIT"],
]

export function Stack() {
  return (
    <div className="border-y bg-card/60 py-10">
      <p className="mb-6 text-center text-sm font-medium text-muted-foreground">Built with open-source tools, each checked for licence and network use</p>
      <Marquee pauseOnHover className="[--duration:36s] [--gap:1rem]">
        {TOOLS.map(([t, l]) => (
          <div key={t} className="flex items-center gap-2 rounded-full border bg-background px-4 py-2 text-sm">
            <span className="font-semibold">{t}</span>
            <span className="text-muted-foreground">· {l}</span>
          </div>
        ))}
      </Marquee>
    </div>
  )
}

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
    ["Turn on Bharosa", "Settings › Accessibility › Bharosa › turn it on. This lets it press the one switch it needs. It works without it, with fewer fixes."],
    ["Ask", "Open Bharosa, tap the big mic, and say what's wrong in Telugu, Hindi or English."],
  ]
  return (
    <Section
      id="download"
      eyebrow="Download"
      title="Put Bharosa on an Android phone"
      lead="Scan the code with an Android phone. It opens this section there, with the download button and the same steps."
    >
      <div className="grid gap-8 lg:grid-cols-[22rem_1fr]">
        <Card className="relative items-center overflow-hidden p-8 text-center">
          <div className="rounded-2xl border bg-white p-4">
            {qrTarget ? (
              <QRCodeSVG value={qrTarget} size={208} level="M" fgColor="#1b2333" marginSize={1} title="QR code: open the Bharosa download page on your phone" />
            ) : (
              <div className="size-[208px]" />
            )}
          </div>
          <p className="mt-3 break-all font-mono text-xs text-muted-foreground">{qrTarget}</p>
          <Separator className="my-5" />
          {apk.url ? (
            <>
              <Button asChild size="lg" className="w-full rounded-full">
                <a href={apk.url} download="bharosa-debug.apk">
                  <Download className="size-5" /> Download APK{apk.bytes ? ` · ${fmtBytes(apk.bytes)}` : ""}
                </a>
              </Button>
              {apk.sha256 && (
                <p className="mt-3 text-left text-[11px] leading-snug text-muted-foreground">
                  SHA-256 <span className="font-mono break-all">{apk.sha256}</span>
                </p>
              )}
            </>
          ) : (
            <p className="rounded-xl bg-accent p-3 text-sm text-accent-foreground">The download link isn't on this version of the site yet.</p>
          )}
          <BorderBeam size={160} duration={10} colorFrom="#0e7c6b" colorTo="#f2a516" />
        </Card>
        <div className="grid gap-4">
          <ol className="grid gap-3">
            {steps.map(([t, d], i) => (
              <li key={t} className="flex gap-4 rounded-2xl border bg-card p-4">
                <span className="grid size-9 shrink-0 place-items-center rounded-full bg-primary text-sm font-bold text-primary-foreground">{i + 1}</span>
                <div>
                  <p className="font-semibold">{t}</p>
                  <p className="text-sm text-muted-foreground">{d}</p>
                </div>
              </li>
            ))}
          </ol>
          <div className="flex gap-3 rounded-2xl border border-saffron/40 bg-accent p-4 text-sm text-accent-foreground">
            <AlertTriangle className="size-5 shrink-0" aria-hidden />
            <p>
              This is a debug build for the prototype round, signed with a test key and not from the Play Store. It needs Android 10 or later and asks for no internet permission. It understands requests with the keyword matcher; the Gemma model is not in this build.
            </p>
          </div>
          <div className="flex items-center gap-2 text-sm text-muted-foreground">
            <Smartphone className="size-4" aria-hidden /> Menus differ by phone maker; on iQOO and vivo phones the names may differ slightly.
          </div>
        </div>
      </div>
    </Section>
  )
}

export function Team() {
  return (
    <Section id="team" eyebrow="Team" title={TEAM.name}>
      <div className="grid gap-4 md:grid-cols-3">
        {TEAM.members.map((m) => (
          <Card key={m.name} className="p-6">
            <div className="grid size-12 place-items-center rounded-full bg-secondary text-lg font-bold text-secondary-foreground">
              {m.name.replace(/[^A-Za-z]/g, "").slice(0, 1) || "?"}
            </div>
            <p className="mt-4 font-semibold">{m.name}</p>
            <p className="text-sm text-primary">{m.role}</p>
            <p className="mt-1 text-sm text-muted-foreground">{m.line}</p>
          </Card>
        ))}
      </div>
    </Section>
  )
}

export function Footer() {
  return (
    <footer className="border-t bg-[#1b2333] text-white">
      <div className="mx-auto flex max-w-6xl flex-col gap-8 px-5 py-14 sm:px-8 md:flex-row md:items-end md:justify-between">
        <div>
          <p className="text-2xl font-bold">Bharosa means trust.</p>
          <p className="mt-2 max-w-md text-white/70">Say what's wrong, in your own language, and the phone fixes itself.</p>
          <Badge variant="outline" className="mt-4 rounded-full border-white/20 text-white/80">iQOO Builders Cup 2026 · Smart Living</Badge>
        </div>
        <div className="flex flex-wrap gap-2">
          {(
            [
              [Code2, "Code", LINKS.repo],
              [FileText, "Pitch deck", LINKS.deck],
              [ExternalLink, "Concept demo", LINKS.conceptDemo],
            ] as const
          ).map(([Icon, t, href]) => (
            <Button key={t} asChild variant="outline" className="rounded-full border-white/20 bg-transparent text-white hover:bg-white/10 hover:text-white">
              <a href={href} target="_blank" rel="noreferrer"><Icon className="size-4" /> {t}</a>
            </Button>
          ))}
        </div>
      </div>
      <p className="pb-8 text-center text-xs text-white/50">
        Concept screens are designs, not photos of a device. Figures marked as targets are not measured yet. {TEAM.contact}
      </p>
    </footer>
  )
}
