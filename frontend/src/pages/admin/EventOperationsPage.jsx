import { useEffect, useState } from 'react';
import AdminLayout from '../../components/admin/AdminLayout';
import Standings from '../../components/common/Standings';
import PrintReport from '../../components/common/PrintReport';
import { Button, Input, Select, SurfaceCard, ToastBanner } from '../../components/ui';
import client, { formatApiError } from '../../api/client';

function WebsiteForm({ event }) {
  const base = '/api/admin/events/' + event.id + '/form';
  const [fields, setFields] = useState(null);
  const [responses, setResponses] = useState([]);
  const [error, setError] = useState('');
  const [saved, setSaved] = useState(false);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    Promise.all([client.get(base), client.get(base + '/responses')])
      .then(([form, answers]) => { setFields(form.data.fields); setResponses(answers.data); })
      .catch(err => setError(formatApiError(err, 'Unable to load this form')));
  }, [base]);

  function change(next) {
    setSaved(false);
    setFields(next);
  }
  async function save(e) {
    e.preventDefault();
    setError('');
    setBusy(true);
    setSaved(false);
    try {
      const response = await client.put(base, { fields });
      setFields(response.data.fields);
      setSaved(true);
    } catch (err) {
      setError(formatApiError(err, 'Unable to save form'));
    } finally { setBusy(false); }
  }
  return <SurfaceCard className="space-y-4 p-5 text-sm">
    <h2 className="font-bold text-lg">Website registration · {event.title}</h2>
    <p>Add up to 12 short questions after the standard registration fields. Each answer applies to one registration.
      These questions apply only to the website. Saved answers keep their original labels.</p>
    <ToastBanner tone="error" message={error} onClose={() => setError('')} />
    {saved && <p role="status" className="text-green-800">Registration form saved.</p>}
    {fields && <form onSubmit={save}>
      <fieldset disabled={busy || !!event.completedAt} className="space-y-3">
        {fields.map((field, index) => <div key={index} className="flex flex-wrap items-center gap-3">
          <Input className="flex-1 min-w-48" required maxLength={80} value={field.label}
            aria-label={'Question ' + (index + 1)} placeholder="Question label"
            onChange={e => change(fields.map((f, i) => i === index ? { ...f, label: e.target.value } : f))} />
          <label><input type="checkbox" checked={field.required}
            onChange={e => change(fields.map((f, i) => i === index ? { ...f, required: e.target.checked } : f))} /> Required</label>
          <Button variant="danger" size="sm" onClick={() => confirm('Are you sure?') && change(fields.filter((_, i) => i !== index))}>Remove</Button>
        </div>)}
        <div className="flex gap-2">
          <Button variant="secondary" disabled={fields.length >= 12} onClick={() => change([...fields, { label: '', required: false }])}>Add question</Button>
          <Button type="submit">Save form</Button>
        </div>
      </fieldset>
    </form>}
    <div className="flex items-center justify-between gap-2 border-t pt-4">
      <h3 className="font-bold">Responses ({responses.length})</h3>
      <PrintReport title={event.title + ' · Form responses'} sections={[{ title: 'Answers', columns: ['Code', 'Name', 'Question', 'Answer'],
        rows: responses.flatMap(r => Object.entries(r.answers).map(([q, a]) => [r.code, r.name, q, a])) }]} />
    </div>
    {responses.map(r => <details key={r.code} className="rounded-xl bg-slate-50 p-3">
      <summary className="cursor-pointer font-semibold">{r.name} · {r.code}</summary>
      {Object.entries(r.answers).map(([q, a]) => <p key={q} className="break-words py-1"><strong>{q}</strong> · {a || 'No answer'}</p>)}
    </details>)}
  </SurfaceCard>;
}

export default function EventOperationsPage({ leaderboard = false }) {
  const [events, setEvents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [current, setCurrent] = useState('');
  const [form, setForm] = useState(false);
  const [error, setError] = useState('');
  useEffect(() => {
    setLoading(true);
    setError('');
    setForm(false);
    client.get('/api/admin/events').then(({ data }) => {
      const available = leaderboard ? data.filter(e => e.completedAt) : data;
      setEvents(available);
      setCurrent(String(available[0]?.id ?? ''));
      if (!available.length && !leaderboard) setError('Create an event first.');
    }).catch(err => setError(formatApiError(err))).finally(() => setLoading(false));
  }, [leaderboard]);
  const event = events.find(ev => String(ev.id) === current);
  return <AdminLayout><div className="space-y-5">
    <h1 className="text-2xl font-display font-extrabold">{leaderboard ? 'Leaderboard' : 'Result Management'}</h1>
    <div className="flex flex-wrap items-center gap-2">
      {loading && <p role="status">Loading events…</p>}
      {!loading && leaderboard && !events.length && !error && <p>No completed events to display.</p>}
      {!!events.length && <Select aria-label="Select event"  className="max-w-xs" value={current} onChange={e => setCurrent(e.target.value)}>
        {events.map(ev => <option key={ev.id} value={ev.id}>{ev.title}</option>)}
      </Select>}
      {!leaderboard && <><Button variant={form ? 'secondary' : 'primary'} onClick={() => setForm(false)}>Scores &amp; winners</Button>
      <Button variant={form ? 'primary' : 'secondary'} onClick={() => setForm(true)}>Registration form</Button></>}
    </div>
    <ToastBanner tone="error" message={error} onClose={() => setError('')} />
    {event && (form ? <WebsiteForm key={current} event={event} /> : <Standings key={current} event={event} portal="admin"
      onComplete={() => setEvents(list => list.map(ev => ev.id === event.id ? { ...ev, completedAt: true } : ev))} />)}
  </div></AdminLayout>;
}
