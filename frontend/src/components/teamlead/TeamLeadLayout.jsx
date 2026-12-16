import { useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { LayoutDashboard, CheckSquare, FileSpreadsheet, LogOut, Menu, X } from 'lucide-react';
import { BootfeetLogo } from '../common/MotionPrimitives';
import { api, clearAuthSession, getStoredUser } from '../../api/client';

export default function TeamLeadLayout({ children }) {
  const navigate = useNavigate();
  const [mobileOpen, setMobileOpen] = useState(false);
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

  const navClass = ({ isActive }) =>
    `flex items-center gap-3 px-4 py-3 rounded-2xl text-sm font-semibold transition-all ${
      isActive
        ? 'bg-[#1E293B] text-white shadow-sm'
        : 'text-[#64748B] hover:bg-white/80 hover:text-[#1E293B]'
    }`;

  const sidebarContent = (
    <div className="flex flex-col justify-between h-full py-6 px-4">
      <div className="space-y-8">
        <Link to="/team-lead/dashboard" className="flex items-center gap-2.5 px-2 font-display font-extrabold text-lg text-[#1E293B]">
          <BootfeetLogo className="w-8 h-8" />
          <span>BOOTFETE</span>
        </Link>

        <nav className="space-y-1.5">
          <NavLink to="/team-lead/dashboard" onClick={() => setMobileOpen(false)} className={navClass}>
            <LayoutDashboard className="w-4 h-4" />
            <span>Dashboard</span>
          </NavLink>
          <NavLink to="/team-lead/verifications" onClick={() => setMobileOpen(false)} className={navClass}>
            <CheckSquare className="w-4 h-4" />
            <span>Verifications</span>
          </NavLink>
          <NavLink to="/team-lead/questions" onClick={() => setMobileOpen(false)} className={navClass}>
            <FileSpreadsheet className="w-4 h-4" />
            <span>Question Banks</span>
          </NavLink>
        </nav>
      </div>

      <button
        type="button"
        onClick={logout}
        className="flex items-center gap-3 px-4 py-3 rounded-2xl text-sm font-semibold text-red-600 hover:bg-red-50 transition"
      >
        <LogOut className="w-4 h-4" />
        <span>Sign Out</span>
      </button>
    </div>
  );

  return (
    <div className="min-h-screen ice-bg flex flex-col lg:flex-row">
      <aside className="hidden lg:block w-64 shrink-0 bg-white/75 backdrop-blur-xl border-r border-white/80">
        {sidebarContent}
      </aside>

      {mobileOpen && (
        <div className="fixed inset-0 z-50 lg:hidden bg-black/30" onClick={() => setMobileOpen(false)}>
          <aside className="w-64 h-full bg-white shadow-xl" onClick={(e) => e.stopPropagation()}>
            <div className="flex justify-end p-3">
              <button type="button" onClick={() => setMobileOpen(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            {sidebarContent}
          </aside>
        </div>
      )}

      <div className="flex-1 flex flex-col min-w-0">
        <header className="h-16 px-4 sm:px-8 flex items-center justify-between bg-white/60 backdrop-blur-md border-b border-white/80">
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => setMobileOpen(true)}
              className="lg:hidden p-2 rounded-xl bg-white border border-slate-200"
            >
              <Menu className="w-5 h-5" />
            </button>
            <span className="text-sm font-semibold text-[#64748B]">Team Lead Portal</span>
          </div>
          <div className="flex items-center gap-3">
            <span className="hidden sm:inline-flex items-center gap-1.5 text-xs font-semibold bg-emerald-50 text-emerald-700 px-3 py-1 rounded-full">
              <span className="w-2 h-2 rounded-full bg-emerald-500" />
              Assigned Scope
            </span>
            <div className="flex items-center gap-2 bg-white px-3 py-1.5 rounded-full border border-slate-100 shadow-sm text-xs font-bold text-[#1E293B]">
              <span className="w-6 h-6 rounded-full bg-[#1E293B] text-white flex items-center justify-center text-[10px]">
                TL
              </span>
              <span>{user?.username || 'teamlead'}</span>
            </div>
          </div>
        </header>

        <main className="flex-1 p-4 sm:p-8 max-w-7xl w-full mx-auto">{children}</main>
      </div>
    </div>
  );
}
