import { useEffect, useState } from 'react';
import { Check, MessageSquare, Send, X, XCircle } from 'lucide-react';
import { api } from '../../api/client';
import TeamLeadLayout from '../../components/teamlead/TeamLeadLayout';

export default function TeamLeadVerificationsPage() {
  const [items, setItems] = useState([]);
  const [events, setEvents] = useState([]);
  const [eventId, setEventId] = useState('');
  const [toast, setToast] = useState('');
  const [msgModal, setMsgModal] = useState(null);
  const [messages, setMessages] = useState([]);
  const [newMsg, setNewMsg] = useState('');

  const showToast = (msg) => {
    setToast(msg);
    setTimeout(() => setToast(''), 3500);
  };

  const loadData = async () => {
    const [dashRes, verRes] = await Promise.all([
      api.get('/team-lead/dashboard'),
      api.get('/team-lead/verifications', { params: eventId ? { eventId } : {} })
    ]);
    setEvents(dashRes.data?.assignedEvents || []);
    setItems(verRes.data || []);
  };

  useEffect(() => {
    loadData();
  }, [eventId]);

  const handleVerify = async (id) => {
    try {
      await api.patch(`/team-lead/verifications/${id}/verify`, { notes: 'Verified by Team Lead' });
      showToast('Student verified.');
      loadData();
    } catch (err) {
      showToast(err.response?.data?.error || 'Failed to verify student.');
    }
  };

  const handleReject = async (id) => {
    const reason = window.prompt('Enter rejection reason:');
    if (!reason) return;
    try {
      await api.patch(`/team-lead/verifications/${id}/reject`, { notes: reason });
      showToast('Student verification rejected.');
      loadData();
    } catch (err) {
      showToast(err.response?.data?.error || 'Failed to reject student.');
    }
  };

  const handleForward = async (id) => {
    const notes = window.prompt('Optional note to Admin:', 'Ready for final approval');
    if (notes === null) return;
    try {
      await api.patch(`/team-lead/verifications/${id}/forward`, { notes });
      showToast('Forwarded to Admin for final approval.');
      loadData();
    } catch (err) {
      showToast(err.response?.data?.error || 'Failed to forward student.');
    }
  };

  const openMessages = async (item) => {
    setMsgModal(item);
    const { data } = await api.get(`/team-lead/verifications/${item.id}/messages`);
    setMessages(data || []);
  };

  const sendMessage = async (e) => {
    e.preventDefault();
    if (!newMsg.trim() || !msgModal) return;
    await api.post(`/team-lead/verifications/${msgModal.id}/messages`, { message: newMsg });
    setNewMsg('');
    const { data } = await api.get(`/team-lead/verifications/${msgModal.id}/messages`);
    setMessages(data || []);
  };

  return (
    <TeamLeadLayout>
      <div className="flex flex-wrap items-center justify-between gap-4 mb-6">
        <div>
          <h1 className="font-display font-extrabold text-3xl text-[#1E293B]">Student Verifications</h1>
          <p className="text-sm text-[#64748B] mt-1">Verify registered students and forward to Admin</p>
        </div>
        <select
          value={eventId}
          onChange={(e) => setEventId(e.target.value)}
          className="rounded-full border border-slate-200 bg-white px-4 py-2 text-xs font-semibold text-[#1E293B]"
        >
          <option value="">All Assigned Events</option>
          {events.map((ev) => (
            <option key={ev.id} value={ev.id}>{ev.title}</option>
          ))}
        </select>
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
                {v.college || 'Bishop Heber College'} · {v.department} · {v.year} · {v.email} · {v.phone}
              </div>
              <div className="flex flex-wrap items-center gap-3 mt-2 text-xs font-bold">
                <span className="text-[#3B82F6]">Team Lead: {v.teamLeadStatus}</span>
                <span className="text-emerald-700">Admin: {v.adminStatus}</span>
                {v.teamLeadNotes && <span className="text-[#64748B] font-normal">Note: {v.teamLeadNotes}</span>}
              </div>
            </div>

            <div className="flex flex-wrap items-center gap-2 shrink-0">
              <button
                type="button"
                onClick={() => handleVerify(v.id)}
                className="inline-flex items-center gap-1.5 bg-emerald-600 text-white text-xs font-bold px-3.5 py-2 rounded-full hover:bg-emerald-700"
              >
                <Check className="w-3.5 h-3.5" /> Verify
              </button>
              <button
                type="button"
                onClick={() => handleForward(v.id)}
                className="inline-flex items-center gap-1.5 bg-[#3B82F6] text-white text-xs font-bold px-3.5 py-2 rounded-full hover:bg-blue-600"
              >
                <Send className="w-3.5 h-3.5" /> Forward to Admin
              </button>
              <button
                type="button"
                onClick={() => handleReject(v.id)}
                className="inline-flex items-center gap-1.5 bg-red-50 text-red-700 border border-red-200 text-xs font-bold px-3.5 py-2 rounded-full hover:bg-red-100"
              >
                <XCircle className="w-3.5 h-3.5" /> Reject
              </button>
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

        {items.length === 0 && (
          <div className="bg-white/80 rounded-2xl p-10 text-center text-sm text-[#64748B] border border-white">
            No student registrations found for your assigned events.
          </div>
        )}
      </div>

      {msgModal && (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl p-6 w-full max-w-md space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="font-display font-bold text-lg">
                Messages — {msgModal.studentName}
              </h2>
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
                placeholder="Write a message to Admin..."
                className="flex-1 px-3.5 py-2 rounded-full border border-slate-200 text-xs"
              />
              <button type="submit" className="bg-[#1E293B] text-white text-xs font-bold px-4 py-2 rounded-full">
                Send
              </button>
            </form>
          </div>
        </div>
      )}
    </TeamLeadLayout>
  );
}
