import { useState } from 'react';
import { useNavigate, Link } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import { Lock, ArrowLeft } from 'lucide-react';
import { api, getRoleHomePath, saveAuthSession } from '../../api/client';
import { BootfeetLogo } from '../../components/common/MotionPrimitives';

export default function LoginPage() {
  const navigate = useNavigate();
  const prefersReduced = useReducedMotion();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState('');
  const [info, setInfo] = useState('');
  const [loading, setLoading] = useState(false);

  const handleLogin = async (e) => {
    e.preventDefault();
    setError('');
    setInfo('');
    setLoading(true);
    try {
      const { data } = await api.post('/auth/login', { username, password });
      saveAuthSession(data);
      if (data.mustChangePassword) {
        navigate('/change-password');
      } else {
        navigate(getRoleHomePath(data.role));
      }
    } catch (err) {
      setError(err.response?.data?.error || 'Invalid credentials');
    } finally {
      setLoading(false);
    }
  };

  const handleRequestOtp = async () => {
    setError('');
    setInfo('');
    if (!username.trim()) {
      setError('Enter your Student ID or Email first to receive a new OTP.');
      return;
    }
    setLoading(true);
    try {
      const { data } = await api.post('/auth/request-otp', { username });
      setInfo(data.message || 'New One-Time Password sent to your email.');
    } catch (err) {
      setError(err.response?.data?.error || 'Unable to send OTP.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen ice-bg flex items-center justify-center px-4 py-12">
      <motion.form
        onSubmit={handleLogin}
        initial={prefersReduced ? false : { opacity: 0, y: 18 }}
        animate={{ opacity: 1, y: 0 }}
        transition={{ duration: 0.45, ease: [0.22, 1, 0.36, 1] }}
        className="w-full max-w-md glass-card rounded-3xl p-8 sm:p-9 shadow-soft space-y-5"
      >
        <span className="inline-block px-3 py-1 rounded-full bg-[#DCE8F7] text-[11px] font-bold uppercase tracking-wider text-[#1E293B]">
          BOOTFETE Portal
        </span>

        <div className="flex items-center gap-3">
          <BootfeetLogo className="w-10 h-10" />
          <div>
            <h1 className="font-display font-extrabold text-2xl text-[#1E293B]">Sign In</h1>
            <p className="text-xs text-[#64748B]">Admin, Team Lead &amp; Student Portal</p>
          </div>
        </div>

        {error && (
          <div className="bg-red-50 border border-red-200 text-red-700 text-sm p-3.5 rounded-2xl">
            {error}
          </div>
        )}

        {info && (
          <div className="bg-emerald-50 border border-emerald-200 text-emerald-700 text-sm p-3.5 rounded-2xl">
            {info}
          </div>
        )}

        <div>
          <label className="block text-xs font-bold uppercase text-[#64748B] mb-1.5">Username, Student ID or Email</label>
          <input
            required
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            placeholder="Enter username or email"
            className="w-full px-4 py-3 rounded-full border border-white bg-white/90 text-[#1E293B] placeholder-[#64748B]/70 focus:outline-none focus:border-[#1E293B] text-sm shadow-sm"
          />
        </div>

        <div>
          <label className="block text-xs font-bold uppercase text-[#64748B] mb-1.5">Password</label>
          <input
            type="password"
            required
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            placeholder="••••••••••••"
            className="w-full px-4 py-3 rounded-full border border-white bg-white/90 text-[#1E293B] placeholder-[#64748B]/70 focus:outline-none focus:border-[#1E293B] text-sm shadow-sm"
          />
        </div>

        <button
          type="submit"
          disabled={loading}
          className="w-full bg-[#1E293B] text-white font-semibold py-3.5 rounded-full hover:bg-slate-800 flex items-center justify-center gap-2 disabled:opacity-50 transition-colors"
        >
          <Lock className="w-4 h-4" />
          {loading ? 'Signing in...' : 'Sign In'}
        </button>

        <button
          type="button"
          disabled={loading}
          onClick={handleRequestOtp}
          className="w-full border border-[#1E293B]/20 bg-white/80 text-[#1E293B] text-xs font-bold py-2.5 rounded-full hover:bg-white transition-colors disabled:opacity-50"
        >
          Send New One-Time Password (Students)
        </button>

        <div className="text-center pt-1">
          <Link to="/" className="inline-flex items-center gap-1.5 text-xs font-semibold text-[#64748B] hover:text-[#1E293B]">
            <ArrowLeft className="w-3.5 h-3.5" />
            Back to Event Home
          </Link>
        </div>
      </motion.form>
    </div>
  );
}
