import { useState } from 'react';
import { motion, useReducedMotion } from 'framer-motion';
import { Bell } from 'lucide-react';
import { FadeUp } from '../common/MotionPrimitives';
import { HIGHLIGHT_PILLARS, HIGHLIGHTS } from '../../data/eventConfig';

function AnimatedTick({ active, delay }) {
  const prefersReduced = useReducedMotion();

  return (
    <span
      className={`w-6 h-6 rounded-full flex items-center justify-center shrink-0 transition-colors ${
        active ? 'bg-[#1E293B] text-white' : 'bg-[#DCE8F7] text-[#1E293B]'
      }`}
    >
      <svg className="w-3.5 h-3.5" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="3">
        <motion.path
          d="M5 13l4 4L19 7"
          strokeLinecap="round"
          strokeLinejoin="round"
          initial={prefersReduced ? { pathLength: 1 } : { pathLength: 0 }}
          whileInView={{ pathLength: 1 }}
          viewport={{ once: true, amount: 0.3 }}
          transition={{ duration: 0.45, delay }}
        />
      </svg>
    </span>
  );
}

export default function HighlightsSection() {
  const prefersReduced = useReducedMotion();
  const [selectedIdx, setSelectedIdx] = useState(1);

  return (
    <section id="highlights" className="py-20 bg-white/40 backdrop-blur-md border-y border-white/70">
      <div className="max-w-6xl mx-auto px-4 sm:px-6 grid lg:grid-cols-2 gap-14 items-center">
        {/* Left: Phone checklist + floating notification */}
        <div className="relative flex justify-center">
          <motion.div
            initial={prefersReduced ? false : { opacity: 0, x: -30 }}
            whileInView={{ opacity: 1, x: 0 }}
            viewport={{ once: true, amount: 0.25 }}
            transition={{ duration: 0.65 }}
            className="w-full max-w-[340px] bg-[#1E293B] rounded-[2.6rem] p-3 shadow-soft"
          >
            <div className="bg-[#EBF1F6] rounded-[2.1rem] p-5">
              <div className="w-16 h-1.5 bg-slate-300 rounded-full mx-auto mb-4" />
              <div className="font-display font-bold text-lg text-[#1E293B] mb-3">Event Highlights</div>

              <div className="space-y-2">
                {HIGHLIGHTS.map((item, idx) => {
                  const isSelected = selectedIdx === idx;
                  return (
                    <motion.button
                      key={item}
                      type="button"
                      onClick={() => setSelectedIdx(idx)}
                      animate={
                        prefersReduced
                          ? {}
                          : isSelected
                          ? { scale: 1.04, x: 6 }
                          : { scale: 1, x: 0 }
                      }
                      transition={{ type: 'spring', stiffness: 320, damping: 22 }}
                      className={`w-full text-left flex items-center gap-3 p-2.5 rounded-xl border transition-colors ${
                        isSelected
                          ? 'bg-white border-[#1E293B]/30 shadow-md'
                          : 'bg-white/70 border-white hover:bg-white'
                      }`}
                    >
                      <AnimatedTick active={isSelected} delay={0.08 + idx * 0.06} />
                      <span className="text-xs font-semibold text-[#1E293B]">{item}</span>
                    </motion.button>
                  );
                })}
              </div>
            </div>
          </motion.div>

          <motion.div
            initial={prefersReduced ? false : { opacity: 0, y: 16 }}
            whileInView={{ opacity: 1, y: 0 }}
            viewport={{ once: true }}
            transition={{ duration: 0.5, delay: 0.35 }}
            className="hidden sm:flex items-center gap-3 absolute -bottom-4 right-2 sm:right-6 glass-card px-4 py-3 rounded-2xl shadow-soft"
          >
            <span className="w-8 h-8 rounded-full bg-[#DCE8F7] flex items-center justify-center">
              <Bell className="w-4 h-4 text-[#1E293B]" />
            </span>
            <div>
              <div className="text-[11px] font-bold text-[#1E293B]">Digital Pass Ready</div>
              <div className="text-[10px] text-[#64748B]">Emailed on confirmation</div>
            </div>
          </motion.div>
        </div>

        {/* Right: Content + 3 numbered pillars */}
        <div>
          <FadeUp>
            <span className="inline-block px-3.5 py-1 rounded-full glass-card text-[11px] font-bold uppercase tracking-wider text-[#1E293B] mb-4">
              WHY JOIN US?
            </span>
            <h2 className="font-display font-extrabold text-3xl sm:text-4xl text-[#1E293B] tracking-tight">
              Make Every Moment Count.
            </h2>
            <p className="mt-4 text-[#64748B] leading-relaxed">
              Discover new opportunities, challenge yourself, connect with talented students and
              experience an unforgettable event.
            </p>
          </FadeUp>

          <div className="mt-7 space-y-4">
            {HIGHLIGHT_PILLARS.map((p, i) => (
              <FadeUp key={p.num} delay={0.1 + i * 0.08}>
                <div className="glass-card rounded-2xl p-4 flex items-start gap-4 shadow-sm">
                  <span className="font-display font-extrabold text-lg text-white bg-[#1E293B] px-3 py-1 rounded-xl">
                    {p.num}
                  </span>
                  <div>
                    <div className="font-display font-bold text-base text-[#1E293B]">{p.title}</div>
                    <div className="text-xs sm:text-sm text-[#64748B] mt-0.5">{p.desc}</div>
                  </div>
                </div>
              </FadeUp>
            ))}
          </div>
        </div>
      </div>
    </section>
  );
}
