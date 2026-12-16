import { useEffect, useState } from 'react';
import {
  Activity, Award, Ban, Calendar, Check, Eye, Lock, Pause,
  Play, Plus, Send, Square, X, XCircle
} from 'lucide-react';
import { api } from '../../api/client';
import AdminLayout from '../../components/admin/AdminLayout';

const statusBadge = (status) => {
  if (status === 'LIVE') return 'bg-emerald-100 text-emerald-800';
  if (status === 'PAUSED') return 'bg-amber-100 text-amber-800';
  if (status === 'COMPLETED') return 'bg-blue-100 text-blue-800';
  if (status === 'CANCELLED') return 'bg-red-100 text-red-700';
  if (status === 'SCHEDULED') return 'bg-purple-100 text-purple-800';
  return 'bg-[#DCE8F7] text-[#1E293B]';
};

export default function AdminTestsPage() {
  const [tab, setTab] = useState('tests');
  const [tests, setTests] = useState([]);
  const [banks, setBanks] = useState([]);
  const [events, setEvents] = useState([]);
  const [bankFilter, setBankFilter] = useState('');
  const [selectedBank, setSelectedBank] = useState(null);
  const [createModal, setCreateModal] = useState(false);
  const [scheduleModal, setScheduleModal] = useState(null);
  const [monitorTestId, setMonitorTestId] = useState(null);
  const [monitorData, setMonitorData] = useState(null);
  const [resultsData, setResultsData] = useState(null);
  const [toast, setToast] = useState('');
  const [error, setError] = useState('');
  const [newTest, setNewTest] = useState({
    eventId: '',
    questionBankId: '',
    title: '',
    description: '',
    testMode: 'LIVE',
    durationMinutes: 30,
    passingMarks: 1,
    maxViolations: 3,
    active: false,
    proctoringEnabled: true,
    examDate: '2027-01-20',
    scheduledStartAt: ''
  });

  const showToast = (msg) => {
    setToast(msg);
    setTimeout(() => setToast(''), 4000);
  };

  const loadAll = async () => {
    const [tRes, bRes, eRes] = await Promise.all([
      api.get('/admin/tests'),
      api.get('/admin/question-banks', { params: bankFilter ? { status: bankFilter } : {} }),
      api.get('/admin/events')
    ]);
    setTests(tRes.data || []);
    setBanks(bRes.data || []);
    setEvents(eRes.data || []);
  };

  useEffect(() => {
    loadAll();
  }, [bankFilter]);

  useEffect(() => {
    if (!monitorTestId) return undefined;
    const fetchMonitor = () => {
      api.get(`/admin/tests/${monitorTestId}/live-monitor`).then((res) => setMonitorData(res.data));
    };
    fetchMonitor();
    const timer = setInterval(fetchMonitor, 5000);
    return () => clearInterval(timer);
  }, [monitorTestId]);

  const approvedBanksForEvent = banks.filter(
    (b) => b.status === 'APPROVED' && (!newTest.eventId || String(b.eventId) === String(newTest.eventId))
  );

  const handleCreateTest = async (e) => {
    e.preventDefault();
    setError('');
    try {
      await api.post('/admin/tests', {
        ...newTest,
        eventId: Number(newTest.eventId),
        questionBankId: Number(newTest.questionBankId),
        durationMinutes: Number(newTest.durationMinutes),
        passingMarks: Number(newTest.passingMarks),
        maxViolations: Number(newTest.maxViolations),
        examDate: newTest.examDate || null,
        scheduledStartAt: newTest.scheduledStartAt ? `${newTest.scheduledStartAt}:00` : null
      });
      setCreateModal(false);
      showToast('Examination created and question bank locked.');
      loadAll();
    } catch (err) {
      setError(err.response?.data?.error || 'Failed to create test.');
    }
  };

  const handleScheduleSave = async (e) => {
    e.preventDefault();
    if (!scheduleModal) return;
    try {
      await api.patch(`/admin/tests/${scheduleModal.id}/schedule`, {
        examDate: scheduleModal.examDate,
        scheduledStartAt: scheduleModal.scheduledStartAt.length === 16 ? `${scheduleModal.scheduledStartAt}:00` : scheduleModal.scheduledStartAt,
        durationMinutes: Number(scheduleModal.durationMinutes)
      });
      setScheduleModal(null);
      showToast('Examination scheduled.');
      loadAll();
    } catch (err) {
      showToast(err.response?.data?.error || 'Failed to schedule examination.');
    }
  };

  const handleExamAction = async (id, action, confirmMsg) => {
    if (confirmMsg && !window.confirm(confirmMsg)) return;
    try {
      await api.post(`/admin/tests/${id}/${action}`);
      showToast(`Examination updated (${action}).`);
      loadAll();
      if (monitorTestId === id) {
        const { data } = await api.get(`/admin/tests/${id}/live-monitor`);
        setMonitorData(data);
      }
    } catch (err) {
      showToast(err.response?.data?.error || `Action failed: ${action}`);
    }
  };

  const openBankReview = async (id) => {
    try {
      const { data } = await api.get(`/admin/question-banks/${id}`);
      setSelectedBank(data);
    } catch (err) {
      showToast(err.response?.data?.error || 'Failed to load question bank.');
    }
  };

  const handleBankDecision = async (id, action) => {
    const remarks =
      action === 'approve'
        ? 'Approved for testing'
        : window.prompt(`Enter remarks for ${action}:`);
    if (remarks === null) return;
    try {
      await api.patch(`/admin/question-banks/${id}/${action}`, { remarks });
      showToast(`Question bank updated (${action}).`);
      setSelectedBank(null);
      loadAll();
    } catch (err) {
      showToast(err.response?.data?.error || `Failed to ${action} question bank.`);
    }
  };

  const openResults = async (test) => {
    try {
      const { data } = await api.get(`/admin/tests/${test.id}/results`);
      setResultsData({ test, rows: data || [] });
    } catch (err) {
      showToast(err.response?.data?.error || 'Failed to load results.');
    }
  };

  return (
    <AdminLayout>
      <div className="flex flex-wrap items-center justify-between gap-4 mb-6">
        <div>
          <h1 className="font-display font-extrabold text-3xl text-[#1E293B]">Examination Control</h1>
          <p className="text-sm text-[#64748B] mt-1">
            Schedule, start, pause, resume, end, monitor live attempts, and publish results
          </p>
        </div>
        <div className="flex flex-wrap gap-2.5">
          <button
            type="button"
            onClick={() => setTab('banks')}
            className="inline-flex items-center gap-2 bg-white border border-slate-200 text-[#1E293B] text-sm font-semibold px-4 py-2.5 rounded-full hover:bg-slate-50"
          >
            <Check className="w-4 h-4" /> Approve Questions
          </button>
          <button
            onClick={() => { setError(''); setCreateModal(true); }}
            className="inline-flex items-center gap-2 bg-[#1E293B] text-white text-sm font-semibold px-5 py-2.5 rounded-full hover:bg-slate-800 shadow-sm"
          >
            <Plus className="w-4 h-4" /> Create Test
          </button>
        </div>
      </div>

      {toast && (
        <div className="mb-4 bg-[#1E293B] text-white text-sm font-semibold px-4 py-3 rounded-2xl">
          {toast}
        </div>
      )}

      <div className="flex items-center gap-5 border-b border-slate-200 pb-2 mb-6">
        {[
          { key: 'tests', label: `Examination Control (${tests.length})` },
          { key: 'banks', label: `Question Banks (${banks.length})` }
        ].map((t) => (
          <button
            key={t.key}
            type="button"
            onClick={() => setTab(t.key)}
            className={`text-sm font-bold pb-2 -mb-2.5 transition ${
              tab === t.key ? 'text-[#1E293B] border-b-2 border-[#1E293B]' : 'text-[#64748B]'
            }`}
          >
            {t.label}
          </button>
        ))}
      </div>

      {tab === 'tests' && (
        <div className="space-y-4">
          {tests.map((t) => (
            <div key={t.id} className="bg-white/85 rounded-3xl p-6 border border-white shadow-sm space-y-4">
              <div className="flex flex-wrap items-start justify-between gap-4">
                <div>
                  <div className="flex flex-wrap items-center gap-2 mb-1.5">
                    <span className="text-[11px] font-bold uppercase bg-[#DCE8F7] text-[#1E293B] px-3 py-1 rounded-full">
                      {t.eventTitle} · {t.testMode}
                    </span>
                    <span className={`text-[11px] font-bold px-3 py-1 rounded-full ${statusBadge(t.status)}`}>
                      {t.status}
                    </span>
                    <span className="text-[11px] font-bold px-3 py-1 rounded-full bg-slate-100 text-[#1E293B]">
                      Q-Bank: {t.questionBankStatus}
                    </span>
                    {t.resultsPublished && (
                      <span className="text-[11px] font-bold px-3 py-1 rounded-full bg-emerald-50 text-emerald-700">
                        Results Published
                      </span>
                    )}
                  </div>
                  <h2 className="font-display font-bold text-xl text-[#1E293B]">{t.title}</h2>
                  <p className="text-xs text-[#64748B] mt-1">
                    Bank: {t.questionBankTitle} ({t.questionCount} Qs · {t.totalMarks} marks) · Duration: {t.durationMinutes} mins
                    {t.examDate ? ` · Date: ${t.examDate}` : ''}
                    {t.scheduledStartAt ? ` · Scheduled: ${t.scheduledStartAt.replace('T', ' ').slice(0, 16)}` : ''}
                  </p>
                </div>

                <div className="grid grid-cols-3 gap-2 text-center shrink-0">
                  <div className="px-3 py-2 rounded-2xl bg-slate-50">
                    <div className="text-[10px] font-bold uppercase text-[#64748B]">Registered</div>
                    <div className="font-bold text-sm text-[#1E293B]">{t.registeredCount}</div>
                  </div>
                  <div className="px-3 py-2 rounded-2xl bg-emerald-50">
                    <div className="text-[10px] font-bold uppercase text-emerald-700">Eligible</div>
                    <div className="font-bold text-sm text-emerald-800">{t.eligibleCount}</div>
                  </div>
                  <div className="px-3 py-2 rounded-2xl bg-blue-50">
                    <div className="text-[10px] font-bold uppercase text-blue-700">Attending</div>
                    <div className="font-bold text-sm text-blue-800">{t.attendingCount}</div>
                  </div>
                </div>
              </div>

              <div className="pt-4 border-t border-slate-100 flex flex-wrap items-center gap-2">
                {t.status !== 'LIVE' && t.status !== 'PAUSED' && t.status !== 'COMPLETED' && t.status !== 'CANCELLED' && (
                  <button
                    type="button"
                    onClick={() =>
                      setScheduleModal({
                        id: t.id,
                        title: t.title,
                        examDate: t.examDate || '2027-01-20',
                        scheduledStartAt: t.scheduledStartAt ? t.scheduledStartAt.slice(0, 16) : '2027-01-20T10:00',
                        durationMinutes: t.durationMinutes
                      })
                    }
                    className="inline-flex items-center gap-1.5 text-xs font-bold bg-purple-50 text-purple-800 px-3.5 py-2 rounded-full hover:bg-purple-100"
                  >
                    <Calendar className="w-3.5 h-3.5" /> Schedule Test
                  </button>
                )}

                {(t.status === 'READY' || t.status === 'SCHEDULED' || t.status === 'APPROVED') && (
                  <button
                    type="button"
                    onClick={() => handleExamAction(t.id, 'start', `Start "${t.title}" now? Eligible students will be notified.`)}
                    className="inline-flex items-center gap-1.5 text-xs font-bold bg-emerald-600 text-white px-4 py-2 rounded-full hover:bg-emerald-700"
                  >
                    <Play className="w-3.5 h-3.5" /> Start Test
                  </button>
                )}

                {t.status === 'LIVE' && (
                  <button
                    type="button"
                    onClick={() => handleExamAction(t.id, 'pause')}
                    className="inline-flex items-center gap-1.5 text-xs font-bold bg-amber-500 text-white px-4 py-2 rounded-full hover:bg-amber-600"
                  >
                    <Pause className="w-3.5 h-3.5" /> Pause Test
                  </button>
                )}

                {t.status === 'PAUSED' && (
                  <button
                    type="button"
                    onClick={() => handleExamAction(t.id, 'resume')}
                    className="inline-flex items-center gap-1.5 text-xs font-bold bg-emerald-600 text-white px-4 py-2 rounded-full hover:bg-emerald-700"
                  >
                    <Play className="w-3.5 h-3.5" /> Resume Test
                  </button>
                )}

                {(t.status === 'LIVE' || t.status === 'PAUSED') && (
                  <button
                    type="button"
                    onClick={() => handleExamAction(t.id, 'end', `End "${t.title}" now? All active attempts will be auto-submitted.`)}
                    className="inline-flex items-center gap-1.5 text-xs font-bold bg-[#1E293B] text-white px-4 py-2 rounded-full hover:bg-slate-800"
                  >
                    <Square className="w-3.5 h-3.5" /> End Test
                  </button>
                )}

                {t.status !== 'COMPLETED' && t.status !== 'CANCELLED' && (
                  <button
                    type="button"
                    onClick={() => handleExamAction(t.id, 'cancel', `Cancel "${t.title}"?`)}
                    className="inline-flex items-center gap-1.5 text-xs font-bold bg-red-50 text-red-700 border border-red-200 px-3.5 py-2 rounded-full hover:bg-red-100"
                  >
                    <Ban className="w-3.5 h-3.5" /> Cancel Test
                  </button>
                )}

                <button
                  type="button"
                  onClick={() => setMonitorTestId(t.id)}
                  className="inline-flex items-center gap-1.5 text-xs font-bold text-[#3B82F6] bg-blue-50 px-3.5 py-2 rounded-full hover:bg-blue-100"
                >
                  <Activity className="w-3.5 h-3.5" /> View Live Monitor
                </button>

                <button
                  type="button"
                  onClick={() => openResults(t)}
                  className="inline-flex items-center gap-1.5 text-xs font-bold text-[#1E293B] bg-[#DCE8F7] px-3.5 py-2 rounded-full hover:bg-blue-200"
                >
                  <Award className="w-3.5 h-3.5" /> Results
                </button>

                {t.status === 'COMPLETED' && !t.resultsPublished && (
                  <button
                    type="button"
                    onClick={() => handleExamAction(t.id, 'publish-results')}
                    className="inline-flex items-center gap-1.5 text-xs font-bold bg-[#3B82F6] text-white px-4 py-2 rounded-full hover:bg-blue-600"
                  >
                    <Send className="w-3.5 h-3.5" /> Publish Results
                  </button>
                )}
              </div>
            </div>
          ))}

          {tests.length === 0 && (
            <div className="bg-white/80 rounded-3xl p-10 text-center text-sm text-[#64748B] border border-white">
              No examinations created yet. Approve a Question Bank first, then click &ldquo;Create Test&rdquo;.
            </div>
          )}
        </div>
      )}

      {tab === 'banks' && (
        <div className="space-y-4">
          <div className="flex flex-wrap gap-2">
            {['', 'SUBMITTED_TO_ADMIN', 'APPROVED', 'REJECTED', 'DRAFT'].map((st) => (
              <button
                key={st || 'ALL'}
                type="button"
                onClick={() => setBankFilter(st)}
                className={`px-4 py-1.5 rounded-full text-xs font-bold ${
                  bankFilter === st ? 'bg-[#1E293B] text-white' : 'bg-white text-[#64748B] border border-slate-200'
                }`}
              >
                {st || 'All'}
              </button>
            ))}
          </div>

          <div className="grid md:grid-cols-2 gap-5">
            {banks.map((b) => (
              <div key={b.id} className="bg-white/85 rounded-3xl p-6 border border-white shadow-sm flex flex-col justify-between">
                <div>
                  <div className="flex items-center justify-between gap-2 mb-2">
                    <span className="text-[11px] font-bold uppercase bg-[#DCE8F7] text-[#1E293B] px-3 py-1 rounded-full">
                      {b.eventTitle}
                    </span>
                    <span className="text-xs font-bold text-[#1E293B] flex items-center gap-1">
                      {b.locked && <Lock className="w-3.5 h-3.5" />} {b.status}
                    </span>
                  </div>
                  <h2 className="font-display font-bold text-xl text-[#1E293B]">{b.title}</h2>
                  <p className="text-xs text-[#64748B] mt-1">
                    {b.questionCount} questions · By @{b.createdByUsername}
                  </p>
                </div>

                <div className="mt-5 pt-4 border-t border-slate-100 flex items-center justify-between">
                  <button
                    type="button"
                    onClick={() => openBankReview(b.id)}
                    className="inline-flex items-center gap-1.5 text-xs font-bold text-[#3B82F6] hover:underline"
                  >
                    <Eye className="w-4 h-4" /> Review Questions &amp; History
                  </button>
                  {b.status === 'SUBMITTED_TO_ADMIN' && (
                    <button
                      type="button"
                      onClick={() => handleBankDecision(b.id, 'approve')}
                      className="inline-flex items-center gap-1 bg-emerald-600 text-white text-xs font-bold px-3.5 py-1.5 rounded-full"
                    >
                      <Check className="w-3.5 h-3.5" /> Approve
                    </button>
                  )}
                </div>
              </div>
            ))}
          </div>
        </div>
      )}

      {createModal && (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4 overflow-y-auto">
          <form onSubmit={handleCreateTest} className="bg-white rounded-3xl p-6 w-full max-w-lg space-y-4 my-8">
            <div className="flex items-center justify-between">
              <h2 className="font-display font-bold text-lg">Create Examination</h2>
              <button type="button" onClick={() => setCreateModal(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            {error && <div className="bg-red-50 text-red-700 text-xs p-3 rounded-xl">{error}</div>}
            <select
              required
              value={newTest.eventId}
              onChange={(e) => setNewTest({ ...newTest, eventId: e.target.value, questionBankId: '' })}
              className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
            >
              <option value="">Select Event</option>
              {events.map((ev) => (
                <option key={ev.id} value={ev.id}>{ev.title}</option>
              ))}
            </select>
            <select
              required
              value={newTest.questionBankId}
              onChange={(e) => setNewTest({ ...newTest, questionBankId: e.target.value })}
              className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
            >
              <option value="">Select APPROVED Question Bank</option>
              {approvedBanksForEvent.map((b) => (
                <option key={b.id} value={b.id}>{b.title} ({b.questionCount} Qs)</option>
              ))}
            </select>
            <input
              required
              placeholder="Examination Title"
              value={newTest.title}
              onChange={(e) => setNewTest({ ...newTest, title: e.target.value })}
              className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
            />
            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
              <select
                value={newTest.testMode}
                onChange={(e) => setNewTest({ ...newTest, testMode: e.target.value, proctoringEnabled: e.target.value === 'LIVE' })}
                className="px-3 py-2 rounded-xl border border-slate-200 text-sm"
              >
                <option value="LIVE">LIVE</option>
                <option value="PRACTICE">PRACTICE</option>
              </select>
              <input type="number" min={1} value={newTest.durationMinutes} onChange={(e) => setNewTest({ ...newTest, durationMinutes: e.target.value })} placeholder="Mins" className="px-3 py-2 rounded-xl border border-slate-200 text-sm" />
              <input type="number" min={0} value={newTest.passingMarks} onChange={(e) => setNewTest({ ...newTest, passingMarks: e.target.value })} placeholder="Pass Marks" className="px-3 py-2 rounded-xl border border-slate-200 text-sm" />
              <input type="number" min={1} value={newTest.maxViolations} onChange={(e) => setNewTest({ ...newTest, maxViolations: e.target.value })} placeholder="Max Viol." className="px-3 py-2 rounded-xl border border-slate-200 text-sm" />
            </div>
            <div className="grid sm:grid-cols-2 gap-3">
              <input type="date" value={newTest.examDate} onChange={(e) => setNewTest({ ...newTest, examDate: e.target.value })} className="px-3 py-2 rounded-xl border border-slate-200 text-sm" />
              <input type="datetime-local" value={newTest.scheduledStartAt} onChange={(e) => setNewTest({ ...newTest, scheduledStartAt: e.target.value })} className="px-3 py-2 rounded-xl border border-slate-200 text-sm" />
            </div>
            <label className="flex items-center gap-2 text-xs font-semibold text-[#1E293B]">
              <input
                type="checkbox"
                checked={newTest.proctoringEnabled}
                onChange={(e) => setNewTest({ ...newTest, proctoringEnabled: e.target.checked })}
              />
              Enable Proctoring (tab switch / fullscreen monitoring)
            </label>
            <button type="submit" className="w-full bg-[#1E293B] text-white font-semibold py-3 rounded-full">
              Create Examination
            </button>
          </form>
        </div>
      )}

      {scheduleModal && (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
          <form onSubmit={handleScheduleSave} className="bg-white rounded-3xl p-6 w-full max-w-md space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="font-display font-bold text-lg">Schedule — {scheduleModal.title}</h2>
              <button type="button" onClick={() => setScheduleModal(null)}><X className="w-5 h-5" /></button>
            </div>
            <div>
              <label className="block text-xs font-bold uppercase text-[#64748B] mb-1">Exam Date</label>
              <input
                type="date"
                required
                value={scheduleModal.examDate}
                onChange={(e) => setScheduleModal({ ...scheduleModal, examDate: e.target.value })}
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-bold uppercase text-[#64748B] mb-1">Scheduled Start Time</label>
              <input
                type="datetime-local"
                required
                value={scheduleModal.scheduledStartAt}
                onChange={(e) => setScheduleModal({ ...scheduleModal, scheduledStartAt: e.target.value })}
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-bold uppercase text-[#64748B] mb-1">Duration (Minutes)</label>
              <input
                type="number"
                min={1}
                required
                value={scheduleModal.durationMinutes}
                onChange={(e) => setScheduleModal({ ...scheduleModal, durationMinutes: e.target.value })}
                className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
              />
            </div>
            <button type="submit" className="w-full bg-[#1E293B] text-white font-semibold py-3 rounded-full">
              Save Schedule
            </button>
          </form>
        </div>
      )}

      {selectedBank && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4 overflow-y-auto">
          <div className="bg-white rounded-3xl p-6 w-full max-w-2xl space-y-4 my-8 max-h-[85vh] overflow-y-auto">
            <div className="flex items-center justify-between">
              <div>
                <div className="text-xs font-bold uppercase text-[#3B82F6]">{selectedBank.bank.eventTitle}</div>
                <h2 className="font-display font-bold text-xl">{selectedBank.bank.title} ({selectedBank.bank.status})</h2>
              </div>
              <button type="button" onClick={() => setSelectedBank(null)}><X className="w-5 h-5" /></button>
            </div>
            <div className="flex flex-wrap gap-2">
              <button type="button" onClick={() => handleBankDecision(selectedBank.bank.id, 'approve')} className="inline-flex items-center gap-1 bg-emerald-600 text-white text-xs font-bold px-4 py-2 rounded-full">
                <Check className="w-3.5 h-3.5" /> Approve Bank
              </button>
              <button type="button" onClick={() => handleBankDecision(selectedBank.bank.id, 'request-changes')} className="bg-amber-50 text-amber-800 border border-amber-200 text-xs font-bold px-4 py-2 rounded-full">
                Request Changes
              </button>
              <button type="button" onClick={() => handleBankDecision(selectedBank.bank.id, 'reject')} className="inline-flex items-center gap-1 bg-red-50 text-red-700 border border-red-200 text-xs font-bold px-4 py-2 rounded-full">
                <XCircle className="w-3.5 h-3.5" /> Reject
              </button>
            </div>
            <div className="space-y-2.5">
              {selectedBank.questions.map((q, idx) => (
                <div key={q.id} className="p-3.5 rounded-2xl bg-slate-50 text-xs space-y-1">
                  <div className="font-bold text-[#1E293B]">{idx + 1}. {q.questionText} ({q.marks}m)</div>
                  <div className="text-[#64748B]">
                    {q.options.map((o) => `${o.key}: ${o.text}`).join(' | ')} · <b>Ans: {q.correctOption}</b>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {monitorTestId && monitorData && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl p-6 w-full max-w-3xl space-y-4 max-h-[85vh] overflow-y-auto">
            <div className="flex items-center justify-between">
              <div>
                <h2 className="font-display font-bold text-xl">Live Monitor — {monitorData.test.title}</h2>
                <p className="text-xs text-[#64748B]">Auto-refreshes every 5 seconds · Status: {monitorData.test.status}</p>
              </div>
              <button type="button" onClick={() => { setMonitorTestId(null); setMonitorData(null); }}><X className="w-5 h-5" /></button>
            </div>
            <div className="grid grid-cols-2 sm:grid-cols-6 gap-2 text-center">
              <div className="p-2.5 rounded-2xl bg-slate-100 text-xs font-bold">Eligible: {monitorData.totalEligible}</div>
              <div className="p-2.5 rounded-2xl bg-indigo-50 text-indigo-800 text-xs font-bold">Joined: {monitorData.joinedCount}</div>
              <div className="p-2.5 rounded-2xl bg-blue-50 text-blue-800 text-xs font-bold">Attending: {monitorData.inProgressCount}</div>
              <div className="p-2.5 rounded-2xl bg-emerald-50 text-emerald-800 text-xs font-bold">Submitted: {monitorData.submittedCount}</div>
              <div className="p-2.5 rounded-2xl bg-red-50 text-red-700 text-xs font-bold">Disqualified: {monitorData.disqualifiedCount}</div>
              <div className="p-2.5 rounded-2xl bg-amber-50 text-amber-800 text-xs font-bold">Not Started: {monitorData.notStartedCount}</div>
            </div>
            <div className="text-xs font-bold text-[#1E293B]">
              Remaining Exam Time: {Math.floor((monitorData.remainingSeconds || 0) / 60)}m {(monitorData.remainingSeconds || 0) % 60}s
            </div>
            <div className="space-y-2">
              {monitorData.attempts.map((a) => (
                <div key={a.attemptId} className="p-3 rounded-2xl bg-slate-50 flex items-center justify-between text-xs">
                  <div>
                    <div className="font-bold text-[#1E293B]">{a.studentName} ({a.registerNo})</div>
                    <div className="text-[#64748B]">Violations: {a.violationCount}</div>
                  </div>
                  <div className="text-right">
                    <div className="font-bold">{a.status}</div>
                    {a.score !== null && <div>Score: {a.score}</div>}
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {resultsData && (
        <div className="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl p-6 w-full max-w-2xl space-y-4 max-h-[85vh] overflow-y-auto">
            <div className="flex items-center justify-between">
              <h2 className="font-display font-bold text-xl">Results — {resultsData.test.title}</h2>
              <button type="button" onClick={() => setResultsData(null)}><X className="w-5 h-5" /></button>
            </div>
            <div className="space-y-2">
              {resultsData.rows.map((r) => (
                <div key={r.id} className="p-3 rounded-2xl bg-slate-50 flex items-center justify-between text-xs">
                  <div>
                    <div className="font-bold text-[#1E293B]">{r.studentName} ({r.registerNo})</div>
                    <div className="text-[#64748B]">Correct: {r.correctCount} · Wrong: {r.wrongCount} · Violations: {r.violationCount}</div>
                  </div>
                  <div className="text-right">
                    <div className="font-bold text-sm">{r.score} / {r.totalMarks}</div>
                    <div className={r.passed ? 'text-emerald-700 font-bold' : 'text-red-600 font-bold'}>
                      {r.attemptStatus === 'DISQUALIFIED' ? 'DISQUALIFIED' : r.passed ? 'PASSED' : 'FAILED'}
                    </div>
                  </div>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}
    </AdminLayout>
  );
}
