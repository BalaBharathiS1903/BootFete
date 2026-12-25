import { useEffect, useState } from 'react';
import { Mail, Send } from 'lucide-react';
import AdminLayout from '../../components/admin/AdminLayout';
import client, { formatApiError } from '../../api/client';
import { Button, ErrorState, Field, Input, LoadingState, Select, SurfaceCard, TagChip, Textarea, ToastBanner } from '../../components/ui';

export default function Announcements() {
  const [stats, setStats] = useState(null);
  const [mailStatus, setMailStatus] = useState(null);
  const [loading, setLoading] = useState(true);
  const [broadcast, setBroadcast] = useState({ audience: 'CONFIRMED_STUDENTS', eventId: '', subject: '', message: '' });
  const [sending, setSending] = useState(false);
  const [toast, setToast] = useState('');
  const [error, setError] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const [dashRes, mailRes] = await Promise.all([
        client.get('/api/admin/dashboard'),
        client.get('/api/admin/email/status').catch(() => ({ data: null })),
      ]);
      setStats(dashRes.data);
      setMailStatus(mailRes.data);
    } catch (err) {
      setError(formatApiError(err, 'Failed to load admin overview'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
  }, []);

  const handleBroadcast = async (e) => {
    e.preventDefault();
    if (sending || !confirm('Send this announcement to the selected audience?')) return;
    setSending(true);
    setError('');
    try {
      const res = await client.post('/api/admin/email/broadcast', {
        audience: broadcast.audience,
        eventId: broadcast.audience === 'EVENT_STUDENTS' && broadcast.eventId ? Number(broadcast.eventId) : null,
        subject: broadcast.subject.trim(),
        message: broadcast.message.trim(),
      });
      setToast(`Broadcast sent to ${res.data?.sent ?? 0} of ${res.data?.totalRecipients ?? 0} recipient(s).`);
      setBroadcast({ audience: 'CONFIRMED_STUDENTS', eventId: '', subject: '', message: '' });
      setTimeout(() => setToast(''), 5000);
    } catch (err) {
      setError(formatApiError(err, 'Broadcast failed'));
    } finally {
      setSending(false);
    }
  };

  return (
    <AdminLayout>
      <div className="space-y-5 max-w-3xl">
        <h1>Announcements</h1>
        <ToastBanner tone="success" message={toast} onClose={() => setToast('')} />
        {loading ? <LoadingState/> : !stats ? <ErrorState message={error} onRetry={load}/> : <>
          <ToastBanner tone="error" message={error} onClose={() => setError('')} />
          <SurfaceCard className="p-6 space-y-4 h-fit">
            <div className="flex items-center justify-between gap-2">
              <h2 className="font-display font-bold text-lg text-[#1E2432] flex items-center gap-2">
                <Mail className="w-4 h-4 text-[#363D4E]" /> Broadcast Email
              </h2>
              <TagChip tone={mailStatus?.configured ? 'success' : 'warning'}>
                {!mailStatus ? "Email status unavailable" : mailStatus.configured ? 'SMTP Configured' : 'SMTP not configured'}
              </TagChip>
            </div>

            <form onSubmit={handleBroadcast} className="space-y-3">
              <Field id="bc-audience" label="Audience">
                <Select
                  id="bc-audience"
                  value={broadcast.audience}
                  onChange={(e) => setBroadcast({ ...broadcast, audience: e.target.value })}
                  className="text-xs"
                >
                  <option value="CONFIRMED_STUDENTS">All Confirmed Participants</option>
                  <option value="ALL_STUDENTS">All Registered Students</option>
                  <option value="EVENT_STUDENTS">Specific Event Participants</option>
                </Select>
              </Field>

              {broadcast.audience === 'EVENT_STUDENTS' && (
                <Field id="bc-event" label="Target Event" required>
                  <Select
                    id="bc-event"
                    required
                    value={broadcast.eventId}
                    onChange={(e) => setBroadcast({ ...broadcast, eventId: e.target.value })}
                    className="text-xs"
                  >
                    <option value="">Select Event...</option>
                    {(stats.eventCounts || []).map((ev) => (
                      <option key={ev.eventId} value={ev.eventId}>
                        {ev.eventTitle}
                      </option>
                    ))}
                  </Select>
                </Field>
              )}

              <Field id="bc-subject" label="Subject" required>
                <Input
                  id="bc-subject"
                  required
                  value={broadcast.subject}
                  onChange={(e) => setBroadcast({ ...broadcast, subject: e.target.value })}
                  placeholder="Email Subject *"
                  className="text-xs"
                />
              </Field>
              <Field id="bc-body" label="Announcement Body" required>
                <Textarea
                  id="bc-body"
                  required
                  rows={4}
                  value={broadcast.message}
                  onChange={(e) => setBroadcast({ ...broadcast, message: e.target.value })}
                  placeholder="Announcement text..."
                />
              </Field>
              <Button type="submit" disabled={sending} className="w-full">
                <Send className="w-3.5 h-3.5" /> {sending ? 'Dispatching...' : 'Send Broadcast'}
              </Button>
            </form>
          </SurfaceCard></>}
      </div>
    </AdminLayout>
  );
}
