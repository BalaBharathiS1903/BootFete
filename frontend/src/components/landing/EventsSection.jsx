import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowUpRight, Clock, MapPin, Users } from 'lucide-react';
import client from '../../api/client';
import { FadeUp } from '../common/MotionPrimitives';
import { EVENT_SHOWCASE, formatTime12, getEventVisual } from '../../data/eventConfig';
import { TagChip } from '../ui';

export default function EventsSection() {
  const [events, setEvents] = useState([]);

  useEffect(() => {
    client
      .get('/api/public/events')
      .then((res) => {
        if (Array.isArray(res.data) && res.data.length > 0) {
          setEvents(res.data);
        }
      })
      .catch(() => {});
  }, []);

  const displayList =
    events.length > 0
      ? events.map((ev) => ({
          id: ev.id,
          title: ev.title,
          desc: ev.description, price:ev.price,
          eventType: ev.eventType,
          minTeamSize: ev.minTeamSize,
          maxTeamSize: ev.maxTeamSize,
          rounds: ev.rounds || [],
          activeCount: ev.activeRegistrationCount || 0,
        }))
      : EVENT_SHOWCASE.map((ev) => ({
          id: ev.id,
          title: ev.title,
          desc: ev.desc, price:150,
          eventType: ev.type,
          minTeamSize: ev.type === 'INDIVIDUAL' ? 1 : ev.title==='Marketing'?3:2,
          maxTeamSize: ev.type === 'INDIVIDUAL' ? 1 : ev.title==='Web Design'?2:ev.title==='Marketing'?5:3,
          rounds: [
            ev.prelims ? { id: 1, roundType: 'PRELIMS', label: ev.prelims } : null,
            ev.finals ? { id: 2, roundType: 'FINALS', label: ev.finals } : null,
          ].filter(Boolean),
          activeCount: 0,
        }));

  return (
    <section id="events" className="py-14 px-4 sm:px-8 lg:px-12">
      <div className="w-full">
        <FadeUp className="flex flex-col sm:flex-row sm:items-end justify-between gap-4 mb-10">
          <div>
            <span className="inline-block px-3 py-1 rounded-full bg-[#DFE5EF] text-[#363D4E] text-[11px] font-bold uppercase tracking-wider">
              8 Curated Events
            </span>
            <h2 className="font-display font-extrabold text-3xl sm:text-4xl text-[#1E2432] tracking-tight mt-2">
              Explore Events &amp; Tracks
            </h2>
          </div>
          <div className="flex flex-wrap gap-2">
            <Link
              to="/events"
              className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-full bg-white border border-[#DCE3EE] text-[#1E2432] text-xs font-semibold hover:bg-[#F4F7FC]"
            >
              All Events Page
            </Link>
            <Link
              to="/register"
              className="inline-flex items-center gap-1.5 px-5 py-2.5 rounded-full bg-[#363D4E] text-white text-xs font-semibold hover:bg-[#252B38]"
            >
              Register Now <ArrowUpRight className="w-3.5 h-3.5" />
            </Link>
          </div>
        </FadeUp>

        <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-5">
          {displayList.map((ev) => {
            const art = getEventVisual(ev.title);
            return (
              <div
                key={ev.title}
                className="h-full bg-white rounded-[20px] border border-[#E2E8F0] shadow-soft overflow-hidden flex flex-col justify-between hover:shadow-lift transition-shadow"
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

                  <div className="p-4 space-y-2.5">
                    <div className="flex items-center justify-between gap-2">
                      <TagChip tone="obsidian">
                        {ev.eventType === 'INDIVIDUAL'
                          ? 'Individual'
                          : `Team (${ev.minTeamSize}-${ev.maxTeamSize})`}
                      </TagChip>
                      <span className="text-[11px] font-semibold text-[#5E6B80] flex items-center gap-1">
                        <Users className="w-3 h-3" /> {ev.activeCount}
                      </span>
                    </div>

                    <Link to={`/events/${ev.id}`} className="block">
                      <h3 className="font-display font-bold text-base text-[#1E2432] hover:text-[#363D4E]">
                        {ev.title}
                      </h3>
                    </Link>
                    <span className="inline-flex rounded-full bg-white/80 border border-slate-200 px-2.5 py-1 text-xs font-bold text-slate-800">₹{ev.price ?? 150}</span>
                <p className="text-xs text-[#525E72] line-clamp-2 leading-relaxed">{ev.desc}</p>

                    <div className="space-y-1.5 pt-1">
                      {ev.rounds.map((r) => (
                        <div
                          key={`${ev.title}-${r.roundType}`}
                          className="text-[11px] bg-[#F4F7FC] border border-[#E2E8F0] rounded-[12px] p-2 flex gap-2"
                        >
                          <div className="w-1 rounded-full bg-[#363D4E] shrink-0" aria-hidden="true" />
                          <div className="min-w-0">
                            <div className="font-bold text-[#1E2432]">{r.roundType}</div>
                            {r.label ? (
                              <div className="text-[#525E72] truncate">{r.label}</div>
                            ) : (
                              <>
                                <div className="text-[#1E2432] flex items-center gap-1 mt-0.5">
                                  <Clock className="w-3 h-3 text-[#363D4E]" />
                                  {formatTime12(r.startTime)}–{formatTime12(r.endTime)}
                                </div>
                                <div className="text-[#525E72] flex items-center gap-1 mt-0.5 truncate">
                                  <MapPin className="w-3 h-3" /> {r.venueName}
                                </div>
                              </>
                            )}
                          </div>
                        </div>
                      ))}
                    </div>
                  </div>
                </div>

                <div className="px-4 pb-4 pt-1 flex gap-2">
                  <Link
                    to={`/events/${ev.id}`}
                    className="flex-1 text-center py-2 rounded-full bg-[#F4F7FC] border border-[#E2E8F0] text-[11px] font-semibold text-[#1E2432] hover:bg-[#DFE5EF] transition"
                  >
                    Details
                  </Link>
                  <Link
                    to={`/register?event=${ev.id}`}
                    className="flex-1 text-center py-2 rounded-full bg-[#363D4E] text-white text-[11px] font-semibold hover:bg-[#252B38] transition"
                  >
                    Register
                  </Link>
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </section>
  );
}
