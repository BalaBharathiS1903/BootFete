import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import AdminLayout from '../../components/admin/AdminLayout';
import client, { formatApiError } from '../../api/client';
import { Button, Input, LoadingState, Select, StatusBadge, ToastBanner } from '../../components/ui';

export default function Attendance() {
  const [events, setEvents] = useState([]);
  const [eventId, setEventId] = useState('');
  const [query, setQuery] = useState('');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [rows, setRows] = useState([]);
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const request = useRef(0);
  const load = useCallback(async () => {
    const current = ++request.current;
    setLoading(true);
    setError('');
    try {
      const [regs, choices] = await Promise.all([
        client.get('/api/admin/registrations', { params: {
          status:'CONFIRMED', eventId:eventId || undefined, query:search, page, size:15,
        }}),
        client.get('/api/admin/events'),
      ]);
      if (current !== request.current) return;
      setRows(regs.data);
      setEvents(choices.data);
    } catch (err) {
      if (current === request.current) setError(formatApiError(err));
    } finally { if (current === request.current) setLoading(false); }
  }, [page, eventId, search]);
  useEffect(() => { load(); }, [load]);

  async function mark(row) {
    const action = row.checkedIn ? 'Undo check-in for ' : 'Check in ';
    const names = row.teamMembers.length ? row.teamMembers.map(m => m.name).join(', ') : row.studentName;
    if (busy || !confirm(action + names + ' at ' + row.eventTitle + '?')) return;
    setBusy(true);
    setNotice('');
    try {
      await client.patch('/api/admin/registrations/' + row.id + '/check-in', { checkedIn:!row.checkedIn });
      setNotice('Attendance updated for ' + row.registrationCode);
      await load();
    } catch (err) { setError(formatApiError(err)); }
    finally { setBusy(false); }
  }
  return <AdminLayout><div className="space-y-5">
    <div><h1>Attendance</h1><p>Verify the roster first. Checking in a team updates all its members.</p></div>
    <form className="flex flex-wrap gap-3" onSubmit={e => { e.preventDefault(); setPage(0); setSearch(query.trim()); }}>
      <Input className="max-w-sm" type="search" placeholder="Name, roll number, registration or team ID"
        value={query} aria-label="Search attendance" onChange={e => setQuery(e.target.value)}/>
      <Select className="max-w-xs" aria-label="Filter attendance by event" value={eventId} onChange={e => { setPage(0); setEventId(e.target.value); }}>
        <option value="">All events</option>{events.map(e => <option key={e.id} value={e.id}>{e.title}</option>)}
      </Select>
      <Button type="submit">Search</Button>
      <Button variant="secondary" to="/admin/audit-logs?attendance=1">Attendance history</Button>
    </form>
    <ToastBanner tone="success" message={notice} onClose={() => setNotice('')}/>
    {loading ? <LoadingState/> : error ? <><ToastBanner tone="error" message={error}/><Button onClick={load}>Refresh roster</Button></> :
      <div className="admin-panel overflow-x-auto">
        <table className="text-left w-full">
          <thead><tr>{['Registration','Team ID','Participants','Event','Attendance','Actions'].map(h => <th key={h}>{h}</th>)}</tr></thead>
          <tbody>{rows.map(r => <tr key={r.id} className="border-t">
            <td>{r.registrationCode}</td><td>{r.teamCode || '—'}</td>
            <td>{r.teamMembers.length ? r.teamMembers.map(m => <div key={m.studentId}>{m.name} · {m.registerNo}</div>) :
              r.studentName + ' · ' + r.registerNo}</td>
            <td>{r.eventTitle}</td>
            <td>{r.checkedIn ? <><StatusBadge status="CHECKED_IN"/><small>{new Date(r.checkedInAt).toLocaleString()}</small></> : 'Not checked in'}</td>
            <td><Button size="sm" variant={r.checkedIn ? 'secondary' : 'primary'} disabled={busy} onClick={() => mark(r)}>
              {r.checkedIn ? 'Undo check-in' : 'Check in'}</Button></td>
          </tr>)}</tbody>
        </table>
        {!rows.length && <p className="text-sm text-center p-6">No confirmed registrations on this page.</p>}
      </div>}
    <div className="flex items-center gap-3 text-sm">
      <Button size="sm" variant="secondary" disabled={loading || !page} onClick={() => setPage(page-1)}>Previous</Button>
      Page {page+1}
      <Button size="sm" variant="secondary" disabled={loading || rows.length < 15} onClick={() => setPage(page+1)}>Next</Button>
      <Link className="text-teal-700" to="/admin/reports">Reports</Link>
    </div>
  </div></AdminLayout>;
}
