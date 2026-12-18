import { useEffect, useState } from 'react';
import { AlertTriangle, Calendar } from 'lucide-react';
import client, { formatApiError } from '../../api/client';
import {
  BoardCard,
  Button,
  EmptyState,
  ErrorState,
  LoadingState,
  Modal,
  StatusBadge,
  TagChip,
  Textarea,
  ToastBanner,
  WellColumn,
} from '../ui';

export default function ConflictsListView({
  endpoint,
  title = 'Validation & Import Conflicts',
  subtitle,
  canResolve = false,
  onResolved = undefined,
}) {
  const [conflicts, setConflicts] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [statusFilter, setStatusFilter] = useState('OPEN');
  const [busyId, setBusyId] = useState(null);
  const [overrideTarget, setOverrideTarget] = useState(null);
  const [overrideReason, setOverrideReason] = useState('');

  const load = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await client.get(endpoint);
      setConflicts(Array.isArray(res.data) ? res.data : []);
    } catch (err) {
      setError(formatApiError(err, 'Failed to load conflicts'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [endpoint]);

  const resolve = async (id, action, reason = null) => {
    setBusyId(id);
    setError('');
    try {
      await client.post(`/api/admin/conflicts/${id}/resolve`, { action, reason });
      setOverrideTarget(null);
      setOverrideReason('');
      await load();
      onResolved?.();
    } catch (err) {
      setError(formatApiError(err, 'Conflict action failed'));
    } finally {
      setBusyId(null);
    }
  };

  const filtered = conflicts.filter((c) => statusFilter === 'ALL' || c.status === statusFilter);

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="font-display font-extrabold text-2xl text-[#1E2432] flex items-center gap-2">
            <AlertTriangle className="w-5 h-5 text-[#92400E]" /> {title}
          </h1>
          {subtitle && <p className="text-xs text-[#525E72] mt-0.5">{subtitle}</p>}
        </div>
        <div className="flex flex-wrap gap-1.5">
          {['OPEN', 'RESOLVED', 'DISMISSED', 'ALL'].map((st) => (
            <Button
              key={st}
              size="xs"
              variant={statusFilter === st ? 'primary' : 'secondary'}
              onClick={() => setStatusFilter(st)}
            >
              {st}
            </Button>
          ))}
        </div>
      </div>

      <ToastBanner tone="error" message={error} onClose={() => setError('')} />

      {loading ? (
        <LoadingState message="Checking conflict records..." />
      ) : error && conflicts.length === 0 ? (
        <ErrorState message={error} onRetry={load} />
      ) : filtered.length === 0 ? (
        <EmptyState
          icon={AlertTriangle}
          title="No conflict records"
          description={`Zero ${statusFilter === 'ALL' ? '' : statusFilter.toLowerCase()} import/clash conflicts found.`}
        />
      ) : (
        <WellColumn
          icon={AlertTriangle}
          title={`${statusFilter} Conflicts`}
          count={filtered.length}
        >
          <div className="grid md:grid-cols-2 gap-3">
            {filtered.map((c) => (
              <BoardCard
                key={c.id}
                accent={c.status === 'OPEN' ? 'danger' : c.status === 'RESOLVED' ? 'success' : 'obsidian'}
              >
                <div className="space-y-2.5 text-xs">
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div>
                      <div className="font-display font-bold text-sm text-[#1E2432]">
                        {c.studentName || 'Unknown Student'}
                      </div>
                      <div className="text-[11px] text-[#525E72] font-mono">
                        {c.registerNo} · {c.email}
                      </div>
                    </div>
                    <StatusBadge status={c.status} />
                  </div>

                  <div className="flex flex-wrap items-center gap-1.5">
                    <TagChip tone="info">{c.eventTitle || c.eventTitleRaw || 'Unmatched Event'}</TagChip>
                    <TagChip>#{c.source}</TagChip>
                    {c.teamName && <TagChip>Team: {c.teamName}</TagChip>}
                  </div>

                  <div className="p-2.5 rounded-[12px] bg-[#FEECEE] border border-[#FECDD3] text-[#991B1B] font-medium">
                    {c.conflictReason}
                  </div>

                  <div className="flex items-center gap-1.5 text-[11px] text-[#5E6B80]">
                    <Calendar className="w-3.5 h-3.5" />
                    <span>{c.createdAt ? new Date(c.createdAt).toLocaleString() : 'Imported row'}</span>
                  </div>

                  {canResolve && c.status === 'OPEN' && (
                    <div className="flex flex-wrap items-center gap-2 pt-1">
                      <Button
                        size="xs"
                        variant="primary"
                        disabled={busyId === c.id}
                        onClick={() => resolve(c.id, 'RETRY')}
                      >
                        Retry Check
                      </Button>
                      <Button
                        size="xs"
                        variant="subtle"
                        disabled={busyId === c.id}
                        onClick={() => setOverrideTarget(c)}
                      >
                        Override &amp; Enroll
                      </Button>
                      <Button
                        size="xs"
                        variant="secondary"
                        disabled={busyId === c.id}
                        onClick={() => resolve(c.id, 'DISMISS')}
                      >
                        Dismiss
                      </Button>
                    </div>
                  )}
                </div>
              </BoardCard>
            ))}
          </div>
        </WellColumn>
      )}

      <Modal
        open={Boolean(overrideTarget)}
        onClose={() => {
          setOverrideTarget(null);
          setOverrideReason('');
        }}
        title={`Override Conflict · ${overrideTarget?.studentName || ''}`}
        subtitle={overrideTarget?.conflictReason}
      >
        <div className="space-y-4">
          <Textarea
            rows={3}
            required
            value={overrideReason}
            onChange={(e) => setOverrideReason(e.target.value)}
            placeholder="Mandatory audit-logged justification to bypass clash/limit rules..."
          />
          <div className="flex justify-end gap-2">
            <Button
              variant="secondary"
              onClick={() => {
                setOverrideTarget(null);
                setOverrideReason('');
              }}
            >
              Cancel
            </Button>
            <Button
              variant="primary"
              disabled={!overrideReason.trim() || busyId === overrideTarget?.id}
              onClick={() => resolve(overrideTarget.id, 'OVERRIDE', overrideReason)}
            >
              Confirm Override
            </Button>
          </div>
        </div>
      </Modal>
    </div>
  );
}
