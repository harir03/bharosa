import { Nav, Hero, Stats } from "@/components/site/Hero"
import { Problem, HowItWorks } from "@/components/site/Story"
import { Demo } from "@/components/site/Demo"
import { Built } from "@/components/site/Built"
import { Safety, Business, Stack, DownloadSection, Team, Footer } from "@/components/site/Rest"

export default function App() {
  return (
    <>
      <Nav />
      <main>
        <Hero />
        <Stats />
        <Problem />
        <HowItWorks />
        <Demo />
        <Built />
        <Safety />
        <Stack />
        <Business />
        <DownloadSection />
        <Team />
      </main>
      <Footer />
    </>
  )
}
