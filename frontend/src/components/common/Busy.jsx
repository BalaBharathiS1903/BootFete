import { EVENT_NAME } from '../../data/brand.js';
import { createPortal } from 'react-dom';
import { useEffect, useState, useSyncExternalStore } from 'react';
import client from '../../api/client';

function Crest() {
  return <img src="/assets/crest.jpg" alt="" width="20" height="28" className="shrink-0 object-contain" />;
}

const timers = new WeakMap();
const pending = new Map();
const listeners = new Set();
let failure = '';
const notify = () => listeners.forEach(fn => fn());
const subscribe = fn => { listeners.add(fn); return () => listeners.delete(fn); };
const snapshot = () => {
  for (const message of pending.values()) {
    if (message !== 'Loading') return message;
  }
  return pending.size ? 'Loading' : '';
};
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
  // Reads and forms with their own pending controls can stay interactive.
  const background = config.method === 'get' || config.url === '/api/public/registrations/history'
    || config.url === '/api/auth/send-otp' || config.url === '/api/auth/verify-otp'
    || config.url === '/api/auth/otp' || config.url === '/api/auth/login' || config.url === '/api/admin/auth/login';
  timers.set(config, begin(background ? 'Loading' : 'Working…'));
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

export function LoadingState({ message = `Loading ${EVENT_NAME}…` }) {
  return (
    <div role="status" className="w-full space-y-4 rounded-card border border-slate-200 bg-surface p-5">
      <div className="flex items-center gap-3 text-sm font-semibold text-ink-secondary">
        <Crest />{message}
      </div>
      <div aria-hidden="true" className="space-y-3 motion-safe:animate-pulse">
        <div className="h-3 w-2/5 rounded-full bg-slate-200" />
        <div className="h-3 rounded-full bg-slate-100" />
        <div className="h-3 w-4/5 rounded-full bg-slate-100" />
      </div>
    </div>
  );
}

export function FullScreenLoader() {
  return <div className="mx-auto max-w-5xl px-4 py-8"><LoadingState /></div>;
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
    {show && message === 'Loading' && <div aria-hidden="true" className="pointer-events-none fixed inset-x-0 top-0 z-[9999] h-0.5 bg-slate-200">
      <div className="request-progress h-full bg-obsidian" />
    </div>}
    {show && message && message !== 'Loading' && <div role="status" className="fixed inset-0 z-[9999] grid place-items-center bg-slate-950/40 backdrop-blur-sm">
      <div className="rounded-full bg-white shadow-xl flex items-center gap-3 p-3 pr-6 text-sm font-semibold"><Crest />{message}</div>
    </div>}
    {error && <div role="alert" className="fixed bottom-5 inset-x-4 mx-auto max-w-md z-[10000] bg-white shadow-xl p-4 rounded-xl text-red-900">
      {error} <button onClick={() => {failure=''; notify();}}>Dismiss</button></div>}
  </>,document.body);
}
