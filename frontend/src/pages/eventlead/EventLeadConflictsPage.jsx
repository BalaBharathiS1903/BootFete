import EventLeadLayout from '../../components/role/EventLeadLayout';
import ConflictsListView from '../../components/common/ConflictsListView';

export default function EventLeadConflictsPage() {
  return (
    <EventLeadLayout>
      <ConflictsListView
        endpoint="/api/event-lead/conflicts"
        title="Event Validation Conflicts"
        subtitle="Rows from Google Forms or CSV uploads that failed clash or max-2 rules for your assigned event."
      />
    </EventLeadLayout>
  );
}
