import { BootfeetLogo } from '../../components/common/MotionPrimitives';
import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { KeyRound } from 'lucide-react';
import client, { formatApiError, getRoleHomePath, getStoredUser, markPasswordChanged } from '../../api/client';
import { Button, Field, Input, SurfaceCard, ToastBanner } from '../../components/ui';

export default function ChangePasswordPage() {
  const navigate = useNavigate();
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const role = getStoredUser()?.role;

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    if (newPassword !== confirmPassword) {
      setError('New password and confirmation do not match.');
      return;
    }
    if (newPassword.length < 8) {
      setError('New password must be at least 8 characters long.');
      return;
    }
    setLoading(true);
    try {
      const { data } = await client.post('/api/auth/change-password', { currentPassword, newPassword });
      markPasswordChanged(data.token);
      navigate(getRoleHomePath(role));
    } catch (err) {
      setError(formatApiError(err, 'Failed to change password.'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="min-h-screen w-full ice-canvas flex flex-col justify-center px-4 sm:px-8 lg:px-12 py-10">
      <BootfeetLogo className="mx-auto mb-4 w-14 h-14 rounded-full"/>
      <div className="w-full grid lg:grid-cols-12 gap-6 items-stretch">
        <section className="hidden lg:flex lg:col-span-6 rounded-[28px] bg-white/85 border border-white shadow-frame p-10 flex-col justify-between">
          <div className="space-y-3">
            <span className="inline-block px-3 py-1 rounded-full bg-[#DFE5EF] text-[#363D4E] text-[11px] font-bold uppercase tracking-wider">
              First-Login Security Step
            </span>
            <h2 className="font-display font-extrabold text-3xl text-[#1E2432]">
              Protect Your BOOTFETE Portal Account
            </h2>
            <p className="text-sm text-[#525E72] leading-relaxed">
              Temporary credentials sent by email expire on first login. Choose a strong personal password of at least 8 characters to enter your dashboard or test arena.
            </p>
          </div>
          <div className="rounded-[20px] bg-[#F4F7FC] border border-[#E2E8F0] p-5 text-xs text-[#525E72] space-y-1.5">
            <div className="font-bold text-[#1E2432]">Password Guidelines</div>
            <p>• Minimum 8 characters recommended with letters and numbers.</p>
            <p>• Never share your generated test portal password during live proctored exams.</p>
          </div>
        </section>

        <SurfaceCard className="lg:col-span-6 w-full p-8 sm:p-10 space-y-5 rounded-[28px] shadow-frame flex flex-col justify-center">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-full bg-[#F4F7FC] border border-[#E2E8F0] text-[#363D4E] flex items-center justify-center">
              <KeyRound className="w-5 h-5" />
            </div>
            <div>
              <h1 className="font-display font-extrabold text-xl text-[#1E2432]">Update Your Password</h1>
              <p className="text-xs text-[#525E72]">Set a personal password before accessing your workspace.</p>
            </div>
          </div>

          <ToastBanner tone="error" message={error} onClose={() => setError('')} />

          <form onSubmit={handleSubmit} className="space-y-4">
            <Field id="cp-current" label="Current Password" required>
              <Input
                id="cp-current"
                type="password"
                required
                value={currentPassword}
                onChange={(e) => setCurrentPassword(e.target.value)}
              />
            </Field>
            <Field id="cp-new" label="New Password (min 8 chars)" required>
              <Input
                id="cp-new"
                type="password"
                required
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
              />
            </Field>
            <Field id="cp-confirm" label="Confirm New Password" required>
              <Input
                id="cp-confirm"
                type="password"
                required
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
              />
            </Field>
            <Button type="submit" size="lg" disabled={loading} className="w-full">
              {loading ? 'Saving...' : 'Update & Continue'}
            </Button>
          </form>
        </SurfaceCard>
      </div>
    </div>
  );
}
