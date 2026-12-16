import { useCallback, useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { AlertTriangle, CheckCircle2, Clock, PauseCircle, ShieldAlert } from 'lucide-react';
import { api } from '../../api/client';
import StudentLayout from '../../components/student/StudentLayout';

const VIOLATION_COOLDOWN_MS = 2500;

export default function StudentExamPage() {
  const { testId } = useParams();
  const navigate = useNavigate();
  const [session, setSession] = useState(null);
  const [answers, setAnswers] = useState({});
  const [remaining, setRemaining] = useState(null);
  const [paused, setPaused] = useState(false);
  const [result, setResult] = useState(null);
  const [warning, setWarning] = useState('');
  const [error, setError] = useState('');
  const [saveStatus, setSaveStatus] = useState('idle');
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState('');

  const attemptIdRef = useRef(null);
  const submittingRef = useRef(false);
  const lastViolationAtRef = useRef(0);
  const pendingSavesRef = useRef({});

  const storageKey = (attemptId) => `bootfeet_exam_answers_${attemptId}`;

  const persistAnswerToServer = useCallback(async (attemptId, questionId, optionKey) => {
    setSaveStatus('saving');
    try {
      const { data } = await api.put(`/student/attempts/${attemptId}/answer`, {
        questionId,
        selectedOption: optionKey
      });
      delete pendingSavesRef.current[questionId];
      if (Object.keys(pendingSavesRef.current).length === 0) {
        setSaveStatus('saved');
      }
      if (data.autoSubmitted && data.result) {
        setResult(data.result);
      }
      return true;
    } catch (err) {
      if (err.response?.status === 423) {
        setPaused(true);
      }
      pendingSavesRef.current[questionId] = optionKey;
      setSaveStatus('error');
      return false;
    }
  }, []);

  const flushPendingAnswers = useCallback(async () => {
    const attemptId = attemptIdRef.current;
    if (!attemptId) return;
    const entries = Object.entries(pendingSavesRef.current);
    for (const [qId, opt] of entries) {
      await persistAnswerToServer(attemptId, Number(qId), opt);
    }
  }, [persistAnswerToServer]);

  const handleSubmit = useCallback(async () => {
    if (!attemptIdRef.current || submittingRef.current) return;
    submittingRef.current = true;
    setSubmitting(true);
    setSubmitError('');

    try {
      await flushPendingAnswers();
      const { data } = await api.post(`/student/attempts/${attemptIdRef.current}/submit`);
      sessionStorage.removeItem(storageKey(attemptIdRef.current));
      setResult(data);
    } catch (err) {
      setSubmitError(err.response?.data?.error || 'Failed to submit examination. Please check your connection and retry.');
      submittingRef.current = false;
    } finally {
      setSubmitting(false);
    }
  }, [flushPendingAnswers]);

  useEffect(() => {
    api
      .post(`/student/tests/${testId}/start`)
      .then((res) => {
        const data = res.data;
        const attemptId = data.attemptId;
        attemptIdRef.current = attemptId;

        let mergedAnswers = { ...(data.savedAnswers || {}) };
        try {
          const cached = sessionStorage.getItem(storageKey(attemptId));
          if (cached) {
            const parsed = JSON.parse(cached);
            Object.entries(parsed).forEach(([qId, opt]) => {
              if (!mergedAnswers[qId] || mergedAnswers[qId] !== opt) {
                mergedAnswers[qId] = opt;
                pendingSavesRef.current[Number(qId)] = opt;
              }
            });
          }
        } catch {
          // ignore storage parse failure
        }

        setSession(data);
        setAnswers(mergedAnswers);
        setRemaining(typeof data.remainingSeconds === 'number' ? data.remainingSeconds : 0);
        setPaused(data.testStatus === 'PAUSED');

        if (Object.keys(pendingSavesRef.current).length > 0) {
          flushPendingAnswers();
        }
        if (document.documentElement.requestFullscreen) {
          document.documentElement.requestFullscreen().catch(() => {});
        }
      })
      .catch((err) => {
        setError(err.response?.data?.error || 'Your examination has not started yet. Please wait for the administrator to start the test.');
      });
  }, [testId, flushPendingAnswers]);

  useEffect(() => {
    if (!session || result || paused) return undefined;
    const timer = setInterval(() => {
      setRemaining((prev) => {
        if (prev === null || prev <= 0) return 0;
        return prev - 1;
      });
    }, 1000);
    return () => clearInterval(timer);
  }, [session, result, paused]);

  useEffect(() => {
    if (session && !result && !paused && remaining === 0) {
      handleSubmit();
    }
  }, [remaining, session, result, paused, handleSubmit]);

  useEffect(() => {
    if (!session || result) return undefined;
    const poll = setInterval(async () => {
      if (!attemptIdRef.current) return;
      try {
        const { data } = await api.get(`/student/attempts/${attemptIdRef.current}/status`);
        const isNowPaused = data.testStatus === 'PAUSED';
        setPaused(isNowPaused);
        if (typeof data.remainingSeconds === 'number') {
          setRemaining(data.remainingSeconds);
        }
        if (data.attemptStatus !== 'IN_PROGRESS' && data.result) {
          sessionStorage.removeItem(storageKey(attemptIdRef.current));
          setResult(data.result);
        } else if (!isNowPaused && Object.keys(pendingSavesRef.current).length > 0) {
          flushPendingAnswers();
        }
      } catch {
        // ignore transient poll errors
      }
    }, 5000);
    return () => clearInterval(poll);
  }, [session, result, flushPendingAnswers]);

  useEffect(() => {
    if (!session || result || !session.proctoringEnabled || paused) return undefined;
    const reportViolation = async (type, details) => {
      if (!attemptIdRef.current) return;
      const now = Date.now();
      if (now - lastViolationAtRef.current < VIOLATION_COOLDOWN_MS) {
        return;
      }
      lastViolationAtRef.current = now;
      try {
        const { data } = await api.post(`/student/attempts/${attemptIdRef.current}/violations`, {
          violationType: type,
          details
        });
        setWarning(
          `Proctoring warning (${data.violationCount}/${data.maxViolations}): ${type.replace('_', ' ')}`
        );
        if (data.disqualified && data.result) {
          sessionStorage.removeItem(storageKey(attemptIdRef.current));
          setResult(data.result);
        }
      } catch {
        // ignore transient errors
      }
    };

    const onVisibility = () => {
      if (document.hidden) reportViolation('TAB_SWITCH', 'Switched browser tab');
    };
    const onBlur = () => {
      reportViolation('WINDOW_BLUR', 'Window lost focus');
    };
    const onFullscreen = () => {
      if (!document.fullscreenElement) reportViolation('FULLSCREEN_EXIT', 'Exited fullscreen mode');
    };

    document.addEventListener('visibilitychange', onVisibility);
    window.addEventListener('blur', onBlur);
    document.addEventListener('fullscreenchange', onFullscreen);
    return () => {
      document.removeEventListener('visibilitychange', onVisibility);
      window.removeEventListener('blur', onBlur);
      document.removeEventListener('fullscreenchange', onFullscreen);
    };
  }, [session, result, paused]);

  useEffect(() => {
    if (!session || result) return undefined;

    const blockClipboard = (e, label) => {
      e.preventDefault();
      setWarning(`Copy/Paste and right-click are restricted during the examination (${label}).`);
    };

    const onCopy = (e) => blockClipboard(e, 'Copy blocked');
    const onCut = (e) => blockClipboard(e, 'Cut blocked');
    const onPaste = (e) => blockClipboard(e, 'Paste blocked');
    const onContextMenu = (e) => blockClipboard(e, 'Right-click blocked');
    const onKeyDown = (e) => {
      if ((e.ctrlKey || e.metaKey) && ['c', 'v', 'x', 'a', 'u', 's'].includes(e.key.toLowerCase())) {
        blockClipboard(e, `Shortcut Ctrl+${e.key.toUpperCase()} blocked`);
      } else if (e.key === 'F12') {
        blockClipboard(e, 'Developer tools blocked');
      }
    };

    document.addEventListener('copy', onCopy);
    document.addEventListener('cut', onCut);
    document.addEventListener('paste', onPaste);
    document.addEventListener('contextmenu', onContextMenu);
    document.addEventListener('keydown', onKeyDown);
    return () => {
      document.removeEventListener('copy', onCopy);
      document.removeEventListener('cut', onCut);
      document.removeEventListener('paste', onPaste);
      document.removeEventListener('contextmenu', onContextMenu);
      document.removeEventListener('keydown', onKeyDown);
    };
  }, [session, result]);

  const handleSelect = async (questionId, optionKey) => {
    if (paused || submitting) return;
    setAnswers((prev) => {
      const next = { ...prev, [questionId]: optionKey };
      if (attemptIdRef.current) {
        try {
          sessionStorage.setItem(storageKey(attemptIdRef.current), JSON.stringify(next));
        } catch {
          // ignore storage quota errors
        }
      }
      return next;
    });
    if (!session) return;
    await persistAnswerToServer(session.attemptId, questionId, optionKey);
  };

  const formatTime = (sec) => {
    const safe = Math.max(0, sec || 0);
    const m = Math.floor(safe / 60);
    const s = safe % 60;
    return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
  };

  return (
    <StudentLayout>
      {error && (
        <div className="bg-amber-50 border border-amber-200 text-amber-900 p-6 rounded-3xl text-sm space-y-3 max-w-xl mx-auto text-center">
          <div className="font-semibold">{error}</div>
          <button
            type="button"
            onClick={() => navigate('/student/dashboard')}
            className="bg-[#1E293B] text-white text-xs font-bold px-5 py-2.5 rounded-full"
          >
            Back to Dashboard
          </button>
        </div>
      )}

      {result && (
        <div className="glass-card rounded-3xl p-8 shadow-soft max-w-xl mx-auto text-center space-y-4">
          {result.attemptStatus === 'DISQUALIFIED' ? (
            <ShieldAlert className="w-12 h-12 text-red-600 mx-auto" />
          ) : (
            <CheckCircle2 className="w-12 h-12 text-emerald-600 mx-auto" />
          )}
          <h1 className="font-display font-extrabold text-3xl text-[#1E293B]">
            {result.attemptStatus === 'DISQUALIFIED' ? 'Test Disqualified' : 'Test Submitted'}
          </h1>
          {result.resultsPublished === false ? (
            <div className="bg-[#DCE8F7] text-[#1E293B] px-5 py-4 rounded-2xl text-sm font-semibold">
              Your responses have been saved and recorded. Scores will be displayed once results are published by the Administrator.
            </div>
          ) : (
            <>
              <div className="text-4xl font-display font-extrabold text-[#3B82F6]">
                {result.score} / {result.totalMarks}
              </div>
              <p className="text-sm text-[#64748B]">
                Correct: {result.correctCount} · Wrong: {result.wrongCount} · Unanswered: {result.unansweredCount} · Violations: {result.violationCount}
              </p>
            </>
          )}
          <button
            type="button"
            onClick={() => navigate('/student/dashboard')}
            className="bg-[#1E293B] text-white text-sm font-bold px-6 py-3 rounded-full"
          >
            Back to Student Dashboard
          </button>
        </div>
      )}

      {session && !result && (
        <div className="space-y-6 select-none">
          <div className="sticky top-4 z-30 bg-white/90 backdrop-blur-xl rounded-3xl p-4 sm:px-6 border border-white shadow-soft flex flex-wrap items-center justify-between gap-4">
            <div>
              <span className="text-xs font-bold uppercase text-[#3B82F6]">{session.testMode} MODE</span>
              <h1 className="font-display font-bold text-xl text-[#1E293B]">{session.testTitle}</h1>
              {saveStatus !== 'idle' && (
                <div className={`text-[11px] font-semibold mt-0.5 ${saveStatus === 'error' ? 'text-red-600' : 'text-[#64748B]'}`}>
                  {saveStatus === 'saving'
                    ? 'Saving answer...'
                    : saveStatus === 'error'
                    ? 'Connection issue — retrying unsaved answer...'
                    : 'All answers synced'}
                </div>
              )}
            </div>
            <div className="flex items-center gap-3">
              <span className="inline-flex items-center gap-1.5 bg-[#DCE8F7] text-[#1E293B] px-4 py-2 rounded-full text-sm font-mono font-bold">
                <Clock className="w-4 h-4" /> {formatTime(remaining)}
              </span>
              <button
                type="button"
                disabled={paused || submitting}
                onClick={handleSubmit}
                className="bg-[#1E293B] text-white text-xs font-bold px-5 py-2.5 rounded-full hover:bg-slate-800 disabled:opacity-50"
              >
                {submitting ? 'Submitting...' : 'Submit Test'}
              </button>
            </div>
          </div>

          {submitError && (
            <div className="bg-red-50 border border-red-200 text-red-800 px-5 py-3 rounded-2xl text-xs font-bold flex items-center justify-between gap-3">
              <span>{submitError}</span>
              <button
                type="button"
                onClick={handleSubmit}
                disabled={submitting}
                className="bg-red-700 text-white px-4 py-1.5 rounded-full text-xs"
              >
                Retry Submit
              </button>
            </div>
          )}

          {paused && (
            <div className="bg-amber-50 border border-amber-300 text-amber-900 px-5 py-4 rounded-2xl text-sm font-bold flex items-center gap-3">
              <PauseCircle className="w-5 h-5 shrink-0" />
              Examination is paused by the administrator. Your answers are preserved — please wait until resumed.
            </div>
          )}

          {warning && (
            <div className="bg-amber-50 border border-amber-200 text-amber-800 px-4 py-3 rounded-2xl text-xs font-bold flex items-center gap-2">
              <AlertTriangle className="w-4 h-4" /> {warning}
            </div>
          )}

          <div className={`space-y-4 ${paused ? 'pointer-events-none opacity-60' : ''}`}>
            {session.questions.map((q) => (
              <div key={q.id} className="bg-white/85 rounded-3xl p-6 border border-white shadow-sm space-y-3">
                <div className="font-semibold text-[#1E293B]">
                  {q.order}. {q.questionText} <span className="text-xs text-[#64748B]">({q.marks} mark)</span>
                </div>
                <div className="grid sm:grid-cols-2 gap-2.5">
                  {q.options.map((o) => {
                    const selected = answers[q.id] === o.key;
                    return (
                      <button
                        key={o.key}
                        type="button"
                        disabled={paused}
                        onClick={() => handleSelect(q.id, o.key)}
                        className={`text-left px-4 py-3 rounded-2xl border text-sm transition ${
                          selected
                            ? 'bg-[#1E293B] text-white border-[#1E293B] font-semibold'
                            : 'bg-white border-slate-200 text-[#1E293B] hover:border-[#3B82F6]'
                        }`}
                      >
                        <span className="font-bold mr-2">{o.key}.</span> {o.text}
                      </button>
                    );
                  })}
                </div>
              </div>
            ))}
          </div>
        </div>
      )}
    </StudentLayout>
  );
}
