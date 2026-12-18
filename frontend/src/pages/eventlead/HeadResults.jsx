import {useEffect,useState} from 'react';
import EventLeadLayout from '../../components/role/EventLeadLayout';
import {BoardCard,DataTable,Select,ToastBanner} from '../../components/ui';
import {RetestList} from '../admin/Retests';
import client,{formatApiError} from '../../api/client';

export default function HeadResults() {
  const [tests,setTests]=useState([]);
  const [test,setTest]=useState('');
  const [rows,setRows]=useState([]);
  const [error,setError]=useState('');
  useEffect(()=>{
    client.get('/api/event-lead/tests').then(({data})=>{
      setTests(data);
      if(data.length) setTest(String(data[0].id));
    }).catch(err=>setError(formatApiError(err)));
  },[]);
  useEffect(()=>{
    if(!test) return;
    const controller=new AbortController();
    setRows([]);
    setError('');
    client.get('/api/event-lead/tests/'+test+'/results',{signal:controller.signal})
      .then(({data})=>setRows(data)).catch(err=>{if(!controller.signal.aborted)setError(formatApiError(err));});
    return ()=>controller.abort();
  },[test]);
  return <EventLeadLayout><div className="space-y-6">
    <h1 className="text-2xl font-display font-bold">Test results</h1>
    <ToastBanner tone="error" message={error}/>
    <BoardCard><div className="space-y-4">
      {tests.length ? <Select aria-label="Select test" value={test} onChange={e=>setTest(e.target.value)}>
        {tests.map(t=><option key={t.id} value={t.id}>{t.title} · {t.testMode}</option>)}
      </Select> : <p>No tests for your event yet.</p>}
      {!!test && <DataTable rows={rows} columns={[
        {key:'studentName',label:'Student'},{key:'registerNo',label:'Register number'},
        {key:'attemptStatus',label:'Attempt'},{key:'score',label:'Score',render:r=>r.pendingReview?'Under review':(r.score ?? '—')+' / '+r.totalMarks}
      ]}/>}
    </div></BoardCard>
    <RetestList head/>
  </div></EventLeadLayout>;
}
