import { useRef, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { ArrowUpRight, Menu, X } from 'lucide-react';
import { BootfeetLogo } from './MotionPrimitives';
import { getRoleHomePath, getStoredToken, getStoredUser } from '../../api/client';

export default function Navbar() {
  const [open, setOpen] = useState(false);
  const menuButton = useRef(null);
  const location = useLocation();
  const token = getStoredToken();
  const role = getStoredUser()?.role;

  const isActive = (path) =>
    path === '/' ? location.pathname === '/' : location.pathname.startsWith(path);

  return (
    <header
      className="sticky top-0 z-40 w-full bg-white/95 backdrop-blur-xl border-b border-[#E2E8F0]"
      onBlur={event => {
        if (!event.currentTarget.contains(event.relatedTarget)) setOpen(false);
      }}
      onKeyDown={event => {
        if (open && event.key === 'Escape') {
          setOpen(false);
          menuButton.current?.focus();
        }
      }}
    >
      <div className="w-full px-4 sm:px-8 lg:px-12">
        <div className="flex items-center justify-between h-16">
          <Link to="/" className="flex items-center gap-2.5 font-display font-bold text-[#1E2432]">
            <BootfeetLogo className="w-9 h-12" />
            <span className="text-base tracking-tight">BOOTFETE</span>
            <span className="hidden sm:inline text-[11px] font-semibold px-2.5 py-0.5 rounded-full bg-[#DFE5EF] text-[#363D4E]">
              2027
            </span>
          </Link>

          <nav aria-label="Primary navigation" className="hidden md:flex items-center gap-1.5 text-xs font-semibold">
            {[
              { to: '/', label: 'Home' },
              { to: '/events', label: 'Events' },
              { to: '/schedule', label: 'Schedule' },
              { to: '/status', label: 'Check Status' },
            ].map((item) => (
              <Link
                key={item.to}
                to={item.to}
                className={`px-3.5 py-1.5 rounded-full transition ${
                  isActive(item.to)
                    ? 'bg-[#363D4E] text-white'
                    : 'text-[#525E72] hover:text-[#1E2432] hover:bg-[#F4F7FC]'
                }`}
              >
                {item.label}
              </Link>
            ))}
          </nav>

          <div className="hidden md:flex items-center gap-2">
            <Link
              to={token ? getRoleHomePath(role) : '/login'}
              className="px-4 py-2 rounded-full bg-white border border-[#DCE3EE] text-xs font-semibold text-[#1E2432] hover:bg-[#F4F7FC] transition"
            >
              {token ? 'Workspace' : 'Sign In'}
            </Link>
            <Link
              to="/register"
              className="inline-flex items-center gap-1.5 px-4 py-2 rounded-full bg-[#363D4E] text-white text-xs font-semibold hover:bg-[#252B38] transition shadow-xs"
            >
              Register Now <ArrowUpRight className="w-3.5 h-3.5" />
            </Link>
          </div>

          <button
            ref={menuButton}
            type="button"
            onClick={() => setOpen((o) => !o)}
            className="md:hidden p-3 rounded-full text-[#1E2432] hover:bg-[#F4F7FC]"
            aria-label="Toggle Menu"
            aria-expanded={open}
            aria-controls="mobile-navigation"
          >
            {open ? <X className="w-5 h-5" /> : <Menu className="w-5 h-5" />}
          </button>
        </div>

        <nav
          id="mobile-navigation"
          aria-label="Mobile navigation"
          className={`${open ? 'flex' : 'hidden'} menu-panel absolute inset-x-4 top-full md:hidden max-h-[calc(100dvh-5rem)] overflow-y-auto mt-2 p-4 rounded-[24px] bg-white border border-[#E2E8F0] shadow-frame flex-col gap-1 text-sm font-semibold [&>a]:min-h-11 [&>a]:flex [&>a]:items-center`}
        >
            <Link to="/" onClick={() => setOpen(false)} className="py-2 px-3 rounded-full hover:bg-[#F4F7FC]">
              Home
            </Link>
            <Link to="/events" onClick={() => setOpen(false)} className="py-2 px-3 rounded-full hover:bg-[#F4F7FC]">
              All Events
            </Link>
            <Link to="/schedule" onClick={() => setOpen(false)} className="py-2 px-3 rounded-full hover:bg-[#F4F7FC]">
              Full Schedule
            </Link>
            <Link to="/status" onClick={() => setOpen(false)} className="py-2 px-3 rounded-full hover:bg-[#F4F7FC]">
              Check Status
            </Link>
            <Link
              to={token ? getRoleHomePath(role) : '/login'}
              onClick={() => setOpen(false)}
              className="py-2 px-3 rounded-full hover:bg-[#F4F7FC]"
            >
              {token ? 'My Workspace' : 'Sign In'}
            </Link>
            <Link
              to="/register"
              onClick={() => setOpen(false)}
              className="mt-1 py-2.5 px-4 rounded-full bg-[#363D4E] text-white justify-center"
            >
              Register Now
            </Link>
        </nav>
      </div>
    </header>
  );
}
