import { useEffect, useMemo, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import {
  CheckCircle2,
  Clock,
  Copy,
  ExternalLink,
  MapPin,
  Plus,
  Trash2,
  Users,
} from 'lucide-react';
import { registrationAnswers, selectionError } from './registrationAnswers';
import Navbar from '../components/common/Navbar';
import Footer from '../components/common/Footer';
import client, { formatApiError, getStoredUser } from '../api/client';
import { DEPARTMENTS, YEARS, formatTime12 } from '../data/eventConfig';
import {
  BoardCard,
  Button,
  ErrorState,
  Field,
  Input,
  LoadingState,
  Select,
  StatusBadge,
  SurfaceCard,
  TagChip,
  ToastBanner,
} from '../components/ui';

const emptyMember = () => ({
  name: '',
  registerNo: '',
  college: 'Bishop Heber College',
  department: 'MCA',
  year: 'I MCA',
  email: '',
  phone: '',
});

export default function RegisterPage() {
  const [searchParams] = useSearchParams();
  const [existing,setExisting] = useState([]);
  const [events, setEvents] = useState([]);
  const [loadingEvents, setLoadingEvents] = useState(true);
  const [eventsFailed, setEventsFailed] = useState(false);
  const [eventRetry, setEventRetry] = useState(0);

  const [form, setForm] = useState({
    name: '',
    registerNo: '',
    college: 'Bishop Heber College',
    department: 'MCA',
    year: 'I MCA',
    email: '',
    phone: '',
    teamName: '',
    teamCode: '',
  });
  const [selectedEventIds, setSelectedEventIds] = useState([]);
  const [fields, setFields] = useState({});
  const [answers, setAnswers] = useState({});
  const [formIssue, setFormIssue] = useState('');
  const [retry, setRetry] = useState(0);
  const formsReady = selectedEventIds.every(id => Array.isArray(fields[id]));

  useEffect(() => {
    let active = true;
    setFormIssue('');
    setFields({});
    if (!selectedEventIds.length) return;
    Promise.all(selectedEventIds.map(async id => {
      const { data } = await client.get('/api/public/events/' + id + '/form');
      if (!Array.isArray(data.fields)) throw new Error('Invalid registration form');
      return [id, data.fields];
    })).then(forms => {
      if (active) setFields(Object.fromEntries(forms));
    }).catch(() => {
      if (active) setFormIssue('Unable to load event questions. Check that registration is still open.');
    });
    return () => { active = false; };
  }, [selectedEventIds, retry]);

  const [members, setMembers] = useState([]);

  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [result, setResult] = useState(null);
  const [copiedUrl, setCopiedUrl] = useState(false);

  useEffect(() => {
    let active = true;
    setLoadingEvents(true);
    setEventsFailed(false);
    const preselect = searchParams.get('event');
    Promise.all([client.get('/api/public/events'), getStoredUser()?.role==='STUDENT'
      ? client.get('/api/student/dashboard').then(res=>res.data.activeSlots || []) : Promise.resolve([])])
      .then(([res,slots]) => {
        if (!active) return;
        setExisting(slots);
        const list = Array.isArray(res.data) ? res.data.filter(ev => ev.isOpen) : [];
        setEvents(list);
        if (preselect) {
          const match = list.find(
            (e) => String(e.id) === String(preselect) || e.title.toLowerCase() === preselect.toLowerCase()
          );
          if (match && !selectionError([],match,slots)) setSelectedEventIds([match.id]);
        }
      })
      .catch(() => { if (active) setEventsFailed(true); })
      .finally(() => { if (active) setLoadingEvents(false); });
    return () => { active = false; };
  }, [searchParams, eventRetry]);

  const selectedEvents = useMemo(
    () => events.filter((e) => selectedEventIds.includes(e.id)),
    [events, selectedEventIds]
  );

  const requiresTeamDetails = useMemo(
    () => selectedEvents.some((e) => e.eventType === 'TEAM' || e.maxTeamSize > 1),
    [selectedEvents]
  );

  const maxAllowedMembers = useMemo(() => {
    const teamEvents = selectedEvents.filter((e) => e.maxTeamSize > 1);
    if (teamEvents.length === 0) return 0;
    return Math.min(...teamEvents.map((e) => e.maxTeamSize)) - 1;
  }, [selectedEvents]);

  const minRequiredMembers = useMemo(() => {
    const teamEvents = selectedEvents.filter((e) => e.eventType === 'TEAM' && e.minTeamSize > 1);
    if (teamEvents.length === 0) return 0;
    return Math.max(...teamEvents.map((e) => e.minTeamSize - 1));
  }, [selectedEvents]);

  const toggleEvent = (id) => {
    setError('');
    if (selectedEventIds.includes(id)) {
      setSelectedEventIds(selectedEventIds.filter(x => x !== id));
      return;
    }
    const problem = selectionError(selectedEvents, events.find(event => event.id === id),existing);
    if (problem) return setError(problem);
    setSelectedEventIds([...selectedEventIds, id]);
  };

  useEffect(() => {
    if (!requiresTeamDetails) {
      setMembers([]);
      return;
    }
    if (minRequiredMembers > members.length) {
      setMembers((prev) => [
        ...prev,
        ...Array.from({ length: minRequiredMembers - prev.length }, emptyMember),
      ]);
    } else if (maxAllowedMembers >= 0 && members.length > maxAllowedMembers) {
      setMembers((prev) => prev.slice(0, maxAllowedMembers));
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [requiresTeamDetails, minRequiredMembers, maxAllowedMembers]);

  const updateMember = (idx, key, val) => {
    setMembers((prev) => prev.map((m, i) => (i === idx ? { ...m, [key]: val } : m)));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (selectedEventIds.length === 0) {
      setError('Select at least 1 event (maximum 2 events).');
      return;
    }

    if (!formsReady || submitting) return;
    setSubmitting(true);
    try {
      const payload = {
        ...form,
        eventIds: selectedEventIds,
        formAnswers: registrationAnswers(selectedEventIds, fields, answers),
        teamName: requiresTeamDetails ? form.teamName.trim() || `${form.name.trim()} Squad` : null,
        teamCode: requiresTeamDetails ? form.teamCode.trim() || null : null,
        members: requiresTeamDetails && !form.teamCode.trim() ? members : [],
      };
      const res = await client.post('/api/public/registrations', payload);
      setResult(res.data);
      window.scrollTo({ top: 0, behavior: 'smooth' });
    } catch (err) {
      setError(formatApiError(err, 'Registration failed. Please check details and time clashes.'));
    } finally {
      setSubmitting(false);
    }
  };

  const copyTeamUrl = () => {
    if (!result?.teamPagePath) return;
    navigator.clipboard.writeText(`${window.location.origin}${result.teamPagePath}`);
    setCopiedUrl(true);
    setTimeout(() => setCopiedUrl(false), 2000);
  };

  if (result) {
    const teamUrl = result.teamPagePath ? `${window.location.origin}${result.teamPagePath}` : null;
    return (
      <div className="min-h-screen ice-canvas flex flex-col">
        <Navbar />
        <main className="flex-1 w-full px-4 sm:px-8 lg:px-12 py-10">
          <SurfaceCard className="p-8 space-y-6">
            <div className="flex items-center gap-3.5">
              <div className="w-12 h-12 rounded-full bg-[#E8F6EE] text-[#166534] flex items-center justify-center shrink-0">
                <CheckCircle2 className="w-6 h-6" />
              </div>
              <div>
                <h1 className="font-display font-extrabold text-2xl text-[#1E2432]">
                  Registration Submitted
                </h1>
                <p className="text-xs text-[#525E72]">
                  Your registration is pending. Sign in with your email to edit it before review. The Event Head will review your entry.
                </p>
              </div>
            </div>

            {teamUrl && (
              <div className="p-4 rounded-[18px] bg-[#F4F7FC] border border-[#E2E8F0] space-y-2.5">
                <div className="text-xs font-bold text-[#1E2432] flex items-center justify-between gap-2">
                  <span>Unique Team Lead Workspace URL</span>
                  {result.teamCode && <TagChip tone="obsidian">{result.teamCode}</TagChip>}
                </div>
                <div className="flex flex-wrap items-center gap-2">
                  <code className="flex-1 text-xs bg-white px-3.5 py-2 rounded-[12px] border border-[#E2E8F0] break-all">
                    {teamUrl}
                  </code>
                  <Button size="sm" onClick={copyTeamUrl}>
                    <Copy className="w-3.5 h-3.5" /> {copiedUrl ? 'Copied!' : 'Copy Link'}
                  </Button>
                  <Button to={result.teamPagePath} variant="secondary" size="sm">
                    Open Team Page <ExternalLink className="w-3.5 h-3.5" />
                  </Button>
                </div>
              </div>
            )}

            <div className="space-y-3">
              {(result.registrations || []).map((reg) => (
                <BoardCard key={reg.id} accent="info">
                  <div className="space-y-2">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div>
                        <span className="font-display font-bold text-base text-[#1E2432]">{reg.eventTitle} · ₹{reg.price ?? 150}</span>
                        <span className="ml-2 font-mono text-xs text-[#525E72]">{reg.registrationCode}</span>
                      </div>
                      <StatusBadge status={reg.status} />
                    </div>
                    <div className="flex flex-wrap gap-1.5">
                      {(reg.rounds || []).map((r) => (
                        <TagChip key={r.id}>
                          {r.roundType}: {formatTime12(r.startTime)}–{formatTime12(r.endTime)} · {r.venueName}
                        </TagChip>
                      ))}
                    </div>
                  </div>
                </BoardCard>
              ))}
            </div>

            <div className="flex flex-wrap gap-3 pt-2">
              <Button to="/status">Track Approval Status</Button>
              <Button
                variant="secondary"
                onClick={() => {
                  setResult(null);
                  setSelectedEventIds([]);
                  setAnswers({});
                  setMembers([]);
                }}
              >
                New Registration
              </Button>
            </div>
          </SurfaceCard>
        </main>
        <Footer />
      </div>
    );
  }

  return (
    <div className="min-h-screen ice-canvas flex flex-col">
      <Navbar />
      <main className="flex-1 w-full px-4 sm:px-8 lg:px-12 py-10 space-y-6">
        <SurfaceCard className="p-6 sm:p-8 flex flex-wrap items-center justify-between gap-4">
          <div>
            <TagChip tone="success">Registration · Instant Clash Check</TagChip>
            <h1 className="font-display font-extrabold text-3xl text-[#1E2432] mt-2">
              BOOTFETE 2027 Registration
            </h1>
            <p className="text-xs sm:text-sm text-[#525E72] mt-1">
              Select up to 2 non-overlapping events. All rounds across every team member are verified atomically.
            </p>
          </div>
          <Button to="/schedule" variant="secondary">Compare Round Schedule</Button>
        </SurfaceCard>

        <ToastBanner tone="error" message={error} onClose={() => setError('')} />

        <form onSubmit={handleSubmit} className="space-y-6">
          <SurfaceCard className="p-6 sm:p-8 space-y-4">
            <div className="flex items-center justify-between">
              <h2 aria-live="polite" className="font-display font-bold text-lg text-[#1E2432]">
                1. Choose Events ({selectedEventIds.length}/2 Selected)
              </h2>
              <TagChip tone="info">Max 2 Events</TagChip>
            </div>

            {loadingEvents ? (
              <LoadingState message="Loading available events..." />
            ) : eventsFailed ? (
              <ErrorState title="Couldn’t load events" message="Check your connection and try again. Your details will stay here."
                onRetry={() => setEventRetry(n => n + 1)} />
            ) : events.length === 0 ? (
              <p role="status">No events are open for registration right now. Please check back later.</p>
            ) : (
              <div className="grid sm:grid-cols-2 xl:grid-cols-4 gap-3.5">
                {events.map((ev) => {
                  const active = selectedEventIds.includes(ev.id);
                  const problem = !active && selectionError(selectedEvents, ev,existing);
                  return (
                    <button
                      key={ev.id}
                      type="button"
                      disabled={Boolean(problem)}
                      aria-pressed={active}
                      onClick={() => toggleEvent(ev.id)}
                      className={`disabled:cursor-not-allowed disabled:bg-slate-100 text-left p-4 rounded-[18px] border transition-all flex gap-3 ${
                        active
                          ? 'bg-[#363D4E] text-white border-[#363D4E] shadow-soft'
                          : 'bg-[#F4F7FC] text-[#1E2432] border-[#E2E8F0] hover:bg-white hover:border-[#CBD5E1]'
                      }`}
                    >
                      <div
                        aria-hidden="true"
                        className={`w-1 rounded-full shrink-0 ${active ? 'bg-white' : 'bg-[#363D4E]'}`}
                      />
                      <div className="flex-1 min-w-0 space-y-2">
                        <div className="flex items-center justify-between gap-2">
                          <span className="font-display font-bold text-sm">{ev.title} · ₹{ev.price ?? 150}</span>
                          <span
                            className={`text-[10px] font-bold px-2.5 py-0.5 rounded-full ${
                              active ? 'bg-white/20 text-white' : 'bg-white border border-[#E2E8F0] text-[#363D4E]'
                            }`}
                          >
                            {ev.eventType === 'INDIVIDUAL'
                              ? 'Individual'
                              : `Team ${ev.minTeamSize}-${ev.maxTeamSize}`}
                          </span>
                        </div>
                        {problem && <span className="block text-xs text-red-800">{problem}</span>}
                        <div className="space-y-1 text-[11px]">
                          {(ev.rounds || []).map((r) => (
                            <div
                              key={r.id}
                              className={`flex items-center justify-between gap-2 ${
                                active ? 'text-white/85' : 'text-[#525E72]'
                              }`}
                            >
                              <span className="inline-flex items-center gap-1">
                                <Clock className="w-3 h-3" /> {r.roundType}: {formatTime12(r.startTime)}–
                                {formatTime12(r.endTime)}
                              </span>
                              <span className="inline-flex items-center gap-1">
                                <MapPin className="w-3 h-3" /> {r.venueName}
                              </span>
                            </div>
                          ))}
                        </div>
                      </div>
                    </button>
                  );
                })}
              </div>
            )}
          </SurfaceCard>

          <SurfaceCard className="p-6 sm:p-8 space-y-5">
            <h2 className="font-display font-bold text-lg text-[#1E2432]">
              2. {requiresTeamDetails ? 'Team Leader / Primary Participant Details' : 'Student Details'}
            </h2>

            <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-4">
              <Field id="reg-name" label="Full Name" required>
                <Input
                  id="reg-name"
                  autoComplete="name"
                  required
                  value={form.name}
                  onChange={(e) => setForm({ ...form, name: e.target.value })}
                  placeholder="e.g. Arun Kumar"
                />
              </Field>
              <Field id="reg-roll" label="Roll / Register No" required>
                <Input
                  id="reg-roll"
                  required
                  value={form.registerNo}
                  onChange={(e) => setForm({ ...form, registerNo: e.target.value })}
                  placeholder="e.g. 26MCA001"
                  className="font-mono uppercase"
                />
              </Field>
              <Field id="reg-email" label="Email Address" required>
                <Input
                  id="reg-email"
                  autoComplete="email"
                  type="email"
                  required
                  value={form.email}
                  onChange={(e) => setForm({ ...form, email: e.target.value })}
                  placeholder="arun@bhc.edu.in"
                />
              </Field>
              <Field id="reg-phone" label="Mobile Number" required>
                <Input
                  id="reg-phone"
                  type="tel"
                  autoComplete="tel"
                  required
                  value={form.phone}
                  onChange={(e) => setForm({ ...form, phone: e.target.value })}
                  placeholder="9876543210"
                />
              </Field>
              <Field id="reg-dept" label="Department" required>
                <Select
                  id="reg-dept"
                  value={form.department}
                  onChange={(e) => setForm({ ...form, department: e.target.value })}
                >
                  {DEPARTMENTS.map((d) => (
                    <option key={d} value={d}>
                      {d}
                    </option>
                  ))}
                </Select>
              </Field>
              <Field id="reg-year" label="Year of Study" required>
                <Select
                  id="reg-year"
                  value={form.year}
                  onChange={(e) => setForm({ ...form, year: e.target.value })}
                >
                  {YEARS.map((y) => (
                    <option key={y} value={y}>
                      {y}
                    </option>
                  ))}
                </Select>
              </Field>
              <Field id="reg-college" label="College Name" className="sm:col-span-2 lg:col-span-3">
                <Input
                  id="reg-college"
                  value={form.college}
                  onChange={(e) => setForm({ ...form, college: e.target.value })}
                />
              </Field>
            </div>
          </SurfaceCard>

          {requiresTeamDetails && (
            <SurfaceCard className="p-6 sm:p-8 space-y-5">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <div>
                  <h2 className="font-display font-bold text-lg text-[#1E2432] flex items-center gap-2">
                    <Users className="w-5 h-5 text-[#363D4E]" /> 3. Team Configuration
                  </h2>
                  <p className="text-xs text-[#525E72]">
                    Required extra teammates: {minRequiredMembers} · Max extra teammates: {maxAllowedMembers}. Every teammate is clash-checked individually.
                  </p>
                </div>
                {!form.teamCode.trim() && members.length < maxAllowedMembers && (
                  <Button variant="subtle" size="sm" onClick={() => setMembers((prev) => [...prev, emptyMember()])}>
                    <Plus className="w-3.5 h-3.5" /> Add Team Member
                  </Button>
                )}
              </div>

              <div className="grid sm:grid-cols-2 gap-4">
                <Field id="reg-team-name" label="Team Name" required={!form.teamCode.trim()}>
                  <Input
                    id="reg-team-name"
                    required={!form.teamCode.trim()}
                    value={form.teamName}
                    onChange={(e) => setForm({ ...form, teamName: e.target.value })}
                    placeholder="e.g. ByteBuilders"
                  />
                </Field>
                <Field id="reg-team-code" label="Existing Team Code (optional)">
                  <Input
                    id="reg-team-code"
                    value={form.teamCode}
                    onChange={(e) => setForm({ ...form, teamCode: e.target.value })}
                    placeholder="TM-2027-XXXXX"
                    className="font-mono uppercase"
                  />
                </Field>
              </div>

              {form.teamCode.trim() ? <p>The saved roster will be used. Enter the team leader’s registered email and roll number above.</p> : members.map((m, idx) => (
                <BoardCard key={idx} accent="obsidian">
                  <div className="space-y-3">
                    <div className="flex items-center justify-between">
                      <span className="text-xs font-bold text-[#1E2432]">Team Member #{idx + 2}</span>
                      {members.length > minRequiredMembers && (
                        <Button
                          size="xs"
                          variant="danger"
                          onClick={() => setMembers((prev) => prev.filter((_, i) => i !== idx))}
                        >
                          <Trash2 className="w-3.5 h-3.5" /> Remove
                        </Button>
                      )}
                    </div>
                    <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-3">
                      <Input
                        required
                        aria-label={`Member ${idx + 2} name`}
                        value={m.name}
                        onChange={(e) => updateMember(idx, 'name', e.target.value)}
                        placeholder="Full Name *"
                        className="text-xs"
                      />
                      <Input
                        required
                        aria-label={`Member ${idx + 2} roll number`}
                        value={m.registerNo}
                        onChange={(e) => updateMember(idx, 'registerNo', e.target.value)}
                        placeholder="Roll No *"
                        className="text-xs font-mono uppercase"
                      />
                      <Input
                        required
                        type="email"
                        aria-label={`Member ${idx + 2} email`}
                        value={m.email}
                        onChange={(e) => updateMember(idx, 'email', e.target.value)}
                        placeholder="Email *"
                        className="text-xs"
                      />
                      <Input
                        required
                        aria-label={`Member ${idx + 2} phone`}
                        type="tel"
                        value={m.phone}
                        onChange={(e) => updateMember(idx, 'phone', e.target.value)}
                        placeholder="Phone *"
                        className="text-xs"
                      />
                      <Select
                        aria-label={`Member ${idx + 2} department`}
                        value={m.department}
                        onChange={(e) => updateMember(idx, 'department', e.target.value)}
                        className="text-xs"
                      >
                        {DEPARTMENTS.map((d) => (
                          <option key={d} value={d}>{d}</option>
                        ))}
                      </Select>
                      <Select
                        aria-label={`Member ${idx + 2} year`}
                        value={m.year}
                        onChange={(e) => updateMember(idx, 'year', e.target.value)}
                        className="text-xs"
                      >
                        {YEARS.map((y) => (
                          <option key={y} value={y}>{y}</option>
                        ))}
                      </Select>
                    </div>
                  </div>
                </BoardCard>
              ))}
            </SurfaceCard>
          )}

          {formIssue ? <div role="alert" className="flex flex-wrap items-center gap-3 text-sm text-red-700">
            {formIssue}
            <Button variant="secondary" onClick={() => setRetry(n => n + 1)}>Retry</Button>
          </div> : !formsReady && <LoadingState message="Loading event questions…" />}
          {selectedEvents.map(({ id, title }) => fields[id]?.length > 0 && (
            <SurfaceCard key={id} className="p-6 sm:p-8 space-y-4">
              <h2 className="font-display font-bold text-lg">{title} · Event questions</h2>
              {fields[id].map(({ label, required }) => (
                <label key={label} className="block space-y-1 text-sm font-medium break-words">
                  <span>{label} {required ? '(required)' : '(optional)'}</span>
                  <Input required={required} maxLength={300} value={answers[id]?.['q:' + label] ?? ''}
                    onChange={e => {
                      const value = e.target.value;
                      setAnswers(prev => ({ ...prev, [id]: { ...prev[id], ['q:' + label]: value } }));
                    }} />
                </label>
              ))}
            </SurfaceCard>
          ))}

          <div className="flex flex-wrap items-center justify-between gap-4">
            <p className="text-xs text-[#525E72]">
              Your User ID arrives by email after Event Head confirmation.
            </p>
            <Button type="submit" size="lg" aria-busy={submitting}
              disabled={submitting || loadingEvents || eventsFailed || !selectedEvents.length || !formsReady}>
              {submitting ? <>Submitting registration…</> : 'Submit registration'}
            </Button>
          </div>
        </form>
      </main>
      <Footer />
    </div>
  );
}
