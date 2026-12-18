import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Award, Calendar, Clock, MapPin, ShieldCheck, UserCheck, Users } from 'lucide-react';
import Standings from '../../components/common/Standings';
import EventLeadLayout from '../../components/role/EventLeadLayout';
import client, { formatApiError } from '../../api/client';
import { formatTime12 } from '../../data/eventConfig';
import {
  BoardCard,
  Button,
  ErrorState,
  LoadingState,
  TagChip,
  WellColumn,
} from '../../components/ui';

export default function EventLeadDashboardPage() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await client.get('/api/event-lead/dashboard');
      setData(res.data);
    } catch (err) {
      setError(formatApiError(err, 'Failed to load Event Head dashboard'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const ev = data?.assignedEvent;

  return (
    <EventLeadLayout>
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="font-display font-extrabold text-2xl sm:text-3xl text-[#1E2432]">
              {ev ? `${ev.title} — Event Head Desk` : 'Event Head Dashboard'}
            </h1>
            <p className="text-xs text-[#525E72] mt-0.5">
              Welcome, {data?.eventHeadName || 'Event Head'}. Screen registrations, add manual entries, record check-in attendance, and mark finalists.
            </p>
          </div>
          <Link to="/event-lead/registrations">
            <Button>+ Roster &amp; Check-In</Button>
          </Link>
        </div>

        {loading ? (
          <LoadingState message="Loading event workspace..." />
        ) : error ? (
          <ErrorState message={error} onRetry={load} />
        ) : data && (
          <>
            <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-7 gap-3">
              {[
                { label: 'Total Requests', val: data.totalRegistrations, accent: 'obsidian' },
                { label: 'Pending Review', val: data.pendingCount, accent: 'warning' },
                { label: 'Confirmed', val: data.confirmedCount, accent: 'success' },
                { label: 'Checked In', val: data.checkedInCount ?? 0, accent: 'success' },
                { label: 'Finalists', val: data.qualifiedCount, accent: 'info' },
                { label: 'Conflicts', val: data.openConflictsCount, accent: 'danger' },
              ].map((card) => (
                <BoardCard key={card.label} accent={card.accent}>
                  <div className="text-[11px] font-semibold text-[#525E72]">{card.label}</div>
                  <div className="font-display font-extrabold text-2xl text-[#1E2432] mt-1 tabular-nums">
                    {card.val}
                  </div>
                </BoardCard>
              ))}
            </div>

            {ev && (
              <div className="grid lg:grid-cols-12 gap-5">
                <div className="lg:col-span-7">
                  <WellColumn icon={Calendar} title="Event Schedule & Venues" count={ev.rounds?.length || 0}>
                    {(ev.rounds || []).map((r) => (
                      <BoardCard key={r.id} accent={r.roundType === 'PRELIMS' ? 'info' : 'success'}>
                        <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                          <div>
                            <span className="font-bold text-[#1E2432]">{r.roundType}</span>
                            <span className="ml-2 text-[#525E72]">{r.roundDate}</span>
                          </div>
                          <div className="flex flex-wrap items-center gap-3">
                            <span className="inline-flex items-center gap-1 font-semibold text-[#1E2432]">
                              <Clock className="w-3.5 h-3.5" /> {formatTime12(r.startTime)}–{formatTime12(r.endTime)}
                            </span>
                            <span className="inline-flex items-center gap-1 text-[#525E72]">
                              <MapPin className="w-3.5 h-3.5" /> {r.venueName}
                            </span>
                          </div>
                        </div>
                      </BoardCard>
                    ))}
                    <div className="pt-1 flex flex-wrap gap-2">
                      <TagChip tone="obsidian">{ev.eventType} ({ev.minTeamSize}–{ev.maxTeamSize})</TagChip>
                      <TagChip tone={ev.isOpen ? 'success' : 'danger'}>
                        {ev.isOpen ? 'Registration Open' : 'Closed'}
                      </TagChip>
                    </div>
                  </WellColumn>
                </div>

                <div className="lg:col-span-5">
                  <WellColumn icon={ShieldCheck} title="Event details">
                    <BoardCard><p className="text-sm">{ev.staffCoordinatorName} · Staff coordinator</p>
                      <p className="font-semibold">₹{ev.price}</p></BoardCard>

                    <div className="flex flex-wrap gap-2 pt-2">
                      <Link to="/event-lead/registrations">
                        <Button size="sm" variant="subtle">
                          <UserCheck className="w-3.5 h-3.5" /> Check-In &amp; Finalists
                        </Button>
                      </Link>
                      <Link to="/event-lead/conflicts">
                        <Button size="sm" variant="danger">
                          <Users className="w-3.5 h-3.5" /> Conflicts ({data.openConflictsCount})
                        </Button>
                      </Link>
                      <Link to="/event-lead/messages">
                        <Button size="sm" variant="secondary">
                          <Award className="w-3.5 h-3.5" /> Message students
                        </Button>
                      </Link>
                    </div>
                  </WellColumn>
                </div>
              </div>
            )}
            {ev && <Standings key={ev.id} event={ev} portal="event-lead" />}
          </>
        )}
      </div>
    </EventLeadLayout>
  );
}
