import { useCallback, useEffect, useState } from 'react';
import client, { formatApiError } from '../../api/client';
import { Button, DataTable, Input, Modal, SurfaceCard, TagChip, ToastBanner } from '../ui';
import PrintReport from './PrintReport';

export default function Standings({ event, portal, onComplete = undefined }) {
  const participant = portal === 'student';
  const [data, setData] = useState(null);
  const [entry, setEntry] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [confirmation, setConfirmation] = useState(false);
  const base = '/api/' + portal + '/events/' + event.id;
  const load = useCallback(async () => {
    setError('');
    try {
      const res = await client.get(base + '/standings');
      setData(res.data);
    } catch (err) {
      setError(formatApiError(err, 'Unable to load standings'));
    }
  }, [base]);

  useEffect(() => { load(); }, [load]);

  const save = async (e) => {
    e.preventDefault();
    if (busy) return;
    setBusy(true);
    setError('');
    try {
      if (confirmation) {
        await client.post(base + '/complete');
        onComplete?.();
      } else {
        await client.put(base + '/entries/' + entry.id, entry.scores);
      }
      setEntry(null);
      setConfirmation(false);
      await load();
    } catch (err) {
      setError(formatApiError(err, 'Unable to save results'));
    } finally {
      setBusy(false);
    }
  };

  const message = <ToastBanner tone="error" message={error} onClose={() => setError('')} />;
  if (!data) return <div>{error ? <>{message}<Button onClick={load}>Retry</Button></> : 'Loading standings…'}</div>;
  const sections = [
    { title: 'Winners', columns: ['Place', 'Name'], rows: data.winners.map(w => [w.place, w.name]) },
    ...data.boards.map(board => ({ title: board.title, columns: ['Rank', 'Name', 'Points'],
      rows: board.rows.map(r => [r.rank, r.name, r.score]) }))
  ];
  const rounds = (event.rounds ?? []).flatMap(r => r.roundType === 'PRELIMS_MAINS' ? ['PRELIMS', 'FINALS'] : [r.roundType]);
  const editing = !participant && !data.completedAt;
  const inputs = [['prelims', 'Prelims score'], ['finals', 'Mains score'], ['place', 'Winner place']];
  return <SurfaceCard className="space-y-4 p-5 text-sm">
    <div className="flex flex-wrap justify-between items-center gap-3">
      <h2 className="font-bold text-lg">{event.title} · Standings</h2>
      {data.completedAt && <TagChip tone="success">Event completed</TagChip>}
      <div className="flex flex-wrap gap-2">
        <Button variant="secondary" size="sm" onClick={load}>Refresh</Button>
        <PrintReport title={event.title + (editing ? ' · Staff preview' : ' · Results')} sections={sections}/>
      </div>
    </div>
    {!entry && !confirmation && message}
    {editing && <p>Enter scores per registration. Equal scores share a rank. Assign winner places separately, then complete the event to publish them.</p>}
    {editing && <div className="max-h-96 overflow-auto">
      <table className="w-full text-left text-xs">
        <thead className="sticky top-0 bg-slate-100"><tr>{['Entry', 'Team ID', 'Prelims', 'Mains', 'Place', 'Actions'].map(h => <th key={h} className="p-3">{h}</th>)}</tr></thead>
        <tbody>{data.entries.map(r => <tr key={r.id} className="border-b border-slate-200">
          <td className="p-3"><strong>{r.name}</strong><div>{r.code}</div></td><td>{r.teamCode || '—'}</td>
          {inputs.map(([k]) => <td key={k} className="p-3">{r.scores[k] ?? '—'}</td>)}
          <td><Button size="xs" variant="subtle" onClick={() => { setError(''); setEntry(r); }}>Edit entry</Button></td>
        </tr>)}</tbody>
      </table>
      {!data.entries.length && <p className="p-3">Confirmed registrations will appear here.</p>}
    </div>}
    {portal === 'admin' ? <div className="space-y-4">
      {[{title:'Winners', rows:data.winners}, ...data.boards].map((board,i) => !!board.rows.length &&
        <section className="space-y-2" key={i}>
          <h3 className="font-semibold">{board.title}</h3>
          <DataTable rows={board.rows} columns={[
            {key:i ? 'rank' : 'place',label:i ? 'Rank' : 'Place'},
            {key:'teamCode',label:'Team ID',render:r => r.teamCode || '—'},
            {key:'name',label:'Participant / team'},
            ...(i ? [{key:'score',label:'Points'}] : []),
          ]}/>
        </section>)}
    </div> : <div className="grid gap-3 sm:grid-cols-2">
      {sections.map((s, idx) => s.rows.length > 0 && <div key={idx} className="rounded-xl bg-slate-50 p-4">
        <h3 className="font-bold">{s.title}</h3>
        <ol>{s.rows.map(([rank, name, score], i) => <li key={i} className="py-2 border-b flex gap-3">
          <strong>#{rank}</strong><span className="flex-1">{name}</span>{score != null && <span>{score} pts</span>}
        </li>)}</ol>
      </div>)}
    </div>}
    {!sections.some(s => s.rows.length) && <p>No results available yet.</p>}
    {editing && <Button onClick={() => { setError(''); setConfirmation(true); }}>Complete event</Button>}
    <Modal open={!!entry || confirmation} title={confirmation ? 'Complete ' + event.title + '?' : entry?.name}
      onClose={() => { if (!busy) { setEntry(null); setConfirmation(false); setError(''); } }}>
      <form onSubmit={save} className="space-y-4">
        {message}
        {confirmation ? <p>This closes registration, locks results and publishes standings to confirmed participants.
          {data.winners.length ? ' Winners selected: ' + data.winners.map(w => '#' + w.place + ' ' + w.name).join(', ') : ' No winners have been selected.'}
          {' '}This action cannot be undone here.</p> :
          inputs.map(([key, label]) => (key === 'place' || rounds.includes(key.toUpperCase())) &&
            <label className="block" key={key}>{label}
              <Input type="number" min={key === 'place' ? 1 : 0} max={2147483647} step={1}
                placeholder="Leave blank to clear" value={entry?.scores[key] ?? ''}
                onChange={e => setEntry({ ...entry, scores: { ...entry.scores,
                  [key]: e.target.value === '' ? null : Number(e.target.value) } })} />
            </label>)}
        <Button type="submit" disabled={busy}>{confirmation ? 'Close and publish' : 'Save entry'}</Button>
      </form>
    </Modal>
  </SurfaceCard>;
}
