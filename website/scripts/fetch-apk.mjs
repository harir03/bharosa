// Fetches the APK for the download button at build time.
// GitHub takes no file over 100 MB, so the APK lives on the branch
// apk/main-voices-20dec as parts. This joins them in order, checks the
// SHA-256 and writes public/bharosa.apk, which vite copies into dist.
import fs from "node:fs"
import path from "node:path"
import crypto from "node:crypto"
import { fileURLToPath } from "node:url"

const here = path.dirname(fileURLToPath(import.meta.url))
const cfg = JSON.parse(fs.readFileSync(path.join(here, "..", "apk.json"), "utf8"))
const out = path.join(here, "..", "public", cfg.file)

const sha = (buf) => crypto.createHash("sha256").update(buf).digest("hex")

if (fs.existsSync(out) && sha(fs.readFileSync(out)) === cfg.sha256) {
  console.log(`apk: ${cfg.file} already present and checked`)
  process.exit(0)
}

const parts = []
for (const p of cfg.parts) {
  const url = `https://raw.githubusercontent.com/${cfg.repo}/${cfg.commit}/${p.name}`
  let buf
  for (let tryNo = 1; tryNo <= 3; tryNo++) {
    try {
      const res = await fetch(url)
      if (!res.ok) throw new Error(`HTTP ${res.status}`)
      buf = Buffer.from(await res.arrayBuffer())
      if (sha(buf) !== p.sha256) throw new Error("part checksum differs")
      break
    } catch (e) {
      console.warn(`apk: ${p.name} try ${tryNo} failed: ${e.message}`)
      buf = undefined
    }
  }
  if (!buf) throw new Error(`apk: could not fetch ${p.name}`)
  parts.push(buf)
  console.log(`apk: ${p.name} ok (${buf.length} bytes)`)
}
const whole = Buffer.concat(parts)
if (whole.length !== cfg.bytes || sha(whole) !== cfg.sha256) throw new Error("apk: joined file does not match")
fs.writeFileSync(out, whole)
console.log(`apk: wrote public/${cfg.file} (${whole.length} bytes, ${cfg.sha256})`)
