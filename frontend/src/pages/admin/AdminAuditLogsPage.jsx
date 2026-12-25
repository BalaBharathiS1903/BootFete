import RecordActions from '../../components/common/RecordActions';
import { useEffect, useState } from 'react';
import { MessageSquare } from 'lucide-react';
import AdminLayout from '../../components/admin/AdminLayout';
import EventMessagesPanel from '../../components/common/EventMessagesPanel';
import client, { formatApiError } from '../../api/client';
import {
  BoardCard,
  Button,
  Input, DataTable,
  LoadingState,
  Select,
  SurfaceCard,
  ToastBanner,
  WellColumn,
} from '../../components/ui';

export default function AdminAuditLogsPage({ messages = false }) {
  const [tab, setTab] = useState(messages ? 'messages' : new URLSearchParams(window.location.search).has('attendance') ? 'attendance' : 'all');
  const [logs, setLogs] = useState([]);
  const [allMessages, setAllMessages] = useState([]);
  const [events, setEvents] = useState([]);
  const [selectedEventId, setSelectedEventId] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [query, setQuery] = useState('');
  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    async function load() {
      try {
        if (messages) {
          const [activity, choices] = await Promise.all([client.get('/api/messages/admin/all'), client.get('/api/admin/events')]);
          if (!active) return;
          setAllMessages(activity.data);
          setEvents(choices.data);
          setSelectedEventId(String(choices.data[0]?.id || ''));
        } else {
          const { data } = await client.get('/api/admin/audit-logs' + (tab === 'overrides' ? '/overrides' : ''));
          if (active) setLogs(tab === 'attendance' ? data.filter(l => l.action.startsWith('ATTENDANCE_')) : data);
        }
      } catch (err) { if (active) setError(formatApiError(err)); }
      finally { if (active) setLoading(false); }
    }
    load();
    return () => { active = false; };
  }, [tab, messages]);

  const matches = logs.filter(l => [l.action,l.details,l.actorRole,l.actorUserId,l.entityType,l.entityId,l.reason]
    .join(' ').toLowerCase().includes(query.trim().toLowerCase()));

  return (
    <AdminLayout>
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="font-display font-extrabold text-2xl text-[#1E2432]">
              {messages ? 'Messages' : 'Activity Logs'}
            </h1>
            <p className="text-xs text-[#525E72]">
              {messages ? 'Contact an event head or participant.' : 'Review the latest 100 actions, filter them by attendance or browse all overrides.'}
            </p>
          </div>
          {!messages && <div className="flex flex-wrap gap-1.5">
            {[
              { id: 'overrides', label: 'Rule Overrides' },
              { id: 'all', label: 'Recent activity' },
              { id: 'attendance', label: 'Attendance' },
            ].map((t) => (
              <Button
                key={t.id}
                size="xs"
                variant={tab === t.id ? 'primary' : 'secondary'}
                onClick={() => setTab(t.id)}
              >
                {t.label}
              </Button>
            ))}
          </div>}
        </div>

        <ToastBanner tone="error" message={error} onClose={() => setError('')} />

        {loading ? (
          <LoadingState message="Loading audit history..." />
        ) : tab === 'messages' ? (
          <div className="space-y-6">
            <SurfaceCard className="p-4 flex flex-wrap items-center gap-3 text-xs">
              <span className="font-bold text-[#1E2432]">Target Event:</span>
              <Select
                value={selectedEventId}
                onChange={(e) => setSelectedEventId(e.target.value)}
                className="!w-auto text-xs"
              >
                {events.map((ev) => (
                  <option key={ev.id} value={ev.id}>{ev.title}</option>
                ))}
              </Select>
            </SurfaceCard>
            {selectedEventId && (
              <EventMessagesPanel
                eventId={Number(selectedEventId)}
                eventTitle={events.find((e) => String(e.id) === selectedEventId)?.title || ''}
                role="ADMIN"
              />
            )}
            <WellColumn icon={MessageSquare} title="Recent Global Messages" count={allMessages.length}>
              <div className="space-y-2.5 max-h-96 overflow-y-auto">
                {allMessages.map((m) => (
                  <BoardCard key={m.id} accent="info">
                    <div className="text-xs space-y-1">
                      <div className="flex justify-between">
                        <span className="font-bold text-[#1E2432]">{m.eventTitle} · {m.senderUsername} → {m.recipientScope}</span>
                        <span className="text-[11px] text-[#5E6B80]">{m.createdAt ? new Date(m.createdAt).toLocaleString() : ''}</span>
                      </div>
                      <p className="text-[#525E72]">{m.body}</p>
                  <RecordActions kind="message" item={m} url={'/api/auth/records/messages/'+m.id} refresh={async()=>setAllMessages((await client.get('/api/messages/admin/all')).data)}/>
                    </div>
                  </BoardCard>
                ))}
              </div>
            </WellColumn>
          </div>
        ) : (
          <div className="space-y-4">
            <Input type="search" aria-label="Search activity" placeholder="Action, actor ID or registration code" value={query} onChange={e => setQuery(e.target.value)} className="max-w-sm"/>
            <DataTable key={tab + query} rows={matches} emptyMessage="No matching activity." columns={[
              { key:'createdAt', label:'Date and time', render:l => new Date(l.createdAt).toLocaleString() },
              { key:'action', label:'Activity', render:l => <strong>{l.action.replaceAll('_',' ')}</strong> },
              { key:'actor', label:'Actor', render:l => (l.actorRole || 'System') + (l.actorUserId ? ' #' + l.actorUserId : '') },
              { key:'entity', label:'Record', render:l => [l.entityType,l.entityId].join(' ') },
              { key:'details', label:'Details', render:l => <>{l.details}<small>{l.reason}</small></> },
            ]}/>
          </div>
        )}
      </div>
    </AdminLayout>
  );
}
