import EventWordmark from '../common/EventWordmark';
import { useEffect, useRef, useState } from 'react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import {
  AlertTriangle, BookOpen, CalendarDays, CalendarRange, ChevronRight, ClipboardCheck,
  ClipboardList, FileDown, History, LayoutDashboard, LogOut, Mail, Menu, MessagesSquare,
  Medal, RotateCcw, Search, ShieldCheck, TerminalSquare, Trophy, UserCog, Users, UsersRound, X,
} from 'lucide-react';
import { BootfeetLogo } from '../common/MotionPrimitives';
import PushPreference from '../common/PushPreference';
import client, { clearAuthSession, getStoredUser } from '../../api/client';
import { disablePush } from '../../api/firebase';
import './admin.css';

/** @type {Record<string, [string, string, import('lucide-react').LucideIcon][]>} */
const groups = {
  Dashboard: [['', 'Overview', LayoutDashboard]],
  Registration: [
    ['/teams', 'Teams', UsersRound], ['/students', 'Participants', Users],
    ['/participants', 'Event Registrations', ClipboardList], ['/conflicts', 'Form Conflicts', AlertTriangle],
  ],
  Events: [['/events', 'Manage Events', CalendarDays], ['/schedule', 'Event Schedule', CalendarRange]],
  Operations: [
    ['/attendance', 'Attendance', ClipboardCheck], ['/tests', 'Online Tests', TerminalSquare],
    ['/retests', 'Retest Requests', RotateCcw],
  ],
  Results: [['/operations', 'Result Management', Trophy], ['/leaderboard', 'Leaderboard', Medal]],
  Communication: [['/announcements', 'Announcements', Mail], ['/messages', 'Messages', MessagesSquare]],
  Reports: [['/reports', 'Reports', FileDown]],
  Settings: [
    ['/head-access', 'Event Head Access', ShieldCheck], ['/users', 'Users & Roles', UserCog],
    ['/audit-logs', 'Activity Logs', History], ['/api', 'API Documentation', BookOpen],
  ],
};

export default function AdminLayout({ children, searchQuery = '', onSearchChange = undefined, searchPlaceholder = '' }) {
  const { pathname } = useLocation();
  const navigate = useNavigate();
  const user = getStoredUser();
  const [open, setOpen] = useState(false);
  const drawer = useRef(null);
  const toggle = useRef(null);
  const group = Object.keys(groups).find(key => groups[key].some(([path]) => '/admin' + path === pathname)) || 'Dashboard';
  const title = groups[group].find(([path]) => '/admin' + path === pathname)?.[1];
  useEffect(() => {
    const panel = drawer.current;
    if (open) {
      panel.showModal();
      panel.querySelector('[aria-current]')?.focus();
    } else if (panel.open) panel.close();
  }, [open]);
  async function logout() {
    await disablePush(user?.userId).catch(() => {});
    try { await client.post('/api/auth/logout'); } catch { /* Clear the local session even if offline. */ }
    finally { clearAuthSession(); navigate('/admin/login', { replace: true }); }
  }
  const nav = <>
    <div className="admin-brand">
      <Link to="/" className="flex items-center gap-3">
        <BootfeetLogo className="w-10 h-10 rounded-lg bg-white"/>
        <span><EventWordmark className="text-xl" /><small>Bishop Heber College</small></span>
      </Link>
      <button className="lg:hidden" aria-label="Close menu" onClick={() => setOpen(false)}><X size={20}/></button>
    </div>
    <nav aria-label="Portal navigation">
      {Object.entries(groups).map(([section, items]) => <div key={section}>
        <p>{section}</p>
        {items.map(([path, label, Icon]) =>
          <NavLink key={path} end to={'/admin' + path} onClick={() => setOpen(false)}>
            <Icon size={17} aria-hidden/>{label}
          </NavLink>)}
      </div>)}
    </nav>
    <button className="admin-signout" onClick={logout}><LogOut size={17}/> Sign Out</button>
  </>;
  return <div className="admin-frame">
    <aside className="admin-nav hidden lg:flex">{nav}</aside>
    <dialog ref={drawer} className="admin-nav" onClose={() => { setOpen(false); toggle.current?.focus(); }}
      onClick={e => { if (e.clientX > e.currentTarget.offsetWidth) setOpen(false); }} aria-label="Administration menu">{nav}</dialog>
    <div className="min-w-0 flex-1 flex flex-col">
      <header className="admin-top">
        <button className="lg:hidden p-2" aria-label="Toggle workspace menu" ref={toggle} aria-expanded={open} onClick={() => setOpen(true)}><Menu size={20}/></button>
        <div className="flex items-center gap-2 text-sm min-w-0">
          <span className="hidden sm:inline text-slate-500">{group}</span><ChevronRight className="hidden sm:block" size={15}/>
          <strong>{title}</strong>
        </div>
        <div className="ml-auto flex items-center gap-3">
          <div className="hidden xl:flex gap-4 mr-3 text-xs text-slate-600">
            <Link to="/events">Public events</Link><Link to="/schedule">Public schedule</Link><Link to="/status">Status lookup</Link>
          </div>
          <div className="admin-avatar" title={user?.username}>{user?.username?.slice(0,2).toUpperCase()}</div>
          <div className="hidden sm:block text-sm"><strong>{user?.username}</strong><small>Administrator</small></div>
        </div>
      </header>
      <main>
        {user?.userId && <PushPreference userId={user.userId}/>}
        <div className="admin-content">
          {onSearchChange && <label className="flex items-center gap-2 mb-5 border rounded-lg px-3 max-w-md">
            <Search size={16}/><input className="flex-1 py-2 text-sm" type="search" aria-label="Workspace search"
              value={searchQuery} onChange={e => onSearchChange(e.target.value)} placeholder={searchPlaceholder}/>
          </label>}
          {children}
        </div>
      </main>
    </div>
  </div>;
}
