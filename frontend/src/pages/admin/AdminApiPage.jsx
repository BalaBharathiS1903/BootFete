import { useEffect, useRef, useState } from 'react';
import AdminLayout from '../../components/admin/AdminLayout';
import client, { BACKEND_ORIGIN, getStoredToken } from '../../api/client';

const origin = new URL(BACKEND_ORIGIN || window.location.origin, window.location.href).origin;
const assets = origin + '/api/public/swagger-assets/';
let library;

function loadSwagger() {
  if (!library) {
    library = new Promise((resolve, reject) => {
      const script = document.createElement('script');
      script.src = assets + 'swagger-ui-bundle.js';
      script.onload = () => resolve(window.SwaggerUIBundle);
      script.onerror = () => { library = null; reject(new Error('Swagger unavailable')); };
      document.head.appendChild(script);
    });
  }
  return library;
}

export default function AdminApiPage() {
  const container = useRef(null);
  const [status, setStatus] = useState('Loading API documentation…');
  useEffect(() => {
    let active = true;
    Promise.all([client.get('/api/admin/openapi'), loadSwagger()]).then(([res, Swagger]) => {
      if (!active) return;
      Swagger({
        domNode: container.current,
        spec: { ...res.data, servers: [{ url: origin }] },
        validatorUrl: null,
        docExpansion: 'none',
        filter: true,
        supportedSubmitMethods: ['get'],
        showMutatedRequest: false,
        requestInterceptor(req) {
          const url = new URL(req.url, origin);
          if (url.origin !== origin || !url.pathname.startsWith('/api/') || req.method.toUpperCase() !== 'GET') {
            throw new Error('Only local API reads are available');
          }
          if (!url.pathname.startsWith('/api/public/')) req.headers.Authorization = 'Bearer ' + getStoredToken();
          return req;
        },
      });
      setStatus('');
    }).catch(() => { if (active) setStatus('API documentation unavailable. Check the backend and reload.'); });
    return () => { active = false; };
  }, []);
  return <AdminLayout>
    <link rel="stylesheet" href={assets + 'swagger-ui.css'} />
    <section className="rounded-2xl bg-white p-5 overflow-auto">
      <h1 className="text-2xl font-bold">API documentation</h1>
      <p className="my-2 text-sm">Try GET requests with your current admin session. Other methods show documentation only.</p>
      {status && <p role="status">{status}</p>}
      <div ref={container} />
    </section>
  </AdminLayout>;
}
