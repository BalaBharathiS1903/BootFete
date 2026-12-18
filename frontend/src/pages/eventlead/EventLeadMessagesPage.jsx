import { useEffect, useState } from 'react';
import EventLeadLayout from '../../components/role/EventLeadLayout';
import EventMessagesPanel from '../../components/common/EventMessagesPanel';
import client from '../../api/client';

export default function EventLeadMessagesPage() {
  const [event, setEvent] = useState(null);

  useEffect(() => {
    client
      .get('/api/event-lead/dashboard')
      .then((res) => setEvent(res.data?.assignedEvent || null))
      .catch(() => {});
  }, []);

  return (
    <EventLeadLayout>
      <div className="space-y-4">
        <div>
          <h1 className="font-display font-extrabold text-2xl text-[#1E2432]">
            {event ? `${event.title} · Messages` : 'Event Messages'}
          </h1>
          <p className="text-xs text-[#525E72]">
            Communicate with confirmed students for this event.
          </p>
        </div>
        {event && <EventMessagesPanel eventId={event.id} eventTitle={event.title} role="EVENT_HEAD" />}
      </div>
    </EventLeadLayout>
  );
}
