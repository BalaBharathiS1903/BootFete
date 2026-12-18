import { createPortal } from 'react-dom';
import { useEffect, useState, useSyncExternalStore } from 'react';
import client from '../../api/client';

export function Crest() {
  return <span className="relative inline-grid w-10 h-10 shrink-0 place-items-center rounded-full bg-white align-middle">
    <img src="/assets/crest.jpg" alt="" className="w-5 h-7 object-contain" />
    <span className="absolute inset-0 rounded-full border-2 border-slate-200 border-t-amber-500 border-r-blue-900 motion-safe:animate-spin" />
  </span>;
}

const timers = new WeakMap();
const pending = new Map();
const listeners = new Set();
let failure = '';
const notify = () => listeners.forEach(fn => fn());
const subscribe = fn => { listeners.add(fn); return () => listeners.delete(fn); };
const snapshot = () => pending.values().next().value || '';
function begin(message) {
  const timer = setTimeout(() => {
    failure = 'This is taking too long. Check your connection and try again.';
    finish(timer);
  }, 35000);
  pending.set(timer, message);
  notify();
  return timer;
}
function finish(timer) {
  clearTimeout(timer);
  pending.delete(timer);
  notify();
}
client.interceptors.request.use(config => {
  const login = config.url.includes('/auth/');
  timers.set(config,begin(login ? 'Checking access…' : 'Working…'));
  return config;
});
client.interceptors.response.use(res => {
  finish(timers.get(res.config));
  return res;
}, err => {
  if (err.code === 'ECONNABORTED') failure = 'Request timed out. Please try again.';
  finish(timers.get(err.config));
  return Promise.reject(err);
});

export function FullScreenLoader({ message = 'Loading BOOTFETE…' }) {
  useEffect(() => {
    const timer = begin(message);
    return () => finish(timer);
  }, [message]);
  return null;
}

export default function RequestProgress() {
  const message = useSyncExternalStore(subscribe,snapshot,()=>'');
  const error = useSyncExternalStore(subscribe,()=>failure,()=>'');
  const [show,setShow] = useState(false);
  useEffect(() => {
    if (!message) { setShow(false); return; }
    const delay = setTimeout(() => setShow(true),120);
    return () => clearTimeout(delay);
  }, [message]);
  return createPortal(<>
    {show && message && <div role="status" className="fixed inset-0 z-[9999] grid place-items-center bg-slate-950/40 backdrop-blur-sm">
      <div className="rounded-full bg-white shadow-xl flex items-center gap-3 p-3 pr-6 text-sm font-semibold"><Crest />{message}</div>
    </div>}
    {error && <div role="alert" className="fixed bottom-5 inset-x-4 mx-auto max-w-md z-[10000] bg-white shadow-xl p-4 rounded-xl text-red-900">
      {error} <button onClick={() => {failure=''; notify();}}>Dismiss</button></div>}
  </>,document.body);
}
