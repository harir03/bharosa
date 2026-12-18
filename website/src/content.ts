// Everything a teammate may need to change before submission lives here.

export const LINKS = {
  repo: "https://github.com/harir03/bharosa",
  buildBranch: "https://github.com/harir03/bharosa/tree/build/prototype-1",
  checklist: "https://github.com/harir03/bharosa/blob/build/prototype-1/docs/FEATURE_CHECKLIST.md",
  testReport: "https://github.com/harir03/bharosa/blob/build/prototype-1/docs/TEST_REPORT.md",
  deck: "https://github.com/harir03/bharosa/blob/main/Bharosa_iQOO_Builders_Cup.pdf",
  conceptDemo: "https://bharosa-demo.vercel.app",
}

// The emulator test recording. Paste a YouTube link, or an .mp4 path
// (for example "/video/bharosa-emulator-test.mp4" in public/video/), and
// the placeholder in "See it run" turns into the video. Leave "" for now.
export const TEST_VIDEO_URL = ""

// Team names are still placeholders in the deck too (slide 14).
export const TEAM = {
  name: "[Team name]",
  contact: "[Contact email]",
  members: [
    { name: "[Member 1 name]", role: "[Role, e.g. Team lead and Android]", line: "[College, one line on skills]" },
    { name: "[Member 2 name]", role: "[Role, e.g. On-device AI]", line: "[College, one line on skills]" },
    { name: "[Member 3 name]", role: "[Role, e.g. Speech and design]", line: "[College, one line on skills]" },
  ],
}

// From docs/FEATURE_CHECKLIST.md on build/prototype-1 (18 Dec 2026, 108 rows).
export const CHECKLIST = {
  date: "18 Dec 2026",
  commit: "ab7acd9",
  total: 108,
  tested: 22,
  phoneOnly: 52,
  notBuilt: 14,
  claim: 20,
  tests: 456,
  requests: { passed: 91, total: 92 },
}

export type Status = "tested" | "phone" | "notbuilt" | "plan"

export const STATUS_LABEL: Record<Status, string> = {
  tested: "Built and tested",
  phone: "Built, needs a phone",
  notbuilt: "Not built yet",
  plan: "Plan or target",
}
