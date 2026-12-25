import { EVENT_NAME } from '../../data/brand.js';
import { useEffect, useState } from 'react';
import { disablePush, enablePush, pushKey } from '../../api/firebase';

export default function PushPreference({ userId }) {
  const [key, setKey] = useState(null);
  const [enabled, setEnabled] = useState(false);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState('');

  useEffect(() => {
    let active = true;
    const showNotice = () => setNotice(`You have a new ${EVENT_NAME} message.`);
    window.addEventListener('bootfete-notice', showNotice);
    pushKey().then(async value => {
      if (!value || !active) return;
      setKey(value);
      if (localStorage.getItem('bootfete_push_user') === String(userId) && Notification.permission === 'granted') {
        setBusy(true);
        try {
          await enablePush(userId, value);
          if (active) setEnabled(true);
        } finally {
          if (active) setBusy(false);
        }
      }
    }).catch(() => {});
    return () => { active = false; window.removeEventListener('bootfete-notice', showNotice); };
  }, [userId]);

  async function toggle() {
    setBusy(true);
    try {
      if (enabled) await disablePush(userId);
      else await enablePush(userId, key);
      setEnabled(!enabled);
      setNotice('');
    } catch {
      setNotice('Could not change alerts. Check browser permissions and try again.');
    } finally {
      setBusy(false);
    }
  }

  if (!key) return null;
  return <div className="flex flex-wrap items-center gap-2 px-5 pt-4 text-sm">
    <button type="button" disabled={busy} onClick={toggle} aria-pressed={enabled}
      className="rounded-full bg-white border px-4 py-2 font-semibold disabled:opacity-60">
      {busy ? 'Updating…' : enabled ? 'Disable browser alerts' : 'Enable browser alerts'}
    </button>
    <span role="status">{notice}</span>
  </div>;
}
