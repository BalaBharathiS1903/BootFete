import { useEffect, useState } from 'react';
import { CheckCircle2, FileSpreadsheet, Plus, Send, Trash2, Upload, X } from 'lucide-react';
import { api } from '../../api/client';
import TeamLeadLayout from '../../components/teamlead/TeamLeadLayout';

const EMPTY_Q = {
  questionText: '',
  optionA: '',
  optionB: '',
  optionC: '',
  optionD: '',
  correctOption: 'A',
  marks: 1,
  difficulty: 'MEDIUM',
  explanation: ''
};

export default function TeamLeadQuestionsPage() {
  const [banks, setBanks] = useState([]);
  const [events, setEvents] = useState([]);
  const [selectedBank, setSelectedBank] = useState(null);
  const [bankDetail, setBankDetail] = useState(null);
  const [createModal, setCreateModal] = useState(false);
  const [newBank, setNewBank] = useState({ eventId: '', title: '', description: '' });
  const [qForm, setQForm] = useState({ ...EMPTY_Q });
  const [importFile, setImportFile] = useState(null);
  const [importPreview, setImportPreview] = useState(null);
  const [toast, setToast] = useState('');
  const [error, setError] = useState('');

  const showToast = (msg) => {
    setToast(msg);
    setTimeout(() => setToast(''), 4000);
  };

  const loadBanks = async () => {
    const [dashRes, qbRes] = await Promise.all([
      api.get('/team-lead/dashboard'),
      api.get('/team-lead/question-banks')
    ]);
    const evs = dashRes.data?.assignedEvents || [];
    setEvents(evs);
    setBanks(qbRes.data || []);
    if (evs.length > 0 && !newBank.eventId) {
      setNewBank((p) => ({ ...p, eventId: String(evs[0].id) }));
    }
  };

  const loadBankDetail = async (id) => {
    const { data } = await api.get(`/team-lead/question-banks/${id}`);
    setSelectedBank(id);
    setBankDetail(data);
  };

  useEffect(() => {
    loadBanks();
  }, []);

  const handleCreateBank = async (e) => {
    e.preventDefault();
    setError('');
    try {
      const { data } = await api.post('/team-lead/question-banks', {
        eventId: Number(newBank.eventId),
        title: newBank.title,
        description: newBank.description
      });
      setCreateModal(false);
      setNewBank({ eventId: events[0]?.id ? String(events[0].id) : '', title: '', description: '' });
      showToast('Question bank created.');
      await loadBanks();
      await loadBankDetail(data.id);
    } catch (err) {
      setError(err.response?.data?.error || 'Failed to create question bank.');
    }
  };

  const handleAddQuestion = async (e) => {
    e.preventDefault();
    setError('');
    try {
      await api.post(`/team-lead/question-banks/${selectedBank}/questions`, {
        ...qForm,
        marks: Number(qForm.marks)
      });
      setQForm({ ...EMPTY_Q });
      showToast('Question added.');
      await loadBankDetail(selectedBank);
      await loadBanks();
    } catch (err) {
      setError(err.response?.data?.error || 'Failed to add question.');
    }
  };

  const handleDeleteQuestion = async (qId) => {
    setError('');
    try {
      await api.delete(`/team-lead/question-banks/${selectedBank}/questions/${qId}`);
      showToast('Question removed.');
      await loadBankDetail(selectedBank);
      await loadBanks();
    } catch (err) {
      setError(err.response?.data?.error || 'Failed to delete question.');
    }
  };

  const handleImport = async (dryRun) => {
    if (!importFile || !selectedBank) return;
    setError('');
    try {
      const fd = new FormData();
      fd.append('file', importFile);
      const { data } = await api.post(`/team-lead/question-banks/${selectedBank}/import?dryRun=${dryRun}`, fd, {
        headers: { 'Content-Type': 'multipart/form-data' }
      });
      setImportPreview(data);
      if (!dryRun) {
        showToast(`Imported ${data.importedRows} of ${data.totalRows} rows.`);
        await loadBankDetail(selectedBank);
        await loadBanks();
      }
    } catch (err) {
      setError(err.response?.data?.error || 'Failed to import file.');
    }
  };

  const handleSubmitBank = async () => {
    setError('');
    try {
      await api.post(`/team-lead/question-banks/${selectedBank}/submit`);
      showToast('Submitted to Admin for review.');
      await loadBankDetail(selectedBank);
      await loadBanks();
    } catch (err) {
      setError(err.response?.data?.error || 'Failed to submit bank.');
    }
  };

  const canEdit = bankDetail?.bank && !bankDetail.bank.locked && bankDetail.bank.status !== 'APPROVED';

  return (
    <TeamLeadLayout>
      <div className="flex flex-wrap items-center justify-between gap-4 mb-6">
        <div>
          <h1 className="font-display font-extrabold text-3xl text-[#1E293B]">Question Banks</h1>
          <p className="text-sm text-[#64748B] mt-1">
            Add MCQs manually or bulk-upload CSV / XLSX files and submit to Admin
          </p>
        </div>
        <button
          onClick={() => { setError(''); setCreateModal(true); }}
          className="inline-flex items-center gap-2 bg-[#1E293B] text-white text-sm font-semibold px-5 py-2.5 rounded-full hover:bg-slate-800 shadow-sm"
        >
          <Plus className="w-4 h-4" /> New Question Bank
        </button>
      </div>

      {toast && (
        <div className="mb-4 bg-[#1E293B] text-white text-sm font-semibold px-4 py-3 rounded-2xl">
          {toast}
        </div>
      )}
      {error && (
        <div className="mb-4 bg-red-50 border border-red-200 text-red-700 text-sm px-4 py-3 rounded-2xl">
          {error}
        </div>
      )}

      <div className="grid lg:grid-cols-12 gap-6">
        <div className="lg:col-span-4 space-y-3">
          {banks.map((b) => (
            <button
              key={b.id}
              type="button"
              onClick={() => loadBankDetail(b.id)}
              className={`w-full text-left p-5 rounded-3xl border transition ${
                selectedBank === b.id
                  ? 'bg-[#1E293B] text-white border-[#1E293B] shadow-soft'
                  : 'bg-white/85 text-[#1E293B] border-white hover:bg-white'
              }`}
            >
              <div className="flex items-center justify-between gap-2">
                <span className="text-[11px] font-bold uppercase opacity-80">{b.eventTitle}</span>
                <span
                  className={`text-[10px] font-bold px-2.5 py-0.5 rounded-full ${
                    selectedBank === b.id ? 'bg-white/20 text-white' : 'bg-[#DCE8F7] text-[#1E293B]'
                  }`}
                >
                  {b.status}
                </span>
              </div>
              <div className="font-display font-bold text-lg mt-1">{b.title}</div>
              <div className="text-xs opacity-75 mt-1">{b.questionCount} questions</div>
            </button>
          ))}
          {banks.length === 0 && (
            <div className="bg-white/80 rounded-3xl p-8 text-center text-sm text-[#64748B] border border-white">
              No question banks yet. Create one for your assigned event.
            </div>
          )}
        </div>

        <div className="lg:col-span-8">
          {!bankDetail ? (
            <div className="bg-white/80 rounded-3xl p-10 text-center text-sm text-[#64748B] border border-white">
              Select a question bank on the left to manage questions or upload CSV/XLSX.
            </div>
          ) : (
            <div className="space-y-6">
              <div className="bg-white/85 rounded-3xl p-6 border border-white shadow-sm flex flex-wrap items-center justify-between gap-4">
                <div>
                  <div className="text-xs font-bold uppercase text-[#3B82F6]">{bankDetail.bank.eventTitle}</div>
                  <h2 className="font-display font-bold text-2xl text-[#1E293B]">{bankDetail.bank.title}</h2>
                  {bankDetail.bank.adminNotes && (
                    <div className="text-xs text-amber-700 mt-1 font-semibold">
                      Admin Note: {bankDetail.bank.adminNotes}
                    </div>
                  )}
                </div>
                {canEdit && (
                  <button
                    type="button"
                    onClick={handleSubmitBank}
                    className="inline-flex items-center gap-2 bg-[#3B82F6] text-white text-xs font-bold px-5 py-2.5 rounded-full hover:bg-blue-600"
                  >
                    <Send className="w-4 h-4" /> Submit to Admin
                  </button>
                )}
              </div>

              {canEdit && (
                <div className="bg-white/85 rounded-3xl p-6 border border-white shadow-sm space-y-4">
                  <h3 className="font-display font-bold text-lg text-[#1E293B] flex items-center gap-2">
                    <FileSpreadsheet className="w-5 h-5" /> Bulk Import (CSV / XLSX)
                  </h3>
                  <p className="text-xs text-[#64748B]">
                    Columns: <code>question, optionA, optionB, optionC, optionD, correctOption, marks, difficulty, explanation</code>
                  </p>
                  <div className="flex flex-wrap items-center gap-3">
                    <input
                      type="file"
                      accept=".csv,.xlsx"
                      onChange={(e) => { setImportFile(e.target.files?.[0] || null); setImportPreview(null); }}
                      className="text-xs"
                    />
                    <button
                      type="button"
                      disabled={!importFile}
                      onClick={() => handleImport(true)}
                      className="px-4 py-2 rounded-full border border-slate-200 bg-white text-xs font-bold text-[#1E293B] disabled:opacity-50"
                    >
                      Validate (Dry Run)
                    </button>
                    <button
                      type="button"
                      disabled={!importFile}
                      onClick={() => handleImport(false)}
                      className="inline-flex items-center gap-1.5 px-4 py-2 rounded-full bg-[#1E293B] text-white text-xs font-bold disabled:opacity-50"
                    >
                      <Upload className="w-3.5 h-3.5" /> Import Questions
                    </button>
                  </div>

                  {importPreview && (
                    <div className="p-4 rounded-2xl bg-slate-50 border border-slate-200 text-xs space-y-2">
                      <div className="font-bold text-[#1E293B]">
                        {importPreview.dryRun ? 'Validation Preview' : 'Import Complete'}: {importPreview.validRows} valid / {importPreview.totalRows} total ({importPreview.errors.length} errors)
                      </div>
                      {importPreview.errors.map((err, i) => (
                        <div key={i} className="text-red-600">
                          Row {err.rowNumber}: {err.message}
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              )}

              {canEdit && (
                <form onSubmit={handleAddQuestion} className="bg-white/85 rounded-3xl p-6 border border-white shadow-sm space-y-3">
                  <h3 className="font-display font-bold text-lg text-[#1E293B]">Add Manual Question</h3>
                  <textarea
                    required
                    rows={2}
                    placeholder="Question text..."
                    value={qForm.questionText}
                    onChange={(e) => setQForm({ ...qForm, questionText: e.target.value })}
                    className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
                  />
                  <div className="grid sm:grid-cols-2 gap-3">
                    <input required placeholder="Option A" value={qForm.optionA} onChange={(e) => setQForm({ ...qForm, optionA: e.target.value })} className="px-3.5 py-2 rounded-xl border border-slate-200 text-sm" />
                    <input required placeholder="Option B" value={qForm.optionB} onChange={(e) => setQForm({ ...qForm, optionB: e.target.value })} className="px-3.5 py-2 rounded-xl border border-slate-200 text-sm" />
                    <input required placeholder="Option C" value={qForm.optionC} onChange={(e) => setQForm({ ...qForm, optionC: e.target.value })} className="px-3.5 py-2 rounded-xl border border-slate-200 text-sm" />
                    <input required placeholder="Option D" value={qForm.optionD} onChange={(e) => setQForm({ ...qForm, optionD: e.target.value })} className="px-3.5 py-2 rounded-xl border border-slate-200 text-sm" />
                  </div>
                  <div className="grid grid-cols-3 gap-3">
                    <select value={qForm.correctOption} onChange={(e) => setQForm({ ...qForm, correctOption: e.target.value })} className="px-3 py-2 rounded-xl border border-slate-200 text-sm">
                      <option value="A">Correct: A</option>
                      <option value="B">Correct: B</option>
                      <option value="C">Correct: C</option>
                      <option value="D">Correct: D</option>
                    </select>
                    <input type="number" min={1} value={qForm.marks} onChange={(e) => setQForm({ ...qForm, marks: e.target.value })} className="px-3 py-2 rounded-xl border border-slate-200 text-sm" placeholder="Marks" />
                    <select value={qForm.difficulty} onChange={(e) => setQForm({ ...qForm, difficulty: e.target.value })} className="px-3 py-2 rounded-xl border border-slate-200 text-sm">
                      <option value="EASY">EASY</option>
                      <option value="MEDIUM">MEDIUM</option>
                      <option value="HARD">HARD</option>
                    </select>
                  </div>
                  <button type="submit" className="bg-[#1E293B] text-white text-xs font-bold px-5 py-2.5 rounded-full">
                    Add Question
                  </button>
                </form>
              )}

              <div className="bg-white/85 rounded-3xl p-6 border border-white shadow-sm space-y-3">
                <h3 className="font-display font-bold text-lg text-[#1E293B]">
                  Questions ({bankDetail.questions.length})
                </h3>
                {bankDetail.questions.map((q, idx) => (
                  <div key={q.id} className="p-4 rounded-2xl bg-white border border-slate-100 space-y-2">
                    <div className="flex items-start justify-between gap-3">
                      <div className="font-semibold text-sm text-[#1E293B]">
                        {idx + 1}. {q.questionText}
                      </div>
                      {canEdit && (
                        <button type="button" onClick={() => handleDeleteQuestion(q.id)} className="text-red-600 hover:text-red-700">
                          <Trash2 className="w-4 h-4" />
                        </button>
                      )}
                    </div>
                    <div className="grid sm:grid-cols-2 gap-1.5 text-xs">
                      {q.options.map((o) => (
                        <div
                          key={o.key}
                          className={`px-3 py-1.5 rounded-xl flex items-center gap-1.5 ${
                            o.key === q.correctOption ? 'bg-emerald-50 text-emerald-800 font-bold' : 'bg-slate-50 text-[#64748B]'
                          }`}
                        >
                          {o.key === q.correctOption && <CheckCircle2 className="w-3.5 h-3.5" />}
                          <span>{o.key}: {o.text}</span>
                        </div>
                      ))}
                    </div>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      </div>

      {createModal && (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
          <form onSubmit={handleCreateBank} className="bg-white rounded-3xl p-6 w-full max-w-md space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="font-display font-bold text-lg">Create Question Bank</h2>
              <button type="button" onClick={() => setCreateModal(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <select
              required
              value={newBank.eventId}
              onChange={(e) => setNewBank({ ...newBank, eventId: e.target.value })}
              className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
            >
              <option value="">Select Assigned Event</option>
              {events.map((ev) => (
                <option key={ev.id} value={ev.id}>{ev.title}</option>
              ))}
            </select>
            <input
              required
              placeholder="Bank Title (e.g. Debugging Round 1)"
              value={newBank.title}
              onChange={(e) => setNewBank({ ...newBank, title: e.target.value })}
              className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
            />
            <textarea
              rows={2}
              placeholder="Description (optional)"
              value={newBank.description}
              onChange={(e) => setNewBank({ ...newBank, description: e.target.value })}
              className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
            />
            <button type="submit" className="w-full bg-[#1E293B] text-white font-semibold py-3 rounded-full">
              Create Bank
            </button>
          </form>
        </div>
      )}
    </TeamLeadLayout>
  );
}
