import type { ReactNode } from "react"
import { cn } from "@/lib/utils"
import { Badge } from "@/components/ui/badge"
import { BlurFade } from "@/components/magicui/blur-fade"
import { STATUS_LABEL, type Status } from "@/content"
import { CheckCircle2, Smartphone, CircleDashed, Target } from "lucide-react"

const STATUS_STYLE: Record<Status, string> = {
  tested: "bg-secondary text-secondary-foreground border-primary/20",
  phone: "bg-sky-50 text-sky-800 border-sky-200",
  notbuilt: "bg-muted text-muted-foreground border-border",
  plan: "bg-accent text-accent-foreground border-saffron/30",
}
const STATUS_ICON: Record<Status, typeof CheckCircle2> = {
  tested: CheckCircle2,
  phone: Smartphone,
  notbuilt: CircleDashed,
  plan: Target,
}

export function StatusBadge({ s, className }: { s: Status; className?: string }) {
  const Icon = STATUS_ICON[s]
  return (
    <Badge variant="outline" className={cn("gap-1 rounded-full px-2.5 py-0.5 font-medium", STATUS_STYLE[s], className)}>
      <Icon className="size-3.5" aria-hidden />
      {STATUS_LABEL[s]}
    </Badge>
  )
}

export function Section({
  id,
  eyebrow,
  title,
  lead,
  children,
  className,
}: {
  id: string
  eyebrow: string
  title: ReactNode
  lead?: ReactNode
  children: ReactNode
  className?: string
}) {
  return (
    <section id={id} className={cn("relative mx-auto max-w-6xl px-5 py-20 sm:px-8 sm:py-28", className)}>
      <BlurFade inView>
        <p className="text-sm font-semibold tracking-wide text-primary uppercase">{eyebrow}</p>
        <h2 className="mt-3 max-w-3xl text-3xl font-bold tracking-tight text-balance sm:text-4xl">{title}</h2>
        {lead && <p className="mt-4 max-w-2xl text-lg text-pretty text-muted-foreground">{lead}</p>}
      </BlurFade>
      <div className="mt-12">{children}</div>
    </section>
  )
}
