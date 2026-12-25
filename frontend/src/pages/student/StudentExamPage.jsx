import { BootfeetLogo } from '../../components/common/MotionPrimitives';
import { useCallback, useEffect, useRef, useState } from 'react';
import { createFocusLossGate } from './focusLoss';
import { createAnswerQueue } from './answerQueue';
import { Link, useLocation, useParams } from 'react-router-dom';
import { AlertTriangle, CheckCircle2, Clock, Lock, Send, ShieldAlert } from 'lucide-react';
import client, { formatApiError } from '../../api/client';
import {
  BoardCard,
  Button,
  SurfaceCard,
  TagChip,
  ToastBanner,
  WellColumn,
} from '../../components/ui';

export default function StudentExamPage() {
  const { attemptId } = useParams();
  const location = useLocation();

  const [session] = useState(location.state?.session || null);
  const [currentIdx, setCurrentIdx] = useState(0);
  const [selectedOptions, setSelectedOptions] = useState(location.state?.session?.savedAnswers || {});
  const [answerTexts, setAnswerTexts] = useState(location.state?.session?.savedAnswerTexts || {});
  const [remaining, setRemaining] = useState(location.state?.session?.remainingSeconds ?? 0);
  const [violations, setViolations] = useState(location.state?.session?.violationCount ?? 0);
  const [warningBanner, setWarningBanner] = useState('');
  const [paused, setPaused] = useState(false);
  const [finalResult, setFinalResult] = useState(null);
  const [disqualifiedMsg, setDisqualifiedMsg] = useState('');
  const [locked,setLocked] = useState(!document.fullscreenElement);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');

  const submittingRef = useRef(false);
  const [focusLoss] = useState(createFocusLossGate);
  const lastViolationTsRef = useRef(0);
  const [submitting, setSubmitting] = useState(false);
  const [answers] = useState(() => createAnswerQueue(
    async (answer) => {
      const { data } = await client.put(`/api/student/attempts/${attemptId}/answer`, answer);
      if (data.autoSubmitted && data.result) setFinalResult(data.result);
    },
    setSaving,
    (err) => setError(formatApiError(err, 'Auto-save failed. Submit to retry.'))
  ));

  useEffect(() => {
    if (!session || finalResult || disqualifiedMsg) return;
    const retry = () => {
      if (paused || submittingRef.current || !answers.hasPending()) return;
      answers.flush().then(() => setError('')).catch(err =>
        setError(formatApiError(err, 'Auto-save failed. Submit to retry.')));
    };
    const warn = (event) => {
      if (!answers.hasPending()) return;
      event.preventDefault();
      event.returnValue = true;
    };
    window.addEventListener('online', retry);
    window.addEventListener('beforeunload', warn);
    return () => {
      window.removeEventListener('online', retry);
      window.removeEventListener('beforeunload', warn);
    };
  }, [answers, session, paused, finalResult, disqualifiedMsg]);

  const submitExam = useCallback(async () => {
    if (paused || submittingRef.current || finalResult || disqualifiedMsg) return;
    submittingRef.current = true;
    setSubmitting(true);
    try {
      await answers.flush();
      const res = await client.post(`/api/student/attempts/${attemptId}/submit`);
      setFinalResult(res.data);
    } catch (err) {
      setError(formatApiError(err, 'Failed to submit examination'));
      submittingRef.current = false;
      setSubmitting(false);
    }
  }, [answers, attemptId, finalResult, disqualifiedMsg, paused]);

  useEffect(() => {
    if (!session || paused || finalResult || disqualifiedMsg) return;
    const id = setInterval(() => {
      setRemaining((prev) => Math.max(0, prev - 1));
    }, 1000);
    return () => clearInterval(id);
  }, [session, paused, finalResult, disqualifiedMsg]);

  useEffect(() => {
    if (session && remaining === 0 && !paused && !finalResult && !disqualifiedMsg && !submittingRef.current) {
      submitExam();
    }
  }, [remaining, session, paused, finalResult, disqualifiedMsg, submitExam]);

  useEffect(() => {
    if (!session || finalResult || disqualifiedMsg) return;
    let active = true;
    let polling = false;
    const poll = setInterval(async () => {
      if (polling) return;
      polling = true;
      try {
        const res = await client.get(`/api/student/attempts/${attemptId}/status`);
        if (!active) return;
        const st = res.data;
        if (typeof st.remainingSeconds === 'number') setRemaining(st.remainingSeconds);
        if (typeof st.violationCount === 'number') setViolations(prev => Math.max(prev, st.violationCount));
        setPaused(st.testStatus === 'PAUSED');
        if (st.testStatus === 'CANCELLED') {
          setDisqualifiedMsg('The administrator cancelled this examination.');
          return;
        }
        if (paused && st.testStatus === 'LIVE' && st.attemptStatus === 'IN_PROGRESS') {
          answers.flush().then(() => setError('')).catch(err => setError(formatApiError(err)));
        }
        if (st.attemptStatus === 'DISQUALIFIED') {
          setDisqualifiedMsg('You were disqualified. Contact the admin for a retest.');
        } else if (st.attemptStatus === 'IN_PROGRESS' && st.testStatus === 'LIVE' && st.remainingSeconds === 0) {
          // Retry after a failed save or lost submit response even when the countdown is already zero.
          submitExam();
        } else if (st.attemptStatus === 'SUBMITTED' || st.attemptStatus === 'AUTO_SUBMITTED') {
          if (st.result) setFinalResult(st.result);
          else submitExam();
        }
      } catch {
        // Retry transient network failures on the next status check.
      } finally {
        polling = false;
      }
    }, 5000);
    return () => { active = false; clearInterval(poll); };
  }, [attemptId, session, finalResult, disqualifiedMsg, submitExam, paused, answers]);

  const triggerViolation = useCallback(
    async (violationType, details) => {
      if (paused || !session?.proctoringEnabled || finalResult || disqualifiedMsg) return;
      const now = Date.now();
      if (now - lastViolationTsRef.current < 900) return;
      lastViolationTsRef.current = now;

      try {
        await answers.flush().catch(() => setError('Unable to save the latest change. Contact the proctor.'));
        const res = await client.post(`/api/student/attempts/${attemptId}/violations`, {
          violationType,
          details,
        });
        const d = res.data;
        if (typeof d.violationCount === 'number') setViolations(prev => Math.max(prev, d.violationCount));
        if (d.status === 'AUTO_SUBMITTED' && d.result) setFinalResult(d.result);
        if (d.disqualified) {
          setDisqualifiedMsg(d.message || 'You were disqualified. Contact the admin for a retest.');
          if (d.result) setFinalResult(d.result);
        } else if (d.message) {
          setWarningBanner(d.message);
        }
      } catch (err) {
        setError(formatApiError(err, "Violation could not be recorded. Contact the proctor."));
      }
    },
    [attemptId, session, finalResult, disqualifiedMsg, paused, answers]
  );

  useEffect(() => {
    if (!session?.proctoringEnabled || finalResult || disqualifiedMsg) return;

    const onFocus = () => focusLoss.resume(!document.hidden, document.hasFocus());
    const onVis = () => {
      if (!document.hidden) onFocus();
      else if (focusLoss.leave()) triggerViolation('TAB_SWITCH', 'Switched away from active test tab');
    };
    const onBlur = () => {
      if (focusLoss.leave()) triggerViolation('WINDOW_BLUR', 'Browser window lost focus');
    };
    const blockClipboard = (e) => {
      e.preventDefault();
      triggerViolation('COPY_PASTE_ATTEMPT', `Blocked ${e.type} action during proctored test`);
    };

    function fullscreen() {
      setLocked(!document.fullscreenElement);
      if (!document.fullscreenElement) triggerViolation('FULLSCREEN_EXIT','Exited full screen');
    }
    function keys(e) {
      const key = e.key.toLowerCase();
      if (key === 'f12' || key === 'printscreen' || ((e.ctrlKey || e.metaKey) &&
          (['a','u','s','p','c','v','x'].includes(key) || (e.shiftKey && ['i','j'].includes(key))))) {
        e.preventDefault();
        if (!e.repeat) triggerViolation('BLOCKED_KEY','Restricted keyboard shortcut');
      }
    }
    let detected=false;
    const probe=setInterval(()=>{
      if (document.hidden || !document.fullscreenElement) return;
      const start=performance.now();
      // A browser with developer tools attached may pause here.
      // eslint-disable-next-line no-debugger -- intentional timing probe during an active assessment
      debugger;
      const delta=window.outerWidth-window.innerWidth>200 || window.outerHeight-window.innerHeight>240;
      const open=performance.now()-start>150 || (delta && window.innerWidth>800 && window.visualViewport?.scale===1);
      if (open && !detected) triggerViolation('DEVTOOLS','Browser inspection signal');
      detected=open;
    },3000);
    document.addEventListener('fullscreenchange',fullscreen);
    window.addEventListener('keydown',keys,true);
    document.addEventListener('dragstart',blockClipboard);
    document.addEventListener('drop',blockClipboard);
    document.addEventListener('visibilitychange', onVis);
    window.addEventListener('focus', onFocus);
    window.addEventListener('blur', onBlur);
    document.addEventListener('copy', blockClipboard);
    document.addEventListener('paste', blockClipboard);
    document.addEventListener('cut', blockClipboard);

    return () => {
      clearInterval(probe);
      document.removeEventListener('fullscreenchange',fullscreen);
      window.removeEventListener('keydown',keys,true);
      document.removeEventListener('dragstart',blockClipboard);
      document.removeEventListener('drop',blockClipboard);
      document.removeEventListener('visibilitychange', onVis);
      window.removeEventListener('focus', onFocus);
      window.removeEventListener('blur', onBlur);
      document.removeEventListener('copy', blockClipboard);
      document.removeEventListener('paste', blockClipboard);
      document.removeEventListener('cut', blockClipboard);
    };
  }, [session, finalResult, disqualifiedMsg, triggerViolation, focusLoss]);


  useEffect(()=>{
    if ((finalResult || disqualifiedMsg) && document.fullscreenElement) document.exitFullscreen().catch(()=>{});
  },[finalResult,disqualifiedMsg]);

  const handleSelectOption = (questionId, key) => {
    setSelectedOptions((prev) => ({ ...prev, [questionId]: key }));
    answers.enqueue({ questionId, selectedOption: key, answerText: null });
  };

  const handleTextChange = (questionId, val) => {
    setAnswerTexts((prev) => ({ ...prev, [questionId]: val }));
    answers.enqueue({ questionId, selectedOption: null, answerText: val || null }, 500);
  };

  const formatTimer = (sec) => {
    const m = Math.floor(sec / 60);
    const s = sec % 60;
    return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
  };

  if (!session && !finalResult) {
    return (
      <div className="min-h-screen w-full ice-canvas flex flex-col justify-center px-4 sm:px-8 lg:px-12 py-10">
        <BootfeetLogo className="w-14 h-14 mx-auto mb-4 rounded-full"/>
        <SurfaceCard className="w-full p-8 sm:p-12 text-center space-y-4 rounded-[28px] shadow-frame">
          <h1 className="font-display font-bold text-2xl text-[#1E2432]">Exam Session Unavailable</h1>
          <p className="text-xs sm:text-sm text-[#525E72]">Launch your test directly from your Participant Workspace.</p>
          <Link to="/student/dashboard">
            <Button>Return to Workspace</Button>
          </Link>
        </SurfaceCard>
      </div>
    );
  }

  if (disqualifiedMsg || finalResult) {
    const res = finalResult;
    return (
      <div className="min-h-screen w-full ice-canvas flex flex-col justify-center px-4 sm:px-8 lg:px-12 py-10">
        <BootfeetLogo className="w-14 h-14 mx-auto mb-4 rounded-full"/>
        <SurfaceCard className="w-full rounded-[28px] shadow-frame p-8 sm:p-12 space-y-6 text-center">
          <div
            className={`w-14 h-14 rounded-full mx-auto flex items-center justify-center ${
              disqualifiedMsg ? 'bg-[#FEECEE] text-[#991B1B]' : 'bg-[#E8F6EE] text-[#166534]'
            }`}
          >
            {disqualifiedMsg ? <ShieldAlert className="w-7 h-7" /> : <CheckCircle2 className="w-7 h-7" />}
          </div>
          <h1 className="font-display font-extrabold text-2xl text-[#1E2432]">
            {disqualifiedMsg ? (disqualifiedMsg.includes('cancelled') ? 'Examination cancelled' : 'Attempt terminated for review') : 'Examination Submitted'}
          </h1>
          <p className="text-xs text-[#525E72]">
            {disqualifiedMsg || `${res?.testTitle || session?.testTitle} recorded cleanly.`}
          </p>
          {res && (
            <BoardCard accent={disqualifiedMsg ? 'danger' : 'success'}>
              <div className="text-xs space-y-1 text-left">
                {res.pendingReview ? <div>Submitted for manual grading.</div> : res.resultsPublished || res.testMode === 'PRACTICE' ? (
                  <>
                    <div className="font-display font-bold text-lg text-[#1E2432]">
                      Score: {res.score}/{res.totalMarks}
                    </div>
                    <div className="text-[#525E72]">
                      Correct: {res.correctCount} · Wrong: {res.wrongCount} · Unanswered: {res.unansweredCount}
                    </div>
                  </>
                ) : (
                  <div className="text-[#1E2432] font-medium">
                    Your responses are locked. Live exam scores remain hidden until published by Admin.
                  </div>
                )}
              </div>
            </BoardCard>
          )}
          <Link to="/student/dashboard">
            <Button>Back to Participant Workspace</Button>
          </Link>
        </SurfaceCard>
      </div>
    );
  }

  if (locked) return <main className="min-h-screen ice-canvas grid place-items-center p-6">
    <SurfaceCard className="max-w-md space-y-4 p-8">
      <h1 className="text-xl font-bold">Return to full screen</h1>
      <p role="alert">{warningBanner || 'Full screen is required throughout this test. The timer continues.'}</p>
      <ToastBanner tone="error" message={error}/>
      <Button onClick={()=>document.documentElement.requestFullscreen().catch(()=>setError('Full screen was denied. Please try again.'))}>Resume in full screen</Button>
    </SurfaceCard>
  </main>;

  const questions = session.questions || [];
  const q = questions[currentIdx];
  const isCoding = q?.questionType !== 'MCQ';

  return (
    <div
      className="min-h-screen w-full ice-canvas flex flex-col select-none"
      onContextMenu={(e) => {
        if (session?.proctoringEnabled) {
          e.preventDefault();
          triggerViolation('RIGHT_CLICK', 'Right-click blocked');
        }
      }}
    >
      <div className="flex-1 w-full bg-white/85 backdrop-blur-xl flex flex-col min-h-screen">
        {/* Top Bar */}
        <header className="bg-white border-b border-[#E2E8F0] px-4 sm:px-6 py-4 flex flex-wrap items-center justify-between gap-3">
          <BootfeetLogo className="w-11 h-11 rounded-full"/>
          <div>
            <div className="text-[11px] font-bold text-[#525E72] uppercase tracking-wider">
              {session.eventTitle} · {session.testMode}
            </div>
            <h1 className="font-display font-extrabold text-lg text-[#1E2432]">{session.testTitle}</h1>
          </div>
          <div className="flex flex-wrap items-center gap-2.5 text-xs">
            <TagChip tone="obsidian" className="!py-1.5 !px-3.5 tabular-nums font-mono text-xs">
              <Clock className="w-3.5 h-3.5" /> {formatTimer(remaining)}
            </TagChip>
            {session.proctoringEnabled && (
              <TagChip tone={violations > 0 ? 'danger' : 'neutral'} className="!py-1.5 !px-3">
                <Lock className="w-3.5 h-3.5" /> {'Strikes ' + violations + '/' + session.maxViolations}
              </TagChip>
            )}
            <TagChip tone={saving ? 'warning' : 'success'}>
              {saving ? 'Saving...' : 'Auto-saved'}
            </TagChip>
            <Button disabled={submitting || paused} size="sm" onClick={submitExam}>
              <Send className="w-3.5 h-3.5" /> Submit Test
            </Button>
          </div>
        </header>

        {warningBanner && (
          <div role="alert" className="px-6 py-2.5 bg-[#FEF5E6] border-b border-[#FDE68A] text-xs text-[#92400E] flex items-center justify-between gap-2 font-semibold">
            <span className="flex items-center gap-2">
              <AlertTriangle className="w-4 h-4 shrink-0" /> {warningBanner}
            </span>
            <button type="button" onClick={() => setWarningBanner('')} className="underline text-[11px]">
              Dismiss
            </button>
          </div>
        )}

        {paused && (
          <div className="bg-[#FEECEE] border-b border-[#FECDD3] px-6 py-2.5 text-xs text-[#991B1B] text-center font-semibold">
            Test is currently paused by Admin. Please wait on this page.
          </div>
        )}

        {error && (
          <div className="px-6 pt-3">
            <ToastBanner tone="error" message={error} onClose={() => setError('')} />
          </div>
        )}

        {/* Split IDE Workspace */}
        <div className="flex-1 grid lg:grid-cols-12 p-4 sm:p-6 gap-6">
          <aside className="lg:col-span-3">
            <WellColumn icon={CheckCircle2} title="Questions" count={questions.length}>
              <div className="grid grid-cols-5 gap-2">
                {questions.map((item, idx) => {
                  const answered = Boolean(selectedOptions[item.id] || answerTexts[item.id]?.trim());
                  return (
                    <button
                      key={item.id}
                      type="button"
                      onClick={() => setCurrentIdx(idx)}
                      className={`h-9 rounded-[12px] text-xs font-bold border transition ${
                        idx === currentIdx
                          ? 'bg-[#363D4E] text-white border-[#363D4E] shadow-soft'
                          : answered
                          ? 'bg-[#E8F6EE] text-[#166534] border-[#BBF7D0]'
                          : 'bg-white text-[#1E2432] border-[#E2E8F0] hover:bg-[#DFE5EF]/60'
                      }`}
                    >
                      {idx + 1}
                    </button>
                  );
                })}
              </div>
            </WellColumn>
          </aside>

          <main className="lg:col-span-9 flex flex-col justify-between gap-5">
            {q ? (
              <SurfaceCard className="p-6 space-y-5 flex-1">
                <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                  <TagChip tone="info">Question {currentIdx + 1} of {questions.length} · {q.questionType}</TagChip>
                  <TagChip>{q.marks} Mark(s) · {q.difficulty}</TagChip>
                </div>

                <h2 className="font-display font-bold text-lg sm:text-xl leading-relaxed text-[#1E2432] whitespace-pre-wrap">
                  {q.questionText}
                </h2>

                {isCoding ? (
                  <div className="space-y-3">
                    {q.starterCode && (
                      <pre className="p-3.5 rounded-[14px] bg-[#F4F7FC] border border-[#E2E8F0] text-xs font-mono text-[#1E2432] overflow-x-auto">
                        {q.starterCode}
                      </pre>
                    )}
                    <textarea
                      disabled={submitting || paused} rows={12}
                      value={answerTexts[q.id] ?? ''}
                      onChange={(e) => handleTextChange(q.id, e.target.value)}
                      placeholder="Write your code or solution here (copy/paste blocked during live proctored tests)..."
                      className="w-full p-4 rounded-[16px] bg-white border border-[#DCE3EE] font-mono text-xs text-[#1E2432] focus:outline-none focus:border-[#363D4E] focus:ring-2 focus:ring-[#363D4E]/15 select-text"
                    />
                  </div>
                ) : (
                  <div className="space-y-2.5">
                    {(q.options || []).map((opt) => {
                      const checked = selectedOptions[q.id] === opt.key;
                      return (
                        <button
                          key={opt.key}
                          disabled={submitting || paused} type="button"
                          onClick={() => handleSelectOption(q.id, opt.key)}
                          className={`w-full text-left p-4 rounded-[16px] border text-sm flex items-center gap-3 transition ${
                            checked
                              ? 'bg-[#363D4E] text-white border-[#363D4E] shadow-soft'
                              : 'bg-[#F4F7FC] border-[#E2E8F0] text-[#1E2432] hover:bg-white hover:border-[#CBD5E1]'
                          }`}
                        >
                          <span
                            className={`w-7 h-7 rounded-full flex items-center justify-center text-xs font-bold shrink-0 ${
                              checked ? 'bg-white text-[#363D4E]' : 'bg-white border border-[#E2E8F0] text-[#1E2432]'
                            }`}
                          >
                            {opt.key}
                          </span>
                          <span>{opt.text}</span>
                        </button>
                      );
                    })}
                  </div>
                )}
              </SurfaceCard>
            ) : (
              <p className="text-sm text-[#525E72]">No questions available in this test.</p>
            )}

            <div className="flex items-center justify-between">
              <Button
                variant="secondary"
                disabled={currentIdx === 0}
                onClick={() => setCurrentIdx((i) => Math.max(0, i - 1))}
              >
                ← Previous
              </Button>
              <Button
                disabled={currentIdx >= questions.length - 1}
                onClick={() => setCurrentIdx((i) => Math.min(questions.length - 1, i + 1))}
              >
                Next →
              </Button>
            </div>
          </main>
        </div>
      </div>
    </div>
  );
}
