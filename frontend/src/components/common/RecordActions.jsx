import {useState} from 'react';
import {createPortal} from 'react-dom';
import client,{formatApiError,getStoredUser} from '../../api/client';
import {Button,Input,Textarea,Modal,Select,ToastBanner} from '../ui';

const fields = {
  entry: {teamName:'Team name', notes:'Registration notes'},
  question:{questionText:'Question',marks:'Marks',negativeMarks:'Negative marks',optionA:'Option A',optionB:'Option B',
    optionC:'Option C',optionD:'Option D',correctOption:'Correct answer',starterCode:'Starter code',expectedOutput:'Expected output',explanation:'Explanation'},
  bank:{title:'Question bank name'},
  test:{title:'Test title',description:'Description',durationMinutes:'Duration in minutes'},
  message:{subject:'Subject',body:'Message'},
  venue:{name:'Venue',building:'Building',capacity:'Capacity'}
};
const numeric=['marks','negativeMarks','durationMinutes','capacity'];
const optional=['building','notes','starterCode','description','expectedOutput','explanation','subject'];

export default function RecordActions({kind,item,url,refresh,canDelete=true}) {
  const [open,setOpen]=useState(false);
  const [busy,setBusy]=useState(false);
  const [error,setError]=useState('');
  const user=getStoredUser();
  if (kind==='message' && user?.role!=='ADMIN' && (user?.role==='STUDENT' || user?.userId!==item.senderUserId)) return null;
  if (kind==='entry' && ['REJECTED','CANCELLED'].includes(item.status)) return null;
  const initial={...item};
  if (kind==='question') for (const opt of item.options || []) initial['option'+opt.key]=opt.text;

  async function apply(event,team=false) {
    event?.preventDefault();
    if (busy || (!event && !window.confirm(team?'Are you sure? This archives the team, revokes the team link and cancels all its active registrations.':'Are you sure?'))) return;
    setBusy(true);
    setError('');
    try {
      if (event) {
        /** @type {Record<string,FormDataEntryValue | number>} */
        const data=Object.fromEntries(new FormData(event.currentTarget));
        for (const key of numeric) if (key in data) data[key]=Number(data[key]);
        if (kind==='question') Object.assign(data,{questionType:item.questionType,difficulty:item.difficulty});
        await client.put(url,data);
      } else await client.delete(team?'/api/auth/records/teams/'+item.teamId:url);
      setOpen(false);
      await refresh();
    } catch(err) { setError(formatApiError(err)); }
    finally {setBusy(false);}
  }
  const keys=Object.keys(fields[kind]).filter(key=>{
    if (kind==='entry' && key==='teamName') return Boolean(item.teamName);
    if (kind==='question' && (key.startsWith('option') || key==='correctOption')) return item.questionType==='MCQ';
    return true;
  });
  return <>
    <Button size="xs" disabled={busy} variant="secondary" onClick={()=>{setError('');setOpen(true);}}>Edit</Button>
    {canDelete && <Button size="xs" disabled={busy} variant="danger" onClick={()=>apply(null)}>Delete</Button>}
    {kind==='entry' && item.teamId && user?.role==='ADMIN' &&
      <Button size="xs" disabled={busy} variant="danger" onClick={()=>apply(null,true)}>Delete team</Button>}
    {!open && error && <span className="text-xs text-red-800" role="alert">{error}</span>}
    {open && createPortal(<Modal open title={'Edit '+kind} onClose={()=>!busy && setOpen(false)}>
      <form onSubmit={apply} className="space-y-3 text-sm">
        {keys.map(key=>{
          const Control=['notes','description','body','questionText','starterCode','expectedOutput','explanation'].includes(key)?Textarea:Input;
          return <label key={key} className="block">{fields[kind][key]}
            {key==='correctOption'? <Select name={key} defaultValue={initial[key]}>
              {['A','B','C','D'].map(k=><option key={k}>{k}</option>)}</Select> :
              <Control name={key} defaultValue={initial[key] ?? ''} required={!optional.includes(key)}
                type={numeric.includes(key)?'number':'text'} min={key==='negativeMarks'?0:1}/>}
          </label>;
        })}
        {kind==='message' && <p>Changes affect the portal copy. Delivered emails stay unchanged.</p>}
        <ToastBanner tone="error" message={error}/>
        <Button type="submit" disabled={busy}>Save changes</Button>
      </form>
    </Modal>,document.body)}
  </>;
}
