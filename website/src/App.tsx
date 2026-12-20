import { Nav, Hero } from "@/components/site/Hero"
import { Problem, HowItWorks } from "@/components/site/Story"
import { Demo } from "@/components/site/Demo"
import { Built } from "@/components/site/Built"
import { Backdrop } from "@/components/site/Backdrop"
import { DownloadSection, Safety, Business, Close, Footer } from "@/components/site/Rest"

export default function App() {
  return (
    <div className="relative isolate">
      <Backdrop />
      <Nav />
      <main>
        <Hero />
        <DownloadSection />
        <Problem />
        <HowItWorks />
        <Demo />
        <Built />
        <Safety />
        <Business />
        <Close />
      </main>
      <Footer />
    </div>
  )
}
