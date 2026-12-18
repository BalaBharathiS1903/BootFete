import {
  AlertTriangle,
  BookOpen,
  Trophy,
  Calendar,
  LayoutDashboard,
  ShieldCheck,
  TerminalSquare,
  UserCog,
  Users,
} from 'lucide-react';
import PortalShell from '../common/PortalShell';

const NAV_ITEMS = [
  { to: '/admin', label: 'Overview', icon: LayoutDashboard, exact: true },
  { to: '/admin/events', label: 'Events & Venues', icon: Calendar },
  { to: '/admin/participants', label: 'Registrations & Overrides', icon: Users },
  { to: '/admin/conflicts', label: 'Form Conflicts', icon: AlertTriangle },
  { to: '/admin/head-access', label: 'Event Head Access', icon: ShieldCheck },
  { to: '/admin/users', label: 'Users & Roles', icon: UserCog },
  { to: '/admin/students', label: 'Student Details', icon: BookOpen },
  { to: '/admin/operations', label: 'Results & Forms', icon: Trophy },
  { to: '/admin/retests', label: 'Retest Requests', icon: ShieldCheck },
  { to: '/admin/tests', label: 'Online Tests', icon: TerminalSquare },
  { to: '/admin/audit-logs', label: 'Audit & Messages', icon: ShieldCheck },
  { to: '/admin/api', label: 'API Documentation', icon: BookOpen },
];

export default function AdminLayout({ children, searchQuery = undefined, onSearchChange = undefined, searchPlaceholder = undefined }) {
  return (
    <PortalShell
      roleLabel="Admin Control"
      navItems={NAV_ITEMS}
      searchPlaceholder={searchPlaceholder}
      searchQuery={searchQuery}
      onSearchChange={onSearchChange}
    >
      {children}
    </PortalShell>
  );
}
