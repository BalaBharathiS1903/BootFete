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
    <section id="gallery" className="py-20">
      <div className="max-w-6xl mx-auto px-4 sm:px-6">
        <FadeUp className="text-center max-w-xl mx-auto mb-12">
          <span className="inline-block px-3.5 py-1 rounded-full bg-pastel-yellow text-[11px] font-bold uppercase tracking-wider text-[#111111] mb-3">
            GALLERY
          </span>
          <h2 className="font-display font-extrabold text-3xl sm:text-4xl text-[#111111]">
            Moments That Matter.
          </h2>
          <p className="mt-3 text-[#777777]">
            Take a glimpse into the energy, creativity and excitement of our event.
          </p>
        </FadeUp>

        {/* Masonry-style Grid */}
        <div className="columns-1 sm:columns-2 lg:columns-3 gap-5 space-y-5">
          {GALLERY_ITEMS.map((item, idx) => (
            <motion.button
              type="button"
              key={item.title}
              onClick={() => setLightboxIdx(idx)}
              initial={prefersReduced ? false : { opacity: 0, y: 24 }}
              whileInView={{ opacity: 1, y: 0 }}
              viewport={{ once: true, amount: 0.15 }}
              transition={{ duration: 0.5, delay: (idx % 3) * 0.08 }}
              className="group relative block w-full overflow-hidden rounded-3xl border border-black/10 shadow-soft break-inside-avoid text-left"
            >
              <img
                src={item.image}
                alt={item.title}
                loading="lazy"
                className={`w-full ${item.tall ? 'h-80' : 'h-56'} object-cover group-hover:scale-105 transition-transform duration-300`}
              />
              <div className="absolute inset-0 bg-black/0 group-hover:bg-black/55 transition-colors flex flex-col justify-end p-5 opacity-0 group-hover:opacity-100">
                <div className="font-display font-bold text-white text-lg">{item.title}</div>
                <div className="text-xs text-neutral-200 mt-1">{item.caption}</div>
              </div>
            </motion.button>
          ))}
        </div>
      </div>

      {/* Lightbox Modal */}
      {lightboxIdx !== null && (
        <div
          onClick={() => setLightboxIdx(null)}
          className="fixed inset-0 z-50 bg-black/85 flex items-center justify-center p-4"
        >
          <div onClick={(e) => e.stopPropagation()} className="relative max-w-3xl w-full">
            <button
              type="button"
              onClick={() => setLightboxIdx(null)}
              aria-label="Close lightbox"
              className="absolute -top-12 right-0 text-white p-2 rounded-full bg-white/10 hover:bg-white/20"
            >
              <X className="w-5 h-5" />
            </button>

            <img
              src={GALLERY_ITEMS[lightboxIdx].image}
              alt={GALLERY_ITEMS[lightboxIdx].title}
              className="w-full max-h-[75vh] object-contain rounded-2xl bg-black"
            />
            <div className="mt-4 flex items-center justify-between text-white">
              <div>
                <div className="font-display font-bold text-lg">{GALLERY_ITEMS[lightboxIdx].title}</div>
                <div className="text-xs text-neutral-300">{GALLERY_ITEMS[lightboxIdx].caption}</div>
              </div>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={prev}
                  aria-label="Previous image"
                  className="p-2.5 rounded-full bg-white/15 hover:bg-white/25"
                >
                  <ChevronLeft className="w-5 h-5" />
                </button>
                <button
                  type="button"
                  onClick={next}
                  aria-label="Next image"
                  className="p-2.5 rounded-full bg-white/15 hover:bg-white/25"
                >
                  <ChevronRight className="w-5 h-5" />
                </button>
              </div>
            </div>
          </div>
        </div>
      )}
    </section>
  );
}
