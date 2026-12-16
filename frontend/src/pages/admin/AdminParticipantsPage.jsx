import { useEffect, useState } from 'react';
import {
  Check, Download, Mail, Pencil, Trash2, X, Banknote, XCircle,
  QrCode, Image as ImageIcon, MoreVertical, RefreshCw
} from 'lucide-react';
import { api, BACKEND_ORIGIN } from '../../api/client';
import AdminLayout from '../../components/admin/AdminLayout';
import ProtectedScreenshotModal from '../../components/common/ProtectedScreenshotModal';

const STATUS_TABS = [
  { label: 'All', value: '' },
  { label: 'Paid', value: 'PAID' },
  { label: 'Free', value: 'FREE' },
  { label: 'Pending', value: 'PENDING' },
  { label: 'Rejected', value: 'REJECTED' }
];

export default function AdminParticipantsPage() {
  const [rows, setRows] = useState([]);
  const [events, setEvents] = useState([]);
  const [query, setQuery] = useState('');
  const [eventId, setEventId] = useState('');
  const [source, setSource] = useState('');
  const [status, setStatus] = useState('');
  const [editing, setEditing] = useState(null);
  const [toast, setToast] = useState('');
  const [qrModal, setQrModal] = useState(false);
  const [currentQr, setCurrentQr] = useState('');
  const [upiId, setUpiId] = useState('');
  const [upiName, setUpiName] = useState('BOOTFETE MCA BHC');
  const [qrFile, setQrFile] = useState(null);
  const [screenshotModal, setScreenshotModal] = useState('');
  const [openMenuId, setOpenMenuId] = useState(null);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [totalElements, setTotalElements] = useState(0);

  const notify = (msg) => {
    setToast(msg);
    setTimeout(() => setToast(''), 3500);
  };

  const loadData = async (targetPage = page) => {
    const params = { page: targetPage, size: 25 };
    if (query) params.query = query;
    if (eventId) params.eventId = eventId;
    if (source) params.source = source;
    if (status) params.status = status;

    try {
      const [regRes, evRes, qrRes] = await Promise.all([
        api.get('/admin/registrations/paged', { params }),
        api.get('/admin/events'),
        api.get('/admin/payment-qr')
      ]);
      setRows(regRes.data?.content || []);
      setTotalPages(Math.max(1, regRes.data?.totalPages || 1));
      setTotalElements(regRes.data?.totalElements || 0);
      setEvents(evRes.data);
      setCurrentQr(qrRes.data.qrImageUrl || '');
      if (qrRes.data.upiId) setUpiId(qrRes.data.upiId);
      if (qrRes.data.upiName) setUpiName(qrRes.data.upiName);
    } catch (err) {
      notify(err.response?.data?.error || 'Failed to load participants.');
    }
  };

  useEffect(() => {
    loadData(page);
  }, [eventId, source, status, page]);

  const handleSearch = (e) => {
    e.preventDefault();
    if (page !== 0) {
      setPage(0);
    } else {
      loadData(0);
    }
  };

  const handleDelete = async (id) => {
    setOpenMenuId(null);
    if (!window.confirm('Delete this registration?')) return;
    try {
      await api.delete(`/admin/registrations/${id}`);
      notify('Registration deleted.');
      loadData();
    } catch (err) {
      notify(err.response?.data?.error || 'Failed to delete registration.');
    }
  };

  const handleResendEmail = async (id) => {
    setOpenMenuId(null);
    try {
      const { data } = await api.post(`/admin/registrations/${id}/resend-email`);
      notify(data.message);
    } catch (err) {
      notify(err.response?.data?.error || 'Failed to resend email.');
    }
  };

  const handleApprove = async (id) => {
    setOpenMenuId(null);
    try {
      await api.patch(`/admin/registrations/${id}/approve`);
      notify('Payment approved and confirmation email queued.');
      loadData();
    } catch (err) {
      notify(err.response?.data?.error || 'Failed to approve payment.');
    }
  };

  const handleReject = async (id) => {
    setOpenMenuId(null);
    const reason = window.prompt('Rejection reason (optional):', 'Invalid or unmatched UTR');
    if (reason === null) return;
    try {
      await api.patch(`/admin/registrations/${id}/reject`, { reason });
      notify('Payment rejected.');
      loadData();
    } catch (err) {
      notify(err.response?.data?.error || 'Failed to reject payment.');
    }
  };

  const handleMarkCash = async (id) => {
    setOpenMenuId(null);
    if (!window.confirm('Mark this registration as paid by CASH?')) return;
    try {
      await api.patch(`/admin/registrations/${id}/mark-cash`);
      notify('Marked as CASH paid and confirmation email queued.');
      loadData();
    } catch (err) {
      notify(err.response?.data?.error || 'Failed to mark cash paid.');
    }
  };

  const handleSaveEdit = async (e) => {
    e.preventDefault();
    try {
      await api.put(`/admin/registrations/${editing.id}`, {
        name: editing.name,
        college: editing.college || '',
        department: editing.department,
        year: editing.year,
        email: editing.email,
        phone: editing.phone
      });
      setEditing(null);
      notify('Participant updated.');
      loadData();
    } catch (err) {
      notify(err.response?.data?.error || 'Failed to update participant.');
    }
  };

  const handleUploadQr = async (e) => {
    e.preventDefault();
    if (!qrFile) return;
    try {
      const formData = new FormData();
      formData.append('file', qrFile);
      const { data } = await api.post('/admin/payment-qr', formData, {
        headers: { 'Content-Type': 'multipart/form-data' }
      });
      setCurrentQr(data.qrImageUrl);
      setQrFile(null);
      setQrModal(false);
      notify('UPI QR code uploaded successfully.');
    } catch (err) {
      notify(err.response?.data?.error || 'Failed to upload QR code.');
    }
  };

  const handleSaveUpiSettings = async () => {
    try {
      const { data } = await api.put('/admin/payment-settings', { upiId, upiName });
      setUpiId(data.upiId || upiId);
      setUpiName(data.upiName || upiName);
      setToast(`UPI ID updated to ${data.upiId || upiId}.`);
      setTimeout(() => setToast(''), 3000);
    } catch (err) {
      setToast(err.response?.data?.error || 'Failed to save UPI ID.');
      setTimeout(() => setToast(''), 3000);
    }
  };

  const handleRemoveQr = async () => {
    try {
      await api.delete('/admin/payment-qr');
      setCurrentQr('');
      setQrFile(null);
      setToast(`Custom QR removed. Using auto-generated QR for ${upiId}.`);
      setTimeout(() => setToast(''), 3000);
    } catch (err) {
      setToast(err.response?.data?.error || 'Failed to remove QR code.');
      setTimeout(() => setToast(''), 3000);
    }
  };

  const handleSyncGoogleSheet = async () => {
    try {
      const { data } = await api.post('/admin/sync-google-sheet');
      setToast(`Synced Google Sheet: ${data.imported} imported, ${data.skipped} skipped.`);
      setTimeout(() => setToast(''), 4000);
      loadData();
    } catch (err) {
      setToast(err.response?.data?.error || 'Failed to sync Google Sheet.');
      setTimeout(() => setToast(''), 4000);
    }
  };

  const handleExportExcel = async () => {
    const params = {};
    if (query) params.query = query;
    if (eventId) params.eventId = eventId;
    if (source) params.source = source;
    if (status) params.status = status;

    const res = await api.get('/admin/registrations/export', {
      params,
      responseType: 'blob'
    });
    const url = window.URL.createObjectURL(new Blob([res.data]));
    const link = document.createElement('a');
    link.href = url;
    link.setAttribute('download', 'bootfeet-registrations.xlsx');
    document.body.appendChild(link);
    link.click();
    link.remove();
  };

  const statusDot = (st) => {
    if (st === 'PAID' || st === 'FREE') return 'text-emerald-700';
    if (st === 'PENDING') return 'text-amber-700';
    return 'text-red-700';
  };

  return (
    <AdminLayout searchValue={query} onSearchChange={setQuery} onSearchSubmit={handleSearch}>
      {/* Page Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mb-6">
        <h1 className="font-display font-extrabold text-2xl sm:text-3xl text-[#1E293B]">Participants</h1>
        <div className="flex flex-wrap gap-3">
          <button
            onClick={handleSyncGoogleSheet}
            className="inline-flex items-center gap-2 bg-white/90 border border-white text-[#1E293B] text-xs sm:text-sm font-semibold px-4 py-2.5 rounded-full hover:bg-white transition-colors shadow-sm"
          >
            <RefreshCw className="w-4 h-4" />
            Sync Google Form
          </button>
          <button
            onClick={() => setQrModal(true)}
            className="inline-flex items-center gap-2 bg-white/90 border border-white text-[#1E293B] text-xs sm:text-sm font-semibold px-4 py-2.5 rounded-full hover:bg-white transition-colors shadow-sm"
          >
            <QrCode className="w-4 h-4" />
            Upload UPI QR
          </button>
          <button
            onClick={handleExportExcel}
            className="inline-flex items-center gap-2 bg-[#1E293B] text-white text-xs sm:text-sm font-semibold px-5 py-2.5 rounded-full hover:bg-slate-800 shadow-sm"
          >
            <Download className="w-4 h-4" />
            Export Excel (.xlsx)
          </button>
        </div>
      </div>

      {toast && (
        <div className="mb-4 bg-[#DCE8F7] border border-white text-[#1E293B] px-4 py-3 rounded-2xl text-sm font-semibold">
          {toast}
        </div>
      )}

      {/* Underline Status Tabs + Filter Selects */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 border-b border-[#1E293B]/10 pb-3 mb-6">
        <div className="flex items-center gap-6 overflow-x-auto">
          {STATUS_TABS.map((tab) => {
            const active = status === tab.value;
            return (
              <button
                key={tab.label}
                type="button"
                onClick={() => setStatus(tab.value)}
                className={`pb-2 text-sm font-semibold whitespace-nowrap border-b-2 transition-colors ${
                  active
                    ? 'border-[#1E293B] text-[#1E293B]'
                    : 'border-transparent text-[#64748B] hover:text-[#1E293B]'
                }`}
              >
                {tab.label}
              </button>
            );
          })}
        </div>

        <div className="flex flex-wrap gap-2">
          <select
            value={eventId}
            onChange={(e) => setEventId(e.target.value)}
            className="px-3.5 py-2 rounded-full border border-white text-xs font-medium bg-white/90 text-[#1E293B] shadow-sm"
          >
            <option value="">All Events</option>
            {events.map((ev) => (
              <option key={ev.id} value={ev.id}>{ev.title}</option>
            ))}
          </select>
          <select
            value={source}
            onChange={(e) => setSource(e.target.value)}
            className="px-3.5 py-2 rounded-full border border-white text-xs font-medium bg-white/90 text-[#1E293B] shadow-sm"
          >
            <option value="">All Sources</option>
            <option value="WEBSITE">Website</option>
            <option value="GOOGLE_FORM">Google Form</option>
          </select>
        </div>
      </div>

      {/* Column Labels */}
      <div className="hidden lg:grid grid-cols-12 gap-4 px-5 pb-2 text-xs font-bold uppercase tracking-wider text-[#64748B]">
        <div className="col-span-2">ID</div>
        <div className="col-span-3">Name</div>
        <div className="col-span-2">Payment</div>
        <div className="col-span-2">Events</div>
        <div className="col-span-1">Status</div>
        <div className="col-span-1">Total</div>
        <div className="col-span-1 text-right">Action</div>
      </div>

      {/* Floating Frosted Row Cards */}
      <div className="space-y-3">
        {rows.map((r) => {
          const initials = (r.name || 'S').split(' ').map((w) => w[0]).join('').slice(0, 2).toUpperCase();
          return (
            <div
              key={r.id}
              className="relative bg-white/85 rounded-2xl px-5 py-4 border border-white shadow-sm hover:bg-white transition-all grid grid-cols-1 lg:grid-cols-12 gap-3 lg:gap-4 items-center text-sm"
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
                    onClick={() => setScreenshotModal(r.paymentScreenshotUrl)}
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
        })}

        {rows.length === 0 && (
          <div className="bg-white/80 rounded-2xl p-10 text-center text-sm text-[#64748B] border border-white">
            No participants found.
          </div>
        )}
      </div>

      {totalPages > 1 && (
        <div className="mt-6 flex items-center justify-between text-xs font-semibold text-[#64748B]">
          <span>
            Showing page {page + 1} of {totalPages} ({totalElements} total)
          </span>
          <div className="flex items-center gap-2">
            <button
              type="button"
              disabled={page === 0}
              onClick={() => setPage((p) => Math.max(0, p - 1))}
              className="px-4 py-2 rounded-full bg-white border border-slate-200 text-[#1E293B] disabled:opacity-40"
            >
              Previous
            </button>
            <button
              type="button"
              disabled={page + 1 >= totalPages}
              onClick={() => setPage((p) => p + 1)}
              className="px-4 py-2 rounded-full bg-white border border-slate-200 text-[#1E293B] disabled:opacity-40"
            >
              Next
            </button>
          </div>
        </div>
      )}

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

      {/* Upload UPI QR Modal */}
      {qrModal && (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
          <form onSubmit={handleUploadQr} className="bg-white rounded-3xl p-6 w-full max-w-md space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="font-display font-bold text-lg">UPI Payment &amp; QR Code</h2>
              <button type="button" onClick={() => setQrModal(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>

            <div className="text-center">
              <div className="text-xs text-[#777777] mb-2">
                {currentQr ? 'Current Uploaded QR' : `Auto-Generated QR (${upiId})`}
              </div>
              <img
                src={
                  currentQr
                    ? `${BACKEND_ORIGIN}${currentQr}?t=${Date.now()}`
                    : `https://api.qrserver.com/v1/create-qr-code/?size=180x180&data=${encodeURIComponent(
                        `upi://pay?pa=${upiId}&pn=${upiName}&cu=INR`
                      )}`
                }
                alt="Active UPI QR"
                className="w-40 h-40 mx-auto object-contain rounded-2xl border border-black/10 p-2"
              />
            </div>

            <div className="space-y-2 border-t border-slate-100 pt-3">
              <div className="text-xs font-bold uppercase text-[#64748B]">UPI ID Settings</div>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                <input
                  type="text"
                  value={upiId}
                  onChange={(e) => setUpiId(e.target.value)}
                  placeholder="name@okhdfcbank"
                  className="rounded-xl border border-slate-200 px-3 py-2 text-sm"
                />
                <input
                  type="text"
                  value={upiName}
                  onChange={(e) => setUpiName(e.target.value)}
                  placeholder="Payee Name"
                  className="rounded-xl border border-slate-200 px-3 py-2 text-sm"
                />
              </div>
              <button
                type="button"
                onClick={handleSaveUpiSettings}
                className="w-full bg-[#3B82F6] text-white text-xs font-bold py-2.5 rounded-full hover:bg-blue-600 transition"
              >
                Save UPI ID
              </button>
            </div>

            <div className="space-y-2 border-t border-slate-100 pt-3">
              <div className="text-xs font-bold uppercase text-[#64748B]">Custom QR Image (Optional)</div>
              <input
                type="file"
                required
                accept="image/png,image/jpeg,image/webp"
                onChange={(e) => setQrFile(e.target.files?.[0] || null)}
                className="w-full text-sm"
              />
              <div className="flex gap-2">
                <button type="submit" className="flex-1 bg-[#111111] text-white font-semibold py-2.5 rounded-full text-sm">
                  Save QR Code
                </button>
                <button
                  type="button"
                  onClick={handleRemoveQr}
                  className="inline-flex items-center justify-center gap-1.5 bg-red-600 text-white font-semibold px-4 py-2.5 rounded-full text-sm hover:bg-red-700 transition"
                >
                  <Trash2 className="w-4 h-4" />
                  Remove QR
                </button>
              </div>
            </div>
          </form>
        </div>
      )}

      <ProtectedScreenshotModal screenshotPath={screenshotModal} onClose={() => setScreenshotModal('')} />
    </AdminLayout>
  );
}
