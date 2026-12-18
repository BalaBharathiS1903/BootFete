import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, Calendar, Mail, Send } from 'lucide-react';
import AdminLayout from '../../components/admin/AdminLayout';
import client, { formatApiError } from '../../api/client';
import {
  BoardCard,
  Button,
  ErrorState,
  Field,
  Input,
  LoadingState,
  Select,
  SurfaceCard,
  TagChip,
  Textarea,
  ToastBanner,
  WellColumn,
} from '../../components/ui';

export default function AdminDashboardPage() {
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
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="font-display font-extrabold text-2xl sm:text-3xl text-[#1E2432]">
              BOOTFETE Admin Overview
            </h1>
            <p className="text-xs text-[#525E72] mt-0.5">
              Central governance across events, venue warnings, approvals, rule overrides, and online tests.
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <Link to="/admin/events">
              <Button variant="secondary">Events &amp; Rounds</Button>
            </Link>
            <Link to="/admin/tests">
              <Button>Exam Control</Button>
            </Link>
          </div>
        </div>

        <ToastBanner tone="success" message={toast} onClose={() => setToast('')} />
        <ToastBanner tone="error" message={error} onClose={() => setError('')} />

        {loading ? (
          <LoadingState message="Loading fest governance overview..." />
        ) : error && !stats ? (
          <ErrorState message={error} onRetry={load} />
        ) : stats && (
          <>
            {stats.venueWarningsCount > 0 && (
              <div className="p-4 rounded-[18px] bg-[#FEF5E6] border border-[#FDE68A] text-xs text-[#92400E] flex flex-wrap items-center justify-between gap-3">
                <div className="flex items-center gap-2 font-bold">
                  <AlertTriangle className="w-4 h-4" />
                  <span>{stats.venueWarningsCount} Venue Double-Booking Warning(s) Detected (e.g. CS Lab 4 overlap)</span>
                </div>
                <Link to="/admin/events">
                  <Button size="xs" variant="primary">Inspect Venues →</Button>
                </Link>
              </div>
            )}

            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
              {[
                { label: 'Total Registrations', val: stats.totalRegistrations, accent: 'obsidian' },
                { label: 'Pending (Event Head)', val: stats.pendingCount, accent: 'warning' },
                { label: 'Confirmed', val: stats.confirmedCount, accent: 'success' },
                { label: 'Rejected', val: stats.rejectedCount, accent: 'danger' },
                { label: 'Cancelled', val: stats.cancelledCount, accent: 'obsidian' },
                { label: 'Open Conflicts', val: stats.openConflictsCount, accent: 'danger' },
                { label: 'Venue Warnings', val: stats.venueWarningsCount, accent: 'warning' },
              ].map((card) => (
                <BoardCard key={card.label} accent={card.accent}>
                  <div className="text-[11px] font-semibold text-[#525E72]">{card.label}</div>
                  <div className="font-display font-extrabold text-2xl text-[#1E2432] mt-1 tabular-nums">{card.val}</div>
                </BoardCard>
              ))}
            </div>

            <div className="grid lg:grid-cols-12 gap-6">
              <div className="lg:col-span-7">
                <WellColumn icon={Calendar} title="Event Participation Summary" count={stats.eventCounts?.length || 0}>
                  <div className="space-y-2.5">
                    {(stats.eventCounts || []).map((ev) => (
                      <BoardCard key={ev.eventId} accent="info">
                        <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                          <div className="flex items-center gap-2">
                            <span className="font-bold text-sm text-[#1E2432]">{ev.eventTitle} · ₹{ev.price ?? 150}</span>
                            <TagChip>{ev.eventType}</TagChip>
                          </div>
                          <div className="flex flex-wrap items-center gap-2">
                            <TagChip>Active: {ev.activeCount}</TagChip>
                            <TagChip tone="success">Confirmed: {ev.confirmedCount}</TagChip>
                            <TagChip tone="info">Finalists: {ev.qualifiedCount}</TagChip>
                          </div>
                        </div>
                      </BoardCard>
                    ))}
                  </div>
                </WellColumn>
              </div>

              <SurfaceCard className="lg:col-span-5 p-6 space-y-4 h-fit">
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
                            {ev.eventTitle} · ₹{ev.price ?? 150}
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
              </SurfaceCard>
            </div>
          </>
        )}
      </div>
    </AdminLayout>
  );
}
