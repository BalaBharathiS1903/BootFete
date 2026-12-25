import colleges from '../data/colleges.json';
import { Clock, MapPin } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import client, { formatApiError } from '../api/client';
import { DEPARTMENTS, YEARS, formatTime12, roundLabel } from '../data/eventConfig';
import { Button, Input, Select, SurfaceCard, Textarea } from '../components/ui';
import { registrationAnswers, selectionError } from './registrationAnswers';

const draftKey = 'bootfete.department.v1';
const newStudent = () => ({
  name: '', registerNo: '', email: '', phone: '', year: YEARS[0], eventIds: [], answers: {},
});
const inputs = [
  ['name', 'Full name', 'text', 120], ['registerNo', 'Register number', 'text', 40],
  ['email', 'Email', 'email', 150], ['phone', 'Phone', 'tel', 15],
];
const label = 'grid min-w-0 gap-1 text-sm font-medium';
const card = 'p-5 sm:p-7 space-y-4';
const heading = 'text-lg font-bold text-slate-900';

function rosterIssue(members, groups) {
  for (const key of ['registerNo', 'email']) {
    const values = members.map(m => m[key].trim().toLowerCase()).filter(Boolean);
    if (new Set(values).size !== values.length) return 'Each member needs a unique register number and email.';
  }
  const empty = members.findIndex(m => !m.eventIds.length);
  if (empty >= 0) return 'Choose at least one event for member ' + (empty + 1) + '.';
  for (const { event, people } of groups) {
    if (event.eventType === 'TEAM' && (people.length < event.minTeamSize || people.length > event.maxTeamSize))
      return event.title + ' needs ' + event.minTeamSize + '–' + event.maxTeamSize + ' members.';
  }
  return '';
}

export default function DepartmentRegistration({ events, initialEvent }) {
  const [college, setCollege] = useState('');
  const [search, setSearch] = useState('');
  const matches = colleges.filter(([name, district]) =>
    (name + ' ' + district).toLowerCase().includes(search.trim().toLowerCase()));
  const [department, setDepartment] = useState('MCA');
  const [otherDepartment, setOtherDepartment] = useState('');
  const [shift, setShift] = useState('');
  const departmentName = department === 'Other' ? otherDepartment.trim() : department;
  const [members, setMembers] = useState(() => [{ ...newStudent(), eventIds: initialEvent ? [initialEvent.id] : [] }]);
  const [fields, setFields] = useState({});
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [review, setReview] = useState(false);
  const [busy, setBusy] = useState(false);
  const [results, setResults] = useState(null);
  const groups = events.map(event => ({ event, people: members.filter(m => m.eventIds.includes(event.id)) }))
    .filter(group => group.people.length);
  const ids = groups.map(g => g.event.id).join(',');
  const [retry, setRetry] = useState(0);
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    let live = true;
    setFailed(false);
    setFields({});
    if (!ids) return;
    Promise.all(ids.split(',').map(async id => {
      const { data } = await client.get('/api/public/events/' + id + '/form');
      if (!Array.isArray(data.fields)) throw new Error();
      return [id, data.fields];
    })).then(entries => { if (live) setFields(Object.fromEntries(entries)); })
      .catch(() => { if (live) setFailed(true); });
    return () => { live = false; };
  }, [ids, retry]);

  const update = (index, changes) => {
    setNotice('');
    setMembers(current => current.map((m, i) => i === index ? { ...m, ...changes } : m));
  };
  const issue = !college ? 'Select your college.'
    : !departmentName || departmentName.toLowerCase() === 'other' ? 'Enter your department name.'
    : !shift ? 'Select your shift.' : rosterIssue(members, groups);
  const ready = groups.every(g => fields[g.event.id]);
  function draft(save) {
    try {
      if (save) {
        sessionStorage.setItem(draftKey, JSON.stringify({ college, department, otherDepartment, shift, members }));
        setNotice('Draft saved in this tab. Clear it before leaving a shared device.');
      } else {
        const saved = JSON.parse(sessionStorage.getItem(draftKey));
        if (!saved) return setNotice('No saved draft in this tab.');
        const restored = saved.members.map(m => {
          const chosen = [];
          for (const id of m.eventIds) {
            const next = events.find(e => e.id === id);
            if (next && !selectionError(chosen, next)) chosen.push(next);
          }
          return { ...m, eventIds: chosen.map(e => e.id) };
        });
        setSearch('');
        setCollege(colleges.some(([name]) => name === saved.college) ? saved.college : '');
        setDepartment(saved.department);
        setOtherDepartment(saved.otherDepartment || '');
        setShift(saved.shift || '');
        setMembers(restored);
        setNotice('Draft restored. Check your choices. Closed or conflicting events were removed.');
      }
    } catch { setNotice('Draft storage is unavailable in this tab.'); }
  }
  async function submit() {
    if (busy || issue || !ready) return;
    setBusy(true);
    setError('');
    try {
      const payload = members.map(({ eventIds, answers, eventDetails = {}, ...student }) => ({
        student: { ...student, college, department: departmentName }, eventIds,
        eventDetails: Object.fromEntries(eventIds.filter(id => eventDetails[id]?.trim())
          .map(id => [id, eventDetails[id].trim()])),
        formAnswers: registrationAnswers(eventIds, fields, answers),
      }));
      const { data } = await client.post('/api/public/registrations/department', { shift, members: payload });
      setResults(data);
      try { sessionStorage.removeItem(draftKey); } catch { /* Storage may be disabled. */ }
    } catch (err) {
      setError(formatApiError(err, 'Unable to confirm registration. Check registration status before retrying.'));
    } finally { setBusy(false); }
  }

  if (results) return <SurfaceCard className={card}>
    <h2 className={heading}>Department registration submitted</h2>
    <p>Save these references. Share each private workspace link only with its event leader.</p>
    {results.map(({ registrations: [r], teamPagePath }) => <div key={r.id} className="border-t pt-3">
      <strong>{r.eventTitle}</strong> · {r.studentName} · {r.registrationCode} · {r.status}
      {teamPagePath && <Link className="block underline" target="_blank" rel="noopener noreferrer" to={teamPagePath}>Open team workspace · {r.teamCode}</Link>}
    </div>)}
    <Button to="/status">Check status</Button>
  </SurfaceCard>;

  const summary = <SurfaceCard className={card}>
    <h2 className={heading}>{review ? 'Review before submitting' : 'Event rosters'} · {members.length}/10 members</h2>
    <p className="break-words">{[college, departmentName, shift].filter(Boolean).join(' · ')}</p>
    {groups.map(({ event, people }) => <div className="border-t pt-3" key={event.id}>
      <strong>{event.title}</strong> · {people.length} selected
      {event.eventType === 'TEAM' && ' · Team size ' + event.minTeamSize + '–' + event.maxTeamSize}
      <p>{people.map((m, i) => (m.name || 'Unnamed') + (i === 0 && event.eventType === 'TEAM' ? ' (lead)' : '')).join(', ')}</p>
    </div>)}
    {issue && <p role="status" className="text-amber-800">{issue}</p>}
  </SurfaceCard>;

  if (review) return <div className="space-y-4">
    {summary}
    <SurfaceCard className={card}>
      {members.map(m => <div key={m.registerNo} className="break-words">
        <strong>{m.name} · {m.registerNo}</strong> · {m.year} · {m.email} · {m.phone}
        {events.filter(e => m.eventIds.includes(e.id)).map(e => <p key={e.id} className="whitespace-pre-wrap">
          {e.title}{m.eventDetails?.[e.id]?.trim() && ' — ' + m.eventDetails[e.id].trim()}
        </p>)}
      </div>)}
      {error && <p role="alert" className="text-red-700">{error}</p>}
      <div className="flex flex-wrap gap-3">
        <Button variant="secondary" disabled={busy} onClick={() => setReview(false)}>Edit members</Button>
        <Button disabled={busy} onClick={submit}>{busy ? 'Submitting…' : 'Submit department registration'}</Button>
      </div>
    </SurfaceCard>
  </div>;

  return <form className="space-y-5" onSubmit={e => {
    e.preventDefault();
    if (!issue && ready) { setReview(true); setError(''); window.scrollTo(0, 0); }
  }}>
    <SurfaceCard className={card}>
      <h2 className={heading}>1. College, department and shift</h2>
      <p>Enter participants only. Include yourself if competing. The first person listed for each team event leads that team and answers its questions. Select one team per event in this submission.</p>
      <p>Each student can enter up to two events. Previously saved registrations are checked on submission.</p>
      <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 xl:grid-cols-[1fr_2fr_1fr_1fr]">
        <label className={label}>Search colleges
          <Input type="search" placeholder="College name or district" value={search}
            onChange={e => setSearch(e.target.value)} />
        </label>
        <label className={label}>College Name
          <Select className="min-w-0 max-w-full" required value={college} onChange={e => { setCollege(e.target.value); setSearch(''); }}>
            <option value="">{matches.length ? 'Select a college' : 'No matching colleges'}</option>
            {college && !matches.some(([name]) => name === college) && <option value={college}>{college}</option>}
            {matches.map(([name, district]) => <option key={name} value={name}>{name} — {district}</option>)}
          </Select>
        </label>
        <label className={label}>Department<Select value={department} onChange={e => setDepartment(e.target.value)}>
          {DEPARTMENTS.map(d => <option key={d}>{d}</option>)}
        </Select></label>
        <label className={label}>Shift
          <Select required value={shift} onChange={e => setShift(e.target.value)}>
            <option value="">Select shift</option>
            <option>Shift I</option>
            <option>Shift II</option>
          </Select>
        </label>
        {department === 'Other' && <label className={label + ' sm:col-span-2'}>Department name
          <Input required maxLength={100} placeholder="Enter your department name"
            value={otherDepartment} onChange={e => setOtherDepartment(e.target.value)} />
        </label>}
      </div>
      <div className="flex gap-4 flex-wrap text-sm underline">
        <button type="button" onClick={() => draft(true)}>Save draft in this tab</button>
        <button type="button" onClick={() => draft(false)}>Restore draft</button>
        <button type="button" onClick={() => { try { sessionStorage.removeItem(draftKey); setNotice('Saved draft cleared.'); } catch { setNotice('Storage unavailable.'); } }}>Clear saved draft</button>
      </div>
      <p role="status">{notice}</p>
    </SurfaceCard>
    {members.map((m, index) => {
      const selected = events.filter(e => m.eventIds.includes(e.id));
      return <SurfaceCard key={index} className={card}>
        <div className="flex justify-between items-center">
          <h2 className={heading}>Member {index + 1} · {selected.length}/2 events</h2>
          {members.length > 1 && <button type="button" className="text-red-700" onClick={() => setMembers(members.filter(person => person !== m))}>Remove member {index + 1}</button>}
        </div>
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
          {inputs.map(([key, title, type, max]) => <label key={key} className={label}>{title}
            <Input type={type} required maxLength={max} minLength={key === 'phone' ? 10 : 1}
              value={m[key]} onChange={e => update(index, { [key]: e.target.value })} />
          </label>)}
          <label className={label}>Year<Select value={m.year} onChange={e => update(index, { year: e.target.value })}>
            {YEARS.map(y => <option key={y}>{y}</option>)}
          </Select></label>
        </div>
        <div className="flex justify-between items-center">
          <h3 className="font-bold">Choose events ({selected.length}/2 selected)</h3>
          <span className="text-xs font-semibold rounded-full bg-blue-50 px-3 py-1">Max 2 events</span>
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-3.5">
          {events.map(ev => {
            const active = selected.includes(ev);
            const people = groups.find(g => g.event === ev)?.people || [];
            const problem = !active && (selectionError(selected, ev) ||
              (ev.eventType === 'TEAM' && people.length >= ev.maxTeamSize && 'Team full'));
            return (
              <button
              key={ev.id}
              type="button"
              disabled={Boolean(problem)}
              role="checkbox" aria-checked={active}
              onClick={() => update(index, { eventIds: active ? m.eventIds.filter(id => id !== ev.id) : [...m.eventIds, ev.id] })}
              className={`disabled:cursor-not-allowed disabled:bg-slate-100 w-full text-left p-4 rounded-[18px] border transition-all flex gap-3 ${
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
                  <span className="font-display font-bold text-sm">{ev.title}</span>
                  <span
                    className={`text-[10px] font-bold px-2.5 py-0.5 rounded-full ${
                      active ? 'bg-white/20 text-white' : 'bg-white border border-[#E2E8F0] text-[#363D4E]'
                    }`}
                  >
                    {ev.eventType === 'INDIVIDUAL'
                      ? 'Individual'
                      : `Team ${ev.minTeamSize}–${ev.maxTeamSize} · ${people.length} selected`}
                  </span>
                </div>
                {problem && <span className="block text-xs text-red-800">{problem}</span>}
                <div className="space-y-1 text-[11px]">
                  {(ev.rounds || []).map((r) => (
                    <div
                      key={r.id ?? r.startTime}
                      className={`flex flex-wrap items-center justify-between gap-2 ${
                        active ? 'text-white/85' : 'text-[#525E72]'
                      }`}
                    >
                      <span className="inline-flex items-center gap-1">
                        <Clock className="w-3 h-3" /> {roundLabel(r.roundType)}: {formatTime12(r.startTime)}–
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
        {selected.map(ev => <label key={ev.id} className={label}>
          Event Details · {ev.title} (optional)
          <Textarea rows={2} maxLength={500} placeholder="Enter extra details for this event"
            value={m.eventDetails?.[ev.id] || ''}
            onChange={e => update(index, { eventDetails: { ...m.eventDetails, [ev.id]: e.target.value } })} />
          <span className="text-right text-xs text-slate-500">{m.eventDetails?.[ev.id]?.length || 0}/500</span>
        </label>)}
        {selected.filter(ev => ev.eventType !== 'TEAM' || groups.find(g => g.event === ev).people[0] === m)
          .map(ev => fields[ev.id]?.map(({ label: title, required }) => <label key={ev.id + title} className={label}>
            {ev.title} · {title} {required && '*'}
            <Input required={required} maxLength={300} value={m.answers[ev.id]?.['q:' + title] || ''}
              onChange={e => update(index, { answers: { ...m.answers, [ev.id]: { ...m.answers[ev.id], ['q:' + title]: e.target.value } } })} />
          </label>))}
      </SurfaceCard>;
    })}
    {members.length < 10 && <Button type="button" variant="secondary" onClick={() => setMembers([...members, newStudent()])}>+ Add member ({members.length}/10)</Button>}
    {summary}
    {failed && <p role="alert">Unable to load questions. <button type="button" className="underline" onClick={() => setRetry(n => n + 1)}>Retry</button></p>}
    <Button type="submit" disabled={!!issue || !ready}>Review registration</Button>
  </form>;
}
