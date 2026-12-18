import { Link } from 'react-router-dom';
import { CalendarDays, CheckCircle2, Lock, MessageSquare, Users } from 'lucide-react';
import { FadeUp } from '../common/MotionPrimitives';
import { BoardCard, SurfaceCard, TagChip, WellColumn } from '../ui';

export default function HighlightsSection() {
  return (
    <section id="highlights" className="py-14 px-4 sm:px-8 lg:px-12 space-y-16">
      <div className="w-full space-y-14">
        <FadeUp className="text-center max-w-3xl mx-auto">
          <span className="inline-block px-3 py-1 rounded-full bg-[#DFE5EF] text-[#363D4E] text-[11px] font-bold uppercase tracking-wider mb-3">
            Unified Engine
          </span>
          <h2 className="font-display font-extrabold text-3xl sm:text-4xl text-[#1E2432] tracking-tight">
            One Validation Pipeline. Every Channel.
          </h2>
          <p className="mt-2.5 text-sm text-[#525E72]">
            Website entries, Google Forms, CSV uploads, and Event Head manual entries execute inside one ACID lock so schedules never collide.
          </p>
        </FadeUp>

        {/* Highlights Grid */}
        <div className="grid lg:grid-cols-12 gap-6 items-center">
          <SurfaceCard className="lg:col-span-6 p-6 sm:p-8 space-y-4">
            <TagChip tone="success">Atomic Clash Guard</TagChip>
            <h3 className="font-display font-extrabold text-2xl text-[#1E2432]">
              Max 2 Events, Round-by-Round Check.
            </h3>
            <p className="text-xs sm:text-sm text-[#525E72] leading-relaxed">
              Back-to-back rounds connect seamlessly while overlapping rounds reject immediately—even for multi-member teams—naming the exact clashing teammate and time window.
            </p>
            <div className="grid sm:grid-cols-2 gap-3 pt-1">
              <BoardCard accent="success">
                <div className="text-xs">
                  <div className="font-bold text-[#1E2432]">No Duplicate Joins</div>
                  <div className="text-[#525E72] mt-0.5">Unique student + event key per slot.</div>
                </div>
              </BoardCard>
              <BoardCard accent="info">
                <div className="text-xs">
                  <div className="font-bold text-[#1E2432]">Private Team URL</div>
                  <div className="text-[#525E72] mt-0.5">No-login status page for squads.</div>
                </div>
              </BoardCard>
            </div>
          </SurfaceCard>

          <div className="lg:col-span-6">
            <WellColumn icon={CalendarDays} title="Live Clash Validation" count="ACID">
              <BoardCard accent="success">
                <div className="text-xs space-y-1">
                  <div className="font-bold text-[#166534] flex items-center gap-1.5">
                    <CheckCircle2 className="w-4 h-4" /> Back-to-back Permitted
                  </div>
                  <p className="text-[#525E72]">
                    Debugging Finals (ends 12:00 PM) → Software Contest Prelims (starts 12:00 PM)
                  </p>
                </div>
              </BoardCard>
              <BoardCard accent="danger">
                <div className="text-xs space-y-1">
                  <div className="font-bold text-[#991B1B]">Overlap Rejected Cleanly</div>
                  <p className="font-mono text-[11px] text-[#991B1B]">
                    &quot;Arun clashes with Debugging (10:30-11:00)&quot;
                  </p>
                </div>
              </BoardCard>
            </WellColumn>
          </div>
        </div>

        {/* Online Exam & Messaging */}
        <div className="grid lg:grid-cols-12 gap-6 items-center">
          <div className="lg:col-span-6 order-2 lg:order-1">
            <WellColumn icon={Lock} title="Proctored Test Guardrails" count="3 Strikes">
              <div className="grid grid-cols-3 gap-2.5 text-center">
                <BoardCard accent="warning">
                  <div className="text-xs">
                    <div className="font-bold text-[#92400E]">Strike 1</div>
                    <div className="text-[11px] text-[#525E72] mt-0.5">Warning</div>
                  </div>
                </BoardCard>
                <BoardCard accent="warning">
                  <div className="text-xs">
                    <div className="font-bold text-[#92400E]">Strike 2</div>
                    <div className="text-[11px] text-[#525E72] mt-0.5">Final Notice</div>
                  </div>
                </BoardCard>
                <BoardCard accent="danger">
                  <div className="text-xs">
                    <div className="font-bold text-[#991B1B]">Strike 3</div>
                    <div className="text-[11px] text-[#525E72] mt-0.5">Disqualified</div>
                  </div>
                </BoardCard>
              </div>
              <div className="text-xs text-[#525E72] flex items-center gap-2 px-1 pt-1">
                <MessageSquare className="w-4 h-4 text-[#363D4E]" />
                Confirmed students receive their User ID &amp; full venues via email.
              </div>
            </WellColumn>
          </div>

          <SurfaceCard className="lg:col-span-6 p-6 sm:p-8 space-y-4 order-1 lg:order-2">
            <TagChip tone="info">Test Arena &amp; Emails</TagChip>
            <h3 className="font-display font-extrabold text-2xl text-[#1E2432]">
              Email OTP &amp; Live Exam IDE.
            </h3>
            <p className="text-xs sm:text-sm text-[#525E72] leading-relaxed">
              Event Head approval generates a unique <span className="font-mono font-semibold text-[#1E2432]">studentname_2027</span> account with emailed schedule details so you enter Practice and Live rounds immediately.
            </p>
            <div className="flex flex-wrap gap-3 pt-1">
              <Link
                to="/login"
                className="inline-flex items-center gap-1.5 px-5 py-2.5 rounded-full bg-[#363D4E] text-white text-xs font-semibold hover:bg-[#252B38]"
              >
                <Users className="w-3.5 h-3.5" /> Portal Sign In
              </Link>
              <Link
                to="/schedule"
                className="inline-flex items-center gap-1.5 px-5 py-2.5 rounded-full bg-[#DFE5EF] text-[#363D4E] text-xs font-semibold hover:bg-[#D3DBE8]"
              >
                Explore Schedule
              </Link>
            </div>
          </SurfaceCard>
        </div>
      </div>
    </section>
  );
}
