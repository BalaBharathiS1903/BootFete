import RecordActions from './RecordActions';
import { useEffect, useState } from 'react';
import { Calendar, Mail, MessageSquare, Send } from 'lucide-react';
import client, { formatApiError } from '../../api/client';
import {
  BoardCard,
  Button,
  CheckboxField,
  EmptyState,
  Field,
  Input,
  LoadingState,
  Select,
  SurfaceCard,
  TagChip,
  Textarea,
  ToastBanner,
  WellColumn,
} from '../ui';

export default function EventMessagesPanel({ eventId, eventTitle, role }) {
  const [messages, setMessages] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [toast, setToast] = useState('');
  const [sending, setSending] = useState(false);

  const scopes =
    role === 'EVENT_HEAD'
      ? [
          { value: 'EVENT_STUDENTS', label: 'Confirmed Students in This Event' },
        ]
      : [
          { value: 'ALL', label: 'Everyone (Event Head + Students)' },
          { value: 'EVENT_HEAD', label: 'Event Head' },
          { value: 'EVENT_STUDENTS', label: 'Confirmed Students in This Event' },
        ];

  const [scope, setScope] = useState(scopes[0].value);
  const [subject, setSubject] = useState('');
  const [body, setBody] = useState('');
  const [sendEmail, setSendEmail] = useState(true);

  const load = async () => {
    if (!eventId) return;
    setLoading(true);
    setError('');
    try {
      const res = await client.get(`/api/messages/event/${eventId}`);
      setMessages(Array.isArray(res.data) ? res.data : []);
    } catch (err) {
      setError(formatApiError(err, 'Failed to load messages'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [eventId]);

  const handleSend = async (e) => {
    e.preventDefault();
    if (!body.trim() || !eventId) return;
    setSending(true);
    setError('');
    try {
      await client.post('/api/messages', {
        eventId,
        recipientScope: scope,
        subject: subject.trim() || `${eventTitle} Announcement`,
        body: body.trim(),
        sendEmail,
      });
      setSubject('');
      setBody('');
      setToast('Message delivered to thread.');
      setTimeout(() => setToast(''), 3500);
      await load();
    } catch (err) {
      setError(formatApiError(err, 'Unable to send message'));
    } finally {
      setSending(false);
    }
  };

  return (
    <div className="grid lg:grid-cols-12 gap-6">
      <SurfaceCard className="lg:col-span-5 p-6 space-y-4 h-fit">
        <h2 className="font-display font-bold text-lg text-[#1E2432] flex items-center gap-2">
          <Send className="w-4 h-4 text-[#363D4E]" /> Send Message
        </h2>
        <ToastBanner tone="success" message={toast} onClose={() => setToast('')} />
        <ToastBanner tone="error" message={error} onClose={() => setError('')} />

        <form onSubmit={handleSend} className="space-y-3">
          <Field id="ev-msg-scope" label="Recipient Scope">
            <Select id="ev-msg-scope" value={scope} onChange={(e) => setScope(e.target.value)} className="text-xs">
              {scopes.map((s) => (
                <option key={s.value} value={s.value}>
                  {s.label}
                </option>
              ))}
            </Select>
          </Field>
          <Field id="ev-msg-subj" label="Subject">
            <Input
              id="ev-msg-subj"
              value={subject}
              onChange={(e) => setSubject(e.target.value)}
              placeholder={`${eventTitle || 'Event'} update`}
              className="text-xs"
            />
          </Field>
          <Field id="ev-msg-body" label="Message Body" required>
            <Textarea
              id="ev-msg-body"
              rows={4}
              required
              value={body}
              onChange={(e) => setBody(e.target.value)}
              placeholder="Write instructions, round updates, or venue reminders..."
            />
          </Field>
          <CheckboxField
            id="ev-msg-email"
            checked={sendEmail}
            onChange={(e) => setSendEmail(e.target.checked)}
            label="Deliver copy by Email to recipients"
          />
          <Button type="submit" disabled={sending} className="w-full">
            <Send className="w-3.5 h-3.5" /> {sending ? 'Sending...' : 'Send Message'}
          </Button>
        </form>
      </SurfaceCard>

      <div className="lg:col-span-7">
        <WellColumn icon={MessageSquare} title="Message History" count={messages.length}>
          {loading ? (
            <LoadingState message="Loading messages..." />
          ) : messages.length === 0 ? (
            <EmptyState
              icon={MessageSquare}
              title="No messages yet"
              description="No event messages have been posted yet."
            />
          ) : (
            <div className="space-y-3 max-h-[540px] overflow-y-auto pr-1">
              {messages.map((m) => (
                <BoardCard key={m.id} accent="obsidian">
                  <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                    <span className="font-bold text-[#1E2432]">{m.senderFullName || m.senderUsername}</span>
                    <span className="text-[11px] text-[#5E6B80] inline-flex items-center gap-1">
                      <Calendar className="w-3 h-3" />
                      {m.createdAt ? new Date(m.createdAt).toLocaleString() : ''}
                    </span>
                  </div>
                  <div className="flex flex-wrap items-center gap-1.5 mt-1">
                    <TagChip>{m.senderRole}</TagChip>
                    <TagChip tone="info">To: {String(m.recipientScope).replace(/_/g, ' ')}</TagChip>
                    {m.registrationCode && <TagChip>#{m.registrationCode}</TagChip>}
                    {m.sentViaEmail && (
                      <TagChip tone="success">
                        <Mail className="w-3 h-3" /> Emailed
                      </TagChip>
                    )}
                  </div>
                  {m.subject && <div className="font-semibold text-xs text-[#1E2432] mt-2">{m.subject}</div>}
                  <p className="text-xs text-[#525E72] mt-1 whitespace-pre-wrap">{m.body}</p>
                  <RecordActions kind="message" item={m} url={'/api/auth/records/messages/'+m.id} refresh={load}/>
                </BoardCard>
              ))}
            </div>
          )}
        </WellColumn>
      </div>
    </div>
  );
}
