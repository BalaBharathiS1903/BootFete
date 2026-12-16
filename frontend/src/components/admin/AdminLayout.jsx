import { useState } from 'react';
import { Link, NavLink, useNavigate } from 'react-router-dom';
import { LayoutDashboard, Users, Calendar, ShieldCheck, CheckSquare, ClipboardList, LogOut, Menu, X } from 'lucide-react';
import { BootfeetLogo } from '../common/MotionPrimitives';
import { api, clearAuthSession, getStoredUser } from '../../api/client';

export default function AdminLayout({ children, searchValue, onSearchChange, onSearchSubmit }) {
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
    navigate('/admin/login');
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
        <Link to="/admin/dashboard" className="flex items-center gap-2.5 px-2 font-display font-extrabold text-lg text-[#1E293B]">
          <BootfeetLogo className="w-8 h-8" />
          <span>BOOTFETE</span>
        </Link>

        <nav className="space-y-1.5">
          <NavLink to="/admin/dashboard" onClick={() => setMobileOpen(false)} className={navClass}>
            <LayoutDashboard className="w-4 h-4" />
            <span>Dashboard</span>
          </NavLink>
          <NavLink to="/admin/participants" onClick={() => setMobileOpen(false)} className={navClass}>
            <Users className="w-4 h-4" />
            <span>Participants</span>
          </NavLink>
          <NavLink to="/admin/events" onClick={() => setMobileOpen(false)} className={navClass}>
            <Calendar className="w-4 h-4" />
            <span>Events</span>
          </NavLink>
          <NavLink to="/admin/team-leads" onClick={() => setMobileOpen(false)} className={navClass}>
            <ShieldCheck className="w-4 h-4" />
            <span>Team Leads</span>
          </NavLink>
          <NavLink to="/admin/verifications" onClick={() => setMobileOpen(false)} className={navClass}>
            <CheckSquare className="w-4 h-4" />
            <span>Approvals</span>
          </NavLink>
          <NavLink to="/admin/examination-control" onClick={() => setMobileOpen(false)} className={navClass}>
            <ClipboardList className="w-4 h-4" />
            <span>Examination Control</span>
          </NavLink>
        </nav>
      </div>

      <button
        onClick={logout}
        className="flex items-center gap-2.5 px-4 py-3 rounded-2xl text-sm font-semibold text-red-600 hover:bg-white/80 transition-colors"
      >
        <LogOut className="w-4 h-4" />
        <span>Sign Out</span>
      </button>
    </div>
  );

  return (
    <div className="min-h-screen ice-bg flex text-[#1E293B] p-0 lg:p-4 gap-4">
      {/* Desktop Frosted Glass Sidebar */}
      <aside className="hidden lg:block w-60 glass-card rounded-3xl shrink-0 sticky top-4 h-[calc(100vh-2rem)] shadow-soft">
        {sidebarContent}
      </aside>

      {/* Mobile Sidebar Drawer */}
      {mobileOpen && (
        <div className="fixed inset-0 z-50 lg:hidden flex">
          <div className="w-64 bg-white/90 backdrop-blur-xl h-full shadow-xl border-r border-white relative">
            <button
              onClick={() => setMobileOpen(false)}
              className="absolute top-5 right-4 p-1.5 rounded-lg hover:bg-slate-100 text-[#1E293B]"
            >
              <X className="w-5 h-5" />
            </button>
            {sidebarContent}
          </div>
          <div className="flex-1 bg-black/30" onClick={() => setMobileOpen(false)} />
        </div>
      )}

      {/* Right Main Area */}
      <div className="flex-1 flex flex-col min-w-0 gap-4">
        <header className="h-16 px-4 sm:px-6 glass-card lg:rounded-3xl flex items-center justify-between gap-4 sticky top-0 lg:top-4 z-30 shadow-sm">
          <div className="flex items-center gap-3 flex-1">
            <button
              onClick={() => setMobileOpen(true)}
              className="lg:hidden p-2 rounded-xl border border-white bg-white/80 text-[#1E293B]"
              aria-label="Open menu"
            >
              <Menu className="w-5 h-5" />
            </button>

            {onSearchChange ? (
              <form onSubmit={onSearchSubmit} className="w-full max-w-sm">
                <input
                  value={searchValue}
                  onChange={(e) => onSearchChange(e.target.value)}
                  placeholder="Search reg no, name, email, ID..."
                  className="w-full px-4 py-2 rounded-full bg-white/90 border border-white text-[#1E293B] placeholder-[#64748B]/70 text-sm focus:outline-none focus:border-[#1E293B] shadow-sm"
                />
              </form>
            ) : (
              <div className="text-sm font-semibold text-[#64748B]">BOOTFETE Admin Portal</div>
            )}
          </div>

          <div className="flex items-center gap-4">
            <span className="hidden sm:inline-flex items-center gap-2 text-xs font-semibold text-[#1E293B] bg-white/90 px-3 py-1.5 rounded-full shadow-sm">
              <span className="w-2 h-2 rounded-full bg-emerald-500" />
              Portal Active
            </span>
            <div className="flex items-center gap-2">
              <div className="w-8 h-8 rounded-full bg-[#1E293B] text-white font-bold text-xs flex items-center justify-center">
                AD
              </div>
              <span className="hidden sm:inline text-sm font-semibold text-[#1E293B]">{user?.username || 'admin'}</span>
            </div>
          </div>
        </header>

        <main className="flex-1 glass-card lg:rounded-3xl p-4 sm:p-8 shadow-soft">{children}</main>
      </div>
    </div>
  );
}
