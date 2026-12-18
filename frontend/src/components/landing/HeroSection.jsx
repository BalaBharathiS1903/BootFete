import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import {
  ArrowRight,
  Calendar,
  CheckCircle2,
  Clock,
  MapPin,
  Plus,
  ShieldCheck,
  Sparkles,
  Star,
} from 'lucide-react';
import { FEST_META } from '../../data/eventConfig';
import { BoardCard, TagChip, WellColumn } from '../ui';

function computeCountdown(isoTarget) {
  const target = new Date(isoTarget).getTime();
  const diff = Math.max(0, target - Date.now());
  const days = Math.floor(diff / (1000 * 60 * 60 * 24));
  const hours = Math.floor((diff / (1000 * 60 * 60)) % 24);
  const mins = Math.floor((diff / (1000 * 60)) % 60);
  const secs = Math.floor((diff / 1000) % 60);
  return { days, hours, mins, secs };
}

export default function HeroSection() {
  const prefersReduced = useReducedMotion();
  const [countdown, setCountdown] = useState(() => computeCountdown(FEST_META.isoStart));

  useEffect(() => {
    const id = setInterval(() => {
      setCountdown(computeCountdown(FEST_META.isoStart));
    }, 1000);
    return () => clearInterval(id);
  }, []);

  return (
    <section className="pt-8 pb-14 sm:pt-10 sm:pb-16 px-4 sm:px-8 lg:px-12">
      <div className="w-full space-y-10">
        {/* Top Centered Copy & Countdown */}
        <div className="text-center max-w-4xl mx-auto space-y-5">
          <div className="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full bg-white border border-[#E2E8F0] shadow-xs text-xs font-semibold text-[#525E72]">
            <Sparkles className="w-3.5 h-3.5 text-[#363D4E]" />
            <span>{FEST_META.tagline} · {FEST_META.dateLabel}</span>
          </div>

          <h1 className="font-display font-extrabold text-4xl sm:text-5xl md:text-[3.4rem] leading-[1.08] tracking-tight text-[#1E2432]">
            BOOTFETE 2027.
            <br />
            <span className="text-[#525E72]">Organised Fest Registration</span>
          </h1>

          <p className="text-sm sm:text-base text-[#525E72] max-w-2xl mx-auto leading-relaxed">
            Join us at Bishop Heber College for eight technical and creative contests.
            Choose up to two events, register solo or with a team, and check your round timings here.
          </p>

          {/* Live Countdown Strip */}
          <div
            aria-label="Countdown to fest kickoff"
            className="inline-flex flex-wrap items-center justify-center gap-2.5 p-2 rounded-full bg-white/90 border border-[#E2E8F0] shadow-soft"
          >
            {[
              { label: 'Days', val: countdown.days },
              { label: 'Hours', val: countdown.hours },
              { label: 'Mins', val: countdown.mins },
              { label: 'Secs', val: countdown.secs },
            ].map((u) => (
              <div
                key={u.label}
                className="px-3.5 py-1.5 rounded-full bg-[#F4F7FC] border border-[#E2E8F0] text-center min-w-[64px]"
              >
                <div className="font-display font-extrabold text-sm sm:text-base text-[#1E2432] tabular-nums leading-none">
                  {String(u.val).padStart(2, '0')}
                </div>
                <div className="text-[10px] font-semibold text-[#525E72] uppercase tracking-wider mt-0.5">
                  {u.label}
                </div>
              </div>
            ))}
          </div>

          <div className="flex flex-wrap items-center justify-center gap-3 pt-1">
            <Link
              to="/register"
              className="inline-flex items-center gap-2 px-6 py-3 rounded-full bg-[#363D4E] text-white text-sm font-semibold hover:bg-[#252B38] transition shadow-soft"
            >
              <Plus className="w-4 h-4" /> Register Now <ArrowRight className="w-4 h-4" />
            </Link>
            <Link
              to="/events"
              className="inline-flex items-center gap-2 px-5 py-3 rounded-full bg-white border border-[#DCE3EE] text-[#1E2432] text-sm font-semibold hover:bg-[#F4F7FC] transition"
            >
              Explore 8 Events
            </Link>
            <Link
              to="/schedule"
              className="inline-flex items-center gap-2 px-5 py-3 rounded-full bg-[#DFE5EF] text-[#363D4E] text-sm font-semibold hover:bg-[#D3DBE8] transition"
            >
              Round Timeline
            </Link>
          </div>
        </div>

        {/* Frosted Workspace Showcase Frame matching Reference Image */}
        <motion.div
          initial={prefersReduced ? false : { opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.55 }}
          className="rounded-[28px] bg-white/85 backdrop-blur-xl border border-white shadow-frame p-4 sm:p-6 lg:p-8"
        >
          <div className="grid lg:grid-cols-12 gap-6 items-stretch">
            {/* Hero Visual Banner */}
            <div className="lg:col-span-5 rounded-[22px] bg-[#F4F7FC] border border-[#E2E8F0] p-4 flex flex-col justify-between gap-4">
              <div className="rounded-[16px] overflow-hidden border border-[#E2E8F0] bg-white aspect-[16/9]">
                <img
                  src={FEST_META.heroImage}
                  alt={FEST_META.heroAlt}
                  className="w-full h-full object-cover"
                />
              </div>
              <div className="px-1 space-y-2">
                <div className="flex items-center justify-between text-xs">
                  <span className="font-display font-bold text-sm text-[#1E2432]">
                    Fest Snapshot · {FEST_META.dateLabel}
                  </span>
                  <TagChip tone="success">Email OTP</TagChip>
                </div>
                <p className="text-xs text-[#525E72] leading-relaxed">
                  Lunch Break 12:30 – 1:30 PM · Max 2 non-overlapping events per student/team · Event Head confirmation includes your User ID.
                </p>
              </div>
            </div>

            {/* 3 Reference-Style Frosted Columns: Morning Prelims / Event Head review / Stage Finals */}
            <div className="lg:col-span-7 grid sm:grid-cols-3 gap-4">
              <WellColumn
                icon={Star}
                title="Morning Prelims"
                count="10:30"
                action={
                  <Link
                    to="/register"
                    className="w-full py-2 rounded-full bg-[#DFE5EF] text-[#363D4E] text-xs font-semibold text-center hover:bg-[#D3DBE8] transition"
                  >
                    + Register Track
                  </Link>
                }
              >
                <BoardCard accent="obsidian" interactive>
                  <div className="text-xs space-y-1.5">
                    <div className="font-bold text-[#1E2432]">Debugging &amp; Web Design</div>
                    <p className="text-[11px] text-[#525E72]">Individual timed technical sprint.</p>
                    <div className="flex items-center gap-1 text-[11px] text-[#5E6B80]">
                      <MapPin className="w-3 h-3" /> CS Lab 4 · 10:30–11:00
                    </div>
                    <div className="flex flex-wrap gap-1 pt-0.5">
                      <TagChip>#Prelims</TagChip>
                      <TagChip>#Solo</TagChip>
                    </div>
                  </div>
                </BoardCard>

                <BoardCard accent="info">
                  <div className="text-xs space-y-1.5">
                    <div className="font-bold text-[#1E2432]">Quiz &amp; AI Event</div>
                    <div className="flex items-center gap-1 text-[11px] text-[#5E6B80]">
                      <Clock className="w-3 h-3" /> CS 202 / Auditorium
                    </div>
                    <div className="flex flex-wrap gap-1">
                      <TagChip>#NoClashCheck</TagChip>
                    </div>
                  </div>
                </BoardCard>
              </WellColumn>

              <WellColumn
                icon={ShieldCheck}
                title="Approval Queue"
                count="3 Steps"
                action={
                  <Link
                    to="/status"
                    className="w-full py-2 rounded-full bg-[#DFE5EF] text-[#363D4E] text-xs font-semibold text-center hover:bg-[#D3DBE8] transition"
                  >
                    Track Status
                  </Link>
                }
              >
                <BoardCard accent="info" interactive>
                  <div className="text-xs space-y-1.5">
                    <div className="font-bold text-[#1E2432]">Event Head review</div>
                    <p className="text-[11px] text-[#525E72]">
                      The Event Head reviews your entry after the schedule check.
                    </p>
                    <div className="flex items-center gap-1 text-[11px] text-[#5E6B80]">
                      <Calendar className="w-3 h-3" /> Unique Team URL
                    </div>
                    <div className="flex flex-wrap gap-1">
                      <TagChip tone="info">#Confirmed</TagChip>
                    </div>
                  </div>
                </BoardCard>

                <BoardCard accent="warning">
                  <div className="text-xs space-y-1.5">
                    <div className="font-bold text-[#1E2432]">Credential Issue</div>
                    <p className="text-[11px] text-[#525E72]">
                      Emailed automatically as name_2027.
                    </p>
                    <TagChip>#TestPortal</TagChip>
                  </div>
                </BoardCard>
              </WellColumn>

              <WellColumn
                icon={CheckCircle2}
                title="Finals &amp; Exam"
                count="1:30+"
                action={
                  <Link
                    to="/login"
                    className="w-full py-2 rounded-full bg-[#363D4E] text-white text-xs font-semibold text-center hover:bg-[#252B38] transition"
                  >
                    Portal Sign In
                  </Link>
                }
              >
                <BoardCard accent="success" interactive>
                  <div className="text-xs space-y-1.5">
                    <div className="font-bold text-[#1E2432]">Proctored Exam Arena</div>
                    <p className="text-[11px] text-[#525E72]">
                      MCQ &amp; coding IDE with 2 warnings &amp; auto-save.
                    </p>
                    <TagChip tone="success">#LiveProctoring</TagChip>
                  </div>
                </BoardCard>

                <BoardCard accent="obsidian">
                  <div className="text-xs space-y-1.5">
                    <div className="font-bold text-[#1E2432]">Stage Finals</div>
                    <p className="text-[11px] text-[#525E72]">
                      Auditorium &amp; CS Block · Up to 4:10 PM
                    </p>
                    <TagChip>#Finalists</TagChip>
                  </div>
                </BoardCard>
              </WellColumn>
            </div>
          </div>
        </motion.div>
      </div>
    </section>
  );
}
