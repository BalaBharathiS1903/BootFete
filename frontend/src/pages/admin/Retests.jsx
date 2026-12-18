import {useCallback,useEffect,useState} from 'react';
import AdminLayout from '../../components/admin/AdminLayout';
import {Button,Input,ToastBanner,BoardCard,StatusBadge} from '../../components/ui';
import client,{formatApiError} from '../../api/client';

export default function Retests() {
  return <AdminLayout><RetestList head={false}/></AdminLayout>;
}

export function RetestList({head}) {
  const [rows,setRows]=useState([]);
  const [page,setPage]=useState(0);
  const [error,setError]=useState('');
  const [busy,setBusy]=useState(false);
  const load=useCallback(async()=>{
    try { setRows((await client.get(head?'/api/event-lead/retests':'/api/admin/tests/retests',{params:{page}})).data); }
    catch(err) {setError(formatApiError(err));}
  },[page,head]);
  useEffect(()=>{load();},[load]);
  async function decide(e,id) {
    e.preventDefault();
    const decision=e.nativeEvent.submitter.value;
    const note=String(new FormData(e.currentTarget).get('note')).trim();
    if (busy || !confirm(head?'Send this request to Admin?':'Record this decision and email the student?')) return;
    setBusy(true);
    setError('');
    try {
      if(head) await client.post('/api/event-lead/retests/'+id,{reason:note});
      else await client.post('/api/admin/tests/attempts/'+id+'/decision',{
        decision,explanation:note || (decision==='RESTORE'?'Retest approved':'Retest rejected')
      });
      await load();
    } catch(err) {setError(formatApiError(err));}
    finally {setBusy(false);}
  }
  return <div className="space-y-4">
    <h1 className="text-2xl font-display font-bold">Retest Requests</h1>
    <ToastBanner tone="error" message={error}/>
    {!rows.length && <p>No disqualifications on this page.</p>}
    {rows.map(row=><BoardCard key={row.id}>
      <div className="space-y-3 text-sm">
        <div className="flex flex-wrap items-center gap-2"><h2 className="font-bold">{row.name} · {row.event} · {row.test}</h2>
          <StatusBadge status={row.status==='CONFIRMED'?'REJECTED':row.status}/></div>
        <p>{row.mode} · Attempt #{row.id} · {row.at?.replace('T',' ')}</p>
        <ol>{row.violations.map((v,i)=><li key={i}>{v.at.replace('T',' ')} · {v.type} · {v.details}</li>)}</ol>
        {row.requestedAt && <p className="rounded-lg bg-blue-50 p-3">Requested by Event Head · {row.requestedAt.replace('T',' ')} · {row.reason}</p>}
        {row.status==='PENDING' && (!head || !row.requestedAt) && <form onSubmit={e=>decide(e,row.id)} className="flex flex-wrap gap-2">
          {head ? <><Input name="note" required maxLength={1000} placeholder="Reason for retest" aria-label="Reason for retest"/>
            <Button disabled={busy} type="submit" value="REQUEST">Request retest</Button></> : <>
          <Input placeholder="Optional note" name="note" maxLength={1500}/>
          <Button disabled={busy} type="submit" value="RESTORE">Approve Retest</Button>
          <Button disabled={busy} type="submit" value="CONFIRM" variant="danger">Reject</Button></>}
        </form>}
      </div>
    </BoardCard>)}
    <div className="flex gap-2"><Button disabled={!page} onClick={()=>setPage(page-1)}>Previous</Button>
      <Button disabled={rows.length<25} onClick={()=>setPage(page+1)}>Next</Button></div>
  </div>;
}
