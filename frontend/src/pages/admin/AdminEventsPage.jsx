import RecordActions from '../../components/common/RecordActions';
import { useEffect, useState } from 'react';
import { AlertTriangle, Building2, Clock, Edit3, MapPin, Plus, Power, Trash2 } from 'lucide-react';
import AdminLayout from '../../components/admin/AdminLayout';
import client, { formatApiError } from '../../api/client';
import { formatTime12, getEventVisual } from '../../data/eventConfig';
import {
  BoardCard,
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
  roundDate: '2027-01-20',
  startTime: '10:30',
  endTime: '11:00',
  venueId: venueId || '',
});

export default function AdminEventsPage() {
  const [events, setEvents] = useState([]);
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
    isOpen: true, published:true, information:{originalUrl:""},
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
      isOpen: true, published:true, information:{originalUrl:""},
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
      staffCoordinatorName: ev.staffCoordinatorName || 'To be confirmed', price:String(ev.price ?? 150),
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

  const toggleOpen = async (id) => {
    try {
      await client.patch(`/api/admin/events/${id}/toggle`);
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Toggle failed'));
    }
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
            <h1 className="font-display font-extrabold text-2xl text-[#1E2432]">Events, Rounds &amp; Venues</h1>
            <p className="text-xs text-[#525E72]">
              Configure events, team sizes, Prelims/Finals rounds, event heads and prices, and monitor venue double-bookings.
            </p>
          </div>
          <Button onClick={openCreate}>
            <Plus className="w-4 h-4" /> + Add Event
          </Button>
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

        {loading ? (
          <LoadingState message="Loading events & venue matrix..." />
        ) : (
          <div className="grid md:grid-cols-2 gap-4">
            {events.map((ev) => {
              const art = getEventVisual(ev.title);
              return (
                <BoardCard key={ev.id} accent={ev.isOpen ? 'obsidian' : 'danger'}>
                  <div className="space-y-3 text-xs">
                    <div className="flex items-start justify-between gap-3">
                      <div className="flex items-start gap-3">
                        <img
                          src={art.image}
                          alt={art.alt}
                          loading="lazy"
                          className="w-14 h-12 rounded-[12px] object-cover border border-[#E2E8F0] shrink-0"
                        />
                        <div>
                          <div className="flex flex-wrap items-center gap-1.5">
                            <h2 className="font-display font-bold text-base text-[#1E2432]">{ev.title} · ₹{ev.price}</h2>
                            {!ev.published && <TagChip>Unpublished</TagChip>}
                            {ev.information?.review && <TagChip tone="warning">Source review needed</TagChip>}
                            <TagChip>{ev.eventType} ({ev.minTeamSize}-{ev.maxTeamSize})</TagChip>
                            <TagChip tone={ev.isOpen ? 'success' : 'danger'}>
                              {ev.completedAt ? 'Completed' : ev.isOpen ? 'Open' : 'Closed'}
                            </TagChip>
                          </div>
                          <p className="text-[#525E72] mt-1">{ev.description}</p>
                        </div>
                      </div>
                      <div className="flex gap-1 shrink-0">
                        <Button size="xs" variant="secondary" disabled={!!ev.completedAt} onClick={() => openEdit(ev)} aria-label={`Edit ${ev.title}`}>
                          <Edit3 className="w-3.5 h-3.5" /> Edit Event
                        </Button>
                        <Button size="xs" variant="subtle" disabled={!!ev.completedAt} onClick={() => toggleOpen(ev.id)} aria-label={`Toggle ${ev.title}`}>
                          <Power className="w-3.5 h-3.5" />
                        </Button>
                        <Button size="xs" variant="danger" disabled={!!ev.completedAt} onClick={() => removeEvent(ev)} aria-label={`Delete ${ev.title}`}>
                          <Trash2 className="w-3.5 h-3.5" />
                        </Button>
                      </div>
                    </div>

                    <div className="space-y-1.5">
                      {(ev.rounds || []).map((r) => (
                        <div key={r.id} className="p-2.5 rounded-[12px] bg-[#F4F7FC] border border-[#E2E8F0] flex flex-wrap items-center justify-between gap-2">
                          <span className="font-bold text-[#1E2432]">{r.roundType} · {r.roundDate}</span>
                          <span className="flex items-center gap-2 text-[#525E72]">
                            <Clock className="w-3 h-3" /> {formatTime12(r.startTime)}–{formatTime12(r.endTime)}
                            <MapPin className="w-3 h-3" /> {r.venueName}
                          </span>
                        </div>
                      ))}
                    </div>

                    <div className="flex flex-wrap gap-3 text-[11px] text-[#525E72] pt-1 border-t border-[#E2E8F0]">
                      <span>Event Head: <strong className="text-[#1E2432]">{ev.eventHead?.fullName || 'To be confirmed'}</strong></span>
                      <span>Coordinator: <strong className="text-[#1E2432]">{ev.staffCoordinatorName || 'To be confirmed'}</strong></span>
                    </div>
                  </div>
                </BoardCard>
              );
            })}
          </div>
        )}

        <SurfaceCard className="p-6 space-y-4">
          <h2 className="font-display font-bold text-lg text-[#1E2432] flex items-center gap-2">
            <Building2 className="w-4 h-4 text-[#363D4E]" /> Campus Venues ({venues.length})
          </h2>
          <form onSubmit={addVenue} className="grid sm:grid-cols-4 gap-2.5">
            <Input
              required
              value={newVenue.name}
              onChange={(e) => setNewVenue({ ...newVenue, name: e.target.value })}
              placeholder="Venue Name (e.g. CS Lab 4) *"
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
        </SurfaceCard>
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
            <Field id="ev-price" label="Price (₹)">
              <Input id="ev-price" type="number" min={0} step={1} required value={form.price} onChange={e=>setForm({...form,price:e.target.value})}/>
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
              rules:'Rules and regulations',evaluation:'Evaluation criteria',submission:'Submission requirements',documentUrl:'Google Docs link',review:'Admin review notes (private)'})
              .map(([key,label]) => {
                if (key==='category') return <label key={key}>{label}<Select value={form.information?.category || 'Technical'}
                  onChange={e=>setForm({...form,information:{...form.information,category:e.target.value}})}>
                  <option>Technical</option><option>Non-Technical</option></Select></label>;
                const Control = ['contact','documentUrl'].includes(key) ? Input : Textarea;
                return <label className="block" key={key}>{label}<Control type={key==='documentUrl'?'url':'text'}
                  rows={key==='rules'?10:3} maxLength={key==='rules'?15000:3000} value={form.information?.[key] || ''}
                  onChange={e => setForm({...form, information:{...form.information,[key]:e.target.value}})}/></label>;
              })}
            {form.information?.originalUrl && <p className="break-all">Supplied URL · {form.information.originalUrl}</p>}
          </fieldset>
          <div className="space-y-2 border-t border-[#E2E8F0] pt-3">
            <div className="flex items-center justify-between">
              <span className="font-bold text-sm text-[#1E2432]">Event Rounds (PRELIMS / FINALS)</span>
              <Button size="xs" variant="subtle" onClick={() => setForm({ ...form, rounds: [...form.rounds, emptyRound(venues[0]?.id)] })}>
                + Add Round
              </Button>
            </div>
            {form.rounds.map((r, idx) => (
              <div key={idx} className="grid sm:grid-cols-6 gap-2 p-2.5 rounded-[14px] bg-[#F4F7FC] border border-[#E2E8F0] items-center">
                <Select
                  value={r.roundType}
                  onChange={(e) => setForm({ ...form, rounds: form.rounds.map((x, i) => (i === idx ? { ...x, roundType: e.target.value } : x)) })}
                  className="!py-1.5 text-xs"
                >
                  <option value="PRELIMS">PRELIMS</option>
                  <option value="FINALS">FINALS</option>
                </Select>
                <Input
                  type="date"
                  required
                  value={r.roundDate}
                  onChange={(e) => setForm({ ...form, rounds: form.rounds.map((x, i) => (i === idx ? { ...x, roundDate: e.target.value } : x)) })}
                  className="!py-1.5 text-xs"
                />
                <Input
                  type="time"
                  required
                  value={r.startTime}
                  onChange={(e) => setForm({ ...form, rounds: form.rounds.map((x, i) => (i === idx ? { ...x, startTime: e.target.value } : x)) })}
                  className="!py-1.5 text-xs"
                />
                <Input
                  type="time"
                  required
                  value={r.endTime}
                  onChange={(e) => setForm({ ...form, rounds: form.rounds.map((x, i) => (i === idx ? { ...x, endTime: e.target.value } : x)) })}
                  className="!py-1.5 text-xs"
                />
                <Select
                  required
                  value={r.venueId}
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
