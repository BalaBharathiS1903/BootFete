import { useEffect, useState } from 'react';
import { Check, Mail, MessageSquare, X, XCircle } from 'lucide-react';
import { api } from '../../api/client';
import AdminLayout from '../../components/admin/AdminLayout';

export default function AdminVerificationsPage() {
  const [items, setItems] = useState([]);
  const [events, setEvents] = useState([]);
  const [eventId, setEventId] = useState('');
  const [adminStatus, setAdminStatus] = useState('');
  const [toast, setToast] = useState('');
  const [msgModal, setMsgModal] = useState(null);
  const [messages, setMessages] = useState([]);
  const [newMsg, setNewMsg] = useState('');

  const showToast = (msg) => {
    setToast(msg);
    setTimeout(() => setToast(''), 6000);
  };

  const loadData = async () => {
    const params = {};
    if (eventId) params.eventId = eventId;
    if (adminStatus) params.adminStatus = adminStatus;

    const [evRes, verRes] = await Promise.all([
      api.get('/admin/events'),
      api.get('/admin/verifications', { params })
    ]);
    setEvents(evRes.data || []);
    setItems(verRes.data || []);
  };

  useEffect(() => {
    loadData();
  }, [eventId, adminStatus]);

  const handleApprove = async (id) => {
    try {
      const { data } = await api.patch(`/admin/verifications/${id}/approve`, { notes: 'Approved by Admin' });
      if (data.newlyProvisioned) {
        const mailNote = data.emailSent
          ? 'Credentials emailed to student!'
          : `Email not sent (${data.emailError || 'configure MAIL_PASSWORD'})`;
        showToast(`Approved! Portal ID: ${data.portalUsername} (${mailNote})`);
      } else {
        showToast(`Approved! Portal ID: ${data.portalUsername} (already provisioned).`);
      }
      loadData();
    } catch (err) {
      showToast(err.response?.data?.error || 'Failed to approve student.');
    }
  };

  const handleResendCredentials = async (id) => {
    try {
      const { data } = await api.post(`/admin/verifications/${id}/resend-credentials`);
      if (data.emailSent) {
        showToast(`New one-time credentials emailed to ${data.email} (Portal ID: ${data.portalUsername}).`);
      } else {
        showToast(`Credentials rotated for ${data.portalUsername} — Email error: ${data.emailError || 'SMTP not configured'}`);
      }
      loadData();
    } catch (err) {
      showToast(err.response?.data?.error || 'Failed to resend credentials.');
    }
  };

  const handleReject = async (id) => {
    const reason = window.prompt('Enter rejection reason:');
    if (!reason) return;
    try {
      await api.patch(`/admin/verifications/${id}/reject`, { notes: reason });
      showToast('Verification rejected.');
      loadData();
    } catch (err) {
      showToast(err.response?.data?.error || 'Failed to reject verification.');
    }
  };

  const openMessages = async (item) => {
    setMsgModal(item);
    const { data } = await api.get(`/admin/verifications/${item.id}/messages`);
    setMessages(data || []);
  };

  const sendMessage = async (e) => {
    e.preventDefault();
    if (!newMsg.trim() || !msgModal) return;
    await api.post(`/admin/verifications/${msgModal.id}/messages`, { message: newMsg });
    setNewMsg('');
    const { data } = await api.get(`/admin/verifications/${msgModal.id}/messages`);
    setMessages(data || []);
  };

  return (
    <AdminLayout>
      <div className="flex flex-wrap items-center justify-between gap-4 mb-6">
        <div>
          <h1 className="font-display font-extrabold text-3xl text-[#1E293B]">Final Student Approvals</h1>
          <p className="text-sm text-[#64748B] mt-1">
            Approve verified students to generate Student Portal credentials and unlock event tests
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <select
            value={eventId}
            onChange={(e) => setEventId(e.target.value)}
            className="rounded-full border border-slate-200 bg-white px-4 py-2 text-xs font-semibold"
          >
            <option value="">All Events</option>
            {events.map((ev) => (
              <option key={ev.id} value={ev.id}>{ev.title}</option>
            ))}
          </select>
          <select
            value={adminStatus}
            onChange={(e) => setAdminStatus(e.target.value)}
            className="rounded-full border border-slate-200 bg-white px-4 py-2 text-xs font-semibold"
          >
            <option value="">All Statuses</option>
            <option value="PENDING">Pending</option>
            <option value="APPROVED">Approved</option>
            <option value="REJECTED">Rejected</option>
          </select>
        </div>
      </div>

      {toast && (
        <div className="mb-4 bg-[#1E293B] text-white text-sm font-semibold px-4 py-3 rounded-2xl">
          {toast}
        </div>
      )}

      <div className="space-y-3">
        {items.map((v) => (
          <div key={v.id} className="bg-white/85 rounded-2xl p-5 border border-white shadow-sm flex flex-col lg:flex-row lg:items-center justify-between gap-4">
            <div>
              <div className="flex flex-wrap items-center gap-2">
                <span className="font-bold text-[#1E293B]">{v.studentName}</span>
                <span className="text-xs font-mono text-[#64748B]">({v.registerNo})</span>
                <span className="text-xs font-bold bg-[#DCE8F7] text-[#1E293B] px-2.5 py-0.5 rounded-full">
                  {v.eventTitle}
                </span>
                <span className="text-xs font-bold bg-slate-100 text-[#1E293B] px-2.5 py-0.5 rounded-full">
                  Pay: {v.paymentStatus}
                </span>
              </div>
              <div className="text-xs text-[#64748B] mt-1">
                {v.college || 'Bishop Heber College'} · {v.department} · {v.year} · {v.email}
              </div>
              <div className="flex flex-wrap items-center gap-3 mt-2 text-xs font-bold">
                <span className="text-[#3B82F6]">Team Lead: {v.teamLeadStatus}</span>
                <span className={v.adminStatus === 'APPROVED' ? 'text-emerald-700' : v.adminStatus === 'REJECTED' ? 'text-red-600' : 'text-amber-700'}>
                  Admin: {v.adminStatus}
                </span>
                {v.portalUsername && (
                  <span className="text-[#1E293B] bg-emerald-50 px-2.5 py-0.5 rounded-full">
                    Portal ID: {v.portalUsername}
                  </span>
                )}
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2 shrink-0">
              {v.adminStatus !== 'APPROVED' ? (
                <button
                  type="button"
                  onClick={() => handleApprove(v.id)}
                  className="inline-flex items-center gap-1.5 bg-emerald-600 text-white text-xs font-bold px-4 py-2 rounded-full hover:bg-emerald-700"
                >
                  <Check className="w-3.5 h-3.5" /> Final Approve &amp; Issue ID
                </button>
              ) : (
                <button
                  type="button"
                  onClick={() => handleResendCredentials(v.id)}
                  className="inline-flex items-center gap-1.5 bg-[#3B82F6] text-white text-xs font-bold px-4 py-2 rounded-full hover:bg-blue-600"
                >
                  <Mail className="w-3.5 h-3.5" /> Resend Credentials
                </button>
              )}
              {v.adminStatus !== 'REJECTED' && (
                <button
                  type="button"
                  onClick={() => handleReject(v.id)}
                  className="inline-flex items-center gap-1.5 bg-red-50 text-red-700 border border-red-200 text-xs font-bold px-3.5 py-2 rounded-full hover:bg-red-100"
                >
                  <XCircle className="w-3.5 h-3.5" /> Reject
                </button>
              )}
              <button
                type="button"
                onClick={() => openMessages(v)}
                className="inline-flex items-center gap-1.5 bg-white border border-slate-200 text-[#1E293B] text-xs font-bold px-3.5 py-2 rounded-full hover:bg-slate-50"
              >
                <MessageSquare className="w-3.5 h-3.5" /> Messages
              </button>
            </div>
          </div>
        ))}
      </div>

      {msgModal && (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl p-6 w-full max-w-md space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="font-display font-bold text-lg">Messages — {msgModal.studentName}</h2>
              <button type="button" onClick={() => setMsgModal(null)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="max-h-60 overflow-y-auto space-y-2">
              {messages.length === 0 ? (
                <div className="text-xs text-[#64748B]">No messages yet.</div>
              ) : (
                messages.map((m) => (
                  <div key={m.id} className="p-3 rounded-2xl bg-slate-50 text-xs">
                    <div className="font-bold text-[#1E293B]">
                      {m.senderUsername} ({m.senderRole})
                    </div>
                    <div className="text-[#475569] mt-0.5">{m.message}</div>
                  </div>
                ))
              )}
            </div>
            <form onSubmit={sendMessage} className="flex gap-2">
              <input
                value={newMsg}
                onChange={(e) => setNewMsg(e.target.value)}
                placeholder="Write a message to Team Lead..."
                className="flex-1 px-3.5 py-2 rounded-full border border-slate-200 text-xs"
              />
              <button type="submit" className="bg-[#1E293B] text-white text-xs font-bold px-4 py-2 rounded-full">
                Send
              </button>
            </form>
          </div>
        </div>
      )}
    </AdminLayout>
  );
}
