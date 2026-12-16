import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { KeyRound } from 'lucide-react';
import { api, clearAuthSession, getRoleHomePath, getStoredUser, saveAuthSession, USER_KEY } from '../../api/client';
import { BootfeetLogo } from '../../components/common/MotionPrimitives';

export default function ChangePasswordPage() {
  const navigate = useNavigate();
  const user = getStoredUser();
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    if (newPassword.length < 8) {
      setError('New password must be at least 8 characters.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('New password and confirmation do not match.');
      return;
    }

    setLoading(true);
    try {
      const { data } = await api.post('/auth/change-password', { currentPassword, newPassword });
      if (data?.token) {
        saveAuthSession(data);
      } else if (user) {
        localStorage.setItem(USER_KEY, JSON.stringify({ ...user, mustChangePassword: false }));
      }
      navigate(getRoleHomePath(data?.role || user?.role));
    } catch (err) {
      setError(err.response?.data?.error || 'Failed to update password.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen ice-bg flex items-center justify-center px-4 py-12">
      <form
        onSubmit={handleSubmit}
        className="w-full max-w-md glass-card rounded-3xl p-8 sm:p-9 shadow-soft space-y-5"
      >
        <div className="flex items-center gap-3">
          <BootfeetLogo className="w-10 h-10" />
          <div>
            <h1 className="font-display font-extrabold text-2xl text-[#1E293B]">Change Password</h1>
            <p className="text-xs text-[#64748B]">
              {user?.mustChangePassword
                ? 'Please set a new personal password before continuing.'
                : 'Update your account password.'}
            </p>
          </div>
        </div>

        {error && (
          <div className="bg-red-50 border border-red-200 text-red-700 text-sm p-3.5 rounded-2xl">
            {error}
          </div>
        )}

        <div>
          <label className="block text-xs font-bold uppercase text-[#64748B] mb-1.5">Current Password</label>
          <input
            type="password"
            required
            value={currentPassword}
            onChange={(e) => setCurrentPassword(e.target.value)}
            className="w-full px-4 py-3 rounded-full border border-white bg-white/90 text-[#1E293B] text-sm shadow-sm"
          />
        </div>

        <div>
          <label className="block text-xs font-bold uppercase text-[#64748B] mb-1.5">New Password (min 8 chars)</label>
          <input
            type="password"
            required
            minLength={8}
            value={newPassword}
            onChange={(e) => setNewPassword(e.target.value)}
            className="w-full px-4 py-3 rounded-full border border-white bg-white/90 text-[#1E293B] text-sm shadow-sm"
          />
        </div>

        <div>
          <label className="block text-xs font-bold uppercase text-[#64748B] mb-1.5">Confirm New Password</label>
          <input
            type="password"
            required
            minLength={8}
            value={confirmPassword}
            onChange={(e) => setConfirmPassword(e.target.value)}
            className="w-full px-4 py-3 rounded-full border border-white bg-white/90 text-[#1E293B] text-sm shadow-sm"
          />
        </div>

        <button
          type="submit"
          disabled={loading}
          className="w-full bg-[#1E293B] text-white font-semibold py-3.5 rounded-full hover:bg-slate-800 flex items-center justify-center gap-2 disabled:opacity-50"
        >
          <KeyRound className="w-4 h-4" />
          {loading ? 'Updating...' : 'Update Password'}
        </button>

        <button
          type="button"
          onClick={async () => {
            await api.post('/auth/logout').catch(() => {});
            clearAuthSession();
            navigate('/login');
          }}
          className="w-full text-xs font-semibold text-[#64748B] hover:text-[#1E293B]"
        >
          Sign out
        </button>
      </form>
    </div>
  );
}
