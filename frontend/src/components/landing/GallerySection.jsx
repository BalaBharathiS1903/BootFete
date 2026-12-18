import { useState } from 'react';
import { motion, useReducedMotion } from 'framer-motion';
import { ChevronLeft, ChevronRight, X } from 'lucide-react';
import { FadeUp } from '../common/MotionPrimitives';
import { GALLERY_ITEMS } from '../../data/eventConfig';

export default function GallerySection() {
  const prefersReduced = useReducedMotion();
  const [lightboxIdx, setLightboxIdx] = useState(null);

  const prev = () => setLightboxIdx((i) => (i - 1 + GALLERY_ITEMS.length) % GALLERY_ITEMS.length);
  const next = () => setLightboxIdx((i) => (i + 1) % GALLERY_ITEMS.length);

  return (
    <section id="gallery" className="py-14 px-4 sm:px-8 lg:px-12">
      <div className="w-full">
        <FadeUp className="text-center max-w-2xl mx-auto mb-10">
          <span className="inline-block px-3 py-1 rounded-full bg-[#DFE5EF] text-[#363D4E] text-[11px] font-bold uppercase tracking-wider mb-3">
            Track Visuals
          </span>
          <h2 className="font-display font-extrabold text-3xl text-[#1E2432]">
            Crafted Across Campus Venues.
          </h2>
          <p className="mt-2 text-xs sm:text-sm text-[#525E72]">
            Explore our bespoke track illustrations highlighting every coding, design, and stage arena.
          </p>
        </FadeUp>

        <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-5">
          {GALLERY_ITEMS.map((item, idx) => (
            <motion.button
              type="button"
              key={item.title}
              onClick={() => setLightboxIdx(idx)}
              whileHover={prefersReduced ? {} : { y: -4 }}
              className="group bg-white rounded-[20px] border border-[#E2E8F0] shadow-soft overflow-hidden text-left focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-[#363D4E]"
            >
              <div className="aspect-[4/3] bg-[#F4F7FC] overflow-hidden">
                <img
                  src={item.image}
                  alt={item.alt}
                  loading="lazy"
                  className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-300"
                />
              </div>
              <div className="p-4 flex items-center justify-between gap-3">
                <div>
                  <div className="font-display font-bold text-sm text-[#1E2432]">{item.title}</div>
                  <div className="text-xs text-[#525E72] mt-0.5">{item.caption}</div>
                </div>
                <span className="px-2.5 py-1 rounded-full bg-[#F4F7FC] text-[10px] font-semibold text-[#363D4E] shrink-0">
                  Preview
                </span>
              </div>
            </motion.button>
          ))}
        </div>
      </div>

      {lightboxIdx !== null && (
        <div
          role="dialog"
          aria-modal="true"
          onClick={() => setLightboxIdx(null)}
          className="fixed inset-0 z-50 bg-[#1E2432]/75 backdrop-blur-xs flex items-center justify-center p-4"
        >
          <div onClick={(e) => e.stopPropagation()} className="relative max-w-2xl w-full bg-white rounded-[24px] p-4 shadow-frame">
            <button
              type="button"
              onClick={() => setLightboxIdx(null)}
              aria-label="Close preview"
              className="absolute top-3 right-3 w-9 h-9 rounded-full bg-white border border-[#E2E8F0] flex items-center justify-center text-[#1E2432] z-10"
            >
              <X className="w-4 h-4" />
            </button>

            <img
              src={GALLERY_ITEMS[lightboxIdx].image}
              alt={GALLERY_ITEMS[lightboxIdx].alt}
              className="w-full max-h-[65vh] object-contain rounded-[16px] bg-[#F4F7FC]"
            />
            <div className="mt-4 flex items-center justify-between gap-3 px-2">
              <div>
                <div className="font-display font-bold text-base text-[#1E2432]">{GALLERY_ITEMS[lightboxIdx].title}</div>
                <div className="text-xs text-[#525E72]">{GALLERY_ITEMS[lightboxIdx].caption}</div>
              </div>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={prev}
                  aria-label="Previous illustration"
                  className="p-2 rounded-full bg-[#F4F7FC] border border-[#E2E8F0] text-[#1E2432]"
                >
                  <ChevronLeft className="w-4 h-4" />
                </button>
                <button
                  type="button"
                  onClick={next}
                  aria-label="Next illustration"
                  className="p-2 rounded-full bg-[#F4F7FC] border border-[#E2E8F0] text-[#1E2432]"
                >
                  <ChevronRight className="w-4 h-4" />
                </button>
              </div>
            </div>
          </div>
        </div>
      )}
    </section>
  );
}
