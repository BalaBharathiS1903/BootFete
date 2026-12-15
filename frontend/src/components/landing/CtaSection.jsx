import { motion, useReducedMotion } from 'framer-motion';
import { ArrowRight } from 'lucide-react';
import { Link } from 'react-router-dom';
import { FadeUp } from '../common/MotionPrimitives';

export default function CtaSection() {
  const prefersReduced = useReducedMotion();

  return (
    <section className="py-16 px-4 sm:px-6">
      <FadeUp className="relative overflow-hidden max-w-5xl mx-auto bg-[#1E293B] text-white rounded-[2.5rem] p-10 sm:p-16 text-center shadow-soft">
        <motion.div
          animate={prefersReduced ? {} : { y: [-8, 8, -8] }}
          transition={{ duration: 7, repeat: Infinity, ease: 'easeInOut' }}
          className="absolute -top-20 -left-16 w-72 h-72 rounded-full bg-[#93C5FD]/20 blur-2xl pointer-events-none"
        />
        <motion.div
          animate={prefersReduced ? {} : { y: [8, -8, 8] }}
          transition={{ duration: 8, repeat: Infinity, ease: 'easeInOut' }}
          className="absolute -bottom-24 -right-12 w-80 h-80 rounded-full bg-white/10 blur-2xl pointer-events-none"
        />

        <div className="relative z-10">
          <span className="inline-block px-3.5 py-1 rounded-full bg-white/15 text-[11px] font-bold uppercase tracking-wider text-[#DCE8F7] mb-4">
            BE PART OF THE EXPERIENCE
          </span>
          <h2 className="font-display font-extrabold text-3xl sm:text-5xl tracking-tight max-w-xl mx-auto">
            Ready to Make Some Memories?
          </h2>
          <p className="mt-4 text-slate-300 max-w-md mx-auto">
            Join us and be part of something exciting.
          </p>
          <motion.div
            whileHover={prefersReduced ? {} : { y: -3, scale: 1.03 }}
            className="inline-block mt-8"
          >
            <Link
              to="/register"
              className="inline-flex items-center gap-2 bg-white hover:bg-[#DCE8F7] text-[#1E293B] font-bold px-8 py-4 rounded-full transition-colors shadow-lg"
            >
              Register Now
              <ArrowRight className="w-4 h-4" />
            </Link>
          </motion.div>
        </div>
      </FadeUp>
    </section>
  );
}
