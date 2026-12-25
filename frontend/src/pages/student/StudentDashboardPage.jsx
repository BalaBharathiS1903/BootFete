import RecordActions from '../../components/common/RecordActions';
import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Award, Bell, Calendar, CheckCircle2, Clock, Lock, Play, TerminalSquare } from 'lucide-react';
import Standings from '../../components/common/Standings';
import StudentLayout from '../../components/student/StudentLayout';
import { formatStudentRound } from '../../data/eventConfig';
import client, { formatApiError } from '../../api/client';
import {
  BoardCard,
  Button,
  EmptyState,
  ErrorState,
  LoadingState,
  StatusBadge,
  TagChip,
  ToastBanner,
  WellColumn,
} from '../../components/ui';

export default function StudentDashboardPage() {
  const navigate = useNavigate();
  const [standings, setStandings] = useState(null);
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [startingId, setStartingId] = useState(null);
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await client.get('/api/student/dashboard');
      setData(res.data);
    } catch (err) {
      setError(formatApiError(err, 'Failed to load participant dashboard'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const handleEnterTest = async (testId) => {
    setStartingId(testId);
    setError('');
    try {
      if (!document.fullscreenElement) {
        if (!document.documentElement.requestFullscreen) throw new Error('Use a browser with full-screen support to take this test.');
        await document.documentElement.requestFullscreen();
      }
      const res = await client.post(`/api/student/tests/${testId}/start`);
      navigate(`/student/exam/${res.data.attemptId}`, { state: { session: res.data } });
    } catch (err) {
      if (document.fullscreenElement) await document.exitFullscreen();
      setError(formatApiError(err, 'Unable to enter test session'));
    } finally {
      setStartingId(null);
    }
  };

  return (
    <StudentLayout>
      <div className="space-y-6">
        <div>
          <h1 className="font-display font-extrabold text-2xl sm:text-3xl text-[#1E2432]">
            {data ? `Welcome, ${data.studentName}` : 'Participant Workspace'}
          </h1>
          <p className="text-xs text-[#525E72] mt-0.5">
            {data
              ? `${data.registerNo} · ${data.department} · ${data.approvedEventCount} confirmed events`
              : 'Your confirmed events, scheduled rounds, online assessments, and published scores.'}
          </p>
        </div>

        <ToastBanner tone="error" message={error} onClose={() => setError('')} />
        {data?.pending?.map(row=><BoardCard key={row.id}>
          <div className="flex gap-2 flex-wrap items-center">
            <h2 className="font-semibold">{row.eventTitle} · Pending</h2>
            <span>{row.teamName} {row.notes}</span>
            <RecordActions kind="entry" item={row} url={'/api/auth/records/entries/'+row.id} refresh={load}/>
          </div>
        </BoardCard>)}

        {loading ? (
          <LoadingState message="Loading participant workspace..." />
        ) : error && !data ? (
          <ErrorState message={error} onRetry={load} />
        ) : data && (
          <>
            <WellColumn icon={Calendar} title="Confirmed Events & Rounds" count={data.confirmedEvents?.length || 0}>
              {(!data.confirmedEvents || data.confirmedEvents.length === 0) ? (
                <EmptyState title="No confirmed events" description="Individual and team events appear here after approval, including entries submitted by your department." />
              ) : (
                <div className="grid sm:grid-cols-2 gap-3.5">
                  {data.confirmedEvents.map((ev) => (
                    <BoardCard key={ev.eventId} accent="success">
                      <div className="text-xs space-y-2">
                        <div className="flex items-center justify-between gap-2">
                          <span className="font-display font-bold text-base text-[#1E2432]">{ev.eventTitle}</span>
                          {ev.qualified && (
                            <TagChip tone="success">
                              <Award className="w-3 h-3" /> Finalist
                            </TagChip>
                          )}
                        </div>
                        <ul className="space-y-1 text-[#525E72]">
                          {(ev.rounds || []).map(formatStudentRound).filter(Boolean).map((line) => (
                            <li key={line} className="flex items-start gap-1.5 leading-relaxed">
                              <CheckCircle2 className="w-3.5 h-3.5 mt-0.5 text-[#166534] shrink-0" /> {line}
                            </li>
                          ))}
                        </ul>
                        <Button size="xs" variant="secondary" onClick={() => setStandings(standings?.id === ev.eventId
                          ? null : { id: ev.eventId, title: ev.eventTitle })}>
                          {standings?.id === ev.eventId ? 'Hide results' : 'Leaderboard & winners'}
                        </Button>
                      </div>
                    </BoardCard>
                  ))}
                </div>
              )}
            </WellColumn>

            {standings && <Standings key={standings.id} event={standings} portal="student" />}
            <WellColumn icon={TerminalSquare} title="Online Assessments (Live & Practice)" count={data.tests?.length || 0}>
              {(!data.tests || data.tests.length === 0) ? (
                <EmptyState
                  icon={TerminalSquare}
                  title="No active tests yet"
                  description="Your tests will unlock here when started by the Admin."
                />
              ) : (
                <div className="grid sm:grid-cols-2 gap-4">
                  {data.tests.map((t) => (
                    <BoardCard key={t.id} accent={t.status === 'LIVE' ? 'success' : 'info'}>
                      <div className="flex flex-col justify-between gap-4 text-xs">
                        <div className="space-y-2">
                          <div className="flex items-center justify-between gap-2">
                            <TagChip tone="info">{t.testMode}</TagChip>
                            <StatusBadge status={t.status} />
                          </div>
                          <h3 className="font-display font-bold text-base text-[#1E2432]">{t.title}</h3>
                          <p className="text-[#525E72]">{t.eventTitle} · {t.questionCount} {t.questionCount === 1 ? 'question' : 'questions'} · {t.totalMarks} {t.totalMarks === 1 ? 'mark' : 'marks'}</p>
                          <div className="flex flex-wrap items-center gap-3 text-[#1E2432]">
                            <span className="inline-flex items-center gap-1 font-semibold">
                              <Clock className="w-3.5 h-3.5" /> {t.durationMinutes} min
                            </span>
                            {t.status === 'SCHEDULED' && t.scheduledStartAt && (
                              <span>{t.scheduledStartAt.replace('T', ' ')} IST · Awaiting admin start</span>
                            )}
                            {t.proctoringEnabled && (
                              <span className="inline-flex items-center gap-1 text-[#991B1B] font-semibold">
                                <Lock className="w-3.5 h-3.5" /> 2 Warnings / 3rd Strike Terminates
                              </span>
                            )}
                          </div>
                        </div>
                        <Button
                          className="w-full"
                          disabled={t.status !== 'LIVE' || startingId === t.id}
                          onClick={() => handleEnterTest(t.id)}
                        >
                          <Play className="w-3.5 h-3.5" />
                          {startingId === t.id ? <>Loading test…</> : t.status === 'LIVE' ? 'Start / Resume Test' : `Status: ${t.status}`}
                        </Button>
                      </div>
                    </BoardCard>
                  ))}
                </div>
              )}
            </WellColumn>

            <div className="grid lg:grid-cols-2 gap-6">
              <WellColumn icon={Award} title="Published Results" count={data.results?.length || 0}>
                {(!data.results || data.results.length === 0) ? (
                  <EmptyState
                    icon={Award}
                    title="No published results yet"
                    description="Scores remain hidden on live rounds until published by Admin."
                  />
                ) : (
                  <div className="space-y-2.5">
                    {data.results.map((r) => (
                      <BoardCard key={r.id} accent={r.passed ? 'success' : 'info'}>
                        <div className="flex items-center justify-between text-xs">
                          <div>
                            <div className="font-bold text-[#1E2432]">{r.testTitle}</div>
                            <div className="text-[#525E72]">{r.eventTitle} · {r.attemptStatus}</div>
                          </div>
                          <div className="text-right">
                            <div className="font-display font-bold text-sm text-[#1E2432]">
                              {r.score != null ? `${r.score}/${r.totalMarks}` : 'Pending'}
                            </div>
                            {r.passed != null && (
                              <TagChip tone={r.passed ? 'success' : 'neutral'}>
                                {r.passed ? 'PASSED' : 'COMPLETED'}
                              </TagChip>
                            )}
                          </div>
                        </div>
                      </BoardCard>
                    ))}
                  </div>
                )}
              </WellColumn>

              <WellColumn icon={Bell} title="Notifications" count={data.notifications?.length || 0}>
                {(!data.notifications || data.notifications.length === 0) ? (
                  <EmptyState icon={Bell} title="All caught up" description="No recent announcements." />
                ) : (
                  <div className="space-y-2.5">
                    {data.notifications.map((n) => (
                      <BoardCard key={n.id} accent="obsidian">
                        <div className="text-xs">
                          <div className="font-bold text-[#1E2432]">{n.title}</div>
                          <p className="text-[#525E72] mt-0.5">{n.message}</p>
                        </div>
                      </BoardCard>
                    ))}
                  </div>
                )}
              </WellColumn>
            </div>
          </>
        )}
      </div>
    </StudentLayout>
  );
}
