import client from './client';
import workerUrl from './firebase-messaging-sw.js?worker&url';

const projectId = import.meta.env.VITE_FIREBASE_PROJECT_ID;
const config = {
  projectId,
  appId: import.meta.env.VITE_FIREBASE_APP_ID,
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY,
  messagingSenderId: import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID,
};

let sdk;
async function messaging() {
  if (!sdk) {
    sdk = Promise.all([
      import(/* @vite-ignore */ 'https://www.gstatic.com/firebasejs/11.10.0/firebase-app.js'),
      import(/* @vite-ignore */ 'https://www.gstatic.com/firebasejs/11.10.0/firebase-messaging.js'),
    ]).then(async ([app, fcm]) => {
      if (!(await fcm.isSupported())) throw new Error('Unsupported browser');
      const instance = fcm.getMessaging(app.initializeApp(config, 'bootfete'));
      fcm.onMessage(instance, () => window.dispatchEvent(new Event('bootfete-notice')));
      return { instance, fcm };
    }).catch(err => { sdk = null; throw err; });
  }
  return sdk;
}

export async function pushKey() {
  if (!Object.values(config).every(Boolean) || !window.isSecureContext ||
      !('Notification' in window) || !('serviceWorker' in navigator)) return null;
  const { data } = await client.get('/api/auth/push');
  return data.projectId === projectId ? data.vapidKey : null;
}

export async function enablePush(userId, vapidKey) {
  if (await Notification.requestPermission() !== 'granted') throw new Error('Permission denied');
  const { instance, fcm } = await messaging();
  const registration = await navigator.serviceWorker.register(workerUrl);
  const token = await fcm.getToken(instance, { vapidKey, serviceWorkerRegistration: registration });
  if (!token) throw new Error('No subscription');
  await client.put('/api/auth/push', { token });
  localStorage.setItem('bootfete_push_user', String(userId));
}

export async function disablePush(userId) {
  if (localStorage.getItem('bootfete_push_user') !== String(userId)) return;
  try {
    await client.delete('/api/auth/push');
  } finally {
    const { instance, fcm } = await messaging();
    await fcm.deleteToken(instance);
    localStorage.removeItem('bootfete_push_user');
  }
}
