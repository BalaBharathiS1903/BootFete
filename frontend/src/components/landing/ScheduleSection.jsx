import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Calendar, Clock, MapPin, Sparkles, Utensils } from 'lucide-react';
import client from '../../api/client';
import { formatTime12 } from '../../data/eventConfig';
import { FadeUp } from '../common/MotionPrimitives';
import { BoardCard, Button, Select, TagChip, WellColumn } from '../ui';

export default function ScheduleSection({ compact = false, schedule = undefined }) {
  const [loaded, setLoaded] = useState(null);
  const [failed, setFailed] = useState(false);
  const { rounds = [], festDate, lunchBreak } = schedule ?? loaded ?? {};
  const [roundFilter, setRoundFilter] = useState('ALL');
  const [venueFilter, setVenueFilter] = useState('ALL');

  useEffect(() => {
    if (schedule) return;
    client.get('/api/public/schedule').then(res => setLoaded(res.data)).catch(() => setFailed(true));
  }, [schedule]);

  if (failed) return <p role="alert" className="p-8">Schedule unavailable. Please try again later.</p>;
  if (!schedule && !loaded) return <p className="p-8">Loading schedule…</p>;
  if (!rounds.length) return <p className="p-8">No rounds scheduled yet.</p>;

  const items = rounds.map((r) => ({
    id: r.roundId,
    eventId: r.eventId,
    event: r.eventTitle,
    round: r.roundType,
    timeRange: `${formatTime12(r.startTime)} – ${formatTime12(r.endTime)}`,
    startTime: String(r.startTime),
    venue: r.venueName,
    building: r.building,
    type: r.eventType,
  }));

  const venues = Array.from(new Set(items.map((i) => i.venue)));
  const filtered = items.filter((item) => {
    if (roundFilter !== 'ALL' && item.round !== roundFilter) return false;
    if (venueFilter !== 'ALL' && item.venue !== venueFilter) return false;
    return true;
  });

  const morningPrelims = filtered.filter((i) => i.round === 'PRELIMS');
  const earlyFinals = filtered.filter((i) => i.round === 'FINALS' && (i.startTime.startsWith('11') || i.startTime.startsWith('13') || i.startTime.startsWith('01')));
  const afternoonFinals = filtered.filter((i) => i.round === 'FINALS' && !earlyFinals.includes(i));

  const renderSlotCard = (item, accent) => (
    <BoardCard key={`${item.event}-${item.round}-${item.id}`} accent={accent} interactive>
      <div className="space-y-1.5 text-xs">
        <div className="flex items-start justify-between gap-2">
          {item.eventId ? (
            <Link to={`/events/${item.eventId}`} className="font-display font-bold text-sm text-[#1E2432] hover:underline">
              {item.event}
            </Link>
          ) : (
            <span className="font-display font-bold text-sm text-[#1E2432]">{item.event}</span>
          )}
          <TagChip tone={item.round === 'PRELIMS' ? 'info' : 'success'}>{item.round}</TagChip>
        </div>
        <div className="flex items-center gap-1.5 text-[#1E2432] font-semibold">
          <Clock className="w-3.5 h-3.5 text-[#363D4E]" /> {item.timeRange}
        </div>
        <div className="flex items-center gap-1.5 text-[#525E72]">
          <MapPin className="w-3.5 h-3.5" /> {item.venue}
        </div>
        <div className="pt-0.5 flex flex-wrap gap-1">
          <TagChip>#{item.type}</TagChip>
          {item.building && <TagChip>#{item.building.replace(/\s+/g, '')}</TagChip>}
        </div>
      </div>
    </BoardCard>
  );

  return (
    <section id="schedule" className="py-14 px-4 sm:px-8 lg:px-12">
      <div className="w-full rounded-[28px] bg-white/90 border border-white shadow-frame p-6 sm:p-8 lg:p-10 space-y-6">
        <FadeUp className="flex flex-col md:flex-row md:items-end justify-between gap-4">
          <div>
            <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-[#DFE5EF] text-[#363D4E] text-[11px] font-bold">
              <Calendar className="w-3.5 h-3.5" /> {festDate} Timetable
            </span>
            <h2 className="font-display font-extrabold text-3xl text-[#1E2432] mt-2">
              Rounds &amp; Venue Board
            </h2>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            {['ALL', 'PRELIMS', 'FINALS'].map((rf) => (
              <Button
                key={rf}
                size="xs"
                variant={roundFilter === rf ? 'primary' : 'secondary'}
                onClick={() => setRoundFilter(rf)}
              >
                {rf === 'ALL' ? 'All Rounds' : rf}
              </Button>
            ))}
            <Select
              aria-label="Filter schedule by venue"
              value={venueFilter}
              onChange={(e) => setVenueFilter(e.target.value)}
              className="!w-auto !py-1.5 !rounded-full text-xs font-semibold"
            >
              <option value="ALL">All Venues</option>
              {venues.map((v) => (
                <option key={v} value={v}>
                  {v}
                </option>
              ))}
            </Select>
          </div>
        </FadeUp>

        <div className="rounded-[16px] bg-[#FEF5E6] border border-[#FDE68A] px-4 py-3 flex flex-wrap items-center justify-between gap-2 text-xs text-[#92400E]">
          <div className="font-bold flex items-center gap-2">
            <Utensils className="w-4 h-4" /> Lunch Break: {lunchBreak}
          </div>
          <div>Morning Prelims conclude 12:30 PM · Stage &amp; Lab Finals resume 1:30 PM</div>
        </div>

        {/* 3 Frosted Column Wells mirroring the Reference Board */}
        <div className="grid lg:grid-cols-3 gap-4 items-start">
          <WellColumn icon={Clock} title="Prelims Slots" count={morningPrelims.length}>
            {morningPrelims.map((item) => renderSlotCard(item, 'info'))}
          </WellColumn>

          <WellColumn icon={Sparkles} title="Midday &amp; Stage Finals" count={earlyFinals.length}>
            {earlyFinals.map((item) => renderSlotCard(item, 'obsidian'))}
          </WellColumn>

          <WellColumn icon={Calendar} title="Afternoon Finals" count={afternoonFinals.length}>
            {afternoonFinals.map((item) => renderSlotCard(item, 'success'))}
          </WellColumn>
        </div>

        {compact && (
          <div className="text-center pt-2">
            <Link
              to="/schedule"
              className="inline-flex items-center gap-2 px-5 py-2.5 rounded-full bg-[#363D4E] text-white text-xs font-semibold hover:bg-[#252B38]"
            >
              Open Full Schedule Matrix →
            </Link>
          </div>
        )}
      </div>
    </section>
  );
}
