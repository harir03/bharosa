// Hand-drawn SVG diagrams for the site, all 440 units wide so they stay
// readable on a phone (about 0.8 scale at 360 px). Box styles carry the
// status: solid white = built and tested, dashed white = built, needs a phone,
// dim = not built yet, dotted dim = plan or hypothesis. Cyan lines are
// dimensions and callouts, as on an engineering drawing.
import { Box, Dim, Label, Line, Svg } from "./common"

export function ProblemDiagram() {
  const screens = ["Settings", "Apps", "WhatsApp", "Notifications"]
  return (
    <Svg w={440} h={392} label="Today the fix is four English menus deep: Settings, Apps, WhatsApp, Notifications, then a switch. With Bharosa the elder says the problem in their own words, Bharosa finds the cause, asks a yes, turns the switch on and reads it again.">
      {(m) => (
        <>
          <Label x={10} y={20} className="xs">TODAY</Label>
          <Label x={240} y={20} className="xs">WITH BHAROSA</Label>
          {screens.map((s, k) => (
            <Box key={s} x={10} y={36 + k * 66} w={180} h={46} title={s} kind="notbuilt" i={k} />
          ))}
          {[0, 1, 2].map((k) => (
            <Line key={k} m={m} kind="grey" i={k + 1} d={`M100 ${82 + k * 66}V${100 + k * 66}`} />
          ))}
          <Line m={m} kind="grey" i={4} d="M100 280V300" />
          <g className="pop" style={{ ["--i" as string]: 5 }}>
            <rect x={70} y={304} width={60} height={30} rx={15} fill="none" stroke="var(--grey)" strokeWidth={1.4} />
            <circle cx={86} cy={319} r={10} fill="var(--grey)" />
          </g>
          <Label x={100} y={360} anchor="middle" className="s" i={5}>
            the switch, in English menus
          </Label>

          <Dim m={m} x1={215} y1={36} x2={215} y2={334} label="4 menus, then a switch" i={6} />
          <Box x={240} y={36} w={190} h={64} title="My WhatsApp messages" sub="stopped coming" i={1} />
          <Line m={m} i={2} d="M335 100V128" />
          <Box x={240} y={130} w={190} h={56} title="Bharosa" sub="reads 5 likely causes" kind="key" i={3} />
          <Line m={m} i={4} d="M335 186V214" />
          <Box x={240} y={216} w={190} h={56} title="Asks a yes" sub="turn notifications on?" i={5} />
          <Line m={m} i={6} d="M335 272V300" />
          <Box x={240} y={302} w={190} h={56} title="Switch on" sub="then read again" i={7} />
        </>
      )}
    </Svg>
  )
}

const PIPE: { t: string; a: string; b: string; k: "tested" | "phone" }[] = [
  { t: "Listen", a: "side key, tile", b: "or floating mic", k: "phone" },
  { t: "Hear", a: "Silero VAD +", b: "IndicConformer, offline", k: "phone" },
  { t: "Pick one recipe", a: "one of a fixed list", b: "of tested fixes", k: "tested" },
  { t: "Ask a yes", a: "reads the plan back;", b: "no or silence cancels", k: "tested" },
  { t: "Act", a: "intent, setting, a tap", b: "or a spoken guide", k: "phone" },
  { t: "Check", a: "reads the phone again,", b: "says if it didn't hold", k: "tested" },
  { t: "Speak", a: "in the chosen language,", b: "with big captions", k: "phone" },
]

export function PipelineDiagram() {
  return (
    <Svg
      w={440}
      h={612}
      label="Seven steps, all on the phone: listen, hear, pick one recipe, ask a yes, act, check, speak. Picking, asking and checking are built and tested; the others are built and need a phone."
    >
      {(m) => (
        <>
          <rect className="zone pop" x={0} y={0} width={440} height={612} rx={16} />
          <Label x={22} y={30}>On the phone · no INTERNET permission</Label>
          <Dim m={m} x1={424} y1={50} x2={424} y2={584} label="7 steps · all on the phone" i={8} />
          {PIPE.map((p, k) => {
            const y = 50 + k * 80
            return (
              <g key={p.t}>
                <Box x={22} y={y} w={196} h={54} title={p.t} kind={p.k} i={k} />
                <Label x={240} y={y + 23} className="s" i={k}>
                  {p.a}
                </Label>
                <Label x={240} y={y + 41} className="s" i={k}>
                  {p.b}
                </Label>
                {k < PIPE.length - 1 && <Line m={m} i={k + 1} d={`M120 ${y + 54}V${y + 78}`} />}
              </g>
            )
          })}
        </>
      )}
    </Svg>
  )
}

export function LadderDiagram() {
  const rungs: { t: string; s: string; k: "tested" | "phone" | "notbuilt" }[] = [
    { t: "1  Gemma 4 E2B", s: "small model; its answer is checked", k: "phone" },
    { t: "2  Meaning match", s: "small embedding model", k: "notbuilt" },
    { t: "3  Keywords, multilingual", s: "103 of 104 test requests right", k: "tested" },
    { t: "4  Big buttons", s: "the elder taps the problem", k: "tested" },
  ]
  const ys = [96, 208, 320, 432]
  return (
    <Svg
      w={440}
      h={566}
      label="The request goes to rung 1, a small Gemma model; if it is unsure, disagrees with the keywords or is missing, rung 2, a meaning match; then rung 3, keywords; then rung 4, big buttons. A hot phone skips the model. Whichever rung answers gives one recipe and its details."
    >
      {(m) => (
        <>
          <Box x={40} y={10} w={260} h={46} title="The request, as text" i={0} />
          {rungs.map((r, k) => (
            <Box key={r.t} x={40} y={ys[k]} w={260} h={62} title={r.t} sub={r.s} kind={r.k} i={k + 1} align="start" />
          ))}
          <Line m={m} i={1} d="M170 56V94" />
          <Line m={m} i={2} d="M170 158V206" />
          <Label x={180} y={186} className="s" i={2}>unsure, a clash, or no model</Label>
          <Line m={m} i={3} d="M170 270V318" />
          <Label x={180} y={298} className="s" i={3}>no match</Label>
          <Line m={m} i={4} d="M170 382V430" />
          <Label x={180} y={410} className="s" i={4}>no match</Label>

          <Line m={m} kind="grey" i={2} d="M40 33H16V239H38" />
          {/* The rotation sits on a group: .pop animates transform on the text itself. */}
          <g transform="rotate(-90 11 136)">
            <text className="xs pop" x={11} y={136} textAnchor="middle" style={{ ["--i" as string]: 2 }}>
              hot phone skips
            </text>
          </g>

          {ys.map((y, k) => (
            <Line key={y} m={m} i={k + 2} end={false} d={`M300 ${y + 31}H372`} />
          ))}
          <Line m={m} i={6} d="M372 127V512" />
          <Box x={232} y={514} w={200} h={46} title="One recipe + details" kind="key" i={7} />
        </>
      )}
    </Svg>
  )
}

export function ActDiagram() {
  const ways: { t: string; s: string; k: "tested" | "phone" | "notbuilt" }[] = [
    { t: "Open the right page", s: "alarm, calendar, maps, Settings", k: "phone" },
    { t: "Change a setting", s: "DND, ringer, volume, text size", k: "phone" },
    { t: "Press one switch", s: "found by its label, not position", k: "phone" },
    { t: "Guided mode", s: "ring, arrow and a spoken step", k: "phone" },
    { t: "AppFunctions", s: "for vivo's own assistant", k: "notbuilt" },
  ]
  return (
    <Svg
      w={440}
      h={518}
      label="After the yes, Bharosa uses the gentlest way that works: open the right page, change a setting, press one switch found by its label, or guided mode, which shows and says which button to press. AppFunctions is not built. Then it reads the phone again."
    >
      {(m) => (
        <>
          <Box x={40} y={10} w={260} h={56} title="After the yes" sub="one recipe and its details" kind="key" i={0} />
          <Line m={m} i={1} end={false} d="M40 38H20V421" />
          {ways.map((w, k) => {
            const y = 96 + k * 74
            return (
              <g key={w.t}>
                <Line m={m} i={k + 1} kind={w.k === "notbuilt" ? "grey" : "blue"} d={`M20 ${y + 29}H38`} />
                <Box x={40} y={y} w={260} h={58} title={w.t} sub={w.s} kind={w.k} i={k + 1} align="start" />
                <Line m={m} i={k + 2} kind={w.k === "notbuilt" ? "grey" : "blue"} end={false} d={`M300 ${y + 29}H372`} />
              </g>
            )
          })}
          <Line m={m} i={6} d="M372 125V466" />
          <Box x={200} y={468} w={232} h={46} title="Check: read the phone again" kind="tested" i={7} />
        </>
      )}
    </Svg>
  )
}

export function YesGateDiagram() {
  return (
    <Svg
      w={440}
      h={428}
      label="Bharosa reads the plan back and the elder answers. A yes word from a short list leads to the change, with an undo saved for 30 minutes. A no, a mix of yes and no, anything else or silence stops it and nothing changes."
    >
      {(m) => (
        <>
          <Box x={110} y={10} w={220} h={50} title="Reads the plan back" kind="tested" i={0} />
          <Line m={m} i={1} d="M220 60V88" />
          <Box x={110} y={90} w={220} h={50} title="The elder answers" i={1} />
          <Line m={m} i={2} d="M220 140V166H110V193" />
          <Line m={m} i={2} d="M220 166H330V193" />
          <Box x={10} y={195} w={200} h={58} title="A yes word" sub="from a short list" kind="tested" i={3} />
          <Box x={230} y={195} w={200} h={58} title="No, a mix, or silence" sub="“haan nahin” counts as no" kind="tested" i={3} />
          <Line m={m} i={4} d="M110 253V281" />
          <Line m={m} i={4} d="M330 253V281" />
          <Box x={10} y={283} w={200} h={50} title="Change, save an undo" kind="phone" i={5} />
          <Box x={230} y={283} w={200} h={50} title="Stop, change nothing" kind="tested" i={5} />
          <Line m={m} i={6} d="M110 333V361" />
          <Box x={10} y={363} w={200} h={58} title="Undo for 30 minutes" sub="one tap, or say “undo”" kind="phone" i={7} />
        </>
      )}
    </Svg>
  )
}

export function ValueDiagram() {
  const who = [
    { x: 0, t: "Elders", s: ["fix it without", "waiting for family"] },
    { x: 152, t: "Families", s: ["fewer “fix my", "phone” calls"] },
    { x: 304, t: "iQOO and vivo", s: ["a reason to buy,", "fewer support calls"] },
  ]
  return (
    <Svg
      w={440}
      h={384}
      label="The recipe library helps elders fix the phone without waiting, families get fewer calls, and iQOO and vivo get a reason to buy and fewer support calls. How iQOO could pay is a hypothesis: ship it in OriginOS, licence it per device, or count support calls avoided."
    >
      {(m) => (
        <>
          <Box x={95} y={10} w={250} h={58} title="Bharosa's recipe library" sub="tested fixes, on the phone" kind="key" i={0} />
          <Line m={m} i={1} d="M220 68V100H68V138" />
          <Line m={m} i={1} d="M220 100V138" />
          <Line m={m} i={1} d="M220 100H372V138" />
          {who.map((w, k) => (
            <Box key={w.t} x={w.x} y={140} w={136} h={74} title={w.t} sub={w.s} i={k + 2} />
          ))}
          <Line m={m} kind="grey" i={5} d="M372 214V288" />
          <Label x={382} y={256} className="s" i={5}>could pay</Label>
          <Box
            x={120}
            y={290}
            w={320}
            h={88}
            title="Three ways iQOO could pay"
            sub={["1  ship it in OriginOS", "2  licence it per active device", "3  count support calls avoided"]}
            kind="plan"
            align="start"
            i={6}
          />
        </>
      )}
    </Svg>
  )
}
