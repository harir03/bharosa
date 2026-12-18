import { StrictMode } from "react"
import { createRoot } from "react-dom/client"
import "@fontsource-variable/inter"
import "@fontsource-variable/jetbrains-mono"
import "@fontsource/noto-sans-telugu/400.css"
import "@fontsource/noto-sans-telugu/600.css"
import "@fontsource/noto-sans-devanagari/400.css"
import "@fontsource/noto-sans-devanagari/600.css"
import "./index.css"
import App from "./App"

createRoot(document.getElementById("root")!).render(
  <StrictMode>
    <App />
  </StrictMode>,
)

// Fade the loading screen out once the fonts are in, but show the mark for at
// least 1.2 s after the page started loading so the draw-in finishes, and never wait more than 3 s.
// The hero rises in as the loading screen fades (see .hero-in in index.css).
const ready = () => document.documentElement.classList.add("ready")
const boot = document.getElementById("boot")
if (!boot) ready()
else {
  const reduced = window.matchMedia("(prefers-reduced-motion: reduce)").matches
  const min = reduced ? 0 : 1200
  const hide = () => {
    const wait = Math.max(0, min - performance.now())
    window.setTimeout(() => {
      boot.classList.add("done")
      ready()
      window.setTimeout(() => boot.remove(), 500)
    }, wait)
  }
  Promise.race([document.fonts.ready, new Promise((r) => window.setTimeout(r, 3000))]).then(hide)
}
