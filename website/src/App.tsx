import { Nav, Hero } from "@/components/site/Hero"
import { Problem, HowItWorks } from "@/components/site/Story"
import { Demo } from "@/components/site/Demo"
import { Built } from "@/components/site/Built"
import { DownloadSection, Safety, Business, Team, Footer } from "@/components/site/Rest"

export default function App() {
  return (
    <>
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
        <Team />
      </main>
      <Footer />
    </>
  )
}
