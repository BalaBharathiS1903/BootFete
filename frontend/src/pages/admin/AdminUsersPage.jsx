import { Editor } from './Directory';
import { useEffect, useState } from 'react';
import { Power, ShieldCheck, UserPlus } from 'lucide-react';
import AdminLayout from '../../components/admin/AdminLayout';
import client, { formatApiError } from '../../api/client';
import {
  BoardCard,
  Button,
  DataTable,
  Input,
  LoadingState,
  Modal,
  Select,
  StatusBadge,
  TagChip,
  ToastBanner,
  WellColumn,
} from '../../components/ui';

export default function AdminUsersPage() {
  const [editing,setEditing] = useState(null);
  const [profile,setProfile] = useState(null);
  const [saving,setSaving] = useState(false);
  const [students,setStudents] = useState([]);
  const [history,setHistory] = useState([]);
  const [users, setUsers] = useState([]);
  const [events, setEvents] = useState([]);
  const [roleFilter, setRoleFilter] = useState('');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [toast, setToast] = useState('');
  const [showCreate, setShowCreate] = useState(false);

  const [form, setForm] = useState({
    fullName: '',
    username: '',
    email: '',
    role: 'EVENT_HEAD',
    staffCode: '',
    department: 'Computer Science',
    phone: '',
    assignedEventId: '',
  });

  const [assigning, setAssigning] = useState(false);
  const cancelCreate = () => {
    setShowCreate(false);
  };
  const loadAll = async () => {
    setLoading(true);
    setError("");
    try {
      const [uRes, eRes, sRes, hRes] = await Promise.all([
        client.get('/api/admin/users'),
        client.get('/api/admin/events'),
        client.get('/api/admin/students'),client.get('/api/admin/users/history'),
      ]);
      setStudents(sRes.data);
      setHistory(hRes.data);
      setUsers(Array.isArray(uRes.data) ? uRes.data : []);
      setEvents(Array.isArray(eRes.data) ? eRes.data : []);
    } catch (err) {
      setError(formatApiError(err, 'Failed to load users'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  const flash = (msg) => {
    setToast(msg);
    setTimeout(() => setToast(''), 6000);
  };

  const handleCreate = async (e) => {
    e.preventDefault();
    setError('');
    try {
      if (saving) return;
      setSaving(true);
      const res = await client.post('/api/admin/users', {
        ...form, username:form.username.trim() || undefined,
        assignedEventId: form.role !== 'ADMIN' && form.assignedEventId ? Number(form.assignedEventId) : null,
      });
      setShowCreate(false);
      setForm({
        fullName: '',
        username: '',
        email: '',
        role: 'EVENT_HEAD',
        staffCode: '',
        department: 'Computer Science',
        phone: '',
        assignedEventId: '',
      });
      flash(
        `User @${res.data.user.username} created.`
      );
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Failed to create user'));
    } finally { setSaving(false); }
  };

  const toggleActive = async (id) => {
    if (saving) return;
    setSaving(true);
    try {
      await client.patch(`/api/admin/users/${id}/toggle-active`);
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Unable to update user status'));
      return;
    } finally { setSaving(false); }
    flash('Account access updated');
  };

  const assignRoleToEvent = async (eventId, eventHeadUserId) => {
    if (assigning || !confirm('Update event assignments? This can replace or remove current responsibilities.')) return;
    setAssigning(true);
    try {
      await client.put(`/api/admin/users/events/${eventId}/assign-roles`, {
        eventHeadUserId: eventHeadUserId ? Number(eventHeadUserId) : null,
      });
      flash('Event head assignment updated.');
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Role assignment failed'));
    } finally {
      setAssigning(false);
    }
  };

  const leads = users.filter((u) => u.active && u.role === 'EVENT_HEAD');

  const filteredUsers = users.filter((u) => {
    if (roleFilter && u.role !== roleFilter) return false;
    if (!search.trim()) return true;
    const q = search.trim().toLowerCase();
    return (
      students.find(s => s.userId === u.id)?.profile.registerNo.toLowerCase().includes(q) ||
      u.role.toLowerCase().includes(q) ||
      u.fullName?.toLowerCase().includes(q) ||
      u.username?.toLowerCase().includes(q) ||
      u.email?.toLowerCase().includes(q) ||
      u.assignedEventTitle?.toLowerCase().includes(q)
    );
  });

  return (
    <AdminLayout searchQuery={search} onSearchChange={setSearch}>
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="font-display font-extrabold text-2xl text-[#1E2432]">
              Users &amp; Event Heads
            </h1>
            <p className="text-xs text-[#525E72]">
              Create event head accounts and assign each head to one event. The admin inbox is managed through server settings.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <Button onClick={() => setShowCreate(true)}>
              <UserPlus className="w-4 h-4" /> + Create Event Head
            </Button>
          </div>
        </div>

        <ToastBanner tone="success" message={toast} onClose={() => setToast('')} />
        <ToastBanner tone="error" message={error} onClose={() => setError('')} />

        {loading ? (
          <LoadingState message="Loading assignments and accounts..." />
        ) : (
          <>
            <Input aria-label="Search accounts" placeholder="Search name, register number, role or email" value={search} onChange={e => setSearch(e.target.value)}/>
            <details><summary className="cursor-pointer font-bold">Role assignment history</summary>
              <DataTable rows={history} columns={['createdAt','actorUserId','action','entityId','details'].map(key => ({key,label:key}))}/>
            </details>
            <WellColumn icon={ShieldCheck} title="Event Head Assignments" count={events.length}>
              <div className="space-y-2.5">
                {events.map((ev) => (
                  <BoardCard key={ev.id} accent="obsidian">
                    <div className="grid sm:grid-cols-2 gap-3 items-center text-xs">
                      <div className="font-display font-bold text-sm text-[#1E2432]">{ev.title} · ₹{ev.price}</div>
                      <Select disabled={assigning}
                        aria-label={`${ev.title} Event Head`}
                        value={ev.eventHead?.id || ''}
                        onChange={(e) => assignRoleToEvent(ev.id, e.target.value)}
                        className="text-xs"
                      >
                        <option value="">-- Assign Event Head --</option>
                        {leads.map((u) => (
                          <option key={u.id} value={u.id}>{u.fullName} (@{u.username})</option>
                        ))}
                      </Select>
                    </div>
                  </BoardCard>
                ))}
              </div>
            </WellColumn>

            <div className="space-y-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h2 className="font-display font-bold text-lg text-[#1E2432]">
                  User Directory ({filteredUsers.length})
                </h2>
                <div className="flex flex-wrap gap-1.5">
                  {['', 'EVENT_HEAD', 'ADMIN', 'STUDENT'].map((r) => (
                    <Button
                      key={r || 'ALL'}
                      size="xs"
                      variant={roleFilter === r ? 'primary' : 'secondary'}
                      onClick={() => setRoleFilter(r)}
                    >
                      {r || 'ALL'}
                    </Button>
                  ))}
                </div>
              </div>

              <DataTable
                rows={filteredUsers}
                columns={[
                  {
                    key: 'name',
                    label: 'Name / Username',
                    render: (u) => (
                      <div>
                        <div className="font-bold text-[#1E2432]">{u.fullName}</div>
                        <div className="font-mono text-[11px] text-[#525E72]">@{u.username}</div>
                      </div>
                    ),
                  },
                  {
                    key: 'role',
                    label: 'Role',
                    render: (u) => <TagChip tone="obsidian">{u.role}</TagChip>,
                  },
                  {
                    key: 'assignedEventTitle',
                    label: 'Assigned Event',
                    render: (u) => <span className="text-[#525E72]">{u.assignedEventTitle || '—'}</span>,
                  },
                  {
                    key: 'email',
                    label: 'Email',
                    render: (u) => <span className="text-[#525E72]">{u.email}</span>,
                  },
                  {
                    key: 'active',
                    label: 'Status',
                    render: (u) => <StatusBadge status={u.active ? 'ACTIVE' : 'DISABLED'} />,
                  },
                  {
                    key: 'action',
                    label: 'Action',
                    render: (u) => (
                      <div className="flex gap-2">
                        <Button size="xs" onClick={() => setProfile(u)}>Profile</Button>
                        {u.role!=='ADMIN' && <><Button size="xs" onClick={() => setEditing(u)}>Edit</Button>
                        <Button size="xs" variant="secondary" onClick={() => { if (!u.active || confirm('Are you sure?')) toggleActive(u.id); }}>
                          <Power className="w-3 h-3" /> {u.active ? 'Delete' : 'Activate'}
                        </Button></>}
                      </div>
                    ),
                  },
                ]}
              />
            </div>
          </>
        )}
      </div>

      {editing && <Editor kind="users" item={editing} close={() => setEditing(null)} refresh={() => {flash('User saved'); return loadAll();}}/>}
      {profile && <Modal open title={profile.fullName} onClose={() => setProfile(null)}>
        {Object.entries(profile).map(([key,value]) => <p className="text-sm mb-2 break-words" key={key}><strong>{key} </strong>{String(value ?? '—')}</p>)}
        <p>Registrations · {students.find(s => s.userId===profile.id)?.registrations.join(', ') || '—'}</p>
      </Modal>}
      <Modal open={showCreate} onClose={cancelCreate} title="Create Event Head">
        <form onSubmit={handleCreate} className="space-y-3">
          <Input required value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} placeholder="Full Name *" className="text-xs" />
          <Input value={form.username} onChange={(e) => setForm({ ...form, username: e.target.value })} placeholder="User ID (generated if left blank)" className="text-xs font-mono" />
          <Input required type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} placeholder="Email *" className="text-xs" />
          {(form.role !== 'ADMIN') && (
            <Select value={form.assignedEventId} onChange={(e) => setForm({ ...form, assignedEventId: e.target.value })} className="text-xs">
              <option value="">Assign Event (optional)...</option>
              {events.map((ev) => <option key={ev.id} value={ev.id}>{ev.title}</option>)}
            </Select>
          )}
          <Input value={form.department} onChange={(e) => setForm({ ...form, department: e.target.value })} placeholder="Department" className="text-xs" />
          <Input value={form.phone} onChange={(e) => setForm({ ...form, phone: e.target.value })} placeholder="Phone" className="text-xs" />
          <div className="flex justify-end gap-2 pt-1">
            <Button variant="secondary" onClick={cancelCreate}>Cancel</Button>
            <ToastBanner tone="error" message={error}/><Button disabled={saving} type="submit">Create Event Head</Button>
          </div>
        </form>
      </Modal>
    </AdminLayout>
  );
}
