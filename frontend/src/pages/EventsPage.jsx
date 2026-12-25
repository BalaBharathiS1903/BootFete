import EventWordmark from '../components/common/EventWordmark';
import { EVENT_NAME } from '../data/brand.js';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, Clock, MapPin, Search, Users } from 'lucide-react';
import Navbar from '../components/common/Navbar';
import Footer from '../components/common/Footer';
import client, { formatApiError } from '../api/client';
import { roundLabel, formatTime12, getEventVisual } from '../data/eventConfig';
import { Button, EmptyState, ErrorState, LoadingState, TagChip } from '../components/ui';

export default function EventsPage() {
  const [events, setEvents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [query, setQuery] = useState('');
  const [category,setCategory] = useState('All');
  const [typeFilter, setTypeFilter] = useState('ALL');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await client.get('/api/public/events');
      setEvents(Array.isArray(res.data) ? res.data : []);
    } catch (err) {
      setError(formatApiError(err, `Unable to load ${EVENT_NAME} events.`));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const filtered = events.filter((ev) => {
    if (category !== 'All' && (ev.information?.category || 'Technical') !== category) return false;
    if (typeFilter !== 'ALL' && ev.eventType !== typeFilter) return false;
    if (query.trim()) {
      const q = query.trim().toLowerCase();
      return (
        ev.title.toLowerCase().includes(q) ||
        (ev.description || '').toLowerCase().includes(q) ||
        (ev.rounds || []).some((r) => r.venueName.toLowerCase().includes(q))
      );
    }
    return true;
  });

  return (
    <div className="min-h-screen ice-canvas text-[#1E2432] flex flex-col">
      <Navbar />
      <main className="flex-1 w-full px-4 sm:px-8 lg:px-12 py-10 space-y-6">
        <div className="rounded-[28px] bg-white/90 border border-white shadow-frame p-6 sm:p-8 flex flex-col md:flex-row md:items-center justify-between gap-4">
          <div>
            <span className="inline-block px-3 py-1 rounded-full bg-[#DFE5EF] text-[#363D4E] text-[11px] font-bold uppercase tracking-wider">
              Events Directory
            </span>
            <h1 className="font-display font-extrabold text-3xl text-[#1E2432] mt-2">
              <EventWordmark /> Competitions
            </h1>
            <p className="text-xs sm:text-sm text-[#525E72] mt-1">
              Click any event to inspect round timings, venues, team limits, and event contacts.
            </p>
          </div>
          <Link to="/register">
            <Button size="lg">
              Register Now <ArrowRight className="w-4 h-4" />
            </Button>
          </Link>
        </div>

        <div className="flex flex-wrap gap-2" aria-label="Event categories">
          {['All','Technical','Non-Technical'].map(label =>
            <Button key={label} aria-pressed={category===label} onClick={()=>setCategory(label)}
              variant={category===label?'primary':'secondary'}>{label}</Button>)}
        </div>
        <div className="bg-white rounded-[20px] border border-[#E2E8F0] p-3.5 shadow-soft flex flex-wrap items-center justify-between gap-3">
          <div className="relative flex-1 min-w-[220px] max-w-md">
            <Search className="w-4 h-4 text-[#5E6B80] absolute left-3.5 top-1/2 -translate-y-1/2" />
            <input
              type="search"
              aria-label="Search events or venues"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Search event title, description, venue..."
              className="w-full pl-9 pr-4 py-2 rounded-full bg-[#F4F7FC] border border-[#E2E8F0] text-xs text-[#1E2432] focus:outline-none focus:bg-white focus:border-[#363D4E]"
            />
          </div>
          <div className="flex flex-wrap gap-1.5">
            {['ALL', 'INDIVIDUAL', 'TEAM'].map((t) => (
              <Button
                key={t}
                size="xs"
                variant={typeFilter === t ? 'primary' : 'secondary'}
                onClick={() => setTypeFilter(t)}
              >
                {t === 'ALL' ? `All (${events.length})` : t}
              </Button>
            ))}
          </div>
        </div>

        {loading ? (
          <LoadingState message="Loading open events..." />
        ) : error ? (
          <ErrorState message={error} onRetry={load} />
        ) : filtered.length === 0 ? (
          <EmptyState
            title="No matching events"
            description="Try clearing your search or switching the Individual / Team filter."
          />
        ) : (
          <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-5">
            {filtered.map((ev) => {
              const art = getEventVisual(ev.title);
              return (
                <article
                  key={ev.id}
                  className="bg-white rounded-[22px] border border-[#E2E8F0] shadow-soft overflow-hidden flex flex-col justify-between hover:shadow-lift transition-shadow"
                >
                  <div>
                    <Link to={`/events/${ev.id}`} className="block aspect-[4/3] bg-[#F4F7FC] overflow-hidden">
                      <img
                        src={art.image}
                        alt={art.alt}
                        loading="lazy"
                        className="w-full h-full object-cover hover:scale-105 transition-transform duration-300"
                      />
                    </Link>

                    <div className="p-5 space-y-3">
                      <div className="flex items-center justify-between gap-2">
                        <TagChip tone="obsidian">
                          {ev.eventType === 'INDIVIDUAL'
                            ? 'Individual'
                            : `Team (${ev.minTeamSize}-${ev.maxTeamSize})`}
                        </TagChip>
                        <span className="text-[11px] font-semibold text-[#5E6B80] inline-flex items-center gap-1">
                          <Users className="w-3.5 h-3.5" /> {ev.activeRegistrationCount || 0} active
                        </span>
                      </div>

                      <div className="flex gap-2 flex-wrap"><TagChip>{ev.information?.category || 'Technical'}</TagChip>
                        {ev.rounds?.[0] && <TagChip tone="info">{formatTime12(ev.rounds[0].startTime)} – {formatTime12(ev.rounds[0].endTime)}</TagChip>}
                      </div>
                      <Link to={`/events/${ev.id}`}>
                        <h2 className="font-display font-bold text-lg text-[#1E2432] hover:underline">
                          {ev.title}
                        </h2>
                      </Link>
                      <span className="inline-flex rounded-full bg-white/80 border border-slate-200 px-2.5 py-1 text-xs font-bold text-slate-800">₹150 per participant · all events</span>
                <p className="text-xs text-[#525E72] leading-relaxed">{ev.description}</p>

                      <div className="space-y-2 pt-1">
                        {(ev.rounds || []).map((r) => (
                          <div
                            key={r.id}
                            className="p-2.5 rounded-[12px] bg-[#F4F7FC] border border-[#E2E8F0] text-xs flex gap-2.5"
                          >
                            <div className="w-1 rounded-full bg-[#363D4E] shrink-0" aria-hidden="true" />
                            <div>
                              <div className="font-bold text-[#1E2432]">{roundLabel(r.roundType)}</div>
                              <div className="text-[11px] text-[#525E72] flex items-center gap-2 mt-0.5">
                                <span className="inline-flex items-center gap-1">
                                  <Clock className="w-3 h-3" /> {formatTime12(r.startTime)}–{formatTime12(r.endTime)}
                                </span>
                                <span className="inline-flex items-center gap-1">
                                  <MapPin className="w-3 h-3" /> {r.venueName}
                                </span>
                              </div>
                            </div>
                          </div>
                        ))}
                      </div>
                    </div>
                  </div>

                  <div className="px-5 pb-5 flex gap-2">
                    <Link to={`/events/${ev.id}`} className="flex-1">
                      <Button variant="subtle" size="sm" className="w-full">
                        View Details
                      </Button>
                    </Link>
                    <Link to={`/register?event=${ev.id}`} className="flex-1">
                      <Button variant="primary" size="sm" className="w-full">
                        Register
                      </Button>
                    </Link>
                  </div>
                </article>
              );
            })}
          </div>
        )}
      </main>
      <Footer />
    </div>
  );
}
