import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Award, Bell, Clock, Play } from 'lucide-react';
import { api } from '../../api/client';
import StudentLayout from '../../components/student/StudentLayout';

export default function StudentDashboardPage() {
  const navigate = useNavigate();
  const [data, setData] = useState(null);

  useEffect(() => {
    const load = () => api.get('/student/dashboard').then((res) => setData(res.data));
    load();
    const timer = setInterval(load, 8000);
    return () => clearInterval(timer);
  }, []);

  return (
    <StudentLayout>
      {!data ? (
        <div className="text-sm text-[#64748B]">Loading student portal...</div>
      ) : (
        <div className="space-y-8">
          <div className="glass-card rounded-3xl p-6 sm:p-8 shadow-soft flex flex-wrap items-center justify-between gap-4">
            <div>
              <span className="text-xs font-bold uppercase text-[#3B82F6]">
                {data.registerNo} · {data.department}
              </span>
              <h1 className="font-display font-extrabold text-3xl text-[#1E293B] mt-1">
                Welcome, {data.studentName}
              </h1>
            </div>
            <div className="bg-[#1E293B] text-white px-5 py-3 rounded-2xl text-xs font-bold">
              Approved Events: {data.approvedEventCount}
            </div>
          </div>

          <div>
            <h2 className="font-display font-bold text-xl text-[#1E293B] mb-4">Your Examinations</h2>
            <div className="grid sm:grid-cols-2 gap-5">
              {data.tests.length === 0 ? (
                <div className="sm:col-span-2 bg-white/80 rounded-3xl p-8 text-center text-sm text-[#64748B] border border-white">
                  No examinations scheduled for your approved events yet.
                </div>
              ) : (
                data.tests.map((t) => {
                  const isLive = t.status === 'LIVE';
                  const isPaused = t.status === 'PAUSED';
                  const isCompleted = t.status === 'COMPLETED';
                  const isWaiting = !isLive && !isPaused && !isCompleted;

                  return (
                    <div key={t.id} className="bg-white/85 rounded-3xl p-6 border border-white shadow-sm flex flex-col justify-between">
                      <div>
                        <div className="flex items-center justify-between gap-2 mb-2">
                          <span className="text-[11px] font-bold uppercase bg-[#DCE8F7] text-[#1E293B] px-3 py-1 rounded-full">
                            {t.eventTitle} · {t.testMode}
                          </span>
                          <span className="text-xs font-bold text-[#3B82F6]">{t.status}</span>
                        </div>
                        <h3 className="font-display font-bold text-xl text-[#1E293B]">{t.title}</h3>
                        <div className="flex flex-wrap items-center gap-4 text-xs text-[#64748B] mt-2">
                          <span className="inline-flex items-center gap-1"><Clock className="w-3.5 h-3.5" /> {t.durationMinutes} mins</span>
                          <span>{t.questionCount} Questions · {t.totalMarks} Marks</span>
                          {t.examDate && <span>Date: {t.examDate}</span>}
                        </div>

                        {isWaiting && (
                          <div className="mt-4 p-3 rounded-2xl bg-amber-50 border border-amber-200 text-amber-800 text-xs font-semibold">
                            Your examination has not started yet. Please wait for the administrator to start the test.
                          </div>
                        )}
                        {isPaused && (
                          <div className="mt-4 p-3 rounded-2xl bg-amber-50 border border-amber-200 text-amber-800 text-xs font-semibold">
                            Examination is currently paused by the administrator.
                          </div>
                        )}
                      </div>

                      {isLive && (
                        <button
                          type="button"
                          onClick={() => navigate(`/student/exam/${t.id}`)}
                          className="mt-5 w-full bg-[#1E293B] text-white text-sm font-semibold py-3 rounded-full hover:bg-slate-800 inline-flex items-center justify-center gap-2"
                        >
                          <Play className="w-4 h-4" /> Start Examination
                        </button>
                      )}
                    </div>
                  );
                })
              )}
            </div>
          </div>

          <div className="grid lg:grid-cols-2 gap-6">
            <div className="bg-white/85 rounded-3xl p-6 border border-white shadow-sm">
              <h2 className="font-display font-bold text-lg text-[#1E293B] flex items-center gap-2 mb-4">
                <Award className="w-5 h-5" /> Your Results
              </h2>
              <div className="space-y-2.5">
                {data.results.length === 0 ? (
                  <div className="text-xs text-[#64748B]">No published results yet.</div>
                ) : (
                  data.results.map((r) => (
                    <div key={r.id} className="p-3.5 rounded-2xl bg-slate-50 flex items-center justify-between text-xs">
                      <div>
                        <div className="font-bold text-[#1E293B]">{r.testTitle} ({r.testMode})</div>
                        <div className="text-[#64748B]">{r.eventTitle} · {r.attemptStatus}</div>
                      </div>
                      <div className="text-right">
                        <div className="font-bold text-sm text-[#1E293B]">{r.score} / {r.totalMarks}</div>
                        <div className={r.passed ? 'text-emerald-700 font-bold' : 'text-red-600 font-bold'}>
                          {r.passed ? 'PASSED' : 'FAILED'}
                        </div>
                      </div>
                    </div>
                  ))
                )}
              </div>
            </div>

            <div className="bg-white/85 rounded-3xl p-6 border border-white shadow-sm">
              <h2 className="font-display font-bold text-lg text-[#1E293B] flex items-center gap-2 mb-4">
                <Bell className="w-5 h-5" /> Notifications
              </h2>
              <div className="space-y-2.5">
                {data.notifications.length === 0 ? (
                  <div className="text-xs text-[#64748B]">No notifications yet.</div>
                ) : (
                  data.notifications.map((n) => (
                    <div key={n.id} className="p-3.5 rounded-2xl bg-slate-50 text-xs">
                      <div className="font-bold text-[#1E293B]">{n.title}</div>
                      <div className="text-[#64748B] mt-0.5">{n.message}</div>
                    </div>
                  ))
                )}
              </div>
            </div>
          </div>
        </div>
      )}
    </StudentLayout>
  );
}
