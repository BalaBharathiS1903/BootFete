import { useEffect, useState } from 'react';
import { Plus, Pencil, Trash2, X } from 'lucide-react';
import { api } from '../../api/client';
import AdminLayout from '../../components/admin/AdminLayout';

const EMPTY_EVENT = {
  title: '',
  description: '',
  categoryColor: 'purple',
  eventDate: '2027-01-20',
  eventTime: '10:00 AM - 12:00 PM',
  venue: 'CS Block, Bishop Heber College, Trichy',
  mapLink: 'https://maps.google.com/?q=Bishop+Heber+College+Trichy',
  fee: 100,
  coordinatorName: '',
  coordinatorPhone: '',
  isOpen: true
};

export default function AdminEventsPage() {
  const [events, setEvents] = useState([]);
  const [modal, setModal] = useState(null);
  const [error, setError] = useState('');
  const [showClosed, setShowClosed] = useState(false);

  const loadEvents = () => {
    api.get('/admin/events').then((res) => setEvents(res.data));
  };

  useEffect(() => {
    loadEvents();
  }, []);

  const handleSave = async (e) => {
    e.preventDefault();
    setError('');
    try {
      const payload = { ...modal, fee: Number(modal.fee) };
      if (modal.id) {
        await api.put(`/admin/events/${modal.id}`, payload);
      } else {
        await api.post('/admin/events', payload);
      }
      setModal(null);
      loadEvents();
    } catch (err) {
      setError(err.response?.data?.error || 'Failed to save event.');
    }
  };

  const handleToggle = async (id) => {
    setError('');
    try {
      await api.patch(`/admin/events/${id}/toggle`);
      loadEvents();
    } catch (err) {
      setError(err.response?.data?.error || 'Failed to toggle event status.');
    }
  };

  const handleDelete = async (ev) => {
    if (!window.confirm(`Delete event "${ev.title}"?`)) return;
    setError('');
    try {
      await api.delete(`/admin/events/${ev.id}`);
      loadEvents();
    } catch (err) {
      setError(err.response?.data?.error || err.response?.data?.message || 'Failed to delete event.');
    }
  };

  const visibleEvents = showClosed ? events : events.filter((ev) => ev.isOpen);

  return (
    <AdminLayout>
      <div className="flex flex-wrap items-center justify-between gap-4 mb-6">
        <div className="flex items-center gap-3">
          <h1 className="font-display font-extrabold text-3xl text-[#1E293B]">Events</h1>
          <button
            type="button"
            onClick={() => setShowClosed((v) => !v)}
            className="text-xs font-bold px-3.5 py-1.5 rounded-full bg-white/80 border border-slate-200 text-[#64748B] hover:text-[#1E293B]"
          >
            {showClosed ? 'Hide Closed' : `Show Closed (${events.filter((e) => !e.isOpen).length})`}
          </button>
        </div>
        <button
          onClick={() => setModal({ ...EMPTY_EVENT })}
          className="inline-flex items-center gap-2 bg-[#1E293B] text-white text-sm font-semibold px-5 py-2.5 rounded-full hover:bg-slate-800 shadow-sm"
        >
          <Plus className="w-4 h-4" />
          Add Event
        </button>
      </div>

      {error && (
        <div className="mb-5 bg-red-50 border border-red-200 text-red-700 text-sm px-4 py-3 rounded-2xl">
          {error}
        </div>
      )}

      <div className="grid sm:grid-cols-2 gap-5">
        {visibleEvents.map((ev) => (
          <div key={ev.id} className="bg-white/85 rounded-3xl p-6 border border-white shadow-sm flex flex-col justify-between">
            <div>
              <div className="flex items-center justify-between mb-2">
                <span className="text-xs font-bold uppercase px-2.5 py-1 rounded-full bg-[#DCE8F7] text-[#1E293B]">
                  {ev.categoryColor}
                </span>
                <span className="font-bold text-[#1E293B]">
                  {Number(ev.fee) === 0 ? 'FREE' : `₹${ev.fee}`}
                </span>
              </div>
              <h2 className="font-display font-bold text-xl text-[#1E293B]">{ev.title}</h2>
              <p className="text-sm text-[#64748B] mt-1">{ev.description}</p>
              <div className="text-xs text-[#64748B] mt-3">
                {ev.eventDate} · {ev.eventTime} · {ev.venue}
              </div>
              <div className="text-xs text-[#64748B] mt-1">
                Coordinator: {ev.coordinatorName} ({ev.coordinatorPhone})
              </div>
            </div>

            <div className="mt-5 pt-4 border-t border-[#1E293B]/10 flex items-center justify-between">
              <button
                onClick={() => handleToggle(ev.id)}
                className={`text-xs font-bold px-3.5 py-1.5 rounded-full ${
                  ev.isOpen ? 'bg-[#DCE8F7] text-[#1E293B]' : 'bg-slate-200 text-slate-600'
                }`}
              >
                {ev.isOpen ? 'Open' : 'Closed'}
              </button>
              <div className="flex items-center gap-4">
                <button
                  onClick={() => setModal({ ...ev })}
                  className="inline-flex items-center gap-1.5 text-sm font-semibold text-[#1E293B] hover:underline"
                >
                  <Pencil className="w-4 h-4" />
                  Edit
                </button>
                <button
                  onClick={() => handleDelete(ev)}
                  className="inline-flex items-center gap-1.5 text-sm font-semibold text-red-600 hover:underline"
                >
                  <Trash2 className="w-4 h-4" />
                  Delete
                </button>
              </div>
            </div>
          </div>
        ))}
      </div>

      {modal && (
        <div className="fixed inset-0 z-50 bg-black/40 flex items-center justify-center p-4 overflow-y-auto">
          <form onSubmit={handleSave} className="bg-white rounded-3xl p-6 w-full max-w-lg space-y-3.5 my-8">
            <div className="flex items-center justify-between">
              <h2 className="font-display font-bold text-lg">{modal.id ? 'Edit Event' : 'New Event'}</h2>
              <button type="button" onClick={() => setModal(null)}>
                <X className="w-5 h-5" />
              </button>
            </div>

            <input
              required
              placeholder="Event Title"
              value={modal.title}
              onChange={(e) => setModal({ ...modal, title: e.target.value })}
              className="w-full px-3.5 py-2.5 rounded-xl border border-black/15 text-sm"
            />
            <textarea
              placeholder="Description"
              value={modal.description}
              onChange={(e) => setModal({ ...modal, description: e.target.value })}
              className="w-full px-3.5 py-2.5 rounded-xl border border-black/15 text-sm"
              rows="2"
            />
            <div className="grid grid-cols-2 gap-3">
              <input
                type="date"
                required
                value={modal.eventDate}
                onChange={(e) => setModal({ ...modal, eventDate: e.target.value })}
                className="px-3.5 py-2.5 rounded-xl border border-black/15 text-sm"
              />
              <input
                required
                placeholder="Time"
                value={modal.eventTime}
                onChange={(e) => setModal({ ...modal, eventTime: e.target.value })}
                className="px-3.5 py-2.5 rounded-xl border border-black/15 text-sm"
              />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <input
                type="number"
                min="0"
                step="0.01"
                required
                placeholder="Fee (INR)"
                value={modal.fee}
                onChange={(e) => setModal({ ...modal, fee: e.target.value })}
                className="px-3.5 py-2.5 rounded-xl border border-black/15 text-sm"
              />
              <select
                value={modal.categoryColor}
                onChange={(e) => setModal({ ...modal, categoryColor: e.target.value })}
                className="px-3.5 py-2.5 rounded-xl border border-black/15 text-sm bg-white"
              >
                <option value="purple">Purple</option>
                <option value="cyan">Cyan</option>
                <option value="orange">Orange</option>
                <option value="yellow">Yellow</option>
              </select>
            </div>
            <input
              required
              placeholder="Venue"
              value={modal.venue}
              onChange={(e) => setModal({ ...modal, venue: e.target.value })}
              className="w-full px-3.5 py-2.5 rounded-xl border border-black/15 text-sm"
            />
            <input
              placeholder="Google Maps Link"
              value={modal.mapLink || ''}
              onChange={(e) => setModal({ ...modal, mapLink: e.target.value })}
              className="w-full px-3.5 py-2.5 rounded-xl border border-black/15 text-sm"
            />
            <div className="grid grid-cols-2 gap-3">
              <input
                required
                placeholder="Coordinator Name"
                value={modal.coordinatorName}
                onChange={(e) => setModal({ ...modal, coordinatorName: e.target.value })}
                className="px-3.5 py-2.5 rounded-xl border border-black/15 text-sm"
              />
              <input
                required
                placeholder="Coordinator Phone"
                value={modal.coordinatorPhone}
                onChange={(e) => setModal({ ...modal, coordinatorPhone: e.target.value })}
                className="px-3.5 py-2.5 rounded-xl border border-black/15 text-sm"
              />
            </div>

            <button type="submit" className="w-full bg-black text-white font-semibold py-3 rounded-full">
              Save Event
            </button>
          </form>
        </div>
      )}
    </AdminLayout>
  );
}
