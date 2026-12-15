import Navbar from '../components/common/Navbar';
import Footer from '../components/common/Footer';
import HeroSection from '../components/landing/HeroSection';
import AboutSection from '../components/landing/AboutSection';
import EventsSection from '../components/landing/EventsSection';
import HighlightsSection from '../components/landing/HighlightsSection';
import CtaSection from '../components/landing/CtaSection';

export default function LandingPage() {
  return (
    <div className="min-h-screen flex flex-col ice-bg text-[#1E293B]">
      <Navbar />
      <main className="flex-1">
        <HeroSection />
        <AboutSection />
        <EventsSection />
        <HighlightsSection />
        <CtaSection />
      </main>
      <Footer />
    </div>
  );
}
