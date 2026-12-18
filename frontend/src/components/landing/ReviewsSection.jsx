import { useState } from 'react';
import { motion, useReducedMotion } from 'framer-motion';
import { ChevronLeft, ChevronRight, Star } from 'lucide-react';
import { FadeUp } from '../common/MotionPrimitives';
import { BoardCard } from '../ui';

export default function ReviewsSection({ reviews: REVIEWS = [] }) {
  const prefersReduced = useReducedMotion();
  const [startIdx, setStartIdx] = useState(0);
  if (!REVIEWS.length) return null;

  const prev = () => setStartIdx((i) => (i - 1 + REVIEWS.length) % REVIEWS.length);
  const next = () => setStartIdx((i) => (i + 1) % REVIEWS.length);

  const visible = [
    REVIEWS[startIdx % REVIEWS.length],
    REVIEWS[(startIdx + 1) % REVIEWS.length],
    REVIEWS[(startIdx + 2) % REVIEWS.length],
  ];

  return (
    <section id="reviews" className="py-14 px-4 sm:px-8 lg:px-12">
      <div className="w-full rounded-[28px] bg-white/90 border border-white shadow-frame p-6 sm:p-10 grid lg:grid-cols-12 gap-8 items-center">
        <div className="lg:col-span-4 space-y-4">
          <FadeUp>
            <span className="inline-block px-3 py-1 rounded-full bg-[#DFE5EF] text-[#363D4E] text-[11px] font-bold uppercase tracking-wider">
              Campus Voices
            </span>
            <h2 className="font-display font-extrabold text-2xl sm:text-3xl text-[#1E2432] mt-2">
              Designed for Clarity.
            </h2>
            <p className="mt-2 text-xs sm:text-sm text-[#525E72]">
              Feedback from participants on clarity, speed, and zero-clash workflows.
            </p>
            <div className="mt-6 flex items-center gap-2.5">
              <motion.button
                type="button"
                onClick={prev}
                whileHover={prefersReduced ? {} : { x: -2 }}
                aria-label="Previous testimonial"
                className="w-10 h-10 rounded-full bg-[#F4F7FC] border border-[#E2E8F0] flex items-center justify-center text-[#1E2432] hover:bg-[#363D4E] hover:text-white transition"
              >
                <ChevronLeft className="w-4 h-4" />
              </motion.button>
              <motion.button
                type="button"
                onClick={next}
                whileHover={prefersReduced ? {} : { x: 2 }}
                aria-label="Next testimonial"
                className="w-10 h-10 rounded-full bg-[#F4F7FC] border border-[#E2E8F0] flex items-center justify-center text-[#1E2432] hover:bg-[#363D4E] hover:text-white transition"
              >
                <ChevronRight className="w-4 h-4" />
              </motion.button>
            </div>
          </FadeUp>
        </div>

        <div className="lg:col-span-8 grid md:grid-cols-3 gap-4">
          {visible.map((rev, idx) => (
            <BoardCard key={`${rev.name}-${idx}`} accent="obsidian" interactive>
              <div className="flex flex-col justify-between h-full space-y-4">
                <div>
                  <div className="flex items-center gap-0.5 mb-2.5" aria-label="5 stars">
                    {[...Array(5)].map((_, s) => (
                      <Star key={s} className="w-3.5 h-3.5 fill-[#363D4E] text-[#363D4E]" />
                    ))}
                  </div>
                  <p className="text-xs text-[#1E2432] leading-relaxed">&ldquo;{rev.quote}&rdquo;</p>
                </div>

                <div className="pt-3 border-t border-[#E2E8F0] flex items-center gap-2.5">
                  <div className="w-8 h-8 rounded-full bg-[#363D4E] text-white text-[11px] font-bold flex items-center justify-center shrink-0">
                    {rev.initials}
                  </div>
                  <div className="min-w-0">
                    <div className="font-display font-bold text-xs text-[#1E2432] truncate">{rev.name}</div>
                    <div className="text-[11px] text-[#525E72] truncate">{rev.designation}</div>
                  </div>
                </div>
              </div>
            </BoardCard>
          ))}
        </div>
      </div>
    </section>
  );
}
