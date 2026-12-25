import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Calendar, Utensils } from 'lucide-react';
import Navbar from '../components/common/Navbar';
import Footer from '../components/common/Footer';
import ScheduleSection from '../components/landing/ScheduleSection';
import client from '../api/client';
import { roundLabel, formatTime12 } from '../data/eventConfig';
import { DataTable, TagChip } from '../components/ui';

export default function SchedulePage() {
  const [scheduleData, setScheduleData] = useState(null);

  const [failed, setFailed] = useState(false);
  useEffect(() => {
    client
      .get('/api/public/schedule')
      .then((res) => setScheduleData(res.data))
      .catch(() => setFailed(true));
  }, []);

  const rounds = scheduleData?.rounds || [];
  const venueNames = Array.from(new Set(rounds.map((r) => r.venueName)));
  const venueRows = venueNames.map((v) => ({
    id: v,
    venue: v,
    slots: rounds.filter((r) => r.venueName === v),
  }));

  return (
    <div className="min-h-screen ice-canvas text-[#1E2432] flex flex-col">
      <Navbar />
      <main className="flex-1">
        <div className="w-full px-4 sm:px-8 lg:px-12 pt-8 pb-2 flex flex-col sm:flex-row sm:items-end justify-between gap-4">
          <div>
            <span className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#363D4E] bg-[#DFE5EF] px-3 py-1 rounded-full">
              <Calendar className="w-3.5 h-3.5" /> {scheduleData?.festDate && scheduleData.festDate + ' · '}Department Fest
            </span>
            <h1 className="font-display font-extrabold text-3xl sm:text-4xl mt-2">
              Official Event Schedule &amp; Venues
            </h1>
            <p className="text-xs sm:text-sm text-[#525E72] mt-1">
              Back-to-back rounds are permitted; overlapping rounds across individuals or teammates are rejected cleanly.
            </p>
          </div>
          <Link
            to="/register"
            className="px-5 py-2.5 rounded-full bg-[#363D4E] text-white text-xs font-semibold self-start sm:self-auto hover:bg-[#252B38]"
          >
            Register Now →
          </Link>
        </div>

        {failed ? <p role="alert" className="p-8">Schedule unavailable. Please reload to try again.</p>
          : scheduleData ? <ScheduleSection schedule={scheduleData} /> : <p className="p-8">Loading schedule…</p>}

        {venueRows.length > 0 && (
          <section className="w-full px-4 sm:px-8 lg:px-12 pb-12 space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="font-display font-bold text-xl text-[#1E2432]">Venue-Wise Matrix</h2>
              <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-[#FEF5E6] border border-[#FDE68A] text-xs font-semibold text-[#92400E]">
                <Utensils className="w-3.5 h-3.5" /> Lunch Break: {scheduleData?.lunchBreak}
              </span>
            </div>
            <DataTable
              rows={venueRows}
              columns={[
                {
                  key: 'venue',
                  label: 'Venue',
                  render: (row) => <span className="font-bold text-[#1E2432] whitespace-nowrap">{row.venue}</span>,
                },
                {
                  key: 'slots',
                  label: 'Scheduled Prelims & Mains',
                  render: (row) => (
                    <div className="flex flex-wrap gap-2">
                      {row.slots.map((r) => (
                        <TagChip key={r.roundId} tone={r.roundType === 'PRELIMS' ? 'info' : 'success'}>
                          <strong>{r.eventTitle}</strong> · {roundLabel(r.roundType)} ({formatTime12(r.startTime)}–{formatTime12(r.endTime)})
                        </TagChip>
                      ))}
                    </div>
                  ),
                },
              ]}
            />
          </section>
        )}
      </main>
      <Footer />
    </div>
  );
}
