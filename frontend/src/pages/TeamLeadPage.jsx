import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { Calendar, CheckCircle2, Clock, MapPin, MessageSquare, Users } from 'lucide-react';
import Navbar from '../components/common/Navbar';
import Footer from '../components/common/Footer';
import client, { formatApiError } from '../api/client';
import { roundLabel, formatTime12 } from '../data/eventConfig';
import {
  BoardCard,
  Button,
  EmptyState,
  ErrorState,
  LoadingState,
  StatusBadge,
  SurfaceCard,
  TagChip,
  WellColumn,
} from '../components/ui';

export default function TeamLeadPage() {
  const { accessToken } = useParams();
  const [team, setTeam] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    setLoading(true);
    client
      .get(`/api/public/teams/${accessToken}`)
      .then((res) => setTeam(res.data))
      .catch((err) => setError(formatApiError(err, 'Invalid or expired Team Workspace link.')))
      .finally(() => setLoading(false));
  }, [accessToken]);

  return (
    <div className="min-h-screen ice-canvas flex flex-col">
      <Navbar />
      <main className="flex-1 w-full px-4 sm:px-8 lg:px-12 py-10">
        {loading ? (
          <LoadingState message="Loading Team Lead Workspace..." />
        ) : error ? (
          <ErrorState
            title="Team Link Unavailable"
            message={error}
            onRetry={() => window.location.reload()}
          />
        ) : (
          <div className="space-y-6">
            <SurfaceCard className="p-6 sm:p-8 flex flex-wrap items-start justify-between gap-4">
              <div>
                <TagChip tone="obsidian">
                  <Users className="w-3.5 h-3.5" /> Team Lead Workspace
                </TagChip>
                <h1 className="font-display font-extrabold text-3xl text-[#1E2432] mt-2">
                  {team.teamName || team.teamCode}
                </h1>
                <p className="text-xs text-[#525E72] mt-1">
                  Leader: <strong className="text-[#1E2432]">{team.leaderName}</strong> ({team.leaderRegisterNo})
                </p>
              </div>
              <div className="px-4 py-2.5 rounded-[16px] bg-[#F4F7FC] border border-[#E2E8F0] text-right">
                <div className="text-[10px] font-bold uppercase text-[#525E72]">Team Code</div>
                <div className="font-mono font-bold text-sm text-[#1E2432]">{team.teamCode}</div>
              </div>
            </SurfaceCard>

            <WellColumn icon={Users} title="Event team roster" count={team.members?.length || 0}>
              <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-3">
                {(team.members || []).map((m) => (
                  <BoardCard key={m.studentId} accent={m.isLeader ? 'obsidian' : 'info'}>
                    <div className="text-xs space-y-1">
                      <div className="flex items-center justify-between gap-2">
                        <span className="font-bold text-sm text-[#1E2432]">{m.name}</span>
                        {m.isLeader && <TagChip tone="obsidian">Leader</TagChip>}
                      </div>
                      <div className="font-mono text-[#525E72]">{m.registerNo}</div>
                      <div className="text-[#525E72]">{m.department} · {m.year}</div>
                      <div className="text-[#5E6B80] truncate">{m.email}</div>
                      <div className="pt-1 flex flex-wrap gap-1.5">
                        {m.portalUsername && (
                          <TagChip tone="info">
                            <CheckCircle2 className="w-3 h-3" /> {m.portalUsername}
                          </TagChip>
                        )}
                      </div>
                    </div>
                  </BoardCard>
                ))}
              </div>
            </WellColumn>

            <WellColumn icon={Calendar} title="Registered Events (Max 2)" count={team.registrations?.length || 0}>
              {(team.registrations || []).map((r) => (
                <BoardCard key={r.id} accent={r.status === 'CONFIRMED' ? 'success' : 'info'}>
                  <div className="space-y-2.5 text-xs">
                    <div className="flex flex-wrap items-center justify-between gap-2">
                      <div>
                        <span className="font-display font-bold text-base text-[#1E2432]">{r.eventTitle}</span>
                        <span className="ml-2 font-mono text-[#525E72]">{r.registrationCode}</span>
                      </div>
                      <div className="flex items-center gap-2">
                        {r.checkedIn && <TagChip tone="success">Checked In</TagChip>}
                        {r.qualified && <TagChip tone="success">Finalist Qualified</TagChip>}
                        <StatusBadge status={r.status} />
                      </div>
                    </div>
                    <div className="flex flex-wrap gap-2">
                      {(r.rounds || []).map((rd) => (
                        <TagChip key={rd.id}>
                          <strong>{roundLabel(rd.roundType)}</strong>
                          <Clock className="w-3 h-3" /> {formatTime12(rd.startTime)}–{formatTime12(rd.endTime)}
                          <MapPin className="w-3 h-3" /> {rd.venueName}
                        </TagChip>
                      ))}
                    </div>
                    {r.rejectionReason && (
                      <div className="p-2.5 rounded-[12px] bg-[#FEECEE] border border-[#FECDD3] text-[#991B1B]">
                        Review note: {r.rejectionReason}
                      </div>
                    )}
                  </div>
                </BoardCard>
              ))}
            </WellColumn>

            <WellColumn icon={MessageSquare} title="Official Event Head Messages" count={team.messages?.length || 0}>
              {(!team.messages || team.messages.length === 0) ? (
                <EmptyState title="No messages yet" description="Event Head updates appear here." />
              ) : (
                team.messages.map((m) => (
                  <BoardCard key={m.id} accent="obsidian">
                    <div className="text-xs space-y-1">
                      <div className="flex justify-between">
                        <span className="font-bold text-[#1E2432]">
                          {m.senderFullName || m.senderUsername} ({m.senderRole})
                        </span>
                        <span className="text-[11px] text-[#5E6B80]">
                          {m.createdAt ? new Date(m.createdAt).toLocaleString() : ''}
                        </span>
                      </div>
                      {m.subject && <div className="font-semibold text-[#1E2432]">{m.subject}</div>}
                      <p className="text-[#525E72] whitespace-pre-wrap">{m.body}</p>
                    </div>
                  </BoardCard>
                ))
              )}
            </WellColumn>

            <div className="text-center">
              <Link to="/register">
                <Button variant="secondary">Register Another Event Slot</Button>
              </Link>
            </div>
          </div>
        )}
      </main>
      <Footer />
    </div>
  );
}
