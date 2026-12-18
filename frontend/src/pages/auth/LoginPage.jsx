import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { KeyRound, Lock, ShieldCheck, User } from 'lucide-react';
import Navbar from '../../components/common/Navbar';
import Footer from '../../components/common/Footer';
import client, { formatApiError, getRoleHomePath, saveAuthSession } from '../../api/client';
import { Button, Field, Input, SurfaceCard, TagChip, ToastBanner } from '../../components/ui';

export default function LoginPage({admin = false}) {
  const navigate = useNavigate();
  const [username, setUsername] = useState('');
  const [otp, setOtp] = useState('');
  const [notice,setNotice] = useState('');
  const send = async () => {
    setLoading(true);
    setError('');
    try {
      const {data} = await client.post('/api/auth/otp',{username:username.trim()});
      setNotice(data.message);
      setOtp('');
    } catch (err) { setError(formatApiError(err)); }
    finally { setLoading(false); }
  };
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!otp) return send();
    setLoading(true);
    setError('');
    try {
      const res = await client.post(admin ? '/api/admin/auth/login' : '/api/auth/login', {
        username: username.trim(),
        otp,
      });
      const data = res.data;
      saveAuthSession(data);

      navigate(getRoleHomePath(data.role));
    } catch (err) {
      setError(formatApiError(err, 'Invalid or expired code.'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen ice-canvas flex flex-col">
      <Navbar />
      <main className="flex-1 w-full px-4 sm:px-8 lg:px-12 py-8 grid lg:grid-cols-12 gap-6 items-stretch">
        <section className="hidden lg:flex lg:col-span-7 rounded-[28px] bg-white/85 border border-white shadow-frame p-8 lg:p-10 flex-col justify-between gap-6">
          <div className="space-y-4">
            <TagChip tone="info">BOOTFETE 2027 · Bishop Heber College</TagChip>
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
              alt="BOOTFETE 2027 unified workspace overview"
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

        <SurfaceCard className="lg:col-span-5 w-full p-8 sm:p-10 flex flex-col justify-center space-y-6 rounded-[28px] shadow-frame">
          <div>
            <TagChip tone="obsidian">
              <ShieldCheck className="w-3.5 h-3.5" /> Unified Portal Sign In
            </TagChip>
            <h1 className="font-display font-extrabold text-2xl text-[#1E2432] mt-3">
              {admin ? 'Admin sign in' : 'Portal sign in'}
            </h1>
            <p className="text-xs text-[#525E72] mt-1">
              Enter your email or User ID. Already have a code? Enter it below to sign in.
            </p>
          </div>

          <ToastBanner tone="error" message={error} onClose={() => setError('')} />

          <form onSubmit={handleSubmit} className="space-y-4">
            <Field id="login-username" label="Email or User ID" required>
              <div className="relative">
                <User className="w-4 h-4 text-[#5E6B80] absolute left-3.5 top-3.5" />
                <Input
                  id="login-username"
                  required
                  autoComplete="username"
                  value={username}
                  onChange={(e) => setUsername(e.target.value)}
                  placeholder="e.g. arunkumar_2027"
                  className="pl-10"
                />
              </div>
            </Field>

            <Field id="login-otp" label="One-time code">
              <div className="relative">
                <Lock className="w-4 h-4 text-[#5E6B80] absolute left-3.5 top-3.5" />
                <Input
                  id="login-otp"
                  type="text" inputMode="numeric" pattern="[0-9]{6}" maxLength={6}
                  autoComplete="one-time-code"
                  value={otp}
                  onChange={(e) => setOtp(e.target.value.replace(/[^0-9]/g,''))}
                  placeholder="6-digit OTP"
                  className="pl-10"
                />
              </div>
            </Field>

            <Button type="submit" size="lg" disabled={loading} className="w-full">
              <KeyRound className="w-4 h-4" /> {otp ? 'Verify & sign in' : notice ? 'Resend OTP' : 'Send OTP'}
            </Button>
            {notice && <p role="status" className="text-sm text-slate-700">{notice}</p>}
            {(otp || !notice) && <button type="button" className="font-semibold text-sm underline" disabled={loading || !username.trim()} onClick={send}>Resend OTP</button>}
          </form>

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
