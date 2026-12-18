import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, Calendar, Clock, MapPin, Users } from 'lucide-react';
import Navbar from '../components/common/Navbar';
import Footer from '../components/common/Footer';
import client, { formatApiError } from '../api/client';
import { formatTime12, getEventVisual } from '../data/eventConfig';
import { BoardCard, Button, ErrorState, LoadingState, SurfaceCard, TagChip, WellColumn } from '../components/ui';

export default function EventDetailPage() {
  const { id } = useParams();
  const [ev, setEv] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await client.get(`/api/public/events/${id}`);
      setEv(res.data);
    } catch (err) {
      setError(formatApiError(err, 'Event details could not be loaded.'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [id]);

  const info = ev?.information || {};
  const art = getEventVisual(ev?.title);

  return (
    <div className="min-h-screen ice-canvas text-[#1E2432] flex flex-col">
      <Navbar />
      <main className="flex-1 w-full px-4 sm:px-8 lg:px-12 py-10 space-y-6">
        <Link
          to="/events"
          className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#525E72] hover:text-[#1E2432]"
        >
          <ArrowLeft className="w-4 h-4" /> Back to All Events
        </Link>

        {loading ? (
          <LoadingState message="Loading event details..." />
        ) : error || !ev ? (
          <ErrorState title="Event Unavailable" message={error || 'Event not found.'} onRetry={load} />
        ) : (
          <div className="space-y-6">
            <SurfaceCard className="p-6 sm:p-8">
              <div className="grid md:grid-cols-12 gap-6 items-center">
                <div className="md:col-span-5 rounded-[18px] overflow-hidden border border-[#E2E8F0] bg-[#F4F7FC] aspect-[4/3]">
                  <img src={art.image} alt={art.alt} className="w-full h-full object-cover" />
                </div>
                <div className="md:col-span-7 space-y-4">
                  <div className="flex flex-wrap items-center gap-2">
                    <TagChip tone="obsidian">
                      {ev.eventType === 'INDIVIDUAL'
                        ? 'Individual Contest'
                        : `Team (${ev.minTeamSize}–${ev.maxTeamSize} Members)`}
                    </TagChip>
                    <TagChip tone={ev.isOpen ? 'success' : 'danger'}>
                      {ev.isOpen ? 'Registration Open' : 'Closed'}
                    </TagChip>
                    <TagChip>#{ev.activeRegistrationCount || 0} Active Entries</TagChip>
                  </div>

                  <h1 className="font-display font-extrabold text-3xl sm:text-4xl text-[#1E2432]">
                    {ev.title}
                  </h1>
                  <p className="font-semibold text-lg">₹{ev.price ?? 150}</p>
              <p className="text-sm text-[#525E72] leading-relaxed">{ev.description}</p>

                  <div className="flex flex-wrap gap-3 pt-2">
                    {ev.isOpen && <Link to={`/register?event=${ev.id}`}>
                      <Button size="lg">Register for {ev.title} →</Button>
                    </Link>}
                    <Link to="/schedule">
                      <Button variant="secondary" size="lg">
                        Compare Full Schedule
                      </Button>
                    </Link>
                  </div>
                </div>
              </div>
            </SurfaceCard>

            <div className="grid md:grid-cols-2 gap-6">
              <WellColumn icon={Calendar} title="Rounds, Timings & Venues" count={ev.rounds?.length || 0}>
                {(ev.rounds || []).map((r) => (
                  <BoardCard key={r.id} accent={r.roundType === 'PRELIMS' ? 'info' : 'success'}>
                    <div className="text-xs space-y-1.5">
                      <div className="flex items-center justify-between">
                        <span className="font-display font-bold text-sm text-[#1E2432]">{r.roundType}</span>
                        <TagChip>{r.roundDate}</TagChip>
                      </div>
                      <div className="flex items-center gap-2 font-semibold text-[#1E2432]">
                        <Clock className="w-3.5 h-3.5 text-[#363D4E]" />
                        {formatTime12(r.startTime)} – {formatTime12(r.endTime)}
                      </div>
                      <div className="flex items-center gap-2 text-[#525E72]">
                        <MapPin className="w-3.5 h-3.5" /> {r.venueName}
                        {r.building ? ` · ${r.building}` : ''}
                      </div>
                    </div>
                  </BoardCard>
                ))}
              </WellColumn>

              <WellColumn icon={Users} title="Event contacts">
                <BoardCard><h3 className="font-semibold text-xs text-slate-500">Event head</h3>
                  <p>{ev.eventHead?.fullName || info.head || 'To be confirmed'}</p>
                  {!ev.headConfirmed && info.head && info.head!=='To be confirmed' && <p>To be confirmed</p>}
                </BoardCard>
                <BoardCard><h3 className="font-semibold text-xs text-slate-500">Staff coordinator</h3><p>{ev.staffCoordinatorName}</p></BoardCard>
                {info.contact && <BoardCard><p className="break-words">{info.contact}</p></BoardCard>}
              </WellColumn>
            </div>
            <SurfaceCard className="p-6 sm:p-8 space-y-5">
              <div className="flex flex-wrap justify-between gap-4 items-center">
                <h2 className="text-xl font-display font-bold">Rules and regulations</h2>
                {info.documentUrl && <a className="font-semibold text-sm underline underline-offset-4" target="_blank" rel="noreferrer" href={info.documentUrl}>Open original document ↗</a>}
              </div>
              {Object.entries({category:'Category',eligibility:'Eligibility',instructions:'Participation instructions',rules:'Competition rules',
                submission:'Submission requirements',evaluation:'Evaluation criteria'}).map(([key,label]) => info[key] &&
                <section key={key} className="max-w-3xl space-y-2">
                  <h3 className="font-bold">{label}</h3>
                  <ul className="list-disc pl-5 space-y-2 text-sm leading-6 text-slate-700 break-words">
                    {info[key].split('\n').filter(Boolean).map((line,i) => <li key={i}>{line}</li>)}
                  </ul>
                </section>)}
              {!info.rules && <p>Rules have not been supplied yet.</p>}
            </SurfaceCard>
          </div>
        )}
      </main>
      <Footer />
    </div>
  );
}
