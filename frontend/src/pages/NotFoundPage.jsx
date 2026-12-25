import { EVENT_NAME } from '../data/brand.js';
import { Link } from 'react-router-dom';
import Navbar from '../components/common/Navbar';
import Footer from '../components/common/Footer';
import { Button, SurfaceCard, TagChip } from '../components/ui';

export default function NotFoundPage() {
  return (
    <div className="min-h-screen ice-canvas flex flex-col">
      <Navbar />
      <main className="flex-1 w-full px-4 sm:px-8 lg:px-12 py-12 flex items-center justify-center">
        <SurfaceCard className="w-full p-10 sm:p-16 text-center shadow-frame space-y-4 rounded-[28px]">
          <TagChip>Error 404</TagChip>
          <h1 className="font-display font-extrabold text-3xl text-[#1E2432]">Page Not Found</h1>
          <p className="text-xs text-[#525E72]">
            The {EVENT_NAME} link you followed does not exist or has moved.
          </p>
          <div className="pt-2 flex justify-center gap-3">
            <Link to="/">
              <Button>Go Home</Button>
            </Link>
            <Link to="/schedule">
              <Button variant="secondary">View Schedule</Button>
            </Link>
          </div>
        </SurfaceCard>
      </main>
      <Footer />
    </div>
  );
}
