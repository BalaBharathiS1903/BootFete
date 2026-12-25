import { useEffect, useState } from 'react';
import AdminLayout from '../../components/admin/AdminLayout';
import { Button, DataTable, ErrorState, Input, LoadingState, Modal, Select, StatusBadge } from '../../components/ui';
import client, { formatApiError } from '../../api/client';

export default function Teams() {
  const [teams, setTeams] = useState(null);
  const [department, setDepartment] = useState('');
  const [query, setQuery] = useState('');
  const [event, setEvent] = useState('');
  const [team, setTeam] = useState(null);
  const [error, setError] = useState('');
  async function load() {
    setError('');
    try {
      const { data } = await client.get('/api/admin/registrations', { params: { view: 'teams' } });
      setTeams(data);
    } catch (err) { setError(formatApiError(err)); }
  }
  useEffect(() => { load(); }, []);
  const rows = teams?.filter(t => (!department || t.department === department) && (!event || t.events.some(e => e.title === event)) &&
    [t.teamCode,t.teamName,t.leader,t.department,t.college,...t.members].join(' ').toLowerCase().includes(query.trim().toLowerCase()));
  return <AdminLayout><div className="space-y-5">
    <div><h1>Teams</h1><p>Filter by department and event to review each team roster. Shift and payment records are unavailable.</p></div>
    {error ? <ErrorState message={error} onRetry={load}/> : !teams ? <LoadingState/> : <>
      <div className="flex flex-wrap gap-3">
        <Input className="max-w-sm" aria-label="Search teams" placeholder="Team ID, member, college or department" type="search" value={query} onChange={e => setQuery(e.target.value)}/>
        <Select className="max-w-xs" aria-label="Filter by department" value={department} onChange={e => setDepartment(e.target.value)}>
          <option value="">All departments</option>
          {[...new Set(teams.map(t => t.department).filter(Boolean))].sort().map(d => <option key={d}>{d}</option>)}
        </Select>
        <Select className="max-w-xs" aria-label="Filter by event" value={event} onChange={e => setEvent(e.target.value)}>
          <option value="">All events</option>
          {[...new Set(teams.flatMap(t => t.events.map(e => e.title)))].sort().map(title => <option key={title}>{title}</option>)}
        </Select>
      </div>
      <DataTable rows={rows} key={JSON.stringify([query, event, department])} emptyMessage="No matching teams." columns={[
        { key:'teamCode', label:'Team ID', render:t => <><strong>{t.teamCode}</strong><small>{t.teamName}</small></> },
        { key:'leader', label:'Team leader' },
        { key:'college', label:'College', render:t => t.college || '—' },
        { key:'department', label:'Department' },
        { key:'members', label:'Participants', render:t => t.members.length },
        { key:'events', label:'Events', render:t => t.events.map(e => e.title).join(', ') || '—' },
        { key:'actions', label:'Actions', render:t => <Button size="sm" variant="subtle" onClick={() => setTeam(t)}>View details</Button> },
      ]}/>
    </>}
    {team && <Modal open title={team.teamName} subtitle={team.teamCode} onClose={() => setTeam(null)}>
      <p>{team.leader} · Team leader</p><p>{team.college} · {team.department}</p>
      <h2 className="mt-5">Participants</h2><ul>{team.members.map((name,i) => <li key={i}>{name}</li>)}</ul>
      <h2 className="mt-5">Selected events</h2>
      {team.events.map((e,i) => <p className="flex justify-between items-center gap-2 py-2 border-b" key={i}>{e.title}<StatusBadge status={e.status}/></p>)}
      {!team.events.length && <p>No event registrations.</p>}
    </Modal>}
  </div></AdminLayout>;
}
