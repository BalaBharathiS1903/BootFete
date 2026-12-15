import { motion, useReducedMotion } from 'framer-motion';
import { FadeUp } from '../common/MotionPrimitives';
import { SPONSORS } from '../../data/eventConfig';

export default function SponsorsSection() {
  const prefersReduced = useReducedMotion();

  return (
    <section id="sponsors" className="py-16 bg-white border-y border-black/5">
      <div className="max-w-6xl mx-auto px-4 sm:px-6">
        <FadeUp className="text-center max-w-xl mx-auto mb-10">
          <h2 className="font-display font-extrabold text-2xl sm:text-3xl text-[#111111]">
            Proudly Supported By.
          </h2>
          <p className="mt-2 text-sm text-[#777777]">
            Together with our partners, we make this experience possible.
          </p>
        </FadeUp>

        <div className="grid grid-cols-2 sm:grid-cols-3 lg:grid-cols-5 gap-4">
          {SPONSORS.map((sp) => (
            <motion.div
              key={sp.role}
              whileHover={prefersReduced ? {} : { y: -3 }}
              className="bg-[#FAF9F6] border border-black/10 rounded-2xl py-5 px-4 text-center opacity-80 hover:opacity-100 transition-opacity"
            >
              <div className="text-[10px] font-bold uppercase tracking-wider text-[#777777]">{sp.role}</div>
              <div className="font-display font-bold text-sm text-[#111111] mt-1">{sp.label}</div>
            </motion.div>
          ))}
        </div>
      </div>
    </section>
  );
}
