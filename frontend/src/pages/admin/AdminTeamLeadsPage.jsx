import { useEffect, useState } from 'react';
import { Plus, Pencil, ShieldCheck, UserCheck, UserX, X } from 'lucide-react';
import { api } from '../../api/client';
import AdminLayout from '../../components/admin/AdminLayout';

const EMPTY_FORM = {
  name: '',
  username: '',
  email: '',
  staffCode: '',
  department: 'MCA',
  phone: '',
  password: '',
  eventIds: []
};

export default function AdminTeamLeadsPage() {
  const [leads, setLeads] = useState([]);
  const [events, setEvents] = useState([]);
  const [modal, setModal] = useState(null);
  const [error, setError] = useState('');
  const [toast, setToast] = useState('');

  const showToast = (msg) => {
    setToast(msg);
    setTimeout(() => setToast(''), 3500);
  };

  const loadData = async () => {
    const [tlRes, evRes] = await Promise.all([
      api.get('/admin/team-leads'),
      api.get('/admin/events')
    ]);
    setLeads(tlRes.data || []);
    setEvents(evRes.data || []);
  };

  useEffect(() => {
    loadData();
  }, []);

  const toggleEvent = (id) => {
    setModal((prev) => {
      const exists = prev.eventIds.includes(id);
      return {
        ...prev,
        eventIds: exists ? prev.eventIds.filter((e) => e !== id) : [...prev.eventIds, id]
      };
    });
  };

  const handleSave = async (e) => {
    e.preventDefault();
    setError('');
    try {
      if (modal.id) {
        await api.put(`/admin/team-leads/${modal.id}`, {
          name: modal.name,
          staffCode: modal.staffCode,
          department: modal.department,
          phone: modal.phone,
          eventIds: modal.eventIds
        });
        showToast('Team Lead updated and events assigned.');
      } else {
        await api.post('/admin/team-leads', modal);
        showToast('Team Lead created (must change password on first login).');
      }
      setModal(null);
      loadData();
    } catch (err) {
      setError(err.response?.data?.error || 'Failed to save Team Lead.');
    }
  };

  const handleToggleActive = async (id) => {
    setError('');
    try {
      await api.patch(`/admin/team-leads/${id}/toggle-active`);
      showToast('Team Lead status updated.');
      loadData();
    } catch (err) {
      setError(err.response?.data?.error || 'Failed to update Team Lead status.');
    }
  };

  return (
    <AdminLayout>
      <div className="flex flex-wrap items-center justify-between gap-4 mb-6">
        <div>
          <h1 className="font-display font-extrabold text-3xl text-[#1E293B]">Team Leads</h1>
          <p className="text-sm text-[#64748B] mt-1">
            Assign staff coordinators to their respective BOOTFETE events
          </p>
        </div>
        <button
          onClick={() => { setError(''); setModal({ ...EMPTY_FORM }); }}
          className="inline-flex items-center gap-2 bg-[#1E293B] text-white text-sm font-semibold px-5 py-2.5 rounded-full hover:bg-slate-800 shadow-sm"
        >
          <Plus className="w-4 h-4" />
          Add Team Lead
        </button>
      </div>

      {toast && (
        <div className="mb-4 bg-[#1E293B] text-white text-sm font-semibold px-4 py-3 rounded-2xl">
          {toast}
        </div>
      )}

      <div className="grid md:grid-cols-2 gap-5">
        {leads.map((tl) => (
          <div key={tl.id} className="bg-white/85 rounded-3xl p-6 border border-white shadow-sm flex flex-col justify-between">
            <div>
              <div className="flex items-start justify-between gap-3">
                <div>
                  <div className="flex items-center gap-2">
                    <h2 className="font-display font-bold text-xl text-[#1E293B]">{tl.name}</h2>
                    <span
                      className={`text-[11px] font-bold px-2.5 py-0.5 rounded-full ${
                        tl.active ? 'bg-emerald-50 text-emerald-700' : 'bg-slate-200 text-slate-600'
                      }`}
                    >
                      {tl.active ? 'Active' : 'Inactive'}
                    </span>
                  </div>
                  <div className="text-xs text-[#64748B] mt-1">
                    @{tl.username} · {tl.email}
                  </div>
                  <div className="text-xs text-[#64748B] mt-0.5">
                    {tl.staffCode ? `Staff ID: ${tl.staffCode} · ` : ''}
                    {tl.department} {tl.phone ? `· ${tl.phone}` : ''}
                  </div>
                </div>
                <ShieldCheck className="w-5 h-5 text-[#3B82F6] shrink-0" />
              </div>

              <div className="mt-4">
                <div className="text-[11px] font-bold uppercase text-[#64748B] mb-1.5">Assigned Events</div>
                <div className="flex flex-wrap gap-1.5">
                  {tl.assignedEvents.length === 0 ? (
                    <span className="text-xs text-amber-700 bg-amber-50 px-2.5 py-1 rounded-full font-semibold">
                      No events assigned
                    </span>
                  ) : (
                    tl.assignedEvents.map((ev) => (
                      <span key={ev.id} className="text-xs font-semibold bg-[#DCE8F7] text-[#1E293B] px-3 py-1 rounded-full">
                        {ev.title}
                      </span>
                    ))
                  )}
                </div>
              </div>
            </div>

            <div className="mt-5 pt-4 border-t border-slate-100 flex items-center justify-between">
              <button
                type="button"
                onClick={() => handleToggleActive(tl.id)}
                className="inline-flex items-center gap-1.5 text-xs font-bold text-[#64748B] hover:text-[#1E293B]"
              >
                {tl.active ? <UserX className="w-4 h-4 text-red-600" /> : <UserCheck className="w-4 h-4 text-emerald-600" />}
                {tl.active ? 'Deactivate' : 'Activate'}
              </button>
              <button
                type="button"
                onClick={() => {
                  setError('');
                  setModal({
                    id: tl.id,
                    name: tl.name,
                    username: tl.username,
                    email: tl.email,
                    staffCode: tl.staffCode || '',
                    department: tl.department || 'MCA',
                    phone: tl.phone || '',
                    eventIds: tl.assignedEvents.map((e) => e.id)
                  });
                }}
                className="inline-flex items-center gap-1.5 text-sm font-semibold text-[#1E293B] hover:underline"
              >
                <Pencil className="w-4 h-4" />
                Edit &amp; Assign Events
              </button>
            </div>
          </div>
        ))}

        {leads.length === 0 && (
          <div className="md:col-span-2 bg-white/80 rounded-3xl p-10 text-center text-sm text-[#64748B] border border-white">
            No Team Leads created yet. Click &ldquo;Add Team Lead&rdquo; to create staff accounts and assign events.
          </div>
        )}
      </div>

      {modal && (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4 overflow-y-auto">
          <form onSubmit={handleSave} className="bg-white rounded-3xl p-6 w-full max-w-lg space-y-4 my-8">
            <div className="flex items-center justify-between">
              <h2 className="font-display font-bold text-lg">
                {modal.id ? 'Edit Team Lead' : 'Create Team Lead'}
              </h2>
              <button type="button" onClick={() => setModal(null)}>
                <X className="w-5 h-5" />
              </button>
            </div>

            {error && (
              <div className="bg-red-50 border border-red-200 text-red-700 text-xs p-3 rounded-xl">
                {error}
              </div>
            )}

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <input
                required
                placeholder="Full Name (e.g. Dr. KMA)"
                value={modal.name}
                onChange={(e) => setModal({ ...modal, name: e.target.value })}
                className="px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
              />
              <input
                required
                disabled={Boolean(modal.id)}
                placeholder="Username"
                value={modal.username}
                onChange={(e) => setModal({ ...modal, username: e.target.value })}
                className="px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm disabled:bg-slate-50"
              />
              <input
                required
                type="email"
                disabled={Boolean(modal.id)}
                placeholder="Email"
                value={modal.email}
                onChange={(e) => setModal({ ...modal, email: e.target.value })}
                className="px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm disabled:bg-slate-50"
              />
              <input
                placeholder="Staff Code"
                value={modal.staffCode}
                onChange={(e) => setModal({ ...modal, staffCode: e.target.value })}
                className="px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
              />
              <input
                placeholder="Department"
                value={modal.department}
                onChange={(e) => setModal({ ...modal, department: e.target.value })}
                className="px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
              />
              <input
                placeholder="Phone"
                value={modal.phone}
                onChange={(e) => setModal({ ...modal, phone: e.target.value })}
                className="px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
              />
            </div>

            {!modal.id && (
              <div>
                <label className="block text-[11px] font-bold uppercase text-[#64748B] mb-1">
                  Initial Password (min 8 characters; leave blank only if SMTP is enabled to auto-email)
                </label>
                <input
                  type="password"
                  minLength={8}
                  placeholder="Enter strong temporary password (min 8 chars)"
                  value={modal.password}
                  onChange={(e) => setModal({ ...modal, password: e.target.value })}
                  className="w-full px-3.5 py-2.5 rounded-xl border border-slate-200 text-sm"
                />
              </div>
            )}

            <div>
              <div className="text-xs font-bold uppercase text-[#64748B] mb-2">Assign Events</div>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2 max-h-48 overflow-y-auto pr-1">
                {events.map((ev) => {
                  const checked = modal.eventIds.includes(ev.id);
                  return (
                    <label
                      key={ev.id}
                      className={`flex items-center gap-2.5 p-2.5 rounded-xl border text-xs font-semibold cursor-pointer transition ${
                        checked ? 'border-[#3B82F6] bg-[#DCE8F7]/60 text-[#1E293B]' : 'border-slate-200 text-[#64748B]'
                      }`}
                    >
                      <input
                        type="checkbox"
                        checked={checked}
                        onChange={() => toggleEvent(ev.id)}
                        className="rounded"
                      />
                      <span className="truncate">{ev.title}</span>
                    </label>
                  );
                })}
              </div>
            </div>

            <button type="submit" className="w-full bg-[#1E293B] text-white font-semibold py-3 rounded-full hover:bg-slate-800">
              {modal.id ? 'Save Changes' : 'Create Team Lead'}
            </button>
          </form>
        </div>
      )}
    </AdminLayout>
  );
}
