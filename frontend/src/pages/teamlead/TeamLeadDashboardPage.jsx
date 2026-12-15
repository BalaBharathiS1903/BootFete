import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowRight, Calendar } from 'lucide-react';
import { api } from '../../api/client';
import TeamLeadLayout from '../../components/teamlead/TeamLeadLayout';

export default function TeamLeadDashboardPage() {
  const [data, setData] = useState(null);

  useEffect(() => {
    api.get('/team-lead/dashboard').then((res) => setData(res.data));
  }, []);

  return (
    <TeamLeadLayout>
      <h1 className="font-display font-extrabold text-3xl text-[#1E293B] mb-2">
        {data ? `Welcome, ${data.teamLeadName}` : 'Team Lead Dashboard'}
      </h1>
      <p className="text-sm text-[#64748B] mb-6">
        Verify participants and manage question banks for your assigned events.
      </p>

      {!data ? (
        <div className="text-sm text-[#64748B]">Loading dashboard...</div>
      ) : (
        <>
          <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-5 mb-8">
            <div className="bg-white/85 p-6 rounded-3xl border border-white shadow-sm">
              <div className="text-xs font-bold uppercase text-[#64748B]">Assigned Students</div>
              <div className="font-display font-extrabold text-3xl mt-2 text-[#1E293B]">{data.totalStudents}</div>
            </div>
            <div className="bg-white/85 p-6 rounded-3xl border border-white shadow-sm">
              <div className="text-xs font-bold uppercase text-amber-700">Pending Verification</div>
              <div className="font-display font-extrabold text-3xl mt-2 text-amber-700">{data.pendingCount}</div>
            </div>
            <div className="bg-[#DCE8F7]/80 p-6 rounded-3xl border border-white shadow-sm">
              <div className="text-xs font-bold uppercase text-[#1E293B]">Verified / Forwarded</div>
              <div className="font-display font-extrabold text-3xl mt-2 text-[#1E293B]">
                {data.verifiedCount + data.forwardedCount}
              </div>
            </div>
            <div className="bg-[#1E293B] p-6 rounded-3xl text-white shadow-soft">
              <div className="text-xs font-bold uppercase text-[#DCE8F7]">Admin Approved</div>
              <div className="font-display font-extrabold text-3xl mt-2">{data.approvedCount}</div>
            </div>
          </div>

          <div className="bg-white/85 rounded-3xl p-6 border border-white shadow-sm">
            <div className="flex items-center justify-between mb-4">
              <h2 className="font-display font-bold text-xl text-[#1E293B]">Your Assigned Events</h2>
              <Link
                to="/team-lead/verifications"
                className="inline-flex items-center gap-1.5 text-xs font-bold text-[#3B82F6] hover:underline"
              >
                Review Students <ArrowRight className="w-3.5 h-3.5" />
              </Link>
            </div>
            <div className="grid sm:grid-cols-2 gap-4">
              {data.assignedEvents.length === 0 ? (
                <div className="text-sm text-[#64748B]">No events assigned yet. Contact Admin.</div>
              ) : (
                data.assignedEvents.map((ev) => (
                  <div key={ev.id} className="p-4 rounded-2xl bg-white border border-slate-100 flex items-start gap-3">
                    <div className="w-9 h-9 rounded-xl bg-[#DCE8F7] flex items-center justify-center shrink-0">
                      <Calendar className="w-4 h-4 text-[#1E293B]" />
                    </div>
                    <div>
                      <div className="font-bold text-[#1E293B]">{ev.title}</div>
                      <div className="text-xs text-[#64748B] mt-0.5">
                        {ev.eventDate} · {ev.eventTime}
                      </div>
                      <div className="text-xs text-[#64748B]">{ev.venue}</div>
                    </div>
                  </div>
                ))
              )}
            </div>
          </div>
        </>
      )}
    </TeamLeadLayout>
  );
}
