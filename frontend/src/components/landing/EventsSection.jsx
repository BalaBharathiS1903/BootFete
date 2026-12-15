import { useEffect, useState } from 'react';
import { motion, useReducedMotion } from 'framer-motion';
import { ArrowUpRight, Mail, X, Clock, MapPin } from 'lucide-react';
import { Link } from 'react-router-dom';
import { api } from '../../api/client';
import { FadeUp } from '../common/MotionPrimitives';
import { EVENT_META, EVENT_SHOWCASE } from '../../data/eventConfig';

const FALLBACK_IMAGES = EVENT_SHOWCASE.map((e) => e.image);

export default function EventsSection() {
  const prefersReduced = useReducedMotion();
  const [events, setEvents] = useState(EVENT_SHOWCASE);
  const [activeEvent, setActiveEvent] = useState(null);

  useEffect(() => {
    api.get('/public/events')
      .then((res) => {
        if (Array.isArray(res.data) && res.data.length > 0) {
          const mapped = res.data.map((ev, idx) => ({
            id: ev.id,
            title: ev.title,
            category: ev.categoryColor ? ev.categoryColor.toUpperCase() : 'EVENT',
            coordinatorName: ev.coordinatorName || '',
            description: ev.description || '',
            image: FALLBACK_IMAGES[idx % FALLBACK_IMAGES.length],
            fee: Number(ev.fee),
            eventTime: ev.eventTime,
            venue: ev.venue
          }));
          setEvents(mapped);
        }
      })
      .catch(() => {});
  }, []);

  return (
    <section id="events" className="py-20 overflow-hidden">
      <div className="max-w-6xl mx-auto px-4 sm:px-6">
        <div className="flex flex-col md:flex-row md:items-end justify-between gap-6 mb-12">
          <FadeUp className="max-w-xl">
            <span className="inline-block px-3.5 py-1 rounded-full glass-card text-[11px] font-bold uppercase tracking-wider text-[#1E293B] mb-3">
              WHAT&apos;S HAPPENING
            </span>
            <h2 className="font-display font-extrabold text-3xl sm:text-4xl text-[#1E293B] tracking-tight">
              Explore Our Events.
            </h2>
            <p className="mt-3 text-[#64748B]">
              Discover exciting competitions, creative challenges and opportunities to showcase your talent.
            </p>
          </FadeUp>

          <motion.div
            animate={prefersReduced ? {} : { rotate: [-4, 4, -4], y: [0, -6, 0] }}
            transition={{ duration: 5, repeat: Infinity, ease: 'easeInOut' }}
            className="hidden md:flex w-24 h-24 rounded-3xl glass-card items-center justify-center shadow-soft shrink-0"
          >
            <Mail className="w-11 h-11 text-[#1E293B]" />
          </motion.div>
        </div>

        <div className="grid sm:grid-cols-2 lg:grid-cols-4 gap-6">
          {events.map((ev, idx) => (
            <motion.div
              key={ev.id}
              initial={prefersReduced ? false : { opacity: 0, y: 36 }}
              whileInView={{ opacity: 1, y: 0 }}
              whileHover={prefersReduced ? {} : { y: -6, scale: 1.01 }}
              viewport={{ once: true, amount: 0.15 }}
              transition={{ duration: 0.5, delay: (idx % 4) * 0.08 }}
              onClick={() => setActiveEvent(ev)}
              className={`glass-card group rounded-3xl p-4 shadow-soft flex flex-col justify-between cursor-pointer ${
                idx % 2 === 1 ? 'lg:mt-6' : ''
              }`}
            >
              <div>
                <div className="overflow-hidden rounded-2xl mb-4 bg-white/80">
                  <img
                    src={ev.image}
                    alt={ev.title}
                    loading="lazy"
                    className="w-full h-36 object-cover group-hover:scale-105 transition-transform duration-300"
                  />
                </div>

                <div className="flex items-center justify-between gap-2 mb-2">
                  <span className="text-[11px] font-bold bg-[#DCE8F7] px-2.5 py-1 rounded-full text-[#1E293B]">
                    {ev.category}
                  </span>
                  <span className="w-7 h-7 rounded-full bg-[#1E293B] text-white flex items-center justify-center group-hover:translate-x-0.5 group-hover:-translate-y-0.5 transition-transform">
                    <ArrowUpRight className="w-4 h-4" />
                  </span>
                </div>

                <h3 className="font-display font-bold text-lg text-[#1E293B]">{ev.title}</h3>
                {ev.coordinatorName && (
                  <div className="text-[11px] font-semibold text-[#64748B] mt-0.5">
                    In-Charge: {ev.coordinatorName}
                  </div>
                )}
                <p className="mt-1.5 text-xs sm:text-sm text-[#64748B] leading-relaxed">
                  {ev.description}
                </p>
              </div>

              <div className="mt-4 pt-3 border-t border-[#1E293B]/10 flex items-center justify-between text-xs font-bold text-[#1E293B]">
                <span>{ev.fee === 0 ? 'FREE' : `₹${ev.fee}`}</span>
                <span className="underline">View Details</span>
              </div>
            </motion.div>
          ))}
        </div>
      </div>

      {activeEvent && (
        <div
          onClick={() => setActiveEvent(null)}
          className="fixed inset-0 z-50 bg-[#1E293B]/50 backdrop-blur-sm flex items-center justify-center p-4"
        >
          <div
            onClick={(e) => e.stopPropagation()}
            className="bg-white/95 backdrop-blur-xl rounded-3xl max-w-lg w-full overflow-hidden shadow-soft border border-white"
          >
            <img src={activeEvent.image} alt={activeEvent.title} className="w-full h-52 object-cover" />
            <div className="p-6 space-y-4">
              <div className="flex items-start justify-between gap-4">
                <div>
                  <span className="inline-block px-3 py-1 rounded-full bg-[#DCE8F7] text-xs font-bold text-[#1E293B] mb-2">
                    {activeEvent.category}
                  </span>
                  <h3 className="font-display font-extrabold text-2xl text-[#1E293B]">{activeEvent.title}</h3>
                </div>
                <button
                  type="button"
                  onClick={() => setActiveEvent(null)}
                  aria-label="Close event modal"
                  className="p-2 rounded-full hover:bg-slate-100 text-[#1E293B]"
                >
                  <X className="w-5 h-5" />
                </button>
              </div>

              <p className="text-sm text-[#64748B] leading-relaxed">{activeEvent.description}</p>

              <div className="flex flex-wrap gap-3 text-xs font-semibold text-[#1E293B]">
                <span className="inline-flex items-center gap-1.5 bg-[#E6EEF6] px-3 py-1.5 rounded-full">
                  <Clock className="w-3.5 h-3.5" />
                  {activeEvent.eventTime}
                </span>
                <span className="inline-flex items-center gap-1.5 bg-[#E6EEF6] px-3 py-1.5 rounded-full">
                  <MapPin className="w-3.5 h-3.5" />
                  {activeEvent.venue || EVENT_META.venue}
                </span>
              </div>

              <div className="pt-2 flex items-center justify-between">
                <span className="font-display font-extrabold text-xl text-[#1E293B]">
                  {activeEvent.fee === 0 ? 'FREE' : `₹${activeEvent.fee}`}
                </span>
                <Link
                  to={`/register?event=${activeEvent.id}`}
                  onClick={() => setActiveEvent(null)}
                  className="bg-[#1E293B] text-white text-sm font-semibold px-6 py-3 rounded-full hover:bg-slate-800"
                >
                  Register Now
                </Link>
              </div>
            </div>
          </div>
        </div>
      )}
    </section>
  );
}
