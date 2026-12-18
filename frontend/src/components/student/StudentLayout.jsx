import { BookOpen } from 'lucide-react';
import PortalShell from '../common/PortalShell';

const NAV_ITEMS = [
  { to: '/student/dashboard', label: 'My Events & Tests', icon: BookOpen, exact: true },
];

export default function StudentLayout({ children }) {
  return (
    <PortalShell
      roleLabel="Participant"
      navItems={NAV_ITEMS}
      subtitle="Online Test & Schedule"
    >
      {children}
    </PortalShell>
  );
}
