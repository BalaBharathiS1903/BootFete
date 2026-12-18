import RecordActions from '../../components/common/RecordActions';
import { useEffect, useRef, useState } from 'react';
import {
  Activity,
  Award,
  BookOpen,
  Pause,
  Play,
  Plus,
  Send,
  Square,
  TerminalSquare,
  Upload,
  XCircle,
} from 'lucide-react';
import PrintReport from '../../components/common/PrintReport';
import { examRequest } from './examRequest';
import AdminLayout from '../../components/admin/AdminLayout';
import client, { formatApiError } from '../../api/client';
import {
  BoardCard,
  Button,
  EmptyState,
  Input,
  LoadingState,
  Modal,
  Select,
  StatusBadge,
  SurfaceCard,
  TagChip,
  Textarea,
  ToastBanner,
  WellColumn,
} from '../../components/ui';

export default function AdminTestsPage() {
  const [tab, setTab] = useState('tests');
  const [tests, setTests] = useState([]);
  const [banks, setBanks] = useState([]);
  const [events, setEvents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [toast, setToast] = useState('');

  const [schedule, setSchedule] = useState(null);
  const [savingSchedule, setSavingSchedule] = useState(false);
  const [showCreateTest, setShowCreateTest] = useState(false);
  const [testForm, setTestForm] = useState({
    capacity: "",
    eventId: '',
    questionBankId: '',
    title: '',
    description: '',
    testMode: 'LIVE',
    durationMinutes: 30,
    passingMarks: '',
    maxViolations: 3,
    proctoringEnabled: true,
    examDate: '',
    scheduledStartTime: '10:30',
  });

  const [monitorData, setMonitorData] = useState(null);
  const [resultsData, setResultsData] = useState(null);

  const [selectedBankId, setSelectedBankId] = useState(null);
  const [bankDetails, setBankDetails] = useState(null);
  const [newBank, setNewBank] = useState({ eventId: '', title: '', description: '' });
  const [qForm, setQForm] = useState({
    questionText: '',
    questionType: 'MCQ',
    optionA: '',
    optionB: '',
    optionC: '',
    optionD: '',
    correctOption: 'A',
    starterCode: '',
    marks: 1,
  });

  const loadAll = async () => {
    setLoading(true);
    try {
      const [tRes, bRes, eRes] = await Promise.all([
        client.get('/api/admin/tests'),
        client.get('/api/admin/question-banks'),
        client.get('/api/admin/events'),
      ]);
      setTests(tRes.data || []);
      setBanks(bRes.data || []);
      setEvents(eRes.data || []);
    } catch (err) {
      setError(formatApiError(err, 'Failed to load tests and question banks'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  const flash = (msg) => {
    setToast(msg);
    setTimeout(() => setToast(''), 4000);
  };

  const approvedBanks = banks.filter((b) => b.status === 'APPROVED' && b.questionCount > 0 && String(b.eventId) === String(testForm.eventId));

  const [working, setWorking] = useState(false);
  const [monitorSearch,setMonitorSearch] = useState('');
  const handleCreateTest = async (e) => {
    e.preventDefault();
    setError('');
    if (working) return;
    setWorking(true);
    try {
      await client.post('/api/admin/tests', examRequest(testForm));
      setShowCreateTest(false);
      flash('Online test created cleanly.');
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Failed to create test'));
    } finally { setWorking(false); }
  };

  const updateSchedule = async (e) => {
    e.preventDefault();
    setSavingSchedule(true);
    setError('');
    try {
      await client.patch('/api/admin/tests/' + schedule.id + '/schedule', {
        examDate: schedule.start.slice(0, 10), scheduledStartAt: schedule.start,
      });
      setSchedule(null);
      flash('Schedule updated. Start the test manually at the chosen time.');
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Failed to schedule test'));
    } finally {
      setSavingSchedule(false);
    }
  };

  const testAction = async (id, action) => {
    if (working || (['cancel','end','publish-results'].includes(action) && !confirm('Confirm test action: '+action+'?'))) return;
    setWorking(true);
    setError('');
    try {
      await client.post(`/api/admin/tests/${id}/${action}`);
      flash(`Test action "${action}" applied.`);
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, `Failed to ${action} test`));
    } finally { setWorking(false); }
  };

  const [monitorId, openMonitor] = useState(null);
  useEffect(() => {
    if (!monitorId) return;
    let active = true;
    let timer;
    const refresh = async () => {
      try {
        const res = await client.get(`/api/admin/tests/${monitorId}/live-monitor`);
        if (active) setMonitorData(res.data);
      } catch (err) {
        if (active) {
          setError(formatApiError(err, 'Unable to load live monitor'));
          openMonitor(null);
          setMonitorData(null);
        }
        return;
      }
      if (active) timer = setTimeout(refresh, 10000);
    };
    refresh();
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [monitorId]);

  const [grading, setGrading] = useState(false);
  const [gradeError, setGradeError] = useState('');
  const grade = async (result, questionId, correct) => {
    setGrading(true);
    setGradeError('');
    try {
      const { data } = await client.put('/api/admin/tests/' + result.testId + '/results/' + result.id + '/answers/' + questionId, { correct });
      setResultsData(rows => rows?.map(row => row.id === data.id ? data : row) ?? null);
    } catch (err) {
      setGradeError(formatApiError(err, 'Unable to record grade'));
    } finally {
      setGrading(false);
    }
  };

  const openResults = async (id) => {
    try {
      const res = await client.get(`/api/admin/tests/${id}/results`);
      setResultsData(res.data || []);
    } catch (err) {
      setError(formatApiError(err, 'Unable to load results'));
    }
  };

  const activeBank = useRef(null);
  const loadBankDetails = async (id) => {
    activeBank.current = id;
    setBankDetails(null);
    setSelectedBankId(id);
    try {
      const res = await client.get(`/api/admin/question-banks/${id}`);
      if (activeBank.current === id) setBankDetails(res.data);
    } catch (err) {
      if (activeBank.current === id) setError(formatApiError(err, 'Unable to load question bank'));
    }
  };

  const createAdminBank = async (e) => {
    e.preventDefault();
    try {
      const res = await client.post('/api/admin/question-banks', {
        eventId: Number(newBank.eventId),
        title: newBank.title.trim(),
        description: newBank.description.trim(),
      });
      setNewBank({ eventId: '', title: '', description: '' });
      await loadAll();
      await loadBankDetails(res.data.id);
      flash('Question bank created.');
    } catch (err) {
      setError(formatApiError(err, 'Failed to create question bank'));
    }
  };

  const addQuestionToBank = async (e) => {
    e.preventDefault();
    if (!selectedBankId) return;
    try {
      await client.post(`/api/admin/question-banks/${selectedBankId}/questions`, {
        ...qForm,
        marks: Number(qForm.marks) || 1,
      });
      setQForm({
        questionText: '',
        questionType: 'MCQ',
        optionA: '',
        optionB: '',
        optionC: '',
        optionD: '',
        correctOption: 'A',
        starterCode: '',
        marks: 1,
      });
      if (activeBank.current === selectedBankId) await loadBankDetails(selectedBankId);
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Failed to add question'));
    }
  };

  const importQuestionsFile = async (e) => {
    const file = e.target.files?.[0];
    if (!file || !selectedBankId) return;
    const fd = new FormData();
    fd.append('file', file);
    try {
      const res = await client.post(`/api/admin/question-banks/${selectedBankId}/import`, fd);
      const { importedRows, errors = [] } = res.data;
      setError(errors.length ? errors.map(row => 'Row ' + row.rowNumber + ' — ' + row.message).join(' | ') : '');
      if (importedRows) flash('Imported ' + importedRows + ' question(s). Rejected ' + errors.length + '.');
      if (activeBank.current === selectedBankId) await loadBankDetails(selectedBankId);
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Import failed'));
    }
  };

  const reviewBank = async (id, action) => {
    const remarks = window.prompt(`Remarks for ${action}:`, action === 'approve' ? 'Approved for contest' : '');
    if (remarks === null) return;
    try {
      await client.patch(`/api/admin/question-banks/${id}/${action}`, { remarks });
      flash(`Bank ${action} updated.`);
      await loadAll();
      if (activeBank.current === id) await loadBankDetails(id);
    } catch (err) {
      setError(formatApiError(err, 'Review action failed'));
    }
  };

  return (
    <AdminLayout>
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="font-display font-extrabold text-2xl text-[#1E2432]">
              Online Test Control &amp; Proctoring
            </h1>
            <p className="text-xs text-[#525E72]">
              Manage LIVE &amp; PRACTICE tests, approve Question Banks, monitor violations in real time, and publish results.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <Button size="sm" variant={tab === 'tests' ? 'primary' : 'secondary'} onClick={() => setTab('tests')}>
              Tests ({tests.length})
            </Button>
            <Button size="sm" variant={tab === 'banks' ? 'primary' : 'secondary'} onClick={() => setTab('banks')}>
              Question Banks ({banks.length})
            </Button>
            {tab === 'tests' && (
              <Button size="sm" variant="subtle" onClick={() => setShowCreateTest(true)}>
                <Plus className="w-4 h-4" /> + New Test
              </Button>
            )}
          </div>
        </div>

        <ToastBanner tone="success" message={toast} onClose={() => setToast('')} />
        <ToastBanner tone="error" message={error} onClose={() => setError('')} />

        {loading ? (
          <LoadingState message="Loading exam engine..." />
        ) : tab === 'tests' ? (
          tests.length === 0 ? (
            <EmptyState
              icon={TerminalSquare}
              title="No online tests yet"
              description="Approve a question bank first, then create a LIVE or PRACTICE test."
            />
          ) : (
            <WellColumn icon={TerminalSquare} title="Scheduled & Active Tests" count={tests.length}>
              <div className="space-y-3">
                {tests.map((t) => (
                  <BoardCard key={t.id} accent={t.status === 'LIVE' ? 'success' : t.status === 'PAUSED' ? 'warning' : 'obsidian'}>
                    <div className="flex flex-wrap items-start justify-between gap-3 text-xs">
                      <div className="space-y-1.5">
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="font-display font-bold text-base text-[#1E2432]">{t.title}</span>
                          <TagChip>{t.testMode}</TagChip>
                          <StatusBadge status={t.status} />
                          {t.resultsPublished && <TagChip tone="success">Results Published</TagChip>}
                        </div>
                        <div className="text-[#525E72]">
                          Event: <strong>{t.eventTitle}</strong> · {t.durationMinutes} min · {t.questionCount} Qs · Total {t.totalMarks} marks · Max Strikes: {t.maxViolations}
                        </div>
                      </div>

                      <div className="flex flex-wrap gap-1.5">
                        {['DRAFT','READY','SCHEDULED'].includes(t.status) && <RecordActions kind="test" item={t} url={'/api/admin/tests/'+t.id} refresh={loadAll}/>}
                        {t.status === 'SCHEDULED' && <TagChip>{t.scheduledStartAt?.replace('T', ' ')} IST</TagChip>}
                        {(['DRAFT', 'READY', 'SCHEDULED'].includes(t.status)) && (
                          <>
                            <Button size="xs" variant="secondary" onClick={() => {
                              setError('');
                              setSchedule({ id: t.id, title: t.title, start: t.scheduledStartAt?.slice(0, 16) || '' });
                            }}>{t.status === 'SCHEDULED' ? 'Reschedule' : 'Schedule'}</Button>
                            <Button size="xs" variant="success" onClick={() => testAction(t.id, 'start')}>
                              <Play className="w-3 h-3" /> Start Live
                            </Button>
                          </>
                        )}
                        {t.status === 'LIVE' && (
                          <>
                            <Button size="xs" variant="subtle" onClick={() => testAction(t.id, 'pause')}>
                              <Pause className="w-3 h-3" /> Pause
                            </Button>
                            <Button size="xs" variant="dangerSolid" onClick={() => testAction(t.id, 'end')}>
                              <Square className="w-3 h-3" /> End
                            </Button>
                          </>
                        )}
                        {t.status === 'PAUSED' && (
                          <Button size="xs" variant="success" onClick={() => testAction(t.id, 'resume')}>
                            <Play className="w-3 h-3" /> Resume
                          </Button>
                        )}
                        {t.status === 'COMPLETED' && !t.resultsPublished && (
                          <Button size="xs" variant="primary" onClick={() => testAction(t.id, 'publish-results')}>
                            <Send className="w-3 h-3" /> Publish Results
                          </Button>
                        )}
                        <Button size="xs" variant="secondary" onClick={() => openMonitor(t.id)}>
                          <Activity className="w-3 h-3" /> Live Monitor
                        </Button>
                        <Button size="xs" variant="secondary" onClick={() => openResults(t.id)}>
                          <Award className="w-3 h-3" /> Results
                        </Button>
                        {t.status !== 'CANCELLED' && t.status !== 'COMPLETED' && (
                          <Button size="xs" variant="danger" onClick={() => testAction(t.id, 'cancel')}>
                            <XCircle className="w-3 h-3" /> Cancel
                          </Button>
                        )}
                      </div>
                    </div>
                  </BoardCard>
                ))}
              </div>
            </WellColumn>
          )
        ) : (
          <div className="grid lg:grid-cols-12 gap-6 text-xs">
            <div className="lg:col-span-5 space-y-4">
              <SurfaceCard className="p-5 space-y-3">
                <h2 className="font-display font-bold text-sm text-[#1E2432]">Create Question Bank (Admin)</h2>
                <form onSubmit={createAdminBank} className="space-y-2.5">
                  <Select required value={newBank.eventId} onChange={(e) => setNewBank({ ...newBank, eventId: e.target.value })} className="text-xs">
                    <option value="">Select Event *</option>
                    {events.filter(ev => !ev.completedAt).map((ev) => <option key={ev.id} value={ev.id}>{ev.title}</option>)}
                  </Select>
                  <Input required value={newBank.title} onChange={(e) => setNewBank({ ...newBank, title: e.target.value })} placeholder="Bank Title *" className="text-xs" />
                  <Button type="submit" className="w-full">Create Bank</Button>
                </form>
              </SurfaceCard>

              <WellColumn icon={BookOpen} title="Question Banks" count={banks.length}>
                {banks.map((b) => (
                  <div
                    key={b.id}
                    onClick={() => loadBankDetails(b.id)}
                    className={`p-3.5 rounded-[16px] border cursor-pointer space-y-1.5 transition ${
                      selectedBankId === b.id ? 'bg-[#363D4E] text-white border-[#363D4E]' : 'bg-white border-[#E2E8F0]'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-bold">{b.title}</span>
                      <StatusBadge status={b.status} />
                    </div>
                    <div className={selectedBankId === b.id ? 'text-white/80' : 'text-[#525E72]'}>
                      {b.eventTitle} · {b.questionCount} questions
                    </div>
                    {b.status === 'SUBMITTED_TO_ADMIN' && (
                      <div className="flex gap-2 pt-1" onClick={(e) => e.stopPropagation()}>
                        <Button size="xs" variant="success" onClick={() => reviewBank(b.id, 'approve')}>Approve</Button>
                        <Button size="xs" variant="secondary" onClick={() => reviewBank(b.id, 'request-changes')}>Request Changes</Button>
                      </div>
                    )}
                  </div>
                ))}
              </WellColumn>
            </div>

            <div className="lg:col-span-7 space-y-4">
              {bankDetails ? (
                <SurfaceCard className="p-5 space-y-4">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div>
                      <h3 className="font-display font-bold text-base text-[#1E2432] flex items-center gap-2">
                        <BookOpen className="w-4 h-4" /> {bankDetails.bank.title}
                        {!bankDetails.bank.locked && <RecordActions kind="bank" item={bankDetails.bank}
                          url={'/api/admin/question-banks/'+bankDetails.bank.id}
                          refresh={async()=>{setBankDetails(null);await loadAll();}}/>}
                      </h3>
                      <p className="text-[#525E72]">{bankDetails.bank.eventTitle} · {bankDetails.bank.status}</p>
                    </div>
                    <div className="flex gap-2">
                      {bankDetails.bank.locked ? <TagChip>Locked for testing</TagChip> :
                      <label className="px-3 py-1.5 rounded-full bg-white border border-[#DCE3EE] font-semibold cursor-pointer inline-flex items-center gap-1 hover:bg-[#F4F7FC]">
                        <Upload className="w-3.5 h-3.5" /> Import CSV/XLSX
                        <input type="file" accept=".csv,.xlsx" onChange={importQuestionsFile} className="hidden" />
                      </label>}
                      {bankDetails.bank.status === 'SUBMITTED_TO_ADMIN' && (
                        <Button size="xs" variant="success" onClick={() => reviewBank(bankDetails.bank.id, 'approve')}>
                          Approve Bank
                        </Button>
                      )}
                    </div>
                  </div>

                  {!bankDetails.bank.locked && <form onSubmit={addQuestionToBank} className="p-4 rounded-[16px] bg-[#F4F7FC] border border-[#E2E8F0] space-y-2.5">
                    <div className="flex gap-2">
                      <Select value={qForm.questionType} onChange={(e) => setQForm({ ...qForm, questionType: e.target.value })} className="!w-auto text-xs">
                        <option value="MCQ">MCQ</option>
                        <option value="CODING">CODING</option>
                      </Select>
                      <Input type="number" min={1} value={qForm.marks} onChange={(e) => setQForm({ ...qForm, marks: e.target.value })} className="!w-24 text-xs" />
                    </div>
                    <Textarea required rows={2} value={qForm.questionText} onChange={(e) => setQForm({ ...qForm, questionText: e.target.value })} placeholder="Question prompt..." />
                    {qForm.questionType === 'MCQ' ? (
                      <div className="grid sm:grid-cols-2 gap-2">
                        {['A', 'B', 'C', 'D'].map((o) => (
                          <Input key={o} required value={qForm[`option${o}`]} onChange={(e) => setQForm({ ...qForm, [`option${o}`]: e.target.value })} placeholder={`Option ${o}`} className="text-xs" />
                        ))}
                        <Select value={qForm.correctOption} onChange={(e) => setQForm({ ...qForm, correctOption: e.target.value })} className="text-xs">
                          {['A', 'B', 'C', 'D'].map((o) => <option key={o} value={o}>Correct: {o}</option>)}
                        </Select>
                      </div>
                    ) : (
                      <Textarea rows={2} value={qForm.starterCode} onChange={(e) => setQForm({ ...qForm, starterCode: e.target.value })} placeholder="Starter code..." className="font-mono" />
                    )}
                    <Button type="submit">Add Question</Button>
                  </form>}

                  <div className="space-y-2 max-h-96 overflow-y-auto">
                    {(bankDetails.questions || []).map((q, i) => (
                      <BoardCard key={q.id} accent="obsidian">
                        <div className="font-semibold text-[#1E2432]">
                          Q{i + 1}. {q.questionText} ({q.questionType}, {q.marks}m)
                          {!bankDetails.bank.locked && <RecordActions kind="question" item={q}
                            url={'/api/admin/question-banks/'+bankDetails.bank.id+'/questions/'+q.id}
                            refresh={async()=>{await loadBankDetails(bankDetails.bank.id);await loadAll();}}/>}
                        </div>
                      </BoardCard>
                    ))}
                  </div>
                </SurfaceCard>
              ) : (
                <EmptyState title="Select a Bank" description="Click any question bank on the left to inspect or add items." />
              )}
            </div>
          </div>
        )}
      </div>

      <Modal open={!!schedule} title={'Schedule ' + (schedule?.title || '')}
        onClose={() => { if (!savingSchedule) setSchedule(null); }}>
        <form onSubmit={updateSchedule} className="space-y-3">
          <ToastBanner tone="error" message={error} onClose={() => setError('')} />
          <label className="block text-sm">Earliest start (India Standard Time)
            <Input type="datetime-local" required value={schedule?.start || ''}
              onChange={e => setSchedule({ ...schedule, start: e.target.value })} />
          </label>
          <Button type="submit" disabled={savingSchedule}>Save schedule</Button>
        </form>
      </Modal>

      <Modal open={showCreateTest} onClose={() => setShowCreateTest(false)} title="Create Online Test">
        <form onSubmit={handleCreateTest} className="space-y-3">
          <ToastBanner tone="error" message={error} onClose={() => setError('')} />
          <Select required value={testForm.eventId} onChange={(e) => setTestForm({ ...testForm, eventId: e.target.value, questionBankId: '' })} className="text-xs">
            <option value="">Select Event *</option>
            {events.filter(ev => !ev.completedAt).map((ev) => <option key={ev.id} value={ev.id}>{ev.title}</option>)}
          </Select>
          <Select required value={testForm.questionBankId} onChange={(e) => setTestForm({ ...testForm, questionBankId: e.target.value })} className="text-xs">
            <option value="">Select Approved Question Bank *</option>
            {approvedBanks.map((b) => <option key={b.id} value={b.id}>{b.title} ({b.questionCount} Qs)</option>)}
          </Select>
          <label>Seat limit (blank for unlimited)<Input type="number" min={1} value={testForm.capacity || ''} onChange={e => setTestForm({...testForm,capacity:e.target.value})}/></label>
          <ToastBanner tone="error" message={error}/>
          <Input required value={testForm.title} onChange={(e) => setTestForm({ ...testForm, title: e.target.value })} placeholder="Test Title *" className="text-xs" />
          <div className="grid grid-cols-3 gap-2">
            <Select value={testForm.testMode} onChange={(e) => setTestForm({ ...testForm, testMode: e.target.value })} className="text-xs">
              <option value="LIVE">LIVE</option>
              <option value="PRACTICE">PRACTICE</option>
            </Select>
            <Input type="number" min={1} value={testForm.durationMinutes} onChange={(e) => setTestForm({ ...testForm, durationMinutes: e.target.value })} placeholder="Minutes" className="text-xs" />
            <label>Passing marks
              <Input placeholder="Default 50% (rounded down, min 1)" type="number" min={0} value={testForm.passingMarks} onChange={(e) => setTestForm({ ...testForm, passingMarks: e.target.value })} />
            </label>
          </div>
          <div className="grid grid-cols-2 gap-2">
            <Input type="date" value={testForm.examDate} onChange={(e) => setTestForm({ ...testForm, examDate: e.target.value })} className="text-xs" />
            <Input type="time" disabled={!testForm.examDate} required={!!testForm.examDate} value={testForm.scheduledStartTime} onChange={(e) => setTestForm({ ...testForm, scheduledStartTime: e.target.value })} className="text-xs" />
          </div>
          <p className="text-xs">Leave the date blank for an unscheduled test. Scheduled tests require an administrator to start them at or after the chosen time (IST).</p>
          <p className="text-xs">All tests require full screen. Two warnings, then disqualification on the third violation.</p>
          <div className="flex justify-end gap-2 pt-1">
            <Button variant="secondary" onClick={() => setShowCreateTest(false)}>Cancel</Button>
            <Button disabled={working} type="submit">Create Test</Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(monitorData)}
        onClose={() => { openMonitor(null); setMonitorData(null); }}
        title={`Live Monitor · ${monitorData?.test?.title || ''}`}
        maxWidth="max-w-3xl"
      >
        {monitorData && (
          <div className="space-y-4 text-xs">
            <div className="grid grid-cols-2 sm:grid-cols-5 gap-2.5 text-center">
              <BoardCard accent="obsidian"><strong>{monitorData.totalEligible}</strong><div>Eligible</div></BoardCard>
              <BoardCard accent="info"><strong>{monitorData.inProgressCount}</strong><div>In Progress</div></BoardCard>
              <BoardCard accent="success"><strong>{monitorData.submittedCount}</strong><div>Submitted</div></BoardCard>
              <BoardCard accent="danger"><strong>{monitorData.disqualifiedCount}</strong><div>Disqualified</div></BoardCard>
              <BoardCard accent="warning"><strong>{monitorData.notStartedCount}</strong><div>Not Started</div></BoardCard>
            </div>
            <div className="space-y-2">
              <Input aria-label="Filter attempts" value={monitorSearch} onChange={e => setMonitorSearch(e.target.value)} placeholder="Name, register number or review status"/>
              {!monitorData.attempts?.length && <p>No attempts yet.</p>}
              {(monitorData.attempts || []).filter(a => [a.studentName,a.registerNo,a.status,a.reviewStatus].join(' ').toLowerCase().includes(monitorSearch.toLowerCase())).map((a) => (
                <BoardCard key={a.attemptId} accent={a.status === 'DISQUALIFIED' ? 'danger' : 'info'}>
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div>
                      <span className="font-bold text-[#1E2432]">{a.studentName}</span>{' '}
                      <span className="font-mono text-[#525E72]">({a.registerNo})</span>
                      <div className="text-[11px] text-[#525E72] mt-0.5">
                        Violations: <strong className={a.violationCount >= a.maxViolations ? 'text-[#991B1B]' : ''}>{a.violationCount}/{a.maxViolations}</strong>
                        {a.score != null ? ` · Score: ${a.score}` : ''}
                      </div>
                    </div>
                    <StatusBadge status={a.reviewStatus || a.status} />
                    <Review attempt={a} source={monitorData.test} tests={tests}/>
                  </div>
                </BoardCard>
              ))}
            </div>
          </div>
        )}
      </Modal>

      <Modal
        open={Boolean(resultsData)}
        onClose={() => setResultsData(null)}
        title={`Test Results (${resultsData?.length || 0})`}
        maxWidth="max-w-2xl"
      >
        <div className="space-y-2.5">
          <PrintReport title={resultsData?.[0]?.testTitle || 'Exam results'} sections={[{
            title: 'Attempts', columns: ['Student', 'Register number', 'Status', 'Violations', 'Score'],
            rows: (resultsData || []).map(r => [r.studentName, r.registerNo, r.attemptStatus, r.violationCount,
              r.pendingReview ? 'Pending' : r.score + '/' + r.totalMarks])
          }]} />
          <ToastBanner tone="error" message={gradeError} onClose={() => setGradeError('')} />
          {(resultsData || []).map((r) => (
            <BoardCard key={r.id} accent={r.attemptStatus === 'DISQUALIFIED' ? 'danger' : 'success'}>
              <div className="flex items-center justify-between text-xs">
                <div>
                  <span className="font-bold text-[#1E2432]">{r.studentName}</span> ({r.registerNo})
                  <div className="text-[#525E72]">Violations: {r.violationCount} · Attempt: {r.attemptStatus}</div>
                </div>
                <div className="font-display font-bold text-sm text-[#1E2432]">{r.pendingReview ? 'Awaiting review' : r.score + '/' + r.totalMarks}</div>
              </div>
              {(r.pendingAnswers || []).map(answer => (
                <div key={answer.questionId} className="mt-3 space-y-2 text-sm">
                  <p>{answer.prompt}</p>
                  <pre className="whitespace-pre-wrap break-words">{answer.response}</pre>
                  <Button disabled={grading} onClick={() => grade(r, answer.questionId, true)}>Award {answer.marks} marks</Button>
                  <Button disabled={grading} variant="secondary" onClick={() => grade(r, answer.questionId, false)}>Award zero</Button>
                </div>
              ))}
            </BoardCard>
          ))}
        </div>
      </Modal>
    </AdminLayout>
  );
}

function Review({attempt, source, tests}) {
  const [action,setAction] = useState('');
  const [busy,setBusy] = useState(false);
  const [error,setError] = useState('');
  const [saved,setSaved] = useState(false);
  const eligible = tests.filter(t => t.id !== source.id && t.eventId === source.eventId && t.testMode === 'LIVE'
    && ['SCHEDULED','READY','LIVE','PAUSED'].includes(t.status));
  async function decide(e) {
    e.preventDefault();
    if (busy || !confirm('Record this decision and notify the participant?')) return;
    const form = new FormData(e.currentTarget);
    setBusy(true);
    setError('');
    try {
      await client.post('/api/admin/tests/attempts/'+attempt.attemptId+'/decision',{
        decision:action, explanation:form.get('reason'), destinationId:Number(form.get('destination')) || null
      });
      setSaved(true);
    } catch (err) { setError(formatApiError(err)); }
    finally { setBusy(false); }
  }
  return <details className="w-full text-sm space-y-3">
    <summary className="cursor-pointer font-semibold">Review attempt #{attempt.attemptId}</summary>
    <p>{attempt.startedAt} · {attempt.status} · {attempt.reviewStatus}</p>
    {attempt.reviewStatus && <p>Reason · Three recorded violations</p>}
    {attempt.recentViolations.map((v,i) => <p key={i}>{v.at} · {v.type} · {v.details}</p>)}
    {attempt.answers?.map((a,i) => <p key={i} className="whitespace-pre-wrap break-words">{a.question} — {a.answer}</p>)}
    {attempt.decisions?.map((d,i) => <p key={i}>{d.at} · Admin #{d.actorId} · {d.action} · {d.reason} · {d.destination} · Replacement #{d.replacement}</p>)}
    {saved && <p role="status">Decision saved. Participant notified.</p>}
    {['PENDING','CONFIRMED','SEAT_EXPIRED'].includes(attempt.reviewStatus) && <form onSubmit={decide} className="space-y-2">
      <label>Decision<Select aria-label="Decision" required value={action} onChange={e => {setAction(e.target.value);setSaved(false);}}>
        <option value="">Choose action</option>
        {attempt.reviewStatus==='PENDING' && <option value="CONFIRM">Confirm disqualification</option>}
        {['LIVE','PAUSED'].includes(source.status) && <option value="RESTORE">Restore eligibility in this session</option>}
        <option value="REASSIGN">Reassign to another session</option>
      </Select></label>
      {action==='REASSIGN' && <label>Destination<Select name="destination" required>
        <option value="">{eligible.length?'Choose another session':'No eligible session available'}</option>
        {eligible.map(t => <option key={t.id} value={t.id}>{t.title} · {t.status} · Capacity {t.capacity || 'unlimited'}</option>)}
      </Select></label>}
      <label>Explanation<Input required name="reason" maxLength={1500}/></label>
      <ToastBanner tone="error" message={error}/>
      <Button type="submit" disabled={busy || saved}>Record decision</Button>
    </form>}
  </details>;
}
