import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  ArrowLeft, Banknote, Check, Download, Image as ImageIcon,
  Mail, MoreVertical, Pencil, Search, Trash2, X, XCircle
} from 'lucide-react';
import { api, BACKEND_ORIGIN } from '../../api/client';
import AdminLayout from '../../components/admin/AdminLayout';

const STATUS_TABS = [
  { label: 'All', value: '' },
  { label: 'Paid', value: 'PAID' },
  { label: 'Free', value: 'FREE' },
  { label: 'Pending', value: 'PENDING' },
  { label: 'Rejected', value: 'REJECTED' }
];

const statusDot = (status) => {
  if (status === 'PAID' || status === 'FREE') return 'text-emerald-600';
  if (status === 'REJECTED') return 'text-red-600';
  return 'text-amber-600';
};

export default function AdminEventDetailsPage() {
  const { eventId } = useParams();
  const [eventInfo, setEventInfo] = useState(null);
  const [rows, setRows] = useState([]);
  const [query, setQuery] = useState('');
  const [source, setSource] = useState('');
  const [status, setStatus] = useState('');
  const [loading, setLoading] = useState(true);
  const [toast, setToast] = useState('');
  const [openMenuId, setOpenMenuId] = useState(null);
  const [editing, setEditing] = useState(null);
  const [screenshotModal, setScreenshotModal] = useState('');

  const showToast = (msg) => {
    setToast(msg);
    setTimeout(() => setToast(''), 3000);
  };

  const loadData = () => {
    setLoading(true);
    const params = { eventId };
    if (source) params.source = source;
    if (status) params.status = status;

    Promise.all([
      api.get('/admin/events'),
      api.get('/admin/registrations', { params })
    ])
      .then(([evRes, regRes]) => {
        const match = evRes.data.find((e) => String(e.id) === String(eventId));
        setEventInfo(match || null);
        setRows(regRes.data || []);
      })
      .finally(() => setLoading(false));
  };

  useEffect(() => {
    loadData();
  }, [eventId, source, status]);

  const filtered = rows.filter((r) => {
    const q = query.trim().toLowerCase();
    if (!q) return true;
    return (
      r.registrationCode?.toLowerCase().includes(q) ||
      r.name?.toLowerCase().includes(q) ||
      r.registerNo?.toLowerCase().includes(q) ||
      r.college?.toLowerCase().includes(q) ||
      r.department?.toLowerCase().includes(q) ||
      r.email?.toLowerCase().includes(q) ||
      r.phone?.toLowerCase().includes(q)
    );
  });

  const handleApprove = async (id) => {
    setOpenMenuId(null);
    await api.patch(`/admin/registrations/${id}/approve`);
    showToast('Payment approved and confirmation email queued.');
    loadData();
  };

  const handleMarkCash = async (id) => {
    setOpenMenuId(null);
    if (!window.confirm('Mark this registration as paid by CASH?')) return;
    await api.patch(`/admin/registrations/${id}/mark-cash`);
    showToast('Marked as CASH paid and confirmation email queued.');
    loadData();
  };

  const handleReject = async (id) => {
    setOpenMenuId(null);
    const reason = window.prompt('Rejection reason (optional):', 'Invalid or unmatched UTR');
    if (reason === null) return;
    await api.patch(`/admin/registrations/${id}/reject`, { reason });
    showToast('Payment rejected.');
    loadData();
  };

  const handleResendEmail = async (id) => {
    setOpenMenuId(null);
    const { data } = await api.post(`/admin/registrations/${id}/resend-email`);
    showToast(data.message || 'Confirmation email queued.');
  };

  const handleSaveEdit = async (e) => {
    e.preventDefault();
    await api.put(`/admin/registrations/${editing.id}`, {
      name: editing.name,
      college: editing.college || '',
      department: editing.department,
      year: editing.year,
      email: editing.email,
      phone: editing.phone
    });
    setEditing(null);
    showToast('Participant details updated.');
    loadData();
  };

  const handleDelete = async (id) => {
    setOpenMenuId(null);
    if (!window.confirm('Delete this registration?')) return;
    await api.delete(`/admin/registrations/${id}`);
    showToast('Registration deleted.');
    loadData();
  };

  const handleExport = async () => {
    const params = { eventId };
    if (query) params.query = query;
    if (source) params.source = source;
    if (status) params.status = status;

    const res = await api.get('/admin/registrations/export', {
      params,
      responseType: 'blob'
    });
    const url = window.URL.createObjectURL(new Blob([res.data]));
    const a = document.createElement('a');
    a.href = url;
    a.download = `${(eventInfo?.title || 'event').replace(/\s+/g, '-').toLowerCase()}-participants.xlsx`;
    a.click();
    window.URL.revokeObjectURL(url);
  };

  const paidCount = rows.filter((r) => r.paymentStatus === 'PAID' || r.paymentStatus === 'FREE').length;
  const pendingCount = rows.filter((r) => r.paymentStatus === 'PENDING').length;

  return (
    <AdminLayout>
      <div className="mb-4">
        <Link
          to="/admin/dashboard"
          className="inline-flex items-center gap-1.5 text-sm font-semibold text-[#64748B] hover:text-[#1E293B]"
        >
          <ArrowLeft className="w-4 h-4" />
          Back to Dashboard
        </Link>
      </div>

      {toast && (
        <div className="mb-4 bg-[#1E293B] text-white text-sm font-semibold px-4 py-3 rounded-2xl shadow-sm">
          {toast}
        </div>
      )}

      <div className="bg-white/85 rounded-3xl p-6 border border-white shadow-sm mb-6 flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display font-extrabold text-2xl sm:text-3xl text-[#1E293B]">
            {eventInfo ? eventInfo.title : `Event #${eventId}`}
          </h1>
          {eventInfo && (
            <p className="text-sm text-[#64748B] mt-1">
              {eventInfo.eventDate} · {eventInfo.eventTime} · {eventInfo.venue}
              {eventInfo.coordinatorName ? ` · Coordinator: ${eventInfo.coordinatorName} (${eventInfo.coordinatorPhone})` : ''}
            </p>
          )}
        </div>

        <div className="flex flex-wrap items-center gap-2.5">
          <span className="bg-[#DCE8F7] text-[#1E293B] text-xs font-bold px-3.5 py-2 rounded-full">
            {rows.length} Registered
          </span>
          <span className="bg-emerald-50 text-emerald-700 text-xs font-bold px-3.5 py-2 rounded-full">
            {paidCount} Confirmed
          </span>
          <span className="bg-amber-50 text-amber-700 text-xs font-bold px-3.5 py-2 rounded-full">
            {pendingCount} Pending
          </span>
          <button
            type="button"
            onClick={handleExport}
            className="inline-flex items-center gap-2 bg-[#1E293B] text-white text-xs font-bold px-4 py-2 rounded-full hover:bg-slate-800 transition"
          >
            <Download className="w-4 h-4" />
            Export Excel (.xlsx)
          </button>
        </div>
      </div>

      <div className="flex flex-wrap items-center justify-between gap-4 mb-5">
        <div className="flex items-center gap-5 border-b border-slate-200 pb-2">
          {STATUS_TABS.map((t) => (
            <button
              key={t.label}
              type="button"
              onClick={() => setStatus(t.value)}
              className={`text-sm font-semibold pb-2 -mb-2.5 transition ${
                status === t.value
                  ? 'text-[#1E293B] border-b-2 border-[#1E293B]'
                  : 'text-[#64748B] hover:text-[#1E293B]'
              }`}
            >
              {t.label}
            </button>
          ))}
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <div className="relative w-64">
            <Search className="w-4 h-4 text-[#64748B] absolute left-3.5 top-1/2 -translate-y-1/2" />
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Search name, reg no, college..."
              className="w-full pl-9 pr-4 py-2 rounded-full border border-slate-200 bg-white text-xs font-medium text-[#1E293B] focus:outline-none focus:ring-2 focus:ring-[#3B82F6]"
            />
          </div>
          <select
            value={source}
            onChange={(e) => setSource(e.target.value)}
            className="rounded-full border border-slate-200 bg-white px-4 py-2 text-xs font-semibold text-[#1E293B]"
          >
            <option value="">All Sources</option>
            <option value="WEBSITE">Website</option>
            <option value="GOOGLE_FORM">Google Form</option>
          </select>
        </div>
      </div>

      <div className="space-y-2.5">
        <div className="hidden lg:grid grid-cols-12 px-5 py-2 text-[11px] font-bold uppercase text-[#64748B]">
          <div className="col-span-2">ID</div>
          <div className="col-span-3">Name</div>
          <div className="col-span-2">Payment</div>
          <div className="col-span-2">Events</div>
          <div className="col-span-1">Status</div>
          <div className="col-span-1">Total</div>
          <div className="col-span-1 text-right">Action</div>
        </div>

        {loading ? (
          <div className="bg-white/80 rounded-2xl p-10 text-center text-sm text-[#64748B] border border-white">
            Loading participants...
          </div>
        ) : filtered.length === 0 ? (
          <div className="bg-white/80 rounded-2xl p-10 text-center text-sm text-[#64748B] border border-white">
            No participants found for this event.
          </div>
        ) : (
          filtered.map((r) => {
            const initials = (r.name || '?')
              .split(' ')
              .slice(0, 2)
              .map((w) => w[0]?.toUpperCase() || '')
              .join('');
            return (
              <div
                key={r.id}
                className="bg-white/85 rounded-2xl px-5 py-4 border border-white shadow-sm grid grid-cols-1 lg:grid-cols-12 gap-3 items-center text-sm"
              >
                <div className="lg:col-span-2">
                  <div className="font-bold text-[#1E293B]">{r.registrationCode}</div>
                  <div className="text-xs text-[#64748B]">{r.registerNo}</div>
                </div>

                <div className="lg:col-span-3 flex items-center gap-3 min-w-0">
                  <div className="w-9 h-9 rounded-full bg-[#DCE8F7] text-[#1E293B] font-bold text-xs flex items-center justify-center shrink-0">
                    {initials}
                  </div>
                  <div className="min-w-0">
                    <div className="font-semibold text-[#1E293B] truncate">{r.name}</div>
                    <div className="text-xs text-[#64748B] truncate">
                      {r.college || r.department} · {r.year}
                    </div>
                  </div>
                </div>

                <div className="lg:col-span-2 text-xs">
                  <div className="font-semibold text-[#1E293B]">{r.paymentMode || r.source}</div>
                  {r.utrNumber && <div className="text-[#64748B]">UTR: {r.utrNumber}</div>}
                  {r.paymentScreenshotUrl && (
                    <button
                      type="button"
                      onClick={() => setScreenshotModal(`${BACKEND_ORIGIN}${r.paymentScreenshotUrl}`)}
                      className="mt-0.5 inline-flex items-center gap-1 font-bold text-[#1E293B] underline"
                    >
                      <ImageIcon className="w-3.5 h-3.5" />
                      Screenshot
                    </button>
                  )}
                </div>

                <div className="lg:col-span-2 flex flex-wrap gap-1">
                  {r.eventTitles.map((t) => (
                    <span key={t} className="bg-[#E6EEF6] px-2.5 py-0.5 rounded-full text-xs font-medium text-[#1E293B]">
                      {t}
                    </span>
                  ))}
                </div>

                <div className={`lg:col-span-1 text-xs font-bold ${statusDot(r.paymentStatus)}`}>
                  ● {r.paymentStatus}
                </div>

                <div className="lg:col-span-1 font-bold text-[#1E293B]">₹{r.totalAmount}</div>

                <div className="lg:col-span-1 flex justify-end relative">
                  <button
                    type="button"
                    onClick={() => setOpenMenuId(openMenuId === r.id ? null : r.id)}
                    className="p-2 rounded-xl hover:bg-[#E6EEF6] text-[#64748B] hover:text-[#1E293B]"
                    aria-label="Row actions"
                  >
                    <MoreVertical className="w-4 h-4" />
                  </button>

                  {openMenuId === r.id && (
                    <div className="absolute right-0 top-10 z-40 w-48 bg-white rounded-2xl shadow-soft border border-slate-100 py-1.5 text-xs font-semibold">
                      {(r.paymentStatus === 'PENDING' || r.paymentStatus === 'REJECTED') && (
                        <>
                          <button
                            onClick={() => handleApprove(r.id)}
                            className="w-full px-4 py-2 text-left flex items-center gap-2 text-emerald-700 hover:bg-emerald-50"
                          >
                            <Check className="w-3.5 h-3.5" /> Approve Payment
                          </button>
                          <button
                            onClick={() => handleMarkCash(r.id)}
                            className="w-full px-4 py-2 text-left flex items-center gap-2 text-amber-700 hover:bg-amber-50"
                          >
                            <Banknote className="w-3.5 h-3.5" /> Mark Cash Paid
                          </button>
                          <button
                            onClick={() => handleReject(r.id)}
                            className="w-full px-4 py-2 text-left flex items-center gap-2 text-red-600 hover:bg-red-50"
                          >
                            <XCircle className="w-3.5 h-3.5" /> Reject Payment
                          </button>
                        </>
                      )}
                      <button
                        onClick={() => handleResendEmail(r.id)}
                        className="w-full px-4 py-2 text-left flex items-center gap-2 text-[#1E293B] hover:bg-slate-50"
                      >
                        <Mail className="w-3.5 h-3.5" /> Resend Email
                      </button>
                      <button
                        onClick={() => { setOpenMenuId(null); setEditing({ ...r }); }}
                        className="w-full px-4 py-2 text-left flex items-center gap-2 text-[#1E293B] hover:bg-slate-50"
                      >
                        <Pencil className="w-3.5 h-3.5" /> Edit Participant
                      </button>
                      <button
                        onClick={() => handleDelete(r.id)}
                        className="w-full px-4 py-2 text-left flex items-center gap-2 text-red-600 hover:bg-red-50"
                      >
                        <Trash2 className="w-3.5 h-3.5" /> Delete
                      </button>
                    </div>
                  )}
                </div>
              </div>
            );
          })
        )}
      </div>

      {/* Edit Modal */}
      {editing && (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
          <form onSubmit={handleSaveEdit} className="bg-white rounded-3xl p-6 w-full max-w-md space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="font-display font-bold text-lg">Edit Participant</h2>
              <button type="button" onClick={() => setEditing(null)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            {['name', 'college', 'department', 'year', 'email', 'phone'].map((field) => (
              <div key={field}>
                <label className="block text-xs font-bold uppercase text-[#777777] mb-1">{field}</label>
                <input
                  required={field !== 'college'}
                  value={editing[field] || ''}
                  onChange={(e) => setEditing({ ...editing, [field]: e.target.value })}
                  className="w-full px-3.5 py-2.5 rounded-xl border border-black/15 text-sm"
                />
              </div>
            ))}
            <button type="submit" className="w-full bg-[#111111] text-white font-semibold py-3 rounded-full">
              Save Changes
            </button>
          </form>
        </div>
      )}

      {/* View Payment Screenshot Modal */}
      {screenshotModal && (
        <div
          onClick={() => setScreenshotModal('')}
          className="fixed inset-0 z-50 bg-black/70 flex items-center justify-center p-4"
        >
          <div onClick={(e) => e.stopPropagation()} className="bg-white rounded-3xl p-4 max-w-lg w-full space-y-3">
            <div className="flex items-center justify-between px-2">
              <h2 className="font-display font-bold text-base">Student Payment Screenshot</h2>
              <button type="button" onClick={() => setScreenshotModal('')}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <img
              src={screenshotModal}
              alt="Student Payment Screenshot"
              className="w-full max-h-[70vh] object-contain rounded-2xl bg-neutral-50"
            />
          </div>
        </div>
      )}
    </AdminLayout>
  );
}
