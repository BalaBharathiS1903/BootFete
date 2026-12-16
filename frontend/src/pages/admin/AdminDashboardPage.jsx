import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ChevronRight, Mail, QrCode, Save, Send, Trash2, Upload } from 'lucide-react';
import { api, BACKEND_ORIGIN } from '../../api/client';
import AdminLayout from '../../components/admin/AdminLayout';

export default function AdminDashboardPage() {
  const [stats, setStats] = useState(null);
  const [statsError, setStatsError] = useState('');
  const [analytics, setAnalytics] = useState(null);
  const [qrUrl, setQrUrl] = useState('');
  const [upiId, setUpiId] = useState('');
  const [upiName, setUpiName] = useState('BOOTFETE MCA BHC');
  const [qrMsg, setQrMsg] = useState('');
  const [qrBusy, setQrBusy] = useState(false);
  const [mailStatus, setMailStatus] = useState({ configured: false, senderEmail: '' });
  const [mailAudience, setMailAudience] = useState('ALL_STUDENTS');
  const [mailSubject, setMailSubject] = useState('');
  const [mailBody, setMailBody] = useState('');
  const [mailMsg, setMailMsg] = useState('');
  const [mailBusy, setMailBusy] = useState(false);

  useEffect(() => {
    api
      .get('/admin/dashboard')
      .then((res) => setStats(res.data))
      .catch((err) => setStatsError(err.response?.data?.error || 'Unable to load dashboard metrics. Please sign in again.'));
    api.get('/admin/analytics').then((res) => setAnalytics(res.data)).catch(() => {});
    api.get('/admin/email/status').then((res) => setMailStatus(res.data)).catch(() => {});
    api
      .get('/admin/payment-qr')
      .then((res) => {
        setQrUrl(res.data?.qrImageUrl || '');
        if (res.data?.upiId) setUpiId(res.data.upiId);
        if (res.data?.upiName) setUpiName(res.data.upiName);
      })
      .catch(() => {});
  }, []);

  const handleSaveUpi = async (e) => {
    e.preventDefault();
    setQrBusy(true);
    setQrMsg('');
    try {
      const res = await api.put('/admin/payment-settings', { upiId, upiName });
      setUpiId(res.data?.upiId || upiId);
      setUpiName(res.data?.upiName || upiName);
      setQrMsg('UPI ID updated. Students will see the QR generated for this UPI ID.');
    } catch (err) {
      setQrMsg(err.response?.data?.error || 'Failed to save UPI ID.');
    } finally {
      setQrBusy(false);
    }
  };

  const handleQrUpload = async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setQrBusy(true);
    setQrMsg('');
    try {
      const formData = new FormData();
      formData.append('file', file);
      const res = await api.post('/admin/payment-qr', formData);
      setQrUrl(res.data?.qrImageUrl || '');
      setQrMsg('New UPI QR code uploaded.');
    } catch (err) {
      setQrMsg(err.response?.data?.error || 'Failed to upload QR code.');
    } finally {
      setQrBusy(false);
      e.target.value = '';
    }
  };

  const handleQrReset = async () => {
    setQrBusy(true);
    setQrMsg('');
    try {
      await api.delete('/admin/payment-qr');
      setQrUrl('');
      setQrMsg(`Custom QR removed. Students now see the auto-generated UPI QR for ${upiId}.`);
    } catch (err) {
      setQrMsg(err.response?.data?.error || 'Failed to remove QR code.');
    } finally {
      setQrBusy(false);
    }
  };

  const handleBroadcastMail = async (e) => {
    e.preventDefault();
    setMailBusy(true);
    setMailMsg('');
    try {
      const { data } = await api.post('/admin/email/broadcast', {
        audience: mailAudience,
        subject: mailSubject,
        message: mailBody
      });
      setMailMsg(`Sent ${data.sent} of ${data.totalRecipients} email(s).${data.failed ? ` Failed: ${data.failed}` : ''}`);
      setMailSubject('');
      setMailBody('');
    } catch (err) {
      setMailMsg(err.response?.data?.error || 'Failed to send broadcast email.');
    } finally {
      setMailBusy(false);
    }
  };

  const previewUri = upiId ? `upi://pay?pa=${encodeURIComponent(upiId)}&pn=${encodeURIComponent(upiName)}&cu=INR` : '';
  const previewSrc = qrUrl
    ? `${BACKEND_ORIGIN}${qrUrl}?t=${Date.now()}`
    : previewUri
    ? `https://api.qrserver.com/v1/create-qr-code/?size=180x180&data=${encodeURIComponent(previewUri)}`
    : '';

  return (
    <AdminLayout>
      <h1 className="font-display font-extrabold text-3xl text-[#1E293B] mb-6">Dashboard</h1>

      <div className="mb-8 bg-white/85 rounded-3xl p-6 border border-white shadow-sm">
        <div className="flex flex-col lg:flex-row lg:items-start justify-between gap-6">
          <div className="flex-1 space-y-4">
            <div>
              <h2 className="font-display font-bold text-xl text-[#1E293B] flex items-center gap-2">
                <QrCode className="w-5 h-5" />
                UPI Payment &amp; QR Settings
              </h2>
              <p className="text-sm text-[#64748B] mt-1">
                {qrUrl
                  ? 'Students currently see your uploaded custom QR image.'
                  : upiId
                  ? `Using auto-generated dynamic UPI QR for ${upiId}.`
                  : 'Set a UPI ID or upload a custom QR image.'}
              </p>
            </div>

            <form onSubmit={handleSaveUpi} className="grid sm:grid-cols-3 gap-3 items-end">
              <div>
                <label className="block text-[11px] font-bold uppercase text-[#64748B] mb-1">UPI ID</label>
                <input
                  type="text"
                  required
                  value={upiId}
                  onChange={(e) => setUpiId(e.target.value)}
                  placeholder="name@okhdfcbank"
                  className="w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-sm text-[#1E293B] focus:outline-none focus:ring-2 focus:ring-[#3B82F6]"
                />
              </div>
              <div>
                <label className="block text-[11px] font-bold uppercase text-[#64748B] mb-1">Payee Name</label>
                <input
                  type="text"
                  value={upiName}
                  onChange={(e) => setUpiName(e.target.value)}
                  placeholder="BOOTFETE MCA BHC"
                  className="w-full rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-sm text-[#1E293B] focus:outline-none focus:ring-2 focus:ring-[#3B82F6]"
                />
              </div>
              <button
                type="submit"
                disabled={qrBusy}
                className="inline-flex items-center justify-center gap-2 bg-[#3B82F6] text-white text-xs font-bold px-4 py-2.5 rounded-xl hover:bg-blue-600 transition disabled:opacity-50"
              >
                <Save className="w-4 h-4" />
                Save UPI ID
              </button>
            </form>

            <div className="flex flex-wrap items-center gap-3 pt-1">
              <label className="inline-flex items-center gap-2 bg-[#1E293B] text-white text-xs font-bold px-4 py-2.5 rounded-full cursor-pointer hover:bg-slate-800 transition">
                <Upload className="w-4 h-4" />
                {qrBusy ? 'Working...' : 'Upload New QR'}
                <input type="file" accept="image/png,image/jpeg,image/webp" onChange={handleQrUpload} disabled={qrBusy} className="hidden" />
              </label>
              <button
                type="button"
                onClick={handleQrReset}
                disabled={qrBusy}
                className="inline-flex items-center gap-2 bg-red-600 text-white text-xs font-bold px-4 py-2.5 rounded-full hover:bg-red-700 transition disabled:opacity-50"
              >
                <Trash2 className="w-4 h-4" />
                Remove QR
              </button>
            </div>

            {qrMsg && <div className="text-xs font-semibold text-[#1E293B]">{qrMsg}</div>}
          </div>

          <div className="shrink-0 flex flex-col items-center bg-white rounded-2xl border border-slate-200 p-3">
            {previewSrc ? (
              <img
                src={previewSrc}
                alt="Active UPI QR Preview"
                className="w-32 h-32 object-contain rounded-xl"
              />
            ) : (
              <div className="w-32 h-32 rounded-xl bg-slate-50 flex items-center justify-center text-xs text-[#64748B] text-center p-2">
                No UPI ID set
              </div>
            )}
            <span className="mt-2 text-[11px] font-semibold text-[#64748B]">
              {qrUrl ? 'Custom Uploaded QR' : 'Auto-Generated QR'}
            </span>
          </div>
        </div>
      </div>

      {statsError ? (
        <div className="bg-red-50 border border-red-200 text-red-700 text-sm p-4 rounded-2xl">{statsError}</div>
      ) : !stats ? (
        <div className="text-[#64748B]">Loading metrics...</div>
      ) : (
        <>
          <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-5 mb-10">
            <div className="bg-white/85 p-6 rounded-3xl border border-white shadow-sm">
              <div className="text-xs font-bold uppercase text-[#64748B]">Total Registrations</div>
              <div className="font-display font-extrabold text-3xl mt-2 text-[#1E293B]">{stats.totalRegistrations}</div>
            </div>
            <div className="bg-[#DCE8F7]/80 p-6 rounded-3xl border border-white shadow-sm">
              <div className="text-xs font-bold uppercase text-[#1E293B]">Paid / Free</div>
              <div className="font-display font-extrabold text-3xl mt-2 text-[#1E293B]">
                {stats.paidCount} <span className="text-base font-semibold text-[#64748B]">/ {stats.freeCount} free</span>
              </div>
            </div>
            <div className="bg-white/85 p-6 rounded-3xl border border-white shadow-sm">
              <div className="text-xs font-bold uppercase text-amber-700">Pending Payment</div>
              <div className="font-display font-extrabold text-3xl mt-2 text-amber-700">{stats.pendingCount}</div>
            </div>
            <div className="bg-[#1E293B] p-6 rounded-3xl text-white shadow-soft">
              <div className="text-xs font-bold uppercase text-[#DCE8F7]">Total Revenue</div>
              <div className="font-display font-extrabold text-3xl mt-2">₹{stats.totalRevenue}</div>
            </div>
          </div>

          {analytics && (
            <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-5 mb-10">
              <Link to="/admin/verifications" className="bg-white/85 p-5 rounded-3xl border border-white shadow-sm hover:bg-white transition">
                <div className="text-xs font-bold uppercase text-[#64748B]">Approved Portal Students</div>
                <div className="font-display font-extrabold text-2xl mt-1 text-emerald-700">{analytics.approvedStudents}</div>
              </Link>
              <Link to="/admin/verifications" className="bg-white/85 p-5 rounded-3xl border border-white shadow-sm hover:bg-white transition">
                <div className="text-xs font-bold uppercase text-[#64748B]">Pending Approvals</div>
                <div className="font-display font-extrabold text-2xl mt-1 text-amber-700">{analytics.pendingApprovals}</div>
              </Link>
              <Link to="/admin/tests" className="bg-white/85 p-5 rounded-3xl border border-white shadow-sm hover:bg-white transition">
                <div className="text-xs font-bold uppercase text-[#64748B]">Pending Question Banks</div>
                <div className="font-display font-extrabold text-2xl mt-1 text-[#3B82F6]">{analytics.pendingQuestionBanks}</div>
              </Link>
              <Link to="/admin/tests" className="bg-white/85 p-5 rounded-3xl border border-white shadow-sm hover:bg-white transition">
                <div className="text-xs font-bold uppercase text-[#64748B]">Active Tests / Results</div>
                <div className="font-display font-extrabold text-2xl mt-1 text-[#1E293B]">
                  {analytics.activeTests} <span className="text-sm font-semibold text-[#64748B]">/ {analytics.totalResults} results</span>
                </div>
              </Link>
            </div>
          )}

          <div className="bg-white/80 rounded-3xl p-6 border border-white shadow-sm">
            <h2 className="font-display font-bold text-xl text-[#1E293B] mb-4">Registrations Per Event</h2>
            <div className="space-y-3">
              {stats.eventCounts.length === 0 ? (
                <div className="text-sm text-[#64748B]">No registrations yet.</div>
              ) : (
                stats.eventCounts.map((ec) => (
                  <Link
                    key={ec.eventId}
                    to={`/admin/events/${ec.eventId}/participants`}
                    className="flex items-center justify-between p-4 rounded-2xl bg-white border border-slate-100 hover:border-[#3B82F6]/40 hover:bg-[#F8FAFC] transition group"
                  >
                    <span className="font-semibold text-[#1E293B] group-hover:text-[#3B82F6] transition">
                      {ec.eventTitle}
                    </span>
                    <span className="inline-flex items-center gap-2">
                      <span className="bg-[#DCE8F7] text-[#1E293B] text-xs font-bold px-3.5 py-1 rounded-full">
                        {ec.count} participants
                      </span>
                      <ChevronRight className="w-4 h-4 text-[#64748B] group-hover:translate-x-0.5 transition" />
                    </span>
                  </Link>
                ))
              )}
            </div>
          </div>

          <div className="mt-8 bg-white/85 rounded-3xl p-6 border border-white shadow-sm space-y-4">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div>
                <h2 className="font-display font-bold text-xl text-[#1E293B] flex items-center gap-2">
                  <Mail className="w-5 h-5" />
                  Mail All Students
                </h2>
                <p className="text-xs text-[#64748B] mt-1">
                  Sender: <b>{mailStatus.senderEmail || 'Not configured'}</b> ·{' '}
                  {mailStatus.configured ? (
                    <span className="text-emerald-700 font-bold">SMTP Ready</span>
                  ) : (
                    <span className="text-amber-700 font-bold">
                      Set MAIL_PASSWORD (Gmail App Password) on backend to enable sending
                    </span>
                  )}
                </p>
              </div>
              <select
                value={mailAudience}
                onChange={(e) => setMailAudience(e.target.value)}
                className="rounded-full border border-slate-200 bg-white px-4 py-2 text-xs font-semibold text-[#1E293B]"
              >
                <option value="ALL_STUDENTS">All Registered Students</option>
                <option value="PAID_STUDENTS">Paid / Confirmed Students</option>
                <option value="APPROVED_STUDENTS">Approved Portal Students</option>
              </select>
            </div>

            <form onSubmit={handleBroadcastMail} className="space-y-3">
              <input
                required
                value={mailSubject}
                onChange={(e) => setMailSubject(e.target.value)}
                placeholder="Email Subject (e.g. BOOTFETE 2027 Schedule & Reporting Instructions)"
                className="w-full rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-sm text-[#1E293B]"
              />
              <textarea
                required
                rows={3}
                value={mailBody}
                onChange={(e) => setMailBody(e.target.value)}
                placeholder="Write your announcement or instructions for students..."
                className="w-full rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-sm text-[#1E293B]"
              />
              <div className="flex flex-wrap items-center justify-between gap-3">
                <button
                  type="submit"
                  disabled={mailBusy}
                  className="inline-flex items-center gap-2 bg-[#1E293B] text-white text-xs font-bold px-5 py-2.5 rounded-full hover:bg-slate-800 disabled:opacity-50"
                >
                  <Send className="w-4 h-4" />
                  {mailBusy ? 'Sending...' : 'Send Email to Students'}
                </button>
                {mailMsg && <span className="text-xs font-semibold text-[#1E293B]">{mailMsg}</span>}
              </div>
            </form>
          </div>
        </>
      )}
    </AdminLayout>
  );
}
