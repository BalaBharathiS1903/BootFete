import EventWordmark from './EventWordmark';
import { EVENT_NAME } from '../../data/brand.js';
import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { ArrowLeft, Calendar, LogOut, Menu, Search, X } from 'lucide-react';
import { BootfeetLogo } from './MotionPrimitives';
import PushPreference from './PushPreference';
import { disablePush } from '../../api/firebase';
import client, { clearAuthSession, getStoredUser } from '../../api/client';

/**
 * Unified application shell implementing the frosted Ice-Mist workspace frame,
 * crisp white navigation sidebar with #363D4E Obsidian Slate active pills,
 * top quick-search/header bar, and mobile navigation drawer.
 */
export default function PortalShell({
  roleLabel,
  fixedNavigation = false,
  navItems,
  subtitle = `20.01.2027 · ${EVENT_NAME}`,
  searchQuery = undefined,
  onSearchChange = undefined,
  searchPlaceholder = 'Search entries, events, venues...',
  children,
}) {
  const location = useLocation();
  const navigate = useNavigate();
  const [mobileOpen, setMobileOpen] = useState(false);

  const user = getStoredUser();
  const username = user?.username || roleLabel;
  const initials = String(username || 'BF').slice(0, 2).toUpperCase();

  const handleLogout = async () => {
    await disablePush(user?.userId).catch(() => {});
    try {
      await client.post('/api/auth/logout');
    } catch {
      // ignore if token already expired
    }
    clearAuthSession();
    navigate('/login');
  };

  return (
    <div className={`w-full ice-canvas flex flex-col lg:flex-row ${fixedNavigation ? 'h-dvh overflow-hidden' : 'min-h-screen'}`}>
      {/* Desktop Sidebar Rail */}
      <aside className={`hidden lg:flex lg:flex-col lg:w-64 shrink-0 bg-white border-r border-[#E2E8F0] p-6 justify-between ${fixedNavigation ? 'overflow-y-auto overscroll-contain' : 'min-h-screen'}`}>
          <div>
            <Link to="/" className="flex items-center gap-2.5 px-2">
              <BootfeetLogo className="w-9 h-12" />
              <div>
                <EventWordmark className="text-xl text-ink" />
                <div className="text-[11px] font-medium text-[#525E72]">Workspace</div>
              </div>
            </Link>

            <nav aria-label="Portal navigation" className="mt-8 space-y-1.5">
              {navItems.map((item) => {
                const Icon = item.icon;
                const active = item.exact
                  ? location.pathname === item.to
                  : location.pathname.startsWith(item.to);
                return (
                  <Link
                    key={item.to}
                    to={item.to}
                    className={`flex items-center gap-3 px-4 py-2.5 rounded-full text-xs font-semibold transition-all focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#363D4E]/40 ${
                      active
                        ? 'bg-[#363D4E] text-white shadow-soft'
                        : 'text-[#525E72] hover:text-[#1E2432] hover:bg-[#F4F7FC]'
                    }`}
                  >
                    <Icon className="w-4 h-4 shrink-0" />
                    <span className="truncate">{item.label}</span>
                  </Link>
                );
              })}
            </nav>
          </div>

          <div className="space-y-1.5 pt-4 border-t border-[#E2E8F0]">
            <Link
              to="/schedule"
              className="flex items-center gap-2.5 px-4 py-2 rounded-full text-xs font-semibold text-[#525E72] hover:text-[#1E2432] hover:bg-[#F4F7FC] transition"
            >
              <ArrowLeft className="w-4 h-4" /> Public Schedule
            </Link>
            <button
              type="button"
              onClick={handleLogout}
              className="w-full flex items-center gap-2.5 px-4 py-2 rounded-full text-xs font-semibold text-[#991B1B] hover:bg-[#FEECEE] transition"
            >
              <LogOut className="w-4 h-4" /> Sign Out
            </button>
          </div>
        </aside>

        {/* Main Workspace Surface */}
        <div className="flex-1 flex flex-col min-w-0 min-h-0 bg-[#FFFFFF]/70">
          {/* Top Bar */}
          <header className={`px-4 sm:px-7 py-4 border-b border-[#E2E8F0]/80 flex flex-wrap items-center justify-between gap-3 ${fixedNavigation ? 'sticky top-0 z-30 shrink-0 bg-white' : 'bg-white/85 backdrop-blur'}`}>
            <div className="flex items-center gap-3 flex-1 min-w-0">
              <button
                type="button"
                onClick={() => setMobileOpen((o) => !o)}
                aria-label="Toggle workspace menu"
                className="lg:hidden w-9 h-9 rounded-full bg-white border border-[#E2E8F0] flex items-center justify-center text-[#1E2432]"
              >
                {mobileOpen ? <X className="w-4 h-4" /> : <Menu className="w-4 h-4" />}
              </button>

              <Link to="/" className="lg:hidden shrink-0">
                <BootfeetLogo className="w-7 h-10" />
              </Link>
              {onSearchChange ? (
                <div className="relative flex-1 max-w-sm">
                  <Search className="w-4 h-4 text-[#5E6B80] absolute left-3.5 top-1/2 -translate-y-1/2" />
                  <input
                    type="search"
                    aria-label="Workspace search"
                    value={searchQuery ?? ''}
                    onChange={(e) => onSearchChange(e.target.value)}
                    placeholder={searchPlaceholder}
                    className="w-full pl-9 pr-4 py-2 rounded-full bg-[#F4F7FC] border border-[#E2E8F0] text-xs text-[#1E2432] placeholder:text-[#5E6B80] focus:outline-none focus:bg-white focus:border-[#363D4E]"
                  />
                </div>
              ) : (
                <div className="hidden sm:flex items-center gap-2 text-xs text-[#525E72] font-medium px-3.5 py-1.5 rounded-full bg-[#F4F7FC] border border-[#E2E8F0]">
                  <Calendar className="w-3.5 h-3.5 text-[#363D4E]" />
                  <span>{subtitle}</span>
                </div>
              )}
            </div>

            <div className="flex items-center gap-2.5">
              <Link
                to="/events"
                className="hidden sm:inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-full bg-white border border-[#DCE3EE] text-xs font-semibold text-[#1E2432] hover:bg-[#F4F7FC]"
              >
                Events
              </Link>
              <Link
                to="/status"
                className="hidden sm:inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-full bg-white border border-[#DCE3EE] text-xs font-semibold text-[#1E2432] hover:bg-[#F4F7FC]"
              >
                Status Lookup
              </Link>
              <div className="flex items-center gap-2.5 pl-2">
                <div className="w-8 h-8 rounded-full bg-[#363D4E] text-white text-xs font-bold flex items-center justify-center">
                  {initials}
                </div>
                <div className="hidden sm:block text-left leading-tight">
                  <div className="text-xs font-bold text-[#1E2432]">{username}</div>
                  <div className="text-[10px] font-semibold text-[#525E72]">{roleLabel}</div>
                </div>
              </div>
            </div>
          </header>

          {/* Mobile Drawer */}
          {mobileOpen && (
            <div className={`lg:hidden bg-white border-b border-[#E2E8F0] px-4 py-3 space-y-1 ${fixedNavigation ? 'min-h-0 overflow-y-auto overscroll-contain' : ''}`}>
              {navItems.map((item) => {
                const Icon = item.icon;
                const active = item.exact
                  ? location.pathname === item.to
                  : location.pathname.startsWith(item.to);
                return (
                  <Link
                    key={item.to}
                    to={item.to}
                    onClick={() => setMobileOpen(false)}
                    className={`flex items-center gap-2.5 px-4 py-2 rounded-full text-xs font-semibold ${
                      active ? 'bg-[#363D4E] text-white' : 'text-[#525E72]'
                    }`}
                  >
                    <Icon className="w-4 h-4" /> {item.label}
                  </Link>
                );
              })}
              <button
                type="button"
                onClick={handleLogout}
                className="w-full flex items-center gap-2.5 px-4 py-2 rounded-full text-xs font-semibold text-[#991B1B]"
              >
                <LogOut className="w-4 h-4" /> Sign Out
              </button>
            </div>
          )}

          {/* Workspace Page Body */}
          <main className={`flex-1 w-full ${fixedNavigation ? 'min-h-0 overflow-y-auto' : ''}`}>
            {user?.userId && <PushPreference userId={user.userId} />}
            <div className="p-4 sm:p-6 lg:p-8">{children}</div>
          </main>
        </div>
    </div>
  );
}
