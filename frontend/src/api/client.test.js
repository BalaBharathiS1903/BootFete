import test from 'node:test';
import assert from 'node:assert/strict';
import client, { saveAuthSession, clearAuthSession, getStoredUser, getStoredToken, formatApiError, getRoleHomePath } from './client.js';

const store = new Map();
Object.defineProperty(globalThis, 'localStorage', { value: {
  getItem: key => store.get(key) ?? null,
  setItem: (key, value) => store.set(key, value),
  removeItem: key => store.delete(key),
}});
Object.assign(globalThis, {window: {location: {pathname:'/admin/users'}}});

test('send the OTP session only to protected endpoints', async () => {
  saveAuthSession({ token: 'replacement', role: 'ADMIN', userId: 12 });
  assert.equal(getStoredUser().userId, 12);
  for (const url of ['/api/admin/users', '/api/messages/admin/all', '/api/admin/conflicts', '/api/admin/import/google-sheet']) {
    const response = await client.get(url, { adapter: async config => ({ config, data:null, status:200, statusText:'OK', headers:{} }) });
    assert.equal(response.config.headers.Authorization, 'Bearer replacement');
  }
  for (const url of ['/api/auth/send-otp', '/api/auth/verify-otp', '/api/auth/otp', '/api/auth/login', '/api/admin/auth/login', '/api/public/events']) {
    const response = await client.get(url, { adapter: async config => ({ config, data:null, status:200, statusText:'OK', headers:{} }) });
    assert.equal(response.config.headers.Authorization, undefined);
  }
  clearAuthSession();
});

test('forbidden retains the session and unauthorized redirects to admin login', async () => {
  saveAuthSession({ token: 'old', role: 'ADMIN', userId: 12 });
  for (const status of [403, 401]) {
    await assert.rejects(client.get('/api/admin/users', { adapter: async () => { throw { response: { status } }; } }));
    assert.equal(getStoredToken(), status === 403 ? 'old' : '');
  }
  assert.equal(window.location.href, '/admin/login');
});

test('hide server diagnostics and explain network failures', () => {
  assert.doesNotMatch(formatApiError({response:{status:500,data:{message:'private stack trace'}}}), /private/);
  assert.match(formatApiError({request:{}}), /connection/);
  assert.match(formatApiError({response:{status:403}}), /permission/);
});

test('preserve server validation details and role destinations', () => {
  assert.match(formatApiError({response:{data:{error:'Invalid',fields:{email:'Required'}}}}), /email: Required/);
  assert.deepEqual(['ADMIN','EVENT_HEAD','STUDENT'].map(getRoleHomePath),
    ['/admin','/event-lead','/student/dashboard']);
});
