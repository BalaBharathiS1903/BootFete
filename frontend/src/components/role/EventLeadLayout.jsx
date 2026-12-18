import { AlertTriangle, BookOpen, LayoutDashboard, MessageSquare, Users } from 'lucide-react';
import PortalShell from '../common/PortalShell';

const NAV_ITEMS = [
  { to: '/event-lead', label: 'Event Overview', icon: LayoutDashboard, exact: true },
  { to: '/event-lead/registrations', label: 'Roster & Check-In', icon: Users },
  { to: '/event-lead/conflicts', label: 'Form Conflicts', icon: AlertTriangle },
  { to: '/event-lead/messages', label: 'Messages', icon: MessageSquare },
  { to: '/event-lead/results', label: 'Results & Retests', icon: BookOpen },
  { to: '/event-lead/questions', label: 'Question Banks', icon: BookOpen },
];

export default function EventLeadLayout({ children, searchQuery = undefined, onSearchChange = undefined }) {
  return (
    <PortalShell
      roleLabel="Event Head"
      navItems={NAV_ITEMS}
      subtitle="Registration & Attendance"
      searchQuery={searchQuery}
      onSearchChange={onSearchChange}
    >
      {children}
    </PortalShell>
  );
}
