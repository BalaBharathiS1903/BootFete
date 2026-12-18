import { test } from 'node:test';
import assert from 'node:assert/strict';
import { createServer } from 'vite';
import { createElement as h } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { StaticRouter } from 'react-router-dom';

test('portal guard checks login, role and access', async () => {
  const vite = await createServer({ server: { middlewareMode: true, hmr: false, watch: null }, optimizeDeps: { noDiscovery: true } });
  try {
    const { default: guard } = await vite.ssrLoadModule('/src/components/admin/ProtectedRoute.jsx');
    const session = await vite.ssrLoadModule('/src/api/client.js');
    const values = new Map();
    Object.defineProperty(globalThis, 'localStorage', { value: {
      getItem: key => values.get(key), setItem: (key, value) => values.set(key, value),
      removeItem: key => values.delete(key)
    }});
    Object.assign(globalThis, {window: {location: {pathname:'/admin'}}});
    const check = () => guard({ requiredRole: 'ADMIN', children: 'admin only' });
    assert.equal(check().props.to, '/admin/login');
    session.saveAuthSession({ token: 'test', role: 'STUDENT', userId: 1 });
    assert.match(renderToStaticMarkup(h(StaticRouter, { location: '/admin' }, check())), /Not Authorised/);
    session.saveAuthSession({ token: 'test', role: 'ADMIN', userId: 2 });
    assert.equal(check(), 'admin only');
  } finally {
    await vite.close();
  }
});
