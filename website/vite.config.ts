import { defineConfig } from "vite"
import react from "@vitejs/plugin-react"
import tailwindcss from "@tailwindcss/vite"
import path from "node:path"
import fs from "node:fs"
import crypto from "node:crypto"

// scripts/fetch-apk.mjs puts the APK at public/bharosa.apk before the build
// (see apk.json). If it is present, the download section links to it and
// shows its size and SHA-256. VITE_APK_URL wins for the link.
const apkPath = path.resolve(__dirname, "public/bharosa.apk")
let apk = { url: "", bytes: 0, sha256: "" }
if (fs.existsSync(apkPath)) {
  const buf = fs.readFileSync(apkPath)
  apk = { url: (process.env.SITE_BASE ?? "/") + "bharosa.apk", bytes: buf.length, sha256: crypto.createHash("sha256").update(buf).digest("hex") }
}
if (process.env.VITE_APK_URL) apk.url = process.env.VITE_APK_URL

export default defineConfig({
  base: process.env.SITE_BASE ?? "/",
  plugins: [react(), tailwindcss()],
  resolve: { alias: { "@": path.resolve(__dirname, "./src") } },
  define: { __APK__: JSON.stringify(apk) },
})
