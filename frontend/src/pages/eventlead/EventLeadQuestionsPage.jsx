import RecordActions from '../../components/common/RecordActions';
import { useEffect, useRef, useState } from 'react';
import { BookOpen, Plus, Send, Trash2, Upload } from 'lucide-react';
import EventLeadLayout from '../../components/role/EventLeadLayout';
import client, { formatApiError } from '../../api/client';
import {
  BoardCard,
  Button,
  EmptyState,
  Input,
  Select,
  StatusBadge,
  SurfaceCard,
  TagChip,
  Textarea,
  ToastBanner,
  WellColumn,
} from '../../components/ui';

export default function EventLeadQuestionsPage() {
  const [assignedEvent, setAssignedEvent] = useState(null);
  const [banks, setBanks] = useState([]);
  const [selectedBank, setSelectedBank] = useState(null);
  const [details, setDetails] = useState(null);
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [error, setError] = useState('');
  const [toast, setToast] = useState('');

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
    difficulty: 'MEDIUM',
  });

  const activeBank = useRef(null);
  const loadDetails = async (bankId) => {
    activeBank.current = bankId;
    setSelectedBank(bankId);
    setDetails(null);
    try {
      const res = await client.get(`/api/event-lead/question-banks/${bankId}`);
      if (activeBank.current === bankId) setDetails(res.data);
    } catch (err) {
      if (activeBank.current === bankId) setError(formatApiError(err, 'Unable to load bank details'));
    }
  };

  const loadBanks = async (createdId) => {
    try {
      const [dashRes, bankRes] = await Promise.all([
        client.get('/api/event-lead/dashboard'),
        client.get('/api/event-lead/question-banks'),
      ]);
      setAssignedEvent(dashRes.data?.assignedEvent || null);
      const list = Array.isArray(bankRes.data) ? bankRes.data : [];
      setBanks(list);
      const target = createdId ?? activeBank.current;
      const next = list.find((item) => item.id === target) ?? list[0];
      if (next) await loadDetails(next.id);
      else {
        activeBank.current = null;
        setSelectedBank(null);
        setDetails(null);
      }
    } catch (err) {
      setError(formatApiError(err, 'Failed to load question banks'));
    }
  };

  useEffect(() => {
    loadBanks();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const flash = (msg) => {
    setToast(msg);
    setTimeout(() => setToast(''), 3500);
  };

  const createBank = async (e) => {
    e.preventDefault();
    if (!assignedEvent) return;
    setError('');
    try {
      const res = await client.post('/api/event-lead/question-banks', {
        eventId: assignedEvent.id,
        title: title.trim(),
        description: description.trim(),
      });
      setTitle('');
      setDescription('');
      await loadBanks(res.data.id);
      flash('Question bank created.');
    } catch (err) {
      setError(formatApiError(err, 'Failed to create bank'));
    }
  };

  const addQuestion = async (e) => {
    e.preventDefault();
    if (!selectedBank) return;
    setError('');
    try {
      await client.post(`/api/event-lead/question-banks/${selectedBank}/questions`, {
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
        difficulty: 'MEDIUM',
      });
      await loadBanks();
      flash('Question added.');
    } catch (err) {
      setError(formatApiError(err, 'Failed to add question'));
    }
  };

  const deleteQuestion = async (qid) => {
    if (!confirm("Are you sure?")) return;
    try {
      await client.delete(`/api/event-lead/question-banks/${selectedBank}/questions/${qid}`);
      await loadBanks();
    } catch (err) {
      setError(formatApiError(err, 'Failed to delete question'));
    }
  };

  const handleImport = async (e) => {
    const file = e.target.files?.[0];
    if (!file || !selectedBank) return;
    const fd = new FormData();
    fd.append('file', file);
    try {
      const res = await client.post(`/api/event-lead/question-banks/${selectedBank}/import`, fd);
      const { importedRows, errors = [] } = res.data;
      setError(errors.length ? errors.map(row => 'Row ' + row.rowNumber + ' — ' + row.message).join(' | ') : '');
      if (importedRows) flash('Imported ' + importedRows + ' question(s). Rejected ' + errors.length + '.');
      await loadBanks();
    } catch (err) {
      setError(formatApiError(err, 'Failed to import question file'));
    }
  };

  const submitToAdmin = async () => {
    if (!selectedBank) return;
    try {
      await client.post(`/api/event-lead/question-banks/${selectedBank}/submit`);
      flash('Submitted to Admin for approval.');
      await loadBanks();
    } catch (err) {
      setError(formatApiError(err, 'Unable to submit question bank'));
    }
  };

  const bank = details?.bank;
  const editable = bank && !bank.locked && ['DRAFT', 'REJECTED'].includes(bank.status);

  return (
    <EventLeadLayout>
      <div className="space-y-6">
        <div>
          <h1 className="font-display font-extrabold text-2xl text-[#1E2432]">Question Banks</h1>
          <p className="text-xs text-[#525E72]">
            Prepare MCQ or Coding problems for {assignedEvent?.title || 'your event'} and submit to Admin to launch tests.
          </p>
        </div>

        <ToastBanner tone="success" message={toast} onClose={() => setToast('')} />
        <ToastBanner tone="error" message={error} onClose={() => setError('')} />

        <div className="grid lg:grid-cols-12 gap-6">
          <div className="lg:col-span-4 space-y-4">
            <SurfaceCard className="p-5 space-y-3">
              <h2 className="font-display font-bold text-sm text-[#1E2432] flex items-center gap-1.5">
                <Plus className="w-4 h-4" /> New Question Bank
              </h2>
              <form onSubmit={createBank} className="space-y-2.5">
                <Input
                  required
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="e.g. Debugging Round 1 Bank"
                  className="text-xs"
                />
                <Input
                  value={description}
                  onChange={(e) => setDescription(e.target.value)}
                  placeholder="Notes or syllabus"
                  className="text-xs"
                />
                <Button type="submit" className="w-full">
                  Create Bank
                </Button>
              </form>
            </SurfaceCard>

            <WellColumn icon={BookOpen} title="My Banks" count={banks.length}>
              {banks.map((b) => (
                <button
                  key={b.id}
                  type="button"
                  onClick={() => {
                    loadDetails(b.id);
                  }}
                  className={`w-full text-left p-3.5 rounded-[16px] border text-xs transition ${
                    selectedBank === b.id
                      ? 'bg-[#363D4E] text-white border-[#363D4E] shadow-soft'
                      : 'bg-white border-[#E2E8F0] text-[#1E2432]'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-bold truncate">{b.title}</span>
                    <StatusBadge status={b.status} />
                  </div>
                  <div className={`text-[11px] mt-1 ${selectedBank === b.id ? 'text-white/80' : 'text-[#525E72]'}`}>
                    {b.questionCount} questions
                  </div>
                </button>
              ))}
            </WellColumn>
          </div>

          <div className="lg:col-span-8 space-y-4">
            {bank ? (
              <>
                <SurfaceCard className="p-5 flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <div className="flex items-center gap-2">
                      <BookOpen className="w-4 h-4 text-[#363D4E]" />
                      <h2 className="font-display font-bold text-lg text-[#1E2432]">{bank.title}</h2>
                      <StatusBadge status={bank.status} />
                    </div>
                    {bank.adminNotes && (
                      <div className="text-xs text-[#92400E] bg-[#FEF5E6] border border-[#FDE68A] px-3 py-1.5 rounded-[12px] mt-2">
                        Admin Note: {bank.adminNotes}
                      </div>
                    )}
                  </div>
                  {editable && (
                    <div className="flex flex-wrap gap-2">
                      <label className="px-3.5 py-2 rounded-full bg-white border border-[#DCE3EE] text-xs font-semibold text-[#1E2432] cursor-pointer inline-flex items-center gap-1.5 hover:bg-[#F4F7FC]">
                        <Upload className="w-3.5 h-3.5" /> Import CSV/XLSX
                        <input type="file" accept=".csv,.xlsx" onChange={handleImport} className="hidden" />
                      </label>
                      <Button size="sm" onClick={submitToAdmin}>
                        <Send className="w-3.5 h-3.5" /> Submit to Admin
                      </Button>
                    </div>
                  )}
                </SurfaceCard>

                {editable && <RecordActions kind="bank" item={bank} url={'/api/event-lead/question-banks/'+bank.id}
                  refresh={async()=>{setDetails(null);setSelectedBank(null);await loadBanks(null);}}/>}
                {editable && (
                  <SurfaceCard className="p-5 space-y-3">
                    <form onSubmit={addQuestion} className="space-y-3">
                      <div className="flex flex-wrap items-center justify-between gap-2">
                        <span className="font-bold text-sm text-[#1E2432]">Add Question</span>
                        <div className="flex gap-2">
                          <Select
                            value={qForm.questionType}
                            onChange={(e) => setQForm({ ...qForm, questionType: e.target.value })}
                            className="!w-auto text-xs"
                          >
                            <option value="MCQ">MCQ</option>
                            <option value="CODING">CODING / TEXT</option>
                          </Select>
                          <Input
                            type="number"
                            min={1}
                            value={qForm.marks}
                            onChange={(e) => setQForm({ ...qForm, marks: e.target.value })}
                            className="!w-24 text-xs"
                            placeholder="Marks"
                          />
                        </div>
                      </div>
                      <Textarea
                        required
                        rows={2}
                        value={qForm.questionText}
                        onChange={(e) => setQForm({ ...qForm, questionText: e.target.value })}
                        placeholder="Question prompt..."
                      />
                      {qForm.questionType === 'MCQ' ? (
                        <div className="grid sm:grid-cols-2 gap-2">
                          {['A', 'B', 'C', 'D'].map((opt) => (
                            <Input
                              key={opt}
                              required
                              value={qForm[`option${opt}`]}
                              onChange={(e) => setQForm({ ...qForm, [`option${opt}`]: e.target.value })}
                              placeholder={`Option ${opt}`}
                              className="text-xs"
                            />
                          ))}
                          <Select
                            value={qForm.correctOption}
                            onChange={(e) => setQForm({ ...qForm, correctOption: e.target.value })}
                            className="text-xs"
                          >
                            {['A', 'B', 'C', 'D'].map((o) => <option key={o} value={o}>Correct: {o}</option>)}
                          </Select>
                        </div>
                      ) : (
                        <Textarea
                          rows={3}
                          value={qForm.starterCode}
                          onChange={(e) => setQForm({ ...qForm, starterCode: e.target.value })}
                          placeholder="Starter code snippet (optional)"
                          className="font-mono"
                        />
                      )}
                      <Button type="submit">Add to Bank</Button>
                    </form>
                  </SurfaceCard>
                )}

                <WellColumn icon={BookOpen} title="Questions in Bank" count={details.questions?.length || 0}>
                  {(details.questions || []).map((q, idx) => (
                    <BoardCard key={q.id} accent="obsidian">
                      <div className="text-xs space-y-1.5">
                        <div className="flex items-start justify-between gap-2">
                          <div className="font-semibold text-[#1E2432]">
                            Q{idx + 1}. {q.questionText}
                          </div>
                          <div className="flex items-center gap-2 shrink-0">
                            <TagChip>{q.questionType} · {q.marks}m</TagChip>
                            {editable && (
                              <><RecordActions kind="question" item={q} canDelete={false}
                                url={'/api/event-lead/question-banks/'+selectedBank+'/questions/'+q.id} refresh={()=>loadDetails(selectedBank)}/>
                              <Button size="xs" variant="danger" onClick={() => deleteQuestion(q.id)}>Delete
                                <Trash2 className="w-3.5 h-3.5" />
                              </Button></>
                            )}
                          </div>
                        </div>
                        {q.options?.length > 0 && (
                          <div className="grid sm:grid-cols-2 gap-1 text-[11px] text-[#525E72]">
                            {q.options.map((o) => (
                              <span key={o.key} className={q.correctOption === o.key ? 'font-bold text-[#166534]' : ''}>
                                {o.key}) {o.text}
                              </span>
                            ))}
                          </div>
                        )}
                      </div>
                    </BoardCard>
                  ))}
                </WellColumn>
              </>
            ) : (
              <EmptyState title="Select a Bank" description="Choose or create a question bank on the left." />
            )}
          </div>
        </div>
      </div>
    </EventLeadLayout>
  );
}
