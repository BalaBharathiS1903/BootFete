import { CalendarCheck2, ShieldAlert, Terminal, Users } from 'lucide-react';
import { FadeUp } from '../common/MotionPrimitives';
import { BoardCard } from '../ui';

const FEATURES = [
  {
    icon: ShieldAlert,
    title: 'Zero Time-Clash Guarantee',
    desc: 'Every individual and team member is checked across Prelims and Finals in one ACID transaction before saving.',
    tag: '#AtomicLock',
  },
  {
    icon: Users,
    title: 'Event Head review',
    desc: 'Event Heads approve registrations, record attendance and mark finalists.',
    tag: '#RoleIsolated',
  },
  {
    icon: CalendarCheck2,
    title: 'Venue & Round Clarity',
    desc: 'Structured Prelims and Finals timetable with automatic double-booking alerts across campus labs and halls.',
    tag: '#ScheduleGrid',
  },
  {
    icon: Terminal,
    title: 'Proctored Test Arena',
    desc: 'Confirmed participants sign in with an email OTP for MCQ and coding assessments with auto-save.',
    tag: '#AntiCheat',
  },
];

export default function AboutSection() {
  return (
    <section id="about" className="py-14 px-4 sm:px-8 lg:px-12">
      <div className="w-full">
        <FadeUp className="text-center max-w-3xl mx-auto mb-10">
          <span className="inline-block px-3 py-1 rounded-full bg-[#DFE5EF] text-[#363D4E] text-[11px] font-bold uppercase tracking-wider mb-3">
            Platform Pillars
          </span>
          <h2 className="font-display font-extrabold text-3xl sm:text-4xl text-[#1E2432] tracking-tight">
            Built for Fast, Clash-Free Fests.
          </h2>
          <p className="mt-2.5 text-sm text-[#525E72]">
            Students, team leads, event heads and administrators collaborate inside one unified design system.
          </p>
        </FadeUp>

        <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-4">
          {FEATURES.map((f) => {
            const Icon = f.icon;
            return (
              <BoardCard key={f.title} accent="obsidian" interactive>
                <div className="space-y-3">
                  <div className="w-10 h-10 rounded-full bg-[#F4F7FC] border border-[#E2E8F0] text-[#363D4E] flex items-center justify-center">
                    <Icon className="w-4 h-4" />
                  </div>
                  <h3 className="font-display font-bold text-base text-[#1E2432]">{f.title}</h3>
                  <p className="text-xs text-[#525E72] leading-relaxed">{f.desc}</p>
                  <span className="inline-block px-2.5 py-0.5 rounded-md bg-[#F4F7FC] border border-[#E2E8F0] text-[11px] font-medium text-[#525E72]">
                    {f.tag}
                  </span>
                </div>
              </BoardCard>
            );
          })}
        </div>
      </div>
    </section>
  );
}
