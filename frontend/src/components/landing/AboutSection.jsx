import { motion, useReducedMotion } from 'framer-motion';
import { ArrowRight } from 'lucide-react';
import { FadeUp } from '../common/MotionPrimitives';
import { EVENT_META, SCHEDULE_ITEMS } from '../../data/eventConfig';

const FEATURE_POINTS = [
  { num: '01.', title: 'Innovation and Creativity.' },
  { num: '02.', title: 'Learning and Collaboration.' },
  { num: '03.', title: 'Competition and Recognition.' }
];

export default function AboutSection() {
  const prefersReduced = useReducedMotion();

  return (
    <section id="about" className="py-20 bg-white/40 backdrop-blur-md border-y border-white/70 overflow-hidden">
      <div className="max-w-6xl mx-auto px-4 sm:px-6 grid lg:grid-cols-2 gap-14 items-center">
        {/* Left: Smartphone mockup ONLY */}
        <div className="flex justify-center">
          <motion.div
            initial={prefersReduced ? false : { opacity: 0, rotate: -5, y: 30 }}
            whileInView={{ opacity: 1, rotate: 0, y: 0 }}
            viewport={{ once: true, amount: 0.25 }}
            transition={{ duration: 0.7, ease: [0.22, 1, 0.36, 1] }}
          >
            <motion.div
              animate={prefersReduced ? {} : { y: [-6, 6, -6] }}
              transition={{ duration: 5, repeat: Infinity, ease: 'easeInOut' }}
              className="w-full max-w-[340px] bg-[#1E293B] rounded-[2.8rem] p-3.5 shadow-soft"
            >
              <div className="bg-[#EBF1F6] rounded-[2.2rem] p-5">
                <div className="w-16 h-1.5 bg-slate-300 rounded-full mx-auto mb-5" />
                <div className="text-[11px] font-bold uppercase text-[#64748B]">{EVENT_META.date}</div>
                <div className="font-display font-bold text-xl text-[#1E293B] mb-4">Event Schedule</div>

                <div className="space-y-2.5">
                  {SCHEDULE_ITEMS.map((item, idx) => (
                    <motion.div
                      key={item.title}
                      initial={prefersReduced ? false : { opacity: 0, x: -12 }}
                      whileInView={{ opacity: 1, x: 0 }}
                      viewport={{ once: true }}
                      transition={{ duration: 0.35, delay: idx * 0.06 }}
                      className="bg-white/85 px-3.5 py-2.5 rounded-xl border border-white flex items-center gap-3 shadow-sm"
                    >
                      <span className="w-2.5 h-2.5 rounded-full shrink-0 bg-[#1E293B]" />
                      <span className="text-[11px] font-bold text-[#1E293B] shrink-0">{item.time}</span>
                      <span className="text-xs font-medium text-[#64748B] truncate">{item.title}</span>
                    </motion.div>
                  ))}
                </div>
              </div>
            </motion.div>
          </motion.div>
        </div>

        {/* Right: Content */}
        <div>
          <FadeUp>
            <span className="inline-block px-3.5 py-1 rounded-full glass-card text-[11px] font-bold uppercase tracking-wider text-[#1E293B] mb-4">
              ABOUT THE EVENT
            </span>
            <h2 className="font-display font-extrabold text-3xl sm:text-4xl text-[#1E293B] tracking-tight">
              An Experience Beyond Expectations.
            </h2>
          </FadeUp>

          <FadeUp delay={0.1}>
            <p className="mt-4 text-[#64748B] leading-relaxed">
              Join us for an exciting platform where students come together to showcase their talents,
              explore innovative ideas, exchange knowledge and create unforgettable memories.
            </p>
          </FadeUp>

          <FadeUp delay={0.18}>
            <ul className="mt-6 space-y-3">
              {FEATURE_POINTS.map((feat) => (
                <li key={feat.num} className="flex items-center gap-3 text-sm sm:text-base font-semibold text-[#1E293B]">
                  <span className="text-xs font-extrabold glass-card px-2.5 py-1 rounded-lg">
                    {feat.num}
                  </span>
                  <span>{feat.title}</span>
                </li>
              ))}
            </ul>
          </FadeUp>

          <FadeUp delay={0.25}>
            <motion.div whileHover={prefersReduced ? {} : { y: -3, scale: 1.02 }} className="inline-block mt-8">
              <a
                href="#events"
                className="inline-flex items-center gap-2 bg-[#1E293B] text-white font-semibold px-6 py-3 rounded-full hover:bg-slate-800 transition-colors shadow-soft"
              >
                Discover More
                <ArrowRight className="w-4 h-4" />
              </a>
            </motion.div>
          </FadeUp>
        </div>
      </div>
    </section>
  );
}
