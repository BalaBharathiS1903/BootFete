import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import Navbar from '../components/common/Navbar';
import Footer from '../components/common/Footer';
import EventWordmark from '../components/common/EventWordmark';
import client from '../api/client';
import { Button, ErrorState, LoadingState, SurfaceCard, TagChip } from '../components/ui';
import DepartmentRegistration from './DepartmentRegistration';

export default function RegisterPage() {
  const [params] = useSearchParams();
  const [events, setEvents] = useState(null);
  const [failed, setFailed] = useState(false);
  const [retry, setRetry] = useState(0);
  useEffect(() => {
    let active = true;
    client.get('/api/public/events').then(({ data }) => {
      if (active) setEvents(data.filter(ev => ev.isOpen));
    }).catch(() => { if (active) setFailed(true); });
    return () => { active = false; };
  }, [retry]);

  const requested = params.get('event')?.toLowerCase();
  const initialEvent = events?.find(e => [String(e.id), e.title, e.title.split(' - ')[0]]
    .some(value => value.toLowerCase() === requested));

  return <div className="min-h-screen ice-canvas flex flex-col">
    <Navbar />
    <main className="flex-1 w-full max-w-[1880px] mx-auto px-4 sm:px-8 lg:px-12 py-10 space-y-6">
      <SurfaceCard className="p-6 sm:p-8 flex flex-wrap items-center justify-between gap-4">
        <div>
          <TagChip tone="success">Registration · Instant Clash Check</TagChip>
          <h1 className="font-display font-extrabold text-3xl text-[#1E2432] mt-2">
            <EventWordmark /> Department Registration
          </h1>
          <p className="text-sm text-[#525E72] mt-1">
            Register up to 10 members per submission. Each participant pays ₹150 once for up to two non-overlapping events.
          </p>
        </div>
        <Button to="/schedule" variant="secondary" target="_blank" rel="noopener noreferrer">Compare Round Schedule</Button>
      </SurfaceCard>
      {failed ? <ErrorState title="Could not load events" message="Check your connection."
        onRetry={() => { setFailed(false); setRetry(n => n + 1); }} /> :
        !events ? <LoadingState message="Loading events..." /> :
        events.length ? <DepartmentRegistration events={events} initialEvent={initialEvent} /> :
        <p>No events are open for registration.</p>}
    </main>
    <Footer />
  </div>;
}
