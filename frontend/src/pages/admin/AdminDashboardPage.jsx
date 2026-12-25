import EventWordmark from '../../components/common/EventWordmark';
import { EVENT_NAME } from '../../data/brand.js';
import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { CalendarDays, ClipboardCheck, Clock, CreditCard, RefreshCw, Trophy, Users, UsersRound } from 'lucide-react';
import AdminLayout from '../../components/admin/AdminLayout';
import client, { formatApiError } from '../../api/client';
import { Button, DataTable, ErrorState, LoadingState } from '../../components/ui';

const date = value => value ? new Date(value).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' }) : '—';

export default function AdminDashboardPage() {
  const [stats, setStats] = useState(null);
  const [logs, setLogs] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  async function load() {
    setLoading(true);
    setError('');
    try {
      const [dashboard, activity] = await Promise.all([
        client.get('/api/admin/dashboard'),
        client.get('/api/admin/audit-logs').catch(() => null),
      ]);
      setStats(dashboard.data);
      setLogs(activity?.data.slice(0, 5));
    } catch (err) { setError(formatApiError(err)); }
    finally { setLoading(false); }
  }
  useEffect(() => { load(); }, []);
  const metrics = [
    ['Total Teams', stats?.totalTeams, 'Registered teams', UsersRound],
    ['Total Participants', stats?.totalParticipants, 'Distinct student profiles', Users],
    ['Total Events', stats?.eventCounts?.length, 'Including unpublished events', CalendarDays],
    ['Attendance Completed', stats?.attendanceCompleted, 'Participant check-ins across events', ClipboardCheck],
    ['Verified Payments', null, 'Payment records unavailable', CreditCard],
    ['Pending Payments', null, 'Payment records unavailable', Clock],
    ['Pending Result Approvals', null, 'No approval queue configured', Trophy],
  ];
  const tasks = [
    [stats?.pendingCount, 'Registrations awaiting review', '/admin/participants?status=PENDING'],
    [stats?.openConflictsCount, 'Open form conflicts', '/admin/conflicts'],
    [stats?.venueWarningsCount, 'Venue conflicts', '/admin/events'],
  ].filter(([count]) => count > 0);
  return <AdminLayout><div className="space-y-6">
    <div className="flex flex-wrap gap-3 items-center justify-between">
      <div><h1><EventWordmark /> Admin Overview</h1><p>Registrations, attendance and actions for {EVENT_NAME}</p></div>
      <Button variant="secondary" disabled={loading} onClick={load}><RefreshCw size={15}/>Refresh</Button>
    </div>
    {loading ? <LoadingState message="Loading overview…"/> : error ? <ErrorState message={error} onRetry={load}/> : <>
      <section className="admin-stats" aria-label="Summary">
        {metrics.map(([label, value, description, Icon]) =>
          <article key={label} className={'admin-stat' + (value == null ? ' unavailable' : '')}>
            <h2>{label}</h2><Icon aria-hidden/><strong>{value ?? 'Unavailable'}</strong><small>{description}</small>
          </article>)}
      </section>
      <section className="admin-panel">
        <header><h2>Recent Registrations</h2><Link to="/admin/participants">View all →</Link></header>
        {stats.recentRegistrations ? <DataTable rows={stats.recentRegistrations} emptyMessage="No registrations yet." columns={[
          { key:'teamCode', label:'Team ID', render:r => <strong>{r.teamCode || 'Individual'}</strong> },
          { key:'leaderName', label:'Leader / participant' },
          { key:'college', label:'College', render:r => r.college || '—' },
          { key:'department', label:'Department' },
          { key:'createdAt', label:'Registration date', render:r => date(r.createdAt) },
        ]}/> : <p className="p-5">Registration details unavailable.</p>}
      </section>
      <div className="grid md:grid-cols-2 items-start gap-5">
        <section className="admin-panel"><header><h2>Pending Actions</h2></header>
          <ul>{tasks.map(([count, text, url]) => <li key={url}><Link to={url} className="flex justify-between">{text}<strong>{count} →</strong></Link></li>)}
            {!tasks.length && <li>No pending registrations or conflicts.</li>}
          </ul>
        </section>
        <section className="admin-panel"><header><h2>Recent Activities</h2><Link to="/admin/audit-logs">Activity logs →</Link></header>
          <ul>{logs?.map(log => <li key={log.id} className="flex justify-between flex-wrap gap-1">
            <div><strong className="capitalize">{log.action.replaceAll('_',' ').toLowerCase()}</strong>
              <small>{log.actorRole || 'System'} {log.actorUserId && '#' + log.actorUserId}</small></div>
            <small>{date(log.createdAt)}</small>
          </li>)}
          {!logs?.length && <li>{logs ? 'No activities recorded.' : 'Activity logs unavailable.'}</li>}</ul>
        </section>
      </div>
    </>}
  </div></AdminLayout>;
}
