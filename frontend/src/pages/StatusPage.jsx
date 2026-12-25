import { useState } from 'react';
import { Award, Clock, MapPin, Search, ShieldCheck } from 'lucide-react';
import Navbar from '../components/common/Navbar';
import Footer from '../components/common/Footer';
import client, { formatApiError } from '../api/client';
import { roundLabel, formatTime12 } from '../data/eventConfig';
import {
  BoardCard,
  Button,
  EmptyState,
  Field,
  Input,
  LoadingState,
  StatusBadge,
  SurfaceCard,
  TagChip,
  ToastBanner,
} from '../components/ui';

export default function StatusPage() {
  const [email, setEmail] = useState('');
  const [registerNo, setRegisterNo] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [records, setRecords] = useState(null);

  const handleLookup = async (e) => {
    e.preventDefault();
    if (loading) return;
    setLoading(true);
    setRecords(null);
    setError('');
    try {
      const res = await client.post('/api/public/registrations/history', {
        email: email.trim(),
        registerNo: registerNo.trim(),
      });
      setRecords(Array.isArray(res.data) ? res.data : []);
    } catch (err) {
      setError(formatApiError(err, 'Lookup failed. Check both email and register number.'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen ice-canvas flex flex-col">
      <Navbar />
      <main className="flex-1 w-full px-4 sm:px-8 lg:px-12 py-10 space-y-6">
        <SurfaceCard className="p-6 sm:p-8 space-y-5">
          <div>
            <TagChip tone="obsidian">Live Approval Tracker</TagChip>
            <h1 className="font-display font-extrabold text-2xl sm:text-3xl text-[#1E2432] mt-2">
              Registration Status &amp; Confirmation
            </h1>
            <p className="text-xs sm:text-sm text-[#525E72] mt-1">
              Enter your own registered email and roll number, even if your department registered you. Your individual and team events appear together.
            </p>
          </div>

          <form
            onSubmit={handleLookup}
            onChange={() => { setRecords(null); setError(''); }}
            className="grid sm:grid-cols-3 gap-3 items-end"
          >
            <Field id="status-email" label="Registered Email" required>
              <Input
                id="status-email"
                type="email"
                autoComplete="email"
                readOnly={loading}
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
                placeholder="arun@bhc.edu.in"
              />
            </Field>
            <Field id="status-roll" label="Roll / Register No" required>
              <Input
                id="status-roll"
                readOnly={loading}
                pattern=".*\S.*"
                title="Enter your roll or register number."
                required
                value={registerNo}
                onChange={(e) => setRegisterNo(e.target.value)}
                placeholder="26MCA001"
                className="font-mono uppercase"
              />
            </Field>
            <Button type="submit" size="lg" disabled={loading} aria-busy={loading}>
              <Search className="w-4 h-4" /> {loading ? 'Searching...' : 'Check Status'}
            </Button>
          </form>

          <ToastBanner tone="error" message={error} onClose={() => setError('')} />
        </SurfaceCard>

        {loading && <LoadingState message="Looking up registrations..." />}

        {records !== null && !loading && (
          <div className="space-y-4">
            {records.length === 0 ? (
              <EmptyState
                icon={Search}
                title="No Matching Registrations"
                description="No records matched that email and roll number combination."
                action={
                  <Button to="/register">Register Now</Button>
                }
              />
            ) : (
              records.map((r) => (
                <BoardCard key={r.id} accent={r.status === 'CONFIRMED' ? 'success' : r.status === 'REJECTED' ? 'danger' : 'info'}>
                  <div className="space-y-3 text-xs">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div>
                        <h2 className="font-display font-bold text-lg text-[#1E2432]">{r.eventTitle}</h2>
                        <div className="text-[#525E72] font-mono">
                          {r.registrationCode} · {r.studentName} ({r.registerNo})
                        </div>
                      </div>
                      <div className="flex flex-wrap items-center gap-2">
                        {r.qualified && (
                          <TagChip tone="success">
                            <Award className="w-3.5 h-3.5" /> Finalist Qualified
                          </TagChip>
                        )}
                        {r.checkedIn && <TagChip tone="success">Checked In</TagChip>}
                        <StatusBadge status={r.status} />
                      </div>
                    </div>

                    <div className="flex flex-wrap gap-2">
                      {(r.rounds || []).map((rd) => (
                        <TagChip key={rd.id}>
                          <strong>{roundLabel(rd.roundType)}</strong>
                          <Clock className="w-3 h-3" /> {formatTime12(rd.startTime)}–{formatTime12(rd.endTime)}
                          <MapPin className="w-3 h-3" /> {rd.venueName}
                        </TagChip>
                      ))}
                    </div>

                    {r.status === 'CONFIRMED' && (
                      <div className="p-3.5 rounded-[14px] bg-[#E8F6EE] border border-[#BBF7D0] text-[#166534] flex flex-wrap items-center justify-between gap-2">
                        <div className="flex items-center gap-2">
                          <ShieldCheck className="w-4 h-4 shrink-0" />
                          <span>
                            Confirmed! Portal ID:{' '}
                            <strong className="font-mono">{r.portalUsername || 'Check confirmation email'}</strong>
                          </span>
                        </div>
                        <Button to="/login" size="xs" variant="primary">Go to Test Portal →</Button>
                      </div>
                    )}

                    {r.rejectionReason && (
                      <div className="p-3 rounded-[14px] bg-[#FEECEE] border border-[#FECDD3] text-[#991B1B]">
                        Review note: {r.rejectionReason}
                      </div>
                    )}

                    {r.teamName && <p>Team · {r.teamName}. Your event team leader can open the private workspace from the registration receipt.</p>}
                  </div>
                </BoardCard>
              ))
            )}
          </div>
        )}
      </main>
      <Footer />
    </div>
  );
}
