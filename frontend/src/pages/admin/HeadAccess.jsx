import {useCallback,useEffect,useState} from 'react';
import { Link } from 'react-router-dom';
import AdminLayout from '../../components/admin/AdminLayout';
import {Button,ToastBanner,Input,Select,Modal} from '../../components/ui';
import client,{formatApiError} from '../../api/client';

export default function HeadAccess() {
  const [rows,setRows] = useState([]);
  const [error,setError] = useState('');
  const [edit,setEdit]=useState(null);
  const [heads,setHeads]=useState([]);
  const [choice,setChoice]=useState('');
  const [working,setWorking] = useState(false);
  const load = useCallback(async () => {
    try { setRows((await client.get('/api/admin/head-access')).data); }
    catch(err) { setError(formatApiError(err)); }
  },[]);
  useEffect(()=>{ load(); },[load]);
  useEffect(()=>{
    if (!rows.some(row=>row.delivery==='Sending')) return;
    const timer=setTimeout(load,3000);
    return ()=>clearTimeout(timer);
  },[load,rows]);
  async function send(list) {
    setWorking(true);
    setError('');
    try {
      const results=await Promise.allSettled(list.map(row=>client.post('/api/admin/head-access/'+row.id)));
      const failed=list.filter((_,i)=>results[i].status==='rejected');
      if (failed.length) setError('Retry delivery for ' + failed.map(r=>r.event).join(', '));
      else if (results.some(result=>result.status==='fulfilled' && result.value.data.delivery==='Wait 30 seconds'))
        setError('Allow 30 seconds between emails to the same head.');
      await load();
    } finally { setWorking(false); }
  }
  async function openEdit(row) {
    setError('');
    try {
      const {data}=await client.get('/api/admin/users',{params:{role:'EVENT_HEAD'}});
      setHeads(data.filter(u=>u.active && (!u.assignedEventId || u.assignedEventId===row.id)));
      setChoice(String(data.find(u=>u.active && u.assignedEventId===row.id)?.id || 'create'));
      setEdit(row);
    } catch(err) {setError(formatApiError(err));}
  }
  async function save(e) {
    e.preventDefault();
    if (working) return;
    const fields=Object.fromEntries(new FormData(e.currentTarget));
    setWorking(true);
    setError('');
    try {
      if (choice==='create') {
        await client.post('/api/admin/users',{...fields,role:'EVENT_HEAD',assignedEventId:edit.id});
      } else {
        if (!choice && !confirm('Are you sure? This removes the event assignment.')) return;
        await client.put('/api/admin/users/events/'+edit.id+'/assign-roles',{eventHeadUserId:Number(choice)||null});
      }
      setEdit(null);
      await load();
    } catch(err) {setError(formatApiError(err));}
    finally {setWorking(false);}
  }
  const eligible=rows.filter(r=>r.email && r.delivery!=='Sending');
  return <AdminLayout><div className="space-y-5">
    <h1 className="text-2xl font-display font-extrabold">Event Head Access</h1>
    <p className="text-sm">Each invitation includes a single-use code valid for five minutes. Assign missing accounts in <Link className="underline" to="/admin/users">Users &amp; Roles</Link>.</p>
    <Button disabled={!eligible.length || working} onClick={()=>send(eligible)}>Send to all</Button>
    <ToastBanner tone="error" message={error}/>
    <div className="overflow-x-auto bg-white rounded-2xl shadow-soft"><table className="w-full text-sm text-left whitespace-nowrap">
      <thead className="bg-slate-100"><tr>{['Name','Event','Email','User ID','Status','Last email sent','Delivery','Access'].map(h=><th key={h} className="p-3">{h}</th>)}</tr></thead>
      <tbody>{rows.map(r=><tr key={r.id} className="border-t">
        {[r.name,r.event,r.email,r.username,r.status,r.lastSent?.slice(0,19).replace('T',' '),r.delivery].map((v,i)=><td className="p-3" key={i}>{v || '—'}</td>)}
        <td className="p-3"><Button size="xs" variant="secondary" onClick={()=>openEdit(r)} aria-label={'Edit '+r.event}>Edit</Button> {r.email && <Button size="xs" disabled={working || r.delivery==='Sending'} onClick={()=>send([r])}>
        {r.delivery==='Failed'?'Retry':'Send login mail'}</Button>}</td></tr>)}</tbody>
    </table></div>
    {edit && <Modal open onClose={()=>!working && setEdit(null)} title={'Event head · '+edit.event}>
      <form onSubmit={save} className="space-y-4 text-sm">
        <label className="block">Assignment<Select value={choice} onChange={e=>setChoice(e.target.value)}>
          <option value="">To be confirmed</option>
          {heads.map(u=><option key={u.id} value={u.id}>{u.fullName} · {u.email}</option>)}
          <option value="create">Create and assign a new head</option>
        </Select></label>
        {choice==='create' && <>
          <label className="block">Name<Input name="fullName" required maxLength={120} defaultValue={edit.email || edit.name==='To be confirmed'?'':edit.name}/></label>
          <label className="block">Email<Input type="email" name="email" maxLength={150} required/></label>
          <label className="block">Register number<Input name="staffCode" maxLength={40} required/></label>
          <label className="block">Phone<Input name="phone" type="tel" pattern="[0-9]{10}" required/></label>
          <p>The User ID is generated on save. Send the login email when the head is ready.</p>
        </>}
        <ToastBanner tone="error" message={error}/>
        <Button type="submit" disabled={working}>Save changes</Button>
      </form>
    </Modal>}
  </div></AdminLayout>;
}
