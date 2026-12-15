import { useEffect, useState } from 'react';
import { motion, useReducedMotion, useScroll, useTransform } from 'framer-motion';
import { ArrowRight, Calendar, MapPin } from 'lucide-react';
import { Link } from 'react-router-dom';
import { EVENT_META } from '../../data/eventConfig';

const PHOTO_CARDS = [
  {
    title: 'Code Sprint',
    tag: 'Technical',
    img: 'https://images.unsplash.com/photo-1504384308090-c894fdcc538d?auto=format&fit=crop&w=500&q=80',
    pos: 'top-5 left-4 sm:left-6',
    delay: 0.2
  },
  {
    title: 'Project Expo',
    tag: 'Showcase',
    img: 'https://images.unsplash.com/photo-1531482615713-2afd69097998?auto=format&fit=crop&w=500&q=80',
    pos: 'top-24 right-4 sm:right-6',
    delay: 0.35
  },
  {
    title: 'Cultural Fest',
    tag: 'Stage',
    img: 'https://images.unsplash.com/photo-1492684223066-81342ee5ff30?auto=format&fit=crop&w=500&q=80',
    pos: 'bottom-6 left-6 sm:left-10',
    delay: 0.5
  }
];

export default function HeroSection() {
  const prefersReduced = useReducedMotion();
  const [isMobile, setIsMobile] = useState(false);

  useEffect(() => {
    const check = () => setIsMobile(window.innerWidth < 768);
    check();
    window.addEventListener('resize', check);
    return () => window.removeEventListener('resize', check);
  }, []);

  const { scrollY } = useScroll();
  const cardsY = useTransform(scrollY, [0, 500], [0, prefersReduced ? 0 : isMobile ? -10 : -40]);
  const shapesY = useTransform(scrollY, [0, 500], [0, prefersReduced ? 0 : isMobile ? 6 : 24]);

  return (
    <section id="home" className="relative overflow-hidden pt-10 pb-20 sm:pt-16 sm:pb-28">
      <div className="max-w-6xl mx-auto px-4 sm:px-6 grid lg:grid-cols-2 gap-12 items-center">
        {/* Left column */}
        <div>
          <motion.span
            initial={prefersReduced ? false : { opacity: 0, scale: 0.92 }}
            animate={{ opacity: 1, scale: 1 }}
            transition={{ duration: 0.5 }}
            className="inline-block px-4 py-1.5 rounded-full glass-card text-[11px] font-bold tracking-wider uppercase text-[#1E293B] mb-5 shadow-sm"
          >
            THE BIGGEST EVENT OF THE YEAR
          </motion.span>

          <motion.h1
            initial={prefersReduced ? false : { opacity: 0, y: 40 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.7, ease: [0.22, 1, 0.36, 1] }}
            className="font-display font-extrabold text-4xl sm:text-5xl lg:text-6xl tracking-tight text-[#1E293B] leading-[1.06]"
          >
            {EVENT_META.name}: Where{' '}
            <span className="bg-white/80 border border-white px-2.5 py-0.5 rounded-2xl inline-block shadow-sm">Creativity</span>{' '}
            Meets{' '}
            <span className="bg-[#DCE8F7] text-[#1E293B] px-2.5 py-0.5 rounded-2xl inline-block">Innovation.</span>
          </motion.h1>

          <motion.p
            initial={prefersReduced ? false : { opacity: 0, y: 24 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.65, delay: 0.15 }}
            className="mt-5 text-base sm:text-lg text-[#64748B] max-w-xl leading-relaxed"
          >
            Experience an exciting celebration of innovation, creativity, technology and talent.
            Connect, compete and create unforgettable memories.
          </motion.p>

          <motion.div
            initial={prefersReduced ? false : { opacity: 0, y: 16 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.55, delay: 0.25 }}
            className="mt-6 flex flex-wrap gap-3 text-xs sm:text-sm font-medium text-[#1E293B]"
          >
            <span className="inline-flex items-center gap-1.5 glass-card px-4 py-2 rounded-full shadow-sm">
              <Calendar className="w-4 h-4 text-[#1E293B]" />
              {EVENT_META.date}
            </span>
            <span className="inline-flex items-center gap-1.5 glass-card px-4 py-2 rounded-full shadow-sm">
              <MapPin className="w-4 h-4 text-[#1E293B]" />
              {EVENT_META.venue}
            </span>
            <span className="inline-flex items-center bg-[#DCE8F7]/80 border border-white px-4 py-2 rounded-full font-semibold">
              {EVENT_META.department}
            </span>
          </motion.div>

          <motion.div
            initial={prefersReduced ? false : { opacity: 0, y: 16 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ duration: 0.55, delay: 0.35 }}
            className="mt-8 flex flex-wrap items-center gap-4"
          >
            <motion.div whileHover={prefersReduced ? {} : { y: -3, scale: 1.02 }}>
              <Link
                to="/register"
                className="inline-flex items-center gap-2 bg-[#1E293B] text-white font-semibold px-7 py-3.5 rounded-full hover:bg-slate-800 transition-colors shadow-soft"
              >
                Register Now
                <ArrowRight className="w-4 h-4" />
              </Link>
            </motion.div>
            <motion.div whileHover={prefersReduced ? {} : { y: -3, scale: 1.02 }}>
              <a
                href="#events"
                className="inline-flex items-center gap-2 glass-card text-[#1E293B] font-semibold px-6 py-3.5 rounded-full hover:bg-white transition-colors shadow-sm"
              >
                Explore Events
              </a>
            </motion.div>
          </motion.div>
        </div>

        {/* Right visual composition */}
        <div className="relative h-[420px] sm:h-[460px]">
          <motion.div style={{ y: shapesY }} className="absolute inset-0 pointer-events-none">
            <div className="absolute -top-6 right-6 w-44 h-44 rounded-full bg-white/60 blur-2xl" />
            <div className="absolute bottom-0 left-2 w-48 h-48 rounded-full bg-[#BFDBFE]/50 blur-2xl" />
          </motion.div>

          <motion.div
            style={{ y: cardsY }}
            className="relative h-full rounded-3xl glass-card p-4 shadow-soft overflow-hidden"
          >
            <img
              src="/images/bootfeet-hero.png"
              alt="BOOTFETE Tech Symposium Background"
              className="absolute inset-0 w-full h-full object-cover opacity-25 pointer-events-none"
            />
            <svg
              className="absolute inset-0 w-full h-full pointer-events-none"
              viewBox="0 0 400 400"
              fill="none"
              aria-hidden="true"
            >
              <path
                d="M30 90 C 145 15, 265 185, 360 100 C 310 265, 115 265, 65 350"
                stroke="#1E293B"
                strokeOpacity="0.16"
                strokeWidth="2.5"
                strokeDasharray="7 7"
              />
            </svg>

            <motion.div
              initial={prefersReduced ? false : { opacity: 0, scale: 0.85 }}
              animate={{ opacity: 1, scale: 1 }}
              transition={{ duration: 0.5, delay: 0.5 }}
              className="absolute bottom-6 right-5 glass-card px-4 py-2.5 rounded-2xl shadow-soft z-20"
            >
              <div className="text-[10px] font-bold uppercase text-[#64748B]">Symposium Date</div>
              <div className="font-display font-extrabold text-sm text-[#1E293B]">{EVENT_META.date}</div>
            </motion.div>

            {PHOTO_CARDS.map((card, idx) => (
              <motion.div
                key={card.title}
                initial={prefersReduced ? false : { opacity: 0, y: 36 }}
                animate={
                  prefersReduced
                    ? { opacity: 1 }
                    : { opacity: 1, y: [0, idx % 2 === 0 ? -7 : 7, 0] }
                }
                whileHover={prefersReduced ? {} : { y: -6, scale: 1.03 }}
                transition={{
                  opacity: { duration: 0.5, delay: card.delay },
                  y: {
                    duration: 4.2 + idx * 0.5,
                    repeat: Infinity,
                    ease: 'easeInOut',
                    delay: card.delay + 0.3
                  }
                }}
                className={`absolute ${card.pos} w-48 sm:w-56 h-36 sm:h-40 rounded-2xl border border-white/80 shadow-soft z-10 overflow-hidden group`}
              >
                <img
                  src={card.img}
                  alt={card.title}
                  loading="lazy"
                  className="absolute inset-0 w-full h-full object-cover group-hover:scale-105 transition-transform duration-300"
                />
                <div className="absolute inset-0 bg-gradient-to-t from-[#1E293B]/90 via-[#1E293B]/35 to-transparent" />
                <div className="relative h-full p-3.5 flex flex-col justify-between">
                  <div className="flex justify-end">
                    <span className="bg-white/90 text-[#1E293B] text-[10px] font-bold px-2.5 py-0.5 rounded-full shadow-sm">
                      {card.tag}
                    </span>
                  </div>
                  <div>
                    <div className="font-display font-bold text-sm sm:text-base text-white leading-tight">
                      {card.title}
                    </div>
                    <div className="text-[11px] text-[#DCE8F7] mt-0.5">{EVENT_META.date}</div>
                  </div>
                </div>
              </motion.div>
            ))}
          </motion.div>
        </div>
      </div>
    </section>
  );
}
