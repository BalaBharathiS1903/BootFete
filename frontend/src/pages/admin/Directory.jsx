import { useCallback, useEffect, useState } from 'react';
import AdminLayout from '../../components/admin/AdminLayout';
import { Input, Button, DataTable, LoadingState, Modal, Select, ToastBanner, ErrorState } from '../../components/ui';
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
  const details = row => ({
    ...Object.fromEntries(Object.entries(studentFields).map(([key,label]) => [label,row.profile[key]])),
    'Events, approvals and teams':row.registrations.join('\n'),
    'Test history':row.history.join('\n') || 'No attempts',
  });
  const filtered = rows.filter(row => (!filter || (row.registrations.some(r => r.split(' · ')[1] === filter)))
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
    <h1 className="text-2xl font-display font-extrabold">Student details</h1>
    <div className="flex flex-wrap gap-3">
      <Input className="max-w-xs" aria-label="Search directory" placeholder="Search directory" value={search} onChange={e => setSearch(e.target.value)}/>
      <Select className="max-w-xs" aria-label="Filter by status" value={filter} onChange={e => setFilter(e.target.value)}>
        <option value="">All statuses</option>
        {([...new Set(rows.flatMap(r => r.registrations.map(s => s.split(' · ')[1])))]).map(s => <option key={s}>{s}</option>)}
      </Select>
      <Button disabled={!filtered.length} onClick={download}>Export CSV</Button>
    </div>
    <ToastBanner tone="success" message={message} onClose={() => setMessage('')}/>
    {loading ? <LoadingState/> : error ? <ErrorState message={error} onRetry={load}/> :
      <DataTable rows={filtered} columns={[
        ...(['Name','Register number','Department','Events, approvals and teams'])
          .map(label => ({key:label,label,render:r => <span className="whitespace-pre-line">{details(r)[label]}</span>})),
        {key:'actions', label:'Actions',render:r => <div className="flex gap-2">
          <Button size="xs" variant="secondary" onClick={() => setView(r)}>View details</Button>
          <Button size="xs" onClick={() => setEdit(r)}>Edit</Button>
          {<Button size="xs" variant="danger" onClick={async()=>{
            if (!confirm('Are you sure?')) return;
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
