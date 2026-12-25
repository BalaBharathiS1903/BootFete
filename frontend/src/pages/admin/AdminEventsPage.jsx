import RecordActions from '../../components/common/RecordActions';
import { useEffect, useState } from 'react';
import { AlertTriangle, Building2, Edit3, Plus, Power, Trash2 } from 'lucide-react';
import AdminLayout from '../../components/admin/AdminLayout';
import client, { formatApiError } from '../../api/client';
import { EVENT_SHOWCASE, roundLabel, formatTime12 } from '../../data/eventConfig';
import {
  BoardCard, DataTable,
  Button,
  Field,
  Input,
  LoadingState,
  Modal,
  Select,
  SurfaceCard,
  TagChip,
  Textarea,
  ToastBanner,
  WellColumn,
} from '../../components/ui';

const emptyRound = (venueId) => ({
  roundType: 'PRELIMS',
  roundDate: EVENT_SHOWCASE[0].rounds[0].roundDate,
  startTime: EVENT_SHOWCASE[0].rounds[0].startTime,
  endTime: EVENT_SHOWCASE[0].rounds[0].endTime,
  venueId: venueId || '',
});

export default function AdminEventsPage({ schedule = false }) {
  const [query, setQuery] = useState('');
  const [status, setStatus] = useState('');
  const [details, setDetails] = useState(null);
  const [events, setEvents] = useState([]);
  const state = ev => ev.completedAt ? 'Completed' : ev.isOpen ? 'Open' : 'Closed';
  const rounds = (ev, render) => ev.rounds.length ? ev.rounds.map(r =>
    <div key={r.id} className="whitespace-nowrap py-1">{render(r)}<small>{roundLabel(r.roundType)}</small></div>) : '—';
  const visible = events.filter(ev => (!status || state(ev) === status) &&
    [ev.title, ev.information?.category, ...ev.rounds.map(r => r.venueName)].join(' ').toLowerCase().includes(query.trim().toLowerCase()));
  const [venues, setVenues] = useState([]);
  const [warnings, setWarnings] = useState([]);
  const [leads, setLeads] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [toast, setToast] = useState('');

  const [newVenue, setNewVenue] = useState({ name: '', building: '', capacity: 60 });
  const [editing, setEditing] = useState(null);
  const [form, setForm] = useState({
    title: '',
    description: '',
    categoryColor: '#EBF1FA',
    mapLink: '',
    eventType: 'INDIVIDUAL',
    minTeamSize: 1,
    maxTeamSize: 1,
    isOpen: true, published:true, information:{},
    eventHeadUserId: '',
    staffCoordinatorName: 'To be confirmed', price:'150',
    rounds: [],
  });

  const [saving, setSaving] = useState(false);
  const loadAll = async () => {
    setLoading(true);
    try {
      const [evRes, vRes, wRes, uRes] = await Promise.all([
        client.get('/api/admin/events'),
        client.get('/api/admin/venues').catch(() => null),
        client.get('/api/admin/events/venue-warnings').catch(() => null),
        client.get('/api/admin/users').catch(() => null),
      ]);
      setEvents(evRes.data || []);
      if (!vRes || !wRes || !uRes) setError('Some venue, warning or event head data could not be loaded.');
      setVenues(vRes?.data || []);
      setWarnings(wRes?.data || []);
      const allUsers = Array.isArray(uRes?.data) ? uRes.data : [];
      setLeads(allUsers.filter((u) => u.active && u.role === 'EVENT_HEAD'));
    } catch (err) {
      setError(formatApiError(err, 'Failed to load events and venues'));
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

  const openCreate = () => {
    setEditing('new');
    setForm({
      title: '',
      description: '',
      categoryColor: '#EBF1FA',
      mapLink: '',
      eventType: 'INDIVIDUAL',
      minTeamSize: 1,
      maxTeamSize: 1,
      isOpen: true, published:true, information:{},
      eventHeadUserId: '',
      staffCoordinatorName: 'To be confirmed', price:'150',
      rounds: [emptyRound(venues[0]?.id)],
    });
  };

  const openEdit = (ev) => {
    setEditing(ev);
    setForm({
      title: ev.title,
      information: ev.information || {},
      published: ev.published,
      description: ev.description || '',
      categoryColor: ev.categoryColor || '#EBF1FA',
      mapLink: ev.mapLink || '',
      eventType: ev.eventType,
      minTeamSize: ev.minTeamSize,
      maxTeamSize: ev.maxTeamSize,
      isOpen: ev.isOpen,
      eventHeadUserId: ev.eventHead?.id ? String(ev.eventHead.id) : '',
      staffCoordinatorName: ev.staffCoordinatorName || 'To be confirmed', price:'150',
      rounds: (ev.rounds || []).map((r) => ({
        roundType: r.roundType,
        roundDate: r.roundDate,
        startTime: String(r.startTime).slice(0, 5),
        endTime: String(r.endTime).slice(0, 5),
        venueId: r.venueId,
      })),
    });
  };

  const saveEvent = async (e) => {
    e.preventDefault();
    if (saving || (editing?.published && !form.published && !confirm('Unpublish this event and hide it from registration?'))) return;
    setSaving(true);
    setError('');
    try {
      const payload = {
        ...form,
        minTeamSize: Number(form.minTeamSize) || 1,
        maxTeamSize: Number(form.maxTeamSize) || 1,
        eventHeadUserId: form.eventHeadUserId ? Number(form.eventHeadUserId) : null,
        staffCoordinatorName:form.staffCoordinatorName.trim(), price:Number(form.price),
        rounds: form.rounds.map((r) => ({
          roundType: r.roundType,
          roundDate: r.roundDate,
          startTime: r.startTime.length === 5 ? `${r.startTime}:00` : r.startTime,
          endTime: r.endTime.length === 5 ? `${r.endTime}:00` : r.endTime,
          venueId: Number(r.venueId),
        })),
      };
      const res =
        editing === 'new'
          ? await client.post('/api/admin/events', payload)
          : await client.put(`/api/admin/events/${editing.id}`, payload);
      setEditing(null);
      if (res.data?.venueWarnings) setWarnings(res.data.venueWarnings);
      flash('Event & rounds saved cleanly.');
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Failed to save event'));
    } finally {
      setSaving(false);
    }
  };

  const toggleOpen = async ({ id, title, isOpen }) => {
    if (saving || !confirm((isOpen ? 'Close' : 'Open') + ' registration for ' + title + '?')) return;
    setSaving(true);
    try {
      await client.patch(`/api/admin/events/${id}/toggle`);
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Toggle failed'));
    } finally { setSaving(false); }
  };

  const removeEvent = async (ev) => {
    if (!window.confirm(`Are you sure? Delete event "${ev.title}"? Only events without registrations can be deleted.`)) return;
    try {
      await client.delete(`/api/admin/events/${ev.id}`);
      flash('Event removed.');
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Cannot delete event'));
    }
  };

  const addVenue = async (e) => {
    e.preventDefault();
    try {
      await client.post('/api/admin/venues', {
        name: newVenue.name.trim(),
        building: newVenue.building.trim(),
        capacity: Number(newVenue.capacity) || 60,
      });
      setNewVenue({ name: '', building: '', capacity: 60 });
      flash('Venue added.');
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Failed to add venue'));
    }
  };

  return (
    <AdminLayout>
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="font-display font-extrabold text-2xl text-[#1E2432]">{schedule ? 'Event Schedule' : 'Manage Events'}</h1>
            <p className="text-xs text-[#525E72]">
              Review rounds, venues and active registrations.
            </p>
          </div>
          {!schedule && <Button onClick={openCreate}>
            <Plus className="w-4 h-4" /> Add Event
          </Button>}
        </div>

        <ToastBanner tone="success" message={toast} onClose={() => setToast('')} />
        <ToastBanner tone="error" message={error} onClose={() => setError('')} />

        {warnings.length > 0 && (
          <WellColumn icon={AlertTriangle} title="Venue Double-Booking Warnings" count={warnings.length}>
            {warnings.map((w, i) => (
              <BoardCard key={i} accent="warning">
                <div className="text-xs font-medium text-[#92400E]">{w.message}</div>
              </BoardCard>
            ))}
          </WellColumn>
        )}

        <div className="flex flex-wrap gap-3">
          <Input type="search" aria-label="Search events" className="max-w-sm" placeholder="Event, category or venue" value={query} onChange={e => setQuery(e.target.value)}/>
          <Select className="max-w-48" aria-label="Event status" value={status} onChange={e => setStatus(e.target.value)}>
            <option value="">All statuses</option><option>Open</option><option>Closed</option><option>Completed</option>
          </Select>
        </div>
        {loading ? (
          <LoadingState message="Loading events & venue matrix..." />
        ) : (
          <DataTable key={query + status} rows={visible} emptyMessage="No matching events." columns={[
            { key:'title', label:'Event name', render:ev => <div className="min-w-36"><strong>{ev.title}</strong>
              <small>{ev.eventType} · {ev.minTeamSize}–{ev.maxTeamSize}</small>
              {ev.information?.review && <TagChip tone="warning">Source review needed</TagChip>}</div> },
            { key:'category', label:'Category', render:ev => ev.information?.category || '—' },
            { key:'date', label:'Date', render:ev => rounds(ev,r => r.roundDate) },
            { key:'time', label:'Time', render:ev => rounds(ev,r => formatTime12(r.startTime) + ' – ' + formatTime12(r.endTime)) },
            { key:'venue', label:'Venue', render:ev => rounds(ev,r => r.venueName) },
            { key:'activeRegistrationCount', label:'Active entries' },
            { key:'status', label:'Status', render:ev => <div className="space-y-1">
              <TagChip tone={ev.isOpen ? 'success' : 'neutral'}>{state(ev)}</TagChip>
              {!ev.published && <TagChip>Unpublished</TagChip>}</div> },
            { key:'actions', label:'Actions', render:ev => <div className="flex gap-1">
              <Button size="xs" variant="secondary" onClick={() => setDetails(ev)}>View</Button>
              {!schedule && <>
                <Button size="xs" variant="subtle" disabled={!!ev.completedAt} onClick={() => openEdit(ev)} aria-label={'Edit ' + ev.title}><Edit3 size={15}/></Button>
                <Button size="xs" variant="secondary" disabled={!!ev.completedAt || saving} onClick={() => toggleOpen(ev)}
                  aria-label={'Toggle ' + ev.title} title={ev.isOpen ? 'Close registration' : 'Open registration'}><Power size={15}/></Button>
                <Button size="xs" variant="danger" disabled={!!ev.completedAt} onClick={() => removeEvent(ev)} aria-label={'Delete ' + ev.title}><Trash2 size={15}/></Button>
              </>}
            </div> },
          ]}/>
        )}
        {details && <Modal open title={details.title} onClose={() => setDetails(null)}>
          <div className="space-y-4 text-sm">
            <p>{details.description}</p>
            <p>Event head · {details.eventHead?.fullName || 'To be confirmed'}</p>
            <p>Staff coordinator · {details.staffCoordinatorName}</p>
            {details.rounds.map(r => <p key={r.id}>{roundLabel(r.roundType)} · {r.roundDate} · {formatTime12(r.startTime)} – {formatTime12(r.endTime)} · {r.venueName}</p>)}
          </div>
        </Modal>}

        {!schedule && <SurfaceCard className="p-6 space-y-4">
          <h2 className="font-display font-bold text-lg text-[#1E2432] flex items-center gap-2">
            <Building2 className="w-4 h-4 text-[#363D4E]" /> Campus Venues ({venues.length})
          </h2>
          <form onSubmit={addVenue} className="grid sm:grid-cols-4 gap-2.5">
            <Input
              required
              value={newVenue.name}
              onChange={(e) => setNewVenue({ ...newVenue, name: e.target.value })}
              placeholder="Venue Name (e.g. Lab) *"
              className="text-xs"
            />
            <Input
              value={newVenue.building}
              onChange={(e) => setNewVenue({ ...newVenue, building: e.target.value })}
              placeholder="Building / Block"
              className="text-xs"
            />
            <Input
              type="number"
              min={1}
              value={newVenue.capacity}
              onChange={(e) => setNewVenue({ ...newVenue, capacity: e.target.value })}
              placeholder="Capacity"
              className="text-xs"
            />
            <Button type="submit">Add Venue</Button>
          </form>
          <div className="flex flex-wrap gap-2">
            {venues.map((v) => (
              <div key={v.id} className="flex items-center gap-1"><TagChip>
                <strong>{v.name}</strong> {v.building ? `· ${v.building}` : ''} (Cap: {v.capacity})
              </TagChip><RecordActions kind="venue" item={v} url={'/api/admin/venues/'+v.id} refresh={loadAll}/></div>
            ))}
          </div>
        </SurfaceCard>}
      </div>

      <Modal
        open={Boolean(editing)}
        onClose={() => !saving && setEditing(null)}
        title={editing === 'new' ? 'Create Event' : `Edit ${editing?.title || ''}`}
        maxWidth="max-w-2xl"
      >
        <form onSubmit={saveEvent} className="space-y-4 text-xs">
          <ToastBanner tone="error" message={error}/>
          <label className="flex gap-2"><input type="checkbox" checked={!!form.published} onChange={e => setForm({...form,published:e.target.checked})}/> Publish event details</label>
          {editing?.editedAt && <p>Updated {editing.editedAt} by admin #{editing.editedBy}</p>}
          <fieldset disabled={saving} className="space-y-4">
          <div className="grid sm:grid-cols-2 gap-3">
            <Field id="ev-title" label="Event Title" required>
              <Input id="ev-title" required value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} className="text-xs" />
            </Field>
            <Field id="ev-type" label="Format">
              <Select id="ev-type" value={form.eventType} onChange={(e) => setForm({ ...form, eventType: e.target.value })} className="text-xs">
                <option value="INDIVIDUAL">INDIVIDUAL</option>
                <option value="TEAM">TEAM</option>
              </Select>
            </Field>
            <Field id="ev-min" label="Min Team Size">
              <Input id="ev-min" type="number" min={1} value={form.minTeamSize} onChange={(e) => setForm({ ...form, minTeamSize: e.target.value })} className="text-xs" />
            </Field>
            <Field id="ev-max" label="Max Team Size">
              <Input id="ev-max" type="number" min={1} value={form.maxTeamSize} onChange={(e) => setForm({ ...form, maxTeamSize: e.target.value })} className="text-xs" />
            </Field>
            <Field id="ev-lead" label="Assigned Event Head">
              <Select id="ev-lead" value={form.eventHeadUserId} onChange={(e) => setForm({ ...form, eventHeadUserId: e.target.value })} className="text-xs">
                <option value="">To be confirmed</option>
                {leads.map((u) => <option key={u.id} value={u.id}>{u.fullName} (@{u.username})</option>)}
              </Select>
            </Field>
            <Field id="ev-coord" label="Staff coordinator name">
              <Input id="ev-coord" required maxLength={200} value={form.staffCoordinatorName} onChange={e=>setForm({...form,staffCoordinatorName:e.target.value})} />
            </Field>
            <Field id="ev-price" label="One-time fee per participant (₹)">
              <Input id="ev-price" type="number" readOnly value={form.price}/>
            </Field>
          </div>

          <Field id="ev-desc" label="Description">
            <Textarea id="ev-desc" rows={2} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
          </Field>

          <fieldset className="space-y-3">
            <legend className="font-bold text-sm">Public event information</legend>
            <p>Display names do not grant account permissions. Enter one rule or member per line.</p>
            {Object.entries({category:'Category',
              contact:'Public contact details',eligibility:'Eligibility',instructions:'Participation instructions',
              rules:'Rules and regulations',evaluation:'Evaluation criteria',submission:'Submission requirements',review:'Admin review notes (private)'})
              .map(([key,label]) => {
                if (key==='category') return <label key={key}>{label}<Select value={form.information?.category || 'Technical'}
                  onChange={e=>setForm({...form,information:{...form.information,category:e.target.value}})}>
                  <option>Technical</option><option>Non-Technical</option></Select></label>;
                const Control = key==='contact' ? Input : Textarea;
                return <label className="block" key={key}>{label}<Control
                  rows={key==='rules'?10:3} maxLength={key==='rules'?15000:3000} value={form.information?.[key] || ''}
                  onChange={e => setForm({...form, information:{...form.information,[key]:e.target.value}})}/></label>;
              })}
          </fieldset>
          <div className="space-y-2 border-t border-[#E2E8F0] pt-3">
            <div className="flex items-center justify-between">
              <span className="font-bold text-sm text-[#1E2432]">Event Rounds (Prelims / Mains)</span>
              <Button size="xs" variant="subtle" onClick={() => setForm({ ...form, rounds: [...form.rounds, emptyRound(venues[0]?.id)] })}>
                + Add Round
              </Button>
            </div>
            {form.rounds.map((r, idx) => (
              <div key={idx} className="grid sm:grid-cols-3 gap-2 p-2.5 rounded-[14px] bg-[#F4F7FC] border border-[#E2E8F0] items-center">
                <Select aria-label="Round type"
                  value={r.roundType}
                  onChange={(e) => setForm({ ...form, rounds: form.rounds.map((x, i) => (i === idx ? { ...x, roundType: e.target.value } : x)) })}
                  className="!py-1.5 text-xs"
                >
                  <option value="PRELIMS">Prelims</option>
                  <option value="FINALS">Mains</option>
                  <option value="PRELIMS_MAINS">Prelims &amp; Mains</option>
                </Select>
                <Input
                  aria-label="Round date" type="date"
                  required
                  value={r.roundDate}
                  onChange={(e) => setForm({ ...form, rounds: form.rounds.map((x, i) => (i === idx ? { ...x, roundDate: e.target.value } : x)) })}
                  className="!py-1.5 text-xs"
                />
                <Input
                  type="time"
                  required
                  aria-label="Start time" value={r.startTime}
                  onChange={(e) => setForm({ ...form, rounds: form.rounds.map((x, i) => (i === idx ? { ...x, startTime: e.target.value } : x)) })}
                  className="!py-1.5 text-xs"
                />
                <Input
                  type="time"
                  required
                  aria-label="End time" value={r.endTime}
                  onChange={(e) => setForm({ ...form, rounds: form.rounds.map((x, i) => (i === idx ? { ...x, endTime: e.target.value } : x)) })}
                  className="!py-1.5 text-xs"
                />
                <Select
                  required
                  aria-label="Venue" value={r.venueId}
                  onChange={(e) => setForm({ ...form, rounds: form.rounds.map((x, i) => (i === idx ? { ...x, venueId: e.target.value } : x)) })}
                  className="!py-1.5 text-xs"
                >
                  {venues.map((v) => <option key={v.id} value={v.id}>{v.name}</option>)}
                </Select>
                <Button size="xs" variant="danger" onClick={() => confirm('Are you sure?') && setForm({ ...form, rounds: form.rounds.filter((_, i) => i !== idx) })}>
                  Remove
                </Button>
              </div>
            ))}
          </div>

          <div className="flex justify-end gap-2 pt-2">
            <Button variant="secondary" onClick={() => setEditing(null)}>Cancel</Button>
            <Button type="submit">Save Event &amp; Check Venues</Button>
          </div>
          </fieldset>
        </form>
      </Modal>
    </AdminLayout>
  );
}
