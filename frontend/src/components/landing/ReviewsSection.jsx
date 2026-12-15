import { useState } from 'react';
import { motion, useReducedMotion } from 'framer-motion';
import { ChevronLeft, ChevronRight, Star } from 'lucide-react';
import { FadeUp } from '../common/MotionPrimitives';
import { REVIEWS } from '../../data/eventConfig';

export default function ReviewsSection() {
  const prefersReduced = useReducedMotion();
  const [startIdx, setStartIdx] = useState(0);

  const prev = () => setStartIdx((i) => (i - 1 + REVIEWS.length) % REVIEWS.length);
  const next = () => setStartIdx((i) => (i + 1) % REVIEWS.length);

  const visible = [
    REVIEWS[startIdx % REVIEWS.length],
    REVIEWS[(startIdx + 1) % REVIEWS.length],
    REVIEWS[(startIdx + 2) % REVIEWS.length]
  ];

  return (
    <section id="reviews" className="py-20 bg-white border-t border-black/5">
      <div className="max-w-6xl mx-auto px-4 sm:px-6 grid lg:grid-cols-12 gap-10 items-center">
        {/* Left side */}
        <div className="lg:col-span-4">
          <FadeUp>
            <span className="inline-block px-3.5 py-1 rounded-full bg-pastel-cyan text-[11px] font-bold uppercase tracking-wider text-[#111111] mb-3">
              TESTIMONIALS
            </span>
            <h2 className="font-display font-extrabold text-3xl sm:text-4xl text-[#111111]">
              What People Say.
            </h2>
            <p className="mt-3 text-[#777777]">
              Experiences and memories shared by participants. (Sample testimonials)
            </p>

            <div className="mt-7 flex items-center gap-3">
              <motion.button
                type="button"
                onClick={prev}
                whileHover={prefersReduced ? {} : { x: -2 }}
                aria-label="Previous review"
                className="w-11 h-11 rounded-full bg-[#FAF9F6] border border-black/15 flex items-center justify-center hover:bg-[#111111] hover:text-white transition-colors"
              >
                <ChevronLeft className="w-5 h-5" />
              </motion.button>
              <motion.button
                type="button"
                onClick={next}
                whileHover={prefersReduced ? {} : { x: 2 }}
                aria-label="Next review"
                className="w-11 h-11 rounded-full bg-[#FAF9F6] border border-black/15 flex items-center justify-center hover:bg-[#111111] hover:text-white transition-colors"
              >
                <ChevronRight className="w-5 h-5" />
              </motion.button>
            </div>
          </FadeUp>
        </div>

        {/* Right side: 3 pastel cards */}
        <div className="lg:col-span-8 grid md:grid-cols-3 gap-5">
          {visible.map((rev, idx) => (
            <motion.div
              key={`${rev.name}-${startIdx}-${idx}`}
              initial={prefersReduced ? false : { opacity: 0.7, rotate: rev.tilt }}
              whileInView={{ opacity: 1, rotate: 0 }}
              whileHover={prefersReduced ? {} : { y: -6, scale: 1.02 }}
              viewport={{ once: true, amount: 0.2 }}
              transition={{ duration: 0.55, delay: idx * 0.08 }}
              className={`${rev.color} p-6 rounded-3xl border border-black/10 shadow-soft flex flex-col justify-between`}
            >
              <div>
                <div className="flex items-center gap-1 mb-3" aria-label="5 out of 5 stars">
                  {[...Array(5)].map((_, s) => (
                    <Star key={s} className="w-3.5 h-3.5 fill-[#111111] text-[#111111]" />
                  ))}
                </div>
                <p className="text-sm font-medium text-[#111111] leading-relaxed">
                  &ldquo;{rev.quote}&rdquo;
                </p>
              </div>

              <div className="mt-5 pt-4 border-t border-black/10 flex items-center gap-3">
                <img
                  src={rev.avatar}
                  alt={rev.name}
                  loading="lazy"
                  className="w-9 h-9 rounded-full object-cover border border-black/15 shrink-0"
                />
                <div className="min-w-0">
                  <div className="font-display font-bold text-xs text-[#111111] truncate">{rev.name}</div>
                  <div className="text-[11px] text-[#777777] truncate">{rev.designation}</div>
                </div>
              </div>
            </motion.div>
          ))}
        </div>
      </div>
    </section>
  );
}
