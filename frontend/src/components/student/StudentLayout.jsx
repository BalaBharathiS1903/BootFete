import { useNavigate, Link } from 'react-router-dom';
import { LogOut, GraduationCap } from 'lucide-react';
import { BootfeetLogo } from '../common/MotionPrimitives';
import { api, clearAuthSession, getStoredUser } from '../../api/client';

export default function StudentLayout({ children }) {
  const navigate = useNavigate();
  const user = getStoredUser();

  const logout = async () => {
    try {
      await api.post('/auth/logout');
    } catch {
      // ignore if token already expired
    }
    clearAuthSession();
    navigate('/login');
  };

  return (
    <div className="min-h-screen ice-bg flex flex-col">
      <header className="h-16 px-4 sm:px-8 flex items-center justify-between bg-white/75 backdrop-blur-xl border-b border-white/80">
        <Link to="/student/dashboard" className="flex items-center gap-2.5 font-display font-extrabold text-lg text-[#1E293B]">
          <BootfeetLogo className="w-8 h-8" />
          <span>BOOTFETE Student</span>
        </Link>
        <div className="flex items-center gap-3">
          <span className="hidden sm:inline-flex items-center gap-1.5 text-xs font-semibold bg-[#DCE8F7] text-[#1E293B] px-3 py-1 rounded-full">
            <GraduationCap className="w-3.5 h-3.5" />
            {user?.username || 'Student'}
          </span>
          <button
            type="button"
            onClick={logout}
            className="inline-flex items-center gap-1.5 text-xs font-bold text-red-600 hover:bg-red-50 px-3 py-1.5 rounded-full"
          >
            <LogOut className="w-3.5 h-3.5" /> Sign Out
          </button>
        </div>
      </header>
      <main className="flex-1 p-4 sm:p-8 max-w-6xl w-full mx-auto">{children}</main>
    </div>
  );
}
