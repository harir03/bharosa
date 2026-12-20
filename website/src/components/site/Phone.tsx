import type { ReactNode } from "react"
import { BatteryFull, Check, Mic, Plane, RotateCcw, ShieldCheck, Signal } from "lucide-react"
import { cn } from "@/lib/utils"

/** An iPhone-style frame with a status bar and the Dynamic Island. The screen inside is light (".paper"). */
export function IPhone({ children, className, time = "9:41", screenClass }: { children: ReactNode; className?: string; time?: string; screenClass?: string }) {
  return (
    <div className={cn("iphone", className)}>
      <div className={cn("iphone-screen paper", screenClass)}>
        <div className="iphone-island" aria-hidden />
        <div className="relative z-10 flex items-center justify-between px-7 pt-[1.05rem] text-[13px] font-semibold text-foreground" aria-hidden>
          <span className="tabular-nums">{time}</span>
          <span className="flex items-center gap-1.5">
            <Plane className="size-3.5" />
            <Signal className="size-3.5 opacity-40" />
            <BatteryFull className="size-[1.1rem]" />
          </span>
        </div>
        {children}
      </div>
    </div>
  )
}

function AppBar({ sub }: { sub: string }) {
  return (
    <div className="flex items-center gap-2.5">
      <img src="/favicon.svg" alt="" className="size-9" />
      <div>
        <p className="text-[15px] leading-tight font-semibold">Bharosa</p>
        <p className="text-xs text-muted-foreground">{sub}</p>
      </div>
    </div>
  )
}

/** Screen 1: the elder taps the mic and speaks in Telugu. */
export function ListenScreen() {
  return (
    <div className="flex h-[33rem] flex-col px-5 pt-6 pb-8">
      <AppBar sub="Listening" />
      <div className="mt-6 self-start rounded-full bg-secondary px-3 py-1 text-xs font-semibold text-secondary-foreground">
        <span className="font-indic">తెలుగు</span> · Telugu
      </div>
      <div className="mt-auto text-center">
        <p className="font-indic text-[22px] leading-snug font-semibold">నా ఫోన్ మోగట్లేదు</p>
        <p className="mt-1 text-sm text-muted-foreground">“My phone isn't ringing”</p>
      </div>
      <div className="relative mx-auto mt-10 grid size-28 place-items-center">
        <span className="ring-pulse absolute inset-0 rounded-full bg-primary/30" aria-hidden />
        <span className="absolute inset-2 rounded-full bg-primary/15" aria-hidden />
        <span className="relative grid size-20 place-items-center rounded-full bg-primary text-white shadow-[0_12px_30px_-8px_rgba(29,91,216,0.7)]">
          <Mic className="size-9" />
        </span>
      </div>
      <p className="mt-6 text-center text-xs text-muted-foreground">Tap and speak. No internet needed.</p>
    </div>
  )
}

/** Screen 3: the fix is done and checked, with an undo. */
export function FixedScreen() {
  return (
    <div className="flex h-[33rem] flex-col px-5 pt-6 pb-8">
      <AppBar sub="Done" />
      <div className="mt-10 grid place-items-center text-center">
        <span className="grid size-20 place-items-center rounded-full bg-[#e7f6ec] text-[#1a7f3c]">
          <Check className="size-10" strokeWidth={3} />
        </span>
        <p className="mt-5 text-[21px] leading-snug font-semibold">Calls will ring now</p>
        <p className="mt-1.5 px-2 text-sm text-muted-foreground">Do Not Disturb was on. I turned it off.</p>
      </div>
      <div className="mt-7 grid gap-2 rounded-2xl bg-muted p-4 text-sm">
        <p className="flex items-center gap-2">
          <ShieldCheck className="size-4 text-[#1a7f3c]" /> Checked again: Do Not Disturb off
        </p>
        <p className="flex items-center gap-2 text-muted-foreground">
          <ShieldCheck className="size-4 text-[#1a7f3c]" /> You said yes before the change
        </p>
      </div>
      <div className="mt-auto grid gap-2">
        <span className="flex h-12 items-center justify-center gap-2 rounded-2xl border border-primary/30 text-[15px] font-semibold text-primary">
          <RotateCcw className="size-4" /> Undo · for 30 minutes
        </span>
        <p className="text-center text-[11px] text-muted-foreground">Bharosa network calls: 0</p>
      </div>
    </div>
  )
}
