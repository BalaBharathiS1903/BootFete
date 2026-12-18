import Navbar from '../components/common/Navbar';
import Footer from '../components/common/Footer';
import HeroSection from '../components/landing/HeroSection';
import AboutSection from '../components/landing/AboutSection';
import EventsSection from '../components/landing/EventsSection';
import ScheduleSection from '../components/landing/ScheduleSection';
import HighlightsSection from '../components/landing/HighlightsSection';
import SponsorsSection from '../components/landing/SponsorsSection';
import GallerySection from '../components/landing/GallerySection';
import CtaSection from '../components/landing/CtaSection';

export default function LandingPage() {
  return (
    <div className="min-h-screen ice-canvas text-[#1E2432] flex flex-col">
      <Navbar />
      <main className="flex-1">
        <HeroSection />
        <AboutSection />
        <EventsSection />
        <ScheduleSection compact />
        <HighlightsSection />
        <SponsorsSection />
        <GallerySection />
        <CtaSection />
      </main>
      <Footer />
    </div>
  );
}
