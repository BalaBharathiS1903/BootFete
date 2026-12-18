import RecordActions from './RecordActions';
import { useEffect, useState } from 'react';
import { Mail, Send } from 'lucide-react';
import client, { formatApiError } from '../../api/client';
import {
  BoardCard,
  Button,
  CheckboxField,
  EmptyState,
  Field,
  Input,
  LoadingState,
  Modal,
  Select,
  TagChip,
  Textarea,
  ToastBanner,
} from '../ui';

export default function MessageThreadModal({
  open,
  onClose,
  eventId,
  registration = null,
  role,
  title = undefined,
  onSent = undefined,
}) {
  const [messages, setMessages] = useState([]);
  const [loading, setLoading] = useState(false);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState('');
  const [scope, setScope] = useState('EVENT_HEAD');
  const [subject, setSubject] = useState('');
  const [body, setBody] = useState('');
  const [sendEmail, setSendEmail] = useState(true);

  const scopeOptions = (() => {
    if (role === 'EVENT_HEAD') {
      return registration
        ? [
            { value: 'STUDENT', label: 'Registered Student / Team' },
          ]
        : [
            { value: 'EVENT_STUDENTS', label: 'All Confirmed Students in Event' },
          ];
    }
    return registration
      ? [
          { value: 'STUDENT', label: 'Registered Student / Team' },
          { value: 'EVENT_HEAD', label: 'Event Head' },
        ]
      : [
          { value: 'EVENT_HEAD', label: 'Event Head' },
          { value: 'EVENT_STUDENTS', label: 'Event Confirmed Students' },
          { value: 'ALL', label: 'Everyone (Event Head + Students)' },
        ];
  })();

  const loadMessages = async () => {
    if (!open || (!registration?.id && !eventId)) return;
    setLoading(true);
    setError('');
    try {
      const url = registration?.id
        ? `/api/messages/registration/${registration.id}`
        : `/api/messages/event/${eventId}`;
      const res = await client.get(url);
      setMessages(Array.isArray(res.data) ? res.data : []);
    } catch (err) {
      setError(formatApiError(err, 'Unable to load message history'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (open) {
      setScope(scopeOptions[0]?.value || 'EVENT_HEAD');
      setSubject(registration ? `Update on ${registration.eventTitle} (${registration.registrationCode})` : '');
      setBody('');
      loadMessages();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [open, registration?.id, eventId]);

  const handleSend = async (e) => {
    e.preventDefault();
    if (!body.trim()) return;
    setSending(true);
    setError('');
    try {
      await client.post('/api/messages', {
        eventId: eventId || registration?.eventId,
        registrationId: registration?.id || null,
        recipientScope: scope,
        subject: subject.trim() || null,
        body: body.trim(),
        sendEmail,
      });
      setBody('');
      await loadMessages();
      onSent?.();
    } catch (err) {
      setError(formatApiError(err, 'Failed to send message'));
    } finally {
      setSending(false);
    }
  };

  return (
    <Modal
      open={open}
      onClose={onClose}
      title={title || (registration ? `Messages · ${registration.studentName}` : 'Event Message History')}
      subtitle={registration ? `${registration.registrationCode} · ${registration.eventTitle}` : undefined}
      maxWidth="max-w-xl"
    >
      <div className="space-y-4">
        <div className="bg-[#F4F7FC] rounded-[18px] border border-[#E2E8F0] p-3.5 max-h-72 overflow-y-auto space-y-2.5">
          {loading ? (
            <LoadingState message="Loading thread..." />
          ) : messages.length === 0 ? (
            <EmptyState title="No messages yet" description="Start the conversation below." />
          ) : (
            messages.map((m) => (
              <BoardCard key={m.id} accent="info">
                <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                  <span className="font-bold text-[#1E2432]">{m.senderFullName || m.senderUsername}</span>
                  <span className="text-[11px] text-[#5E6B80]">
                    {m.createdAt ? new Date(m.createdAt).toLocaleString() : ''}
                  </span>
                </div>
                <div className="flex flex-wrap items-center gap-1.5 mt-1">
                  <TagChip>{m.senderRole}</TagChip>
                  <TagChip tone="info">To: {String(m.recipientScope).replace(/_/g, ' ')}</TagChip>
                  {m.sentViaEmail && (
                    <TagChip tone="success">
                      <Mail className="w-3 h-3" /> Email sent
                    </TagChip>
                  )}
                </div>
                {m.subject && <div className="font-semibold text-xs text-[#1E2432] mt-2">{m.subject}</div>}
                <p className="text-xs text-[#525E72] mt-1 whitespace-pre-wrap">{m.body}</p>
                  <RecordActions kind="message" item={m} url={'/api/auth/records/messages/'+m.id} refresh={loadMessages}/>
              </BoardCard>
            ))
          )}
        </div>

        <ToastBanner tone="error" message={error} onClose={() => setError('')} />

        <form onSubmit={handleSend} className="space-y-3">
          <div className="grid sm:grid-cols-2 gap-3">
            <Field id="msg-recipient" label="Recipient">
              <Select id="msg-recipient" value={scope} onChange={(e) => setScope(e.target.value)} className="text-xs">
                {scopeOptions.map((o) => (
                  <option key={o.value} value={o.value}>
                    {o.label}
                  </option>
                ))}
              </Select>
            </Field>
            <Field id="msg-subject" label="Subject">
              <Input
                id="msg-subject"
                value={subject}
                onChange={(e) => setSubject(e.target.value)}
                placeholder="Optional subject"
                className="text-xs"
              />
            </Field>
          </div>
          <Field id="msg-body" label="Message" required>
            <Textarea
              id="msg-body"
              rows={3}
              required
              value={body}
              onChange={(e) => setBody(e.target.value)}
              placeholder="Write your update or instruction..."
            />
          </Field>
          <div className="flex flex-wrap items-center justify-between gap-2 pt-1">
            <CheckboxField
              id="msg-send-email"
              checked={sendEmail}
              onChange={(e) => setSendEmail(e.target.checked)}
              label="Also send via Email (when target has email)"
            />
            <Button type="submit" disabled={sending || !body.trim()}>
              <Send className="w-3.5 h-3.5" /> {sending ? 'Sending...' : 'Send Message'}
            </Button>
          </div>
        </form>
      </div>
    </Modal>
  );
}
