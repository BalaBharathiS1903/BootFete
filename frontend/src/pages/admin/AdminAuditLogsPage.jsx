import RecordActions from '../../components/common/RecordActions';
import { useEffect, useState } from 'react';
import { MessageSquare, ShieldAlert, ShieldCheck } from 'lucide-react';
import AdminLayout from '../../components/admin/AdminLayout';
import EventMessagesPanel from '../../components/common/EventMessagesPanel';
import client, { formatApiError } from '../../api/client';
import {
  BoardCard,
  Button,
  EmptyState,
  LoadingState,
  Select,
  SurfaceCard,
  TagChip,
  ToastBanner,
  WellColumn,
} from '../../components/ui';

export default function AdminAuditLogsPage() {
  const [tab, setTab] = useState('overrides');
  const [logs, setLogs] = useState([]);
  const [allMessages, setAllMessages] = useState([]);
  const [events, setEvents] = useState([]);
  const [selectedEventId, setSelectedEventId] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    setLoading(true);
    Promise.all([
      client.get('/api/admin/audit-logs/overrides'),
      client.get('/api/admin/audit-logs'),
      client.get('/api/messages/admin/all'),
      client.get('/api/admin/events'),
    ])
      .then(([ovRes, allRes, msgRes, evRes]) => {
        setLogs(tab === 'overrides' ? ovRes.data || [] : allRes.data || []);
        setAllMessages(msgRes.data || []);
        const evList = evRes.data || [];
        setEvents(evList);
        if (evList.length > 0 && !selectedEventId) setSelectedEventId(String(evList[0].id));
      })
      .catch((err) => setError(formatApiError(err, 'Failed to load audit & message logs')))
      .finally(() => setLoading(false));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [tab]);

  return (
    <AdminLayout>
      <div className="space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="font-display font-extrabold text-2xl text-[#1E2432]">
              Audit Logs, Overrides &amp; Messages
            </h1>
            <p className="text-xs text-[#525E72]">
              Track every rule/approval override (who, what, when, reason) and message any event head or participant.
            </p>
          </div>
          <div className="flex flex-wrap gap-1.5">
            {[
              { id: 'overrides', label: 'Rule Overrides' },
              { id: 'all', label: 'Full Audit Trail' },
              { id: 'messages', label: 'Message Anyone' },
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
          </div>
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
        ) : logs.length === 0 ? (
          <EmptyState
            icon={ShieldCheck}
            title="No audit entries yet"
            description="Overrides and administrative actions appear here automatically."
          />
        ) : (
          <WellColumn
            icon={tab === 'overrides' ? ShieldAlert : ShieldCheck}
            title={tab === 'overrides' ? 'Admin Rule & Approval Overrides' : 'System Audit Trail'}
            count={logs.length}
          >
            <div className="space-y-2.5">
              {logs.map((l) => (
                <BoardCard key={l.id} accent={l.overrideFlag ? 'warning' : 'obsidian'}>
                  <div className="text-xs space-y-1">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div className="flex items-center gap-2">
                        <span className="font-bold text-[#1E2432]">{l.action}</span>
                        <TagChip>{l.actorType} #{l.actorId ?? 'system'}</TagChip>
                        {l.overrideFlag && <TagChip tone="warning">OVERRIDE</TagChip>}
                      </div>
                      <span className="text-[11px] text-[#5E6B80]">
                        {l.createdAt ? new Date(l.createdAt).toLocaleString() : ''}
                      </span>
                    </div>
                    <div className="text-[#525E72]">
                      Target: {l.entityType} ({l.entityId}) — {l.details}
                    </div>
                    {l.reason && <div className="text-[#92400E] font-semibold">Reason: {l.reason}</div>}
                  </div>
                </BoardCard>
              ))}
            </div>
          </WellColumn>
        )}
      </div>
    </AdminLayout>
  );
}
