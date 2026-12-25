import RecordActions from '../../components/common/RecordActions';
import { useEffect, useState } from 'react';
import { Award, CheckCircle2, MessageSquare, Plus, Trash2, UserCheck, UserPlus, XCircle } from 'lucide-react';
import EventLeadLayout from '../../components/role/EventLeadLayout';
import MessageThreadModal from '../../components/common/MessageThreadModal';
import client, { formatApiError } from '../../api/client';
import { DEPARTMENTS, YEARS } from '../../data/eventConfig';
import {
  BoardCard,
  Button,
  EmptyState,
  Field,
  Input,
  LoadingState,
  Modal,
  Select,
  StatusBadge,
  TagChip,
  ToastBanner,
  WellColumn,
} from '../../components/ui';

const emptyMember = () => ({
  name: '',
  registerNo: '',
  college: 'Bishop Heber College',
  department: 'MCA',
  year: 'I MCA',
  email: '',
  phone: '',
});

export default function EventLeadRegistrationsPage() {
  const [eventInfo, setEventInfo] = useState(null);
  const [regs, setRegs] = useState([]);
  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [toast, setToast] = useState('');

  const [sendTarget, setSendTarget] = useState(null);
  const [sendMessage, setSendMessage] = useState('');
  const [cancelTarget, setCancelTarget] = useState(null);
  const [cancelReason, setCancelReason] = useState('');
  const [msgTarget, setMsgTarget] = useState(null);
  const [showManualModal, setShowManualModal] = useState(false);

  const [manual, setManual] = useState({
    name: '',
    registerNo: '',
    college: 'Bishop Heber College',
    department: 'MCA',
    year: 'I MCA',
    email: '',
    phone: '',
    teamName: '',
    teamCode: '',
  });
  const [members, setMembers] = useState([]);
  const [submittingManual, setSubmittingManual] = useState(false);

  const loadAll = async () => {
    setLoading(true);
    setError('');
    try {
      const [dashRes, regRes] = await Promise.all([
        client.get('/api/event-lead/dashboard'),
        client.get('/api/event-lead/registrations'),
      ]);
      setEventInfo(dashRes.data?.assignedEvent || null);
      setRegs(Array.isArray(regRes.data) ? regRes.data : []);
    } catch (err) {
      setError(formatApiError(err, 'Failed to load event registrations'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, []);

  const flash = (msg) => {
    setToast(msg);
    setTimeout(() => setToast(''), 4000);
  };

  const [reviewing,setReviewing]=useState(false);
  const review = async (row,approve) => {
    if (reviewing || !row || (!approve && !sendMessage.trim())) return;
    if (approve && !confirm('Approve this registration and send confirmation by email?')) return;
    setReviewing(true);
    setError('');
    try {
      await client.patch('/api/event-lead/registrations/'+row.id+(approve?'/approve':'/reject'),
        approve ? {} : {reason:sendMessage.trim(),notifyStudent:true});
      setSendTarget(null);
      setSendMessage('');
      flash(approve?'Registration confirmed.':'Registration rejected.');
      await loadAll();
    } catch (err) {
      setSendTarget(null);
      setError(formatApiError(err, 'Could not review registration'));
    } finally {setReviewing(false);}
  };

  const handleCancel = async () => {
    if (!cancelTarget) return;
    try {
      await client.patch(`/api/event-lead/registrations/${cancelTarget.id}/cancel`, {
        reason: cancelReason.trim() || 'Cancelled by Event Head',
      });
      setCancelTarget(null);
      setCancelReason('');
      flash('Registration cancelled and time slot released.');
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Failed to cancel registration'));
    }
  };

  const toggleQualify = async (reg) => {
    try {
      await client.patch(`/api/event-lead/registrations/${reg.id}/qualify`, {
        qualified: !reg.qualified,
      });
      flash(!reg.qualified ? `${reg.studentName} marked as Finalist.` : 'Finalist status removed.');
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Unable to update finalist flag'));
    }
  };

  const toggleCheckIn = async (reg) => {
    try {
      await client.patch(`/api/event-lead/registrations/${reg.id}/check-in`, {
        checkedIn: !reg.checkedIn,
      });
      flash(!reg.checkedIn ? `${reg.studentName} checked in at venue.` : 'Check-in status cleared.');
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Unable to update attendance check-in'));
    }
  };

  const handleManualSubmit = async (e) => {
    e.preventDefault();
    if (!eventInfo) return;
    setSubmittingManual(true);
    setError('');
    try {
      await client.post('/api/event-lead/registrations/manual', {
        ...manual,
        eventIds: [eventInfo.id],
        teamName: eventInfo.maxTeamSize > 1 ? manual.teamName.trim() || null : null,
        teamCode: manual.teamCode.trim() || null,
        members,
      });
      setShowManualModal(false);
      setManual({
        name: '',
        registerNo: '',
        college: 'Bishop Heber College',
        department: 'MCA',
        year: 'I MCA',
        email: '',
        phone: '',
        teamName: '',
        teamCode: '',
      });
      setMembers([]);
      flash('Manual registration passed all clash checks and saved as PENDING.');
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Manual entry rejected by validation service.'));
    } finally {
      setSubmittingManual(false);
    }
  };

  const filtered = regs.filter((r) => {
    if (statusFilter === 'CHECKED_IN' && !r.checkedIn) return false;
    else if (statusFilter === 'FINALISTS' && !r.qualified) return false;
    else if (statusFilter !== 'ALL' && statusFilter !== 'CHECKED_IN' && statusFilter !== 'FINALISTS' && r.status !== statusFilter) return false;

    if (search.trim()) {
      const q = search.trim().toLowerCase();
      return (
        r.studentName?.toLowerCase().includes(q) ||
        r.registerNo?.toLowerCase().includes(q) ||
        r.registrationCode?.toLowerCase().includes(q) ||
        r.teamName?.toLowerCase().includes(q)
      );
    }
    return true;
  });

  return (
    <EventLeadLayout searchQuery={search} onSearchChange={setSearch}>
      <div className="space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="font-display font-extrabold text-2xl text-[#1E2432]">
              {eventInfo ? `${eventInfo.title} · Roster, Check-In & Finalists` : 'Event Roster'}
            </h1>
            <p className="text-xs text-[#525E72]">
              Review registrations, record venue check-in attendance, mark qualified finalists, or add manual entries.
            </p>
          </div>
          <Button onClick={() => { setError(''); setShowManualModal(true); }}>
            <UserPlus className="w-4 h-4" /> + Add Manual Entry
          </Button>
        </div>

        <ToastBanner tone="success" message={toast} onClose={() => setToast('')} />
        {!showManualModal && <ToastBanner tone="error" message={error} onClose={() => setError('')} />}

        <div className="flex flex-wrap gap-1.5">
          {['ALL', 'PENDING', 'CONFIRMED', 'CHECKED_IN', 'FINALISTS', 'REJECTED', 'CANCELLED'].map((st) => (
            <Button
              key={st}
              size="xs"
              variant={statusFilter === st ? 'primary' : 'secondary'}
              onClick={() => setStatusFilter(st)}
            >
              {st.replace(/_/g, ' ')}
            </Button>
          ))}
        </div>

        {loading ? (
          <LoadingState message="Loading event participants..." />
        ) : filtered.length === 0 ? (
          <EmptyState
            title="No registrations found"
            description="No entries match this filter or search query."
          />
        ) : (
          <WellColumn icon={UserCheck} title={statusFilter.replace(/_/g, ' ')} count={filtered.length}>
            <div className="space-y-3">
              {filtered.map((r) => (
                <BoardCard
                  key={r.id}
                  accent={r.status === 'CONFIRMED' ? 'success' : r.status === 'PENDING' ? 'warning' : 'info'}
                >
                  <div className="space-y-3 text-xs">
                    <div className="flex flex-wrap items-start justify-between gap-3">
                      <div>
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="font-display font-bold text-base text-[#1E2432]">{r.studentName}</span>
                          <span className="font-mono text-[#525E72]">{r.registerNo}</span>
                          <TagChip>{r.registrationCode}</TagChip>
                          {r.checkedIn && (
                            <TagChip tone="success">
                              <CheckCircle2 className="w-3 h-3" /> Checked In
                            </TagChip>
                          )}
                          {r.qualified && (
                            <TagChip tone="obsidian">
                              <Award className="w-3 h-3" /> Finalist Qualified
                            </TagChip>
                          )}
                        </div>
                        <div className="text-[#525E72] mt-0.5">
                          {r.department}{r.shift && ' · ' + r.shift} · {r.year} · {r.email} · {r.phone} · #{r.source}
                        </div>
                        {r.eventDetails?.map((item, i) => (
                          <p key={i} className="mt-1 whitespace-pre-wrap break-words text-sm">
                            <strong>{item.name} · Event Details</strong> {item.details}
                          </p>
                        ))}
                        {r.teamName && (
                          <div className="text-[#2E4A7D] font-semibold mt-1">
                            Team: {r.teamName} ({r.teamCode}) — {r.teamMembers?.length || 1} member(s)
                          </div>
                        )}
                      </div>
                      <StatusBadge status={r.status} />
                    </div>

                    {r.teamMembers?.length > 1 && (
                      <div className="flex flex-wrap gap-1.5">
                        {r.teamMembers.map((m) => (
                          <TagChip key={m.studentId}>
                            {m.name} ({m.registerNo}) {m.isLeader ? '· Lead' : ''}
                          </TagChip>
                        ))}
                      </div>
                    )}

                    {r.notes && (
                      <div className="p-2.5 rounded-[12px] bg-[#F4F7FC] border border-[#E2E8F0] text-[#525E72]">
                        Notes: {r.notes}
                      </div>
                    )}

                    <div className="flex flex-wrap items-center gap-2 pt-1">
                      {r.status === 'PENDING' && <>
                        <Button size="xs" variant="primary" disabled={reviewing} onClick={()=>review(r,true)}>Approve</Button>
                        <Button size="xs" variant="danger" disabled={reviewing} onClick={()=>{setSendMessage('');setSendTarget(r);}}>Reject</Button>
                      </>}

                      <RecordActions kind="entry" item={r} url={'/api/auth/records/entries/'+r.id} refresh={loadAll}/>
                      {r.status === 'CONFIRMED' && (
                        <>
                          <Button
                            size="xs"
                            variant={r.checkedIn ? 'success' : 'subtle'}
                            onClick={() => toggleCheckIn(r)}
                          >
                            <UserCheck className="w-3.5 h-3.5" /> {r.checkedIn ? 'Checked In ✓' : 'Mark Check-In'}
                          </Button>
                          <Button
                            size="xs"
                            variant={r.qualified ? 'primary' : 'secondary'}
                            onClick={() => toggleQualify(r)}
                          >
                            <Award className="w-3.5 h-3.5" /> {r.qualified ? 'Finalist Qualified ✓' : 'Mark Finalist'}
                          </Button>
                        </>
                      )}

                      {r.status !== 'CANCELLED' && r.status !== 'REJECTED' && (
                        <Button size="xs" variant="danger" onClick={() => setCancelTarget(r)}>
                          <XCircle className="w-3.5 h-3.5" /> Cancel
                        </Button>
                      )}

                      <Button size="xs" variant="secondary" onClick={() => setMsgTarget(r)}>
                        <MessageSquare className="w-3.5 h-3.5" /> Messages
                      </Button>
                    </div>
                  </div>
                </BoardCard>
              ))}
            </div>
          </WellColumn>
        )}
      </div>

      {/* Rejection reason */}
      <Modal
        open={Boolean(sendTarget)}
        onClose={() => {
          setSendTarget(null);
          setSendMessage('');
        }}
        title={`Reject registration · ${sendTarget?.studentName || ''}`}
      >
        <div className="space-y-4">
          <textarea
            rows={3}
            maxLength={500} value={sendMessage}
            onChange={(e) => setSendMessage(e.target.value)}
            placeholder="Reason for rejection (sent to the student)"
            className="w-full px-3.5 py-2.5 rounded-[12px] border border-[#DCE3EE] text-xs"
          />
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setSendTarget(null)}>Cancel</Button>
            <Button variant="danger" disabled={reviewing || !sendMessage.trim()} onClick={()=>review(sendTarget,false)}>Reject and notify</Button>
          </div>
        </div>
      </Modal>

      {/* Cancel Modal */}
      <Modal
        open={Boolean(cancelTarget)}
        onClose={() => setCancelTarget(null)}
        title={`Cancel Registration · ${cancelTarget?.studentName || ''}`}
        subtitle="Cancelling frees the student's event limit and round schedule slot."
      >
        <div className="space-y-4">
          <Input
            value={cancelReason}
            onChange={(e) => setCancelReason(e.target.value)}
            placeholder="Reason for cancellation"
          />
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setCancelTarget(null)}>Keep Active</Button>
            <Button variant="dangerSolid" onClick={handleCancel}>Confirm Cancel</Button>
          </div>
        </div>
      </Modal>

      {/* Manual Entry Modal */}
      <Modal
        open={Boolean(showManualModal && eventInfo)}
        onClose={() => setShowManualModal(false)}
        title={`Manual Registration · ${eventInfo?.title || ''}`}
        subtitle="Validated atomically against max 2 events per student, round clashes, and team rules."
        maxWidth="max-w-2xl"
      >
        <form onSubmit={handleManualSubmit} className="space-y-4">
          <div className="grid sm:grid-cols-2 gap-3">
            <Field id="man-name" label="Student Full Name" required>
              <Input id="man-name" required value={manual.name} onChange={(e) => setManual({ ...manual, name: e.target.value })} />
            </Field>
            <Field id="man-roll" label="Roll / Register No" required>
              <Input id="man-roll" required value={manual.registerNo} onChange={(e) => setManual({ ...manual, registerNo: e.target.value })} className="font-mono uppercase" />
            </Field>
            <Field id="man-email" label="Email" required>
              <Input id="man-email" required type="email" value={manual.email} onChange={(e) => setManual({ ...manual, email: e.target.value })} />
            </Field>
            <Field id="man-phone" label="Phone" required>
              <Input id="man-phone" required value={manual.phone} onChange={(e) => setManual({ ...manual, phone: e.target.value })} />
            </Field>
            <Field id="man-dept" label="Department">
              <Select id="man-dept" value={manual.department} onChange={(e) => setManual({ ...manual, department: e.target.value })}>
                {DEPARTMENTS.map((d) => <option key={d} value={d}>{d}</option>)}
              </Select>
            </Field>
            <Field id="man-year" label="Year">
              <Select id="man-year" value={manual.year} onChange={(e) => setManual({ ...manual, year: e.target.value })}>
                {YEARS.map((y) => <option key={y} value={y}>{y}</option>)}
              </Select>
            </Field>
          </div>

          {eventInfo?.maxTeamSize > 1 && (
            <div className="space-y-3 border-t border-[#E2E8F0] pt-3">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold text-[#1E2432]">
                  Team Info (Min {eventInfo.minTeamSize} · Max {eventInfo.maxTeamSize})
                </span>
                {members.length < eventInfo.maxTeamSize - 1 && (
                  <Button size="xs" variant="subtle" onClick={() => setMembers((prev) => [...prev, emptyMember()])}>
                    <Plus className="w-3 h-3" /> Add Member
                  </Button>
                )}
              </div>
              <Input value={manual.teamName} onChange={(e) => setManual({ ...manual, teamName: e.target.value })} placeholder="Team Name" />
              {members.map((m, idx) => (
                <BoardCard key={idx} accent="info">
                  <div className="grid sm:grid-cols-3 gap-2">
                    <Input required value={m.name} onChange={(e) => setMembers((prev) => prev.map((x, i) => (i === idx ? { ...x, name: e.target.value } : x)))} placeholder="Name *" className="text-xs" />
                    <Input required value={m.registerNo} onChange={(e) => setMembers((prev) => prev.map((x, i) => (i === idx ? { ...x, registerNo: e.target.value } : x)))} placeholder="Roll No *" className="text-xs font-mono uppercase" />
                    <div className="flex gap-1">
                      <Input required type="email" value={m.email} onChange={(e) => setMembers((prev) => prev.map((x, i) => (i === idx ? { ...x, email: e.target.value } : x)))} placeholder="Email *" className="text-xs" />
                      <Button size="xs" variant="danger" onClick={() => setMembers((prev) => prev.filter((_, i) => i !== idx))}>
                        <Trash2 className="w-3.5 h-3.5" />
                      </Button>
                    </div>
                    <Input required value={m.phone} onChange={(e) => setMembers((prev) => prev.map((x, i) => (i === idx ? { ...x, phone: e.target.value } : x)))} placeholder="Phone *" className="text-xs" />
                    <Select value={m.department} onChange={(e) => setMembers((prev) => prev.map((x, i) => (i === idx ? { ...x, department: e.target.value } : x)))} className="text-xs">
                      {DEPARTMENTS.map((d) => <option key={d} value={d}>{d}</option>)}
                    </Select>
                    <Select value={m.year} onChange={(e) => setMembers((prev) => prev.map((x, i) => (i === idx ? { ...x, year: e.target.value } : x)))} className="text-xs">
                      {YEARS.map((y) => <option key={y} value={y}>{y}</option>)}
                    </Select>
                  </div>
                </BoardCard>
              ))}
            </div>
          )}

          <ToastBanner tone="error" message={error} onClose={() => setError('')} />
          <div className="flex justify-end gap-2 pt-2">
            <Button variant="secondary" onClick={() => setShowManualModal(false)}>Cancel</Button>
            <Button type="submit" disabled={submittingManual}>
              {submittingManual ? 'Validating...' : 'Register Entry'}
            </Button>
          </div>
        </form>
      </Modal>

      <MessageThreadModal
        open={Boolean(msgTarget)}
        onClose={() => setMsgTarget(null)}
        eventId={msgTarget?.eventId}
        registration={msgTarget}
        role="EVENT_HEAD"
      />
    </EventLeadLayout>
  );
}
