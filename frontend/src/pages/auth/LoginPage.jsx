import EventWordmark from '../../components/common/EventWordmark';
import { EVENT_NAME } from '../../data/brand.js';
import { useLayoutEffect, useRef } from 'react';
import { ShieldCheck } from 'lucide-react';
import { SurfaceCard, TagChip } from '../../components/ui';
import { Link, useNavigate } from 'react-router-dom';
import client, { getRoleHomePath, saveAuthSession } from '../../api/client';
import Navbar from '../../components/common/Navbar';
import Footer from '../../components/common/Footer';
import { mountLogin } from '../../../otp-ui/dist/login.js';
import './login.css';

export default function LoginPage({ admin = false }) {
  const host = useRef(null);
  const navigate = useNavigate();

  // The v3 input needs React 19. Keep the rest of the portal on its existing React 18 root.
  useLayoutEffect(() => {
    const container = document.createElement('div');
    host.current.append(container);
    let active = true;
    const unmount = mountLogin(container, {
      send: identifier => identifier.includes('@')
        ? client.post('/api/auth/send-otp', { email: identifier })
        : client.post('/api/auth/otp', { username: identifier }),
      async verify(identifier, otp) {
        const { data } = identifier.includes('@')
          ? await client.post('/api/auth/verify-otp', { email: identifier, otp })
          : await client.post('/api/auth/login', { username: identifier, otp });
        saveAuthSession(data);
        if (active) navigate(getRoleHomePath(data.role));
      },
    });
    return () => {
      active = false;
      container.remove();
      queueMicrotask(unmount);
    };
  }, [navigate]);

  return (
    <div className="min-h-screen ice-canvas flex flex-col">
      <Navbar />
      <main className="flex-1 w-full px-4 sm:px-8 lg:px-12 py-8 grid lg:grid-cols-12 gap-6 items-stretch">
        <section className="hidden lg:flex lg:col-span-7 rounded-[28px] bg-white/85 border border-white shadow-frame p-8 lg:p-10 flex-col justify-between gap-6">
          <div className="space-y-4">
            <TagChip tone="info"><EventWordmark className="text-base" /> · Bishop Heber College</TagChip>
            <h2 className="font-display font-extrabold text-3xl text-[#1E2432] tracking-tight">
              One Workspace for Students, Event Heads &amp; Admin.
            </h2>
            <p className="text-sm text-[#525E72] max-w-xl leading-relaxed">
              Use your registered email to manage entries, check your schedule and take tests.
            </p>
          </div>
          <div className="rounded-[22px] overflow-hidden border border-[#E2E8F0] bg-[#F4F7FC] aspect-[16/9]">
            <img
              src="/assets/hero-bootfete.webp"
              alt={`${EVENT_NAME} unified workspace overview`}
              loading="lazy"
              className="w-full h-full object-cover"
            />
          </div>
          <div className="grid sm:grid-cols-3 gap-3 text-xs">
            <div className="p-3.5 rounded-[16px] bg-[#F4F7FC] border border-[#E2E8F0]">
              <div className="font-bold text-[#1E2432]">Participants</div>
              <div className="text-[#525E72] mt-0.5">Live MCQ &amp; coding tests</div>
            </div>
            <div className="p-3.5 rounded-[16px] bg-[#F4F7FC] border border-[#E2E8F0]">
              <div className="font-bold text-[#1E2432]">Event Heads</div>
              <div className="text-[#525E72] mt-0.5">Entries, conflicts, check-in</div>
            </div>
            <div className="p-3.5 rounded-[16px] bg-[#F4F7FC] border border-[#E2E8F0]">
              <div className="font-bold text-[#1E2432]">Admin</div>
              <div className="text-[#525E72] mt-0.5">Event controls and retests</div>
            </div>
          </div>
        </section>

        <SurfaceCard className="login-card lg:col-span-5 w-full min-w-0 p-6 sm:p-10 flex flex-col justify-center space-y-6 rounded-[28px] shadow-frame">
          <div>
            <TagChip tone="obsidian">
              <ShieldCheck className="w-3.5 h-3.5" /> Unified Portal Sign In
            </TagChip>
            <h1 className="font-display font-extrabold text-2xl text-[#1E2432] mt-3">
              {admin ? 'Admin sign in' : 'Portal sign in'}
            </h1>
          </div>
          <div ref={host} />
          <div className="pt-3 border-t border-[#E2E8F0] flex items-center justify-between text-xs text-[#525E72]">
            <Link to="/status" className="hover:text-[#1E2432] font-medium">
              Check Status
            </Link>
            <Link to="/register" className="hover:text-[#1E2432] font-semibold text-[#1E2432]">
              New Registration →
            </Link>
          </div>
        </SurfaceCard>
      </main>
      <Footer />
    </div>
  );
}
