// Everything a teammate may need to change before submission lives here.

export const LINKS = {
  repo: "https://github.com/harir03/bharosa",
  buildBranch: "https://github.com/harir03/bharosa/tree/build/prototype-1",
  checklist: "https://github.com/harir03/bharosa/blob/build/prototype-1/docs/FEATURE_CHECKLIST.md",
  testReport: "https://github.com/harir03/bharosa/blob/build/prototype-1/docs/TEST_REPORT.md",
  // Submission links Hari gave on 21 Dec. The demo video is the intro film on the home page.
  prototype: "https://bharosa-site.vercel.app/",
  teamVideo: "https://youtu.be/2_RyzmylsUk?si=N-WR4M4LUDC2onQw",
  deck: "https://drive.google.com/drive/folders/1-Z1TAd3g6DOzpisdo-2RGNWwR8RBifuj?usp=sharing",
  demoVideo: "https://bharosa-site.vercel.app/#film",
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

// From docs/FEATURE_CHECKLIST.md and docs/TEST_REPORT.md on build/prototype-1
// at 0518da3 (19 Dec 2026, 111 rows). Tests and the requests file were run
// again on that commit for this site: 472 tests, 0 failures, 0 skipped;
// tests/requests.csv 103 of 104 (the miss is en-20).
export const CHECKLIST = {
  date: "19 Dec 2026",
  commit: "0518da3",
  total: 111,
  tested: 23,
  phoneOnly: 56,
  notBuilt: 12,
  claim: 20,
  tests: 472,
  requests: { passed: 103, total: 104 },
}

export type Status = "tested" | "phone" | "notbuilt" | "plan"

export const STATUS_LABEL: Record<Status, string> = {
  tested: "Built and tested",
  phone: "Built, needs a phone",
  notbuilt: "Not built yet",
  plan: "Plan or target",
}
