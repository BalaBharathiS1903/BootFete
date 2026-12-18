import AdminLayout from '../../components/admin/AdminLayout';
import ConflictsListView from '../../components/common/ConflictsListView';

export default function AdminConflictsPage() {
  return (
    <AdminLayout>
      <ConflictsListView
        endpoint="/api/admin/conflicts"
        title="Validation & Google Form Conflicts"
        subtitle="Retry clash checks after cancelling/adjusting rounds, dismiss rows, or apply an audit-logged Admin Override."
        canResolve
      />
    </AdminLayout>
  );
}
