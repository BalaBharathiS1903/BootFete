import RecordActions from '../../components/common/RecordActions';
import { useEffect, useRef, useState } from 'react';
import { Award, Download, MessageSquare, RefreshCw, ShieldAlert, Upload, UserCheck, UserPlus, Users } from 'lucide-react';
import { RosterReport } from '../../components/common/PrintReport';
import AdminLayout from '../../components/admin/AdminLayout';
import MessageThreadModal from '../../components/common/MessageThreadModal';
import client, { formatApiError } from '../../api/client';
import { DEPARTMENTS, YEARS } from '../../data/eventConfig';
import {
  BoardCard,
  Button,
  CheckboxField,
  EmptyState,
  Input,
  LoadingState,
  Modal,
  Select,
  StatusBadge,
  SurfaceCard,
  TagChip,
  Textarea,
  ToastBanner,
  WellColumn,
} from '../../components/ui';

export default function AdminParticipantsPage({ reports = false }) {
  const [dryRun, setDryRun] = useState(false);
  const [importing, setImporting] = useState(false);
  const [page,setPage] = useState(0);
  const [regs, setRegs] = useState([]);
  const [events, setEvents] = useState([]);
  const [filters, setFilters] = useState({ query: '', eventId: '', status: new URLSearchParams(window.location.search).get('status') === 'PENDING' ? 'PENDING' : '', source: '' });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [toast, setToast] = useState('');

  const [overrideTarget, setOverrideTarget] = useState(null);
  const [overrideStatus, setOverrideStatus] = useState('CONFIRMED');
  const [overrideReason, setOverrideReason] = useState('');
  const [msgTarget, setMsgTarget] = useState(null);
  const [showEnroll, setShowEnroll] = useState(false);

  const requestId = useRef(0);
  const applied = useRef({});
  const emptyEnrollment = {
    name: '',
    registerNo: '',
    college: 'Bishop Heber College',
    department: 'MCA',
    year: 'I MCA',
    email: '',
    phone: '',
    eventId: '',
    overrideRules: false,
    overrideReason: '',
  };
  const [enroll, setEnroll] = useState(emptyEnrollment);

  const loadAll = async (apply = false, target = apply ? 0 : page) => {
    const id = ++requestId.current;
    setLoading(true);
    setError('');
    try {
      /** @type {Partial<typeof filters>} */
      const params = apply ? {} : applied.current;
      if (apply) {
        if (filters.query.trim()) params.query = filters.query.trim();
        if (filters.eventId) params.eventId = filters.eventId;
        if (filters.status) params.status = filters.status;
        if (filters.source) params.source = filters.source;
      }
      const [rRes, eRes] = await Promise.all([
        client.get('/api/admin/registrations', { params:{...params,page:target,size:50} }),
        client.get('/api/admin/events'),
      ]);
      if (id !== requestId.current) return;
      setPage(target);
      applied.current = params;
      setRegs(Array.isArray(rRes.data) ? rRes.data : []);
      setEvents(Array.isArray(eRes.data) ? eRes.data : []);
    } catch (err) {
      if (id === requestId.current) setError(formatApiError(err, 'Failed to load registrations'));
    } finally {
      if (id === requestId.current) setLoading(false);
    }
  };

  useEffect(() => {
    loadAll(true);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [filters.eventId, filters.status, filters.source]);

  const flash = (msg) => {
    setToast(msg);
    setTimeout(() => setToast(''), 5000);
  };

  const handleOverride = async () => {
    if (!overrideTarget || !overrideReason.trim()) return;
    try {
      await client.patch(`/api/admin/registrations/${overrideTarget.id}/override`, {
        targetStatus: overrideStatus,
        reason: overrideReason.trim(),
      });
      setOverrideTarget(null);
      setOverrideReason('');
      flash('Admin status override applied and audit-logged.');
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Override failed'));
    }
  };

  const toggleQualify = async (r) => {
    try {
      await client.patch(`/api/admin/registrations/${r.id}/qualify`, { qualified: !r.qualified });
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Failed to update finalist flag'));
    }
  };

  const toggleCheckIn = async (r) => {
    if (!confirm((r.checkedIn ? 'Undo check-in for ' : 'Check in ') + (r.teamName || r.studentName) + ' at ' + r.eventTitle + '?')) return;
    try {
      await client.patch(`/api/admin/registrations/${r.id}/check-in`, { checkedIn: !r.checkedIn });
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Failed to update check-in'));
    }
  };

  const importRegistrations = async (file) => {
    if (importing) return;
    setImporting(true);
    setError('');
    setToast('');
    const data = file ? new FormData() : null;
    if (file) data.append('file', file);
    try {
      const endpoint = file ? '/api/admin/import/csv' : '/api/admin/import/google-sheet';
      const { data: result } = await client.post(endpoint, data, { params: { dryRun } });
      if (result.dryRun) {
        flash(result.wouldImportCount + ' would be imported, ' + result.conflictCount + ' conflicts. Nothing saved.');
      } else {
        flash(result.importedCount + ' imported, ' + result.conflictCount + ' conflicts.');
        await loadAll();
      }
    } catch (err) {
      setError(formatApiError(err, 'Import failed'));
    } finally {
      setImporting(false);
    }
  };

  const exportExcel = async () => {
    try {
      const res = await client.get('/api/admin/registrations/export', { params: applied.current, responseType: 'blob' });
      const url = window.URL.createObjectURL(new Blob([res.data]));
      const a = document.createElement('a');
      a.href = url;
      a.download = 'bootfete-registrations.xlsx';
      a.click();
      window.URL.revokeObjectURL(url);
    } catch (err) {
      setError(formatApiError(err, 'Export failed'));
    }
  };

  const handleEnroll = async (e) => {
    e.preventDefault();
    setError('');
    try {
      await client.post('/api/admin/registrations', {
        ...enroll,
        eventIds: [Number(enroll.eventId)],
      });
      setShowEnroll(false);
      setEnroll(emptyEnrollment);
      flash('Registration enrolled cleanly.');
      await loadAll();
    } catch (err) {
      setError(formatApiError(err, 'Enrollment rejected'));
    }
  };

  return (
    <AdminLayout
      searchQuery={filters.query}
      onSearchChange={(val) => setFilters((f) => ({ ...f, query: val }))}
      searchPlaceholder="Search name, roll no, email, code..."
    >
      <div className="space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h1 className="font-display font-extrabold text-2xl text-[#1E2432]">
              {reports ? 'Reports' : 'Event Registrations'}
            </h1>
            <p className="text-xs text-[#525E72]">
              {reports ? 'Export registrations to Excel or print attendance for this page. Print results from Result Management.' :
                'Import registrations, review entries and record attendance.'}
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            {!reports && <><label className="inline-flex items-center gap-2 text-xs">
              <input type="checkbox" checked={dryRun} disabled={importing} onChange={(e) => setDryRun(e.target.checked)} />
              Preview only
            </label>
            <label className="px-3.5 py-2 rounded-full bg-white border border-[#DCE3EE] text-xs font-semibold text-[#1E2432] cursor-pointer inline-flex items-center gap-1.5 hover:bg-[#F4F7FC]">
              <Upload className="w-3.5 h-3.5" /> {dryRun ? 'Preview CSV' : 'Import CSV'}
              <input type="file" accept=".csv" disabled={importing} onChange={(e) => {
                const file = e.target.files?.[0];
                e.target.value = '';
                if (file) importRegistrations(file);
              }} className="hidden" />
            </label>
            <Button variant="secondary" size="sm" disabled={importing} onClick={() => importRegistrations(null)}>
              <RefreshCw className="w-3.5 h-3.5" /> {dryRun ? 'Preview Google Sheet' : 'Sync Google Sheet'}
            </Button>
            </>}
            {!loading && <RosterReport registrations={regs} />}
            <Button disabled={loading} variant="secondary" size="sm" onClick={exportExcel}>
              <Download className="w-3.5 h-3.5" /> Excel
            </Button>
            {!reports && <Button size="sm" onClick={() => { setError(''); setShowEnroll(true); }}>
              <UserPlus className="w-3.5 h-3.5" /> Enroll / Override
            </Button>}
          </div>
        </div>

        <ToastBanner tone="success" message={toast} onClose={() => setToast('')} />
        {!showEnroll && <ToastBanner tone="error" message={error} onClose={() => setError('')} />}

        <SurfaceCard className="p-3.5 grid sm:grid-cols-4 gap-2.5">
          <Select
            value={filters.eventId}
            onChange={(e) => setFilters({ ...filters, eventId: e.target.value })}
            className="text-xs"
          >
            <option value="">All Events</option>
            {events.map((ev) => (
              <option key={ev.id} value={ev.id}>{ev.title}</option>
            ))}
          </Select>
          <Select
            value={filters.status}
            onChange={(e) => setFilters({ ...filters, status: e.target.value })}
            className="text-xs"
          >
            <option value="">All Statuses</option>
            {['PENDING', 'CONFIRMED', 'REJECTED', 'CANCELLED'].map((s) => (
              <option key={s} value={s}>{s}</option>
            ))}
          </Select>
          <Select
            value={filters.source}
            onChange={(e) => setFilters({ ...filters, source: e.target.value })}
            className="text-xs"
          >
            <option value="">All Channels</option>
            {['WEBSITE', 'GOOGLE_FORM', 'CSV_IMPORT', 'MANUAL', 'ADMIN_OVERRIDE'].map((s) => (
              <option key={s} value={s}>{s}</option>
            ))}
          </Select>
          <Button onClick={() => loadAll(true)}>Apply Filters ({regs.length})</Button>
        </SurfaceCard>

        <div className="flex flex-wrap items-center gap-3 text-xs">
          <Button size="sm" disabled={loading || page===0} onClick={()=>loadAll(false,page-1)}>Previous</Button>
          Page {page+1} · Print includes this page. Excel includes all matches.
          <Button size="sm" disabled={loading || regs.length<50} onClick={()=>loadAll(false,page+1)}>Next</Button>
        </div>
        {loading ? (
          <LoadingState message="Loading registrations..." />
        ) : regs.length === 0 ? (
          <EmptyState title="No registrations matched" description="Adjust filters or import a sheet." />
        ) : (
          reports ? <div className="admin-panel overflow-x-auto"><table className="text-left w-full">
            <thead><tr>{['Code','Participant / team','Event','Registration','Check-in'].map(h => <th key={h}>{h}</th>)}</tr></thead>
            <tbody>{regs.map(r => <tr key={r.id}><td>{r.registrationCode}</td><td>{r.teamName || r.studentName}</td>
              <td>{r.eventTitle}</td><td><StatusBadge status={r.status}/></td>
              <td>{r.checkedInAt ? new Date(r.checkedInAt).toLocaleString() : '—'}</td></tr>)}</tbody>
          </table></div> : <WellColumn icon={Users} title="Registrations" count={regs.length}>
            <div className="space-y-3">
              {regs.map((r) => (
                <BoardCard
                  key={r.id}
                  accent={r.status === 'CONFIRMED' ? 'success' : r.status === 'REJECTED' ? 'danger' : 'info'}
                >
                  <div className="text-xs space-y-2.5">
                    <div className="flex flex-wrap items-start justify-between gap-2">
                      <div>
                        <div className="flex flex-wrap items-center gap-2">
                          <span className="font-display font-bold text-sm text-[#1E2432]">{r.studentName}</span>
                          <span className="font-mono text-[#525E72]">{r.registerNo}</span>
                          <TagChip tone="obsidian">{r.eventTitle}</TagChip>
                          <TagChip>{r.registrationCode}</TagChip>
                          {r.checkedIn && <TagChip tone="success">Checked In</TagChip>}
                        </div>
                        <div className="text-[#525E72] mt-0.5">
                          {r.email} · {r.department}{r.shift && ' · ' + r.shift} · #{r.source}
                          {r.teamName ? ` · Team: ${r.teamName} (${r.teamMembers?.length || 1})` : ''}
                          {r.portalUsername ? ` · Login: ${r.portalUsername}` : ''}
                        </div>
                        {r.eventDetails?.map((item, i) => (
                          <p key={i} className="mt-1 whitespace-pre-wrap break-words text-sm">
                            <strong>{item.name} · Event Details</strong> {item.details}
                          </p>
                        ))}
                      </div>
                      <StatusBadge status={r.status} />
                    </div>

                    {r.overrideReason && (
                      <div className="px-3 py-1.5 rounded-[12px] bg-[#FEF5E6] border border-[#FDE68A] text-[#92400E]">
                        Admin Override ({r.overrideByUsername}): {r.overrideReason}
                      </div>
                    )}

                    <div className="flex flex-wrap items-center gap-2">
                      <Button
                        size="xs"
                        variant="subtle"
                        onClick={() => {
                          setOverrideReason('');
                          setOverrideTarget(r);
                          setOverrideStatus('CONFIRMED');
                        }}
                      >
                        <ShieldAlert className="w-3.5 h-3.5" /> Override Status
                      </Button>
                      <RecordActions kind="entry" item={r} url={'/api/auth/records/entries/'+r.id} refresh={loadAll}/>
                      {r.status === 'PENDING' && <Button size="sm" onClick={async () => {
                        try { await client.patch('/api/admin/registrations/'+r.id+'/confirm'); await loadAll(); }
                        catch (err) { setError(formatApiError(err)); }
                      }}>Confirm &amp; email</Button>}
                      {r.status === 'CONFIRMED' && (
                        <>
                          <Button size="xs" variant={r.checkedIn ? 'success' : 'secondary'} onClick={() => toggleCheckIn(r)}>
                            <UserCheck className="w-3.5 h-3.5" /> {r.checkedIn ? 'Checked In ✓' : 'Check In'}
                          </Button>
                          <Button size="xs" variant={r.qualified ? 'primary' : 'secondary'} onClick={() => toggleQualify(r)}>
                            <Award className="w-3.5 h-3.5" /> {r.qualified ? 'Finalist Qualified ✓' : 'Mark Finalist'}
                          </Button>
                        </>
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

      <Modal
        open={Boolean(overrideTarget)}
        onClose={() => setOverrideTarget(null)}
        title={`Admin Override · ${overrideTarget?.studentName || ''}`}
        subtitle={overrideTarget?.eventTitle}
      >
        <div className="space-y-4">
          <Select value={overrideStatus} onChange={(e) => setOverrideStatus(e.target.value)} className="text-xs">
            {['CONFIRMED', 'PENDING', 'REJECTED', 'CANCELLED'].map((s) => (
              <option key={s} value={s}>{s}</option>
            ))}
          </Select>
          <Textarea
            rows={3}
            required
            value={overrideReason}
            onChange={(e) => setOverrideReason(e.target.value)}
            placeholder="Mandatory reason (saved to audit logs)..."
          />
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setOverrideTarget(null)}>Cancel</Button>
            <Button disabled={!overrideReason.trim()} onClick={handleOverride}>Apply Override</Button>
          </div>
        </div>
      </Modal>

      <Modal open={showEnroll} onClose={() => setShowEnroll(false)} title="Admin Direct Enrollment">
        <form onSubmit={handleEnroll} className="space-y-3">
          <div className="grid sm:grid-cols-2 gap-2.5">
            <Input required value={enroll.name} onChange={(e) => setEnroll({ ...enroll, name: e.target.value })} placeholder="Name *" className="text-xs" />
            <Input required value={enroll.registerNo} onChange={(e) => setEnroll({ ...enroll, registerNo: e.target.value })} placeholder="Roll No *" className="text-xs font-mono uppercase" />
            <Input required type="email" value={enroll.email} onChange={(e) => setEnroll({ ...enroll, email: e.target.value })} placeholder="Email *" className="text-xs" />
            <Input required value={enroll.phone} onChange={(e) => setEnroll({ ...enroll, phone: e.target.value })} placeholder="Phone *" className="text-xs" />
            <Select value={enroll.department} onChange={(e) => setEnroll({ ...enroll, department: e.target.value })} className="text-xs">
              {DEPARTMENTS.map((d) => <option key={d} value={d}>{d}</option>)}
            </Select>
            <Select value={enroll.year} onChange={(e) => setEnroll({ ...enroll, year: e.target.value })} className="text-xs">
              {YEARS.map((y) => <option key={y} value={y}>{y}</option>)}
            </Select>
          </div>
          <Select required value={enroll.eventId} onChange={(e) => setEnroll({ ...enroll, eventId: e.target.value })} className="text-xs">
            <option value="">Select Event *</option>
            {events.map((ev) => <option key={ev.id} value={ev.id}>{ev.title}</option>)}
          </Select>
          <CheckboxField
            id="enroll-ov-rules"
            checked={enroll.overrideRules}
            onChange={(e) => setEnroll({ ...enroll, overrideRules: e.target.checked })}
            label="Allow enrollment when registration is closed (audited)"
          />
          {enroll.overrideRules && (
            <Input required value={enroll.overrideReason} onChange={(e) => setEnroll({ ...enroll, overrideReason: e.target.value })} placeholder="Override justification *" className="text-xs" />
          )}
          <ToastBanner tone="error" message={error} onClose={() => setError('')} />
          <div className="flex justify-end gap-2">
            <Button variant="secondary" onClick={() => setShowEnroll(false)}>Cancel</Button>
            <Button type="submit">Enroll Participant</Button>
          </div>
        </form>
      </Modal>

      <MessageThreadModal
        open={Boolean(msgTarget)}
        onClose={() => setMsgTarget(null)}
        eventId={msgTarget?.eventId}
        registration={msgTarget}
        role="ADMIN"
      />
    </AdminLayout>
  );
}
