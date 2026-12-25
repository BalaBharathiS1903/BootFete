import { useCallback, useEffect, useState } from 'react';
import AdminLayout from '../../components/admin/AdminLayout';
import { StatusBadge, Input, Button, DataTable, LoadingState, Modal, Select, ToastBanner, ErrorState } from '../../components/ui';
import client, { formatApiError } from '../../api/client';

const studentFields = { name:'Name', registerNo:'Register number', college:'College', department:'Department', year:'Academic year', email:'Email', phone:'Phone' };
const accountFields = { email:'Email', fullName:'Full name', staffCode:'Register number', department:'Department', phone:'Phone' };

export function Editor({ kind, item, close, refresh }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const account = kind === 'users';
  const profile = item.profile || item;
  const save = async e => {
    e.preventDefault();
    if (busy) return;
    const data = new FormData(e.currentTarget);
    /** @type {Record<string, FormDataEntryValue | number | number[] | boolean>} */
    const body = Object.fromEntries(data);
    setBusy(true);
    try {
      const path = '/api/admin/' + kind;
      if (item.id) await client.put(path+'/'+item.id, body);
      else await client.post(path,body);
      close();
      await refresh();
    } catch (err) { setError(formatApiError(err)); }
    finally { setBusy(false); }
  };
  return <Modal open onClose={() => !busy && close()} title={account ? 'Edit user' : 'Edit student'}>
    <form className="space-y-4 text-sm" onSubmit={save}>
        {account && <p>@{item.username} · {item.email}</p>}
        {Object.entries(account ? accountFields : studentFields).map(([key,label]) =>
          <label key={key} className="block">{label}<Input name={key} disabled={account && item.role==='STUDENT' && key==='email'} type={key==='email'?'email':'text'}
            defaultValue={profile[key] || ''} required={account ? key==='fullName' : key!=='college'}/></label>)}
      <ToastBanner tone="error" message={error}/>
      <Button type="submit" disabled={busy}>{busy?'Saving…':'Save changes'}</Button>
    </form>
  </Modal>;
}

export default function Directory({kind}) {
  const [rows,setRows] = useState([]);
  const [loading,setLoading] = useState(true);
  const [error,setError] = useState('');
  const [message,setMessage] = useState('');
  const [search,setSearch] = useState('');
  const [filter,setFilter] = useState('');
  const [edit,setEdit] = useState(null);
  const [view,setView] = useState(null);
  const load = useCallback(async () => {
    setError('');
    setLoading(true);
    try {
      const list = await client.get('/api/admin/'+kind);
      setRows(list.data);
    } catch (err) { setError(formatApiError(err)); }
    finally { setLoading(false); }
  }, [kind]);
  useEffect(() => { load(); }, [load]);
  const attendance = p => p.checkedIn ? 'Checked in' : p.status === 'CONFIRMED' ? 'Not checked in' : '—';
  const details = row => ({
    ...Object.fromEntries(Object.entries(studentFields).map(([key,label]) => [label,row.profile[key]])),
    'Events, approvals and teams':row.registrations.join('\n'),
    'Attendance':row.participation.map(p => p.event + ' · ' + attendance(p)).join('\n') || '—',
    'Test history':row.history.join('\n') || 'No attempts',
  });
  const filtered = rows.filter(row => (!filter || (row.participation.some(p => p.status === filter)))
    && Object.values(details(row)).join(' ').toLowerCase().includes(search.trim().toLowerCase()));
  function download() {
    const csv = [Object.keys(details(filtered[0])),...filtered.map(r => Object.values(details(r)))]
      .map(line => line.map(cell => '"' + String(cell || '').replace(/^([\s]*[=+@-])/, "'$1").replaceAll('"','""') + '"').join(',')).join('\r\n');
    const a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob(['\uFEFF',csv],{type:'text/csv;charset=utf-8'}));
    a.download = 'students.csv';
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href),1000);
  }
  return <AdminLayout><section className="space-y-5">
    <h1 className="text-2xl font-display font-extrabold">Participants</h1>
    <p>Attendance is listed by event. Payment records are unavailable.</p>
    <div className="flex flex-wrap gap-3">
      <Input className="max-w-xs" aria-label="Search directory" placeholder="Search directory" value={search} onChange={e => setSearch(e.target.value)}/>
      <Select className="max-w-xs" aria-label="Filter by status" value={filter} onChange={e => setFilter(e.target.value)}>
        <option value="">All statuses</option>
        {([...new Set(rows.flatMap(r => r.participation.map(p => p.status)))]).map(s => <option key={s}>{s}</option>)}
      </Select>
      <Button disabled={!filtered.length} onClick={download}>Export CSV</Button>
    </div>
    <ToastBanner tone="success" message={message} onClose={() => setMessage('')}/>
    {loading ? <LoadingState/> : error ? <ErrorState message={error} onRetry={load}/> :
      <DataTable key={search + filter} rows={filtered} columns={[
        {key:'name',label:'Participant name',render:r => <strong>{r.profile.name}</strong>},
        {key:'registerNo',label:'Participant ID',render:r => r.profile.registerNo},
        {key:'teams',label:'Team ID',render:r => [...new Set(r.participation.map(p => p.teamCode).filter(Boolean))].join(', ') || '—'},
        {key:'college',label:'College',render:r => r.profile.college || '—'},
        {key:'department',label:'Department',render:r => r.profile.department},
        {key:'events',label:'Selected events',render:r => r.participation.map((p,i) =>
          <div key={i} className="py-1 min-w-36">{p.event} <StatusBadge status={p.status}/></div>)},
        {key:'attendance',label:'Attendance',render:r => r.participation.map((p,i) =>
          <div className="py-1 min-w-32" key={i}>{p.event}<small>{attendance(p)}</small></div>)},
        {key:'actions', label:'Actions',render:r => <div className="flex gap-2">
          <Button size="xs" variant="secondary" onClick={() => setView(r)}>View details</Button>
          <Button size="xs" onClick={() => setEdit(r)}>Edit</Button>
          {<Button size="xs" variant="danger" onClick={async()=>{
            if (!confirm('Archive the profile of ' + r.profile.name + '?')) return;
            try { await client.delete('/api/admin/'+kind+'/'+r.id); await load(); }
            catch(err){setError(formatApiError(err));}
          }}>Delete</Button>}</div>}
      ]}/>}
    {view && <Modal open title="Student profile" onClose={() => setView(null)}>
      {Object.entries(details(view)).map(([key,value]) => <div key={key} className="mb-3 text-sm whitespace-pre-line break-words"><strong className="block">{key}</strong>{value || '—'}</div>)}
    </Modal>}
    {edit && <Editor kind={kind} item={edit} close={() => setEdit(null)} refresh={() => {setMessage('Changes saved'); return load();}}/>}
  </section></AdminLayout>;
}
