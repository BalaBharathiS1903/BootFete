import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { AnimatePresence, motion, useReducedMotion } from 'framer-motion';
import { Menu, X } from 'lucide-react';
import { BootfeetLogo } from './MotionPrimitives';
import { EVENT_META } from '../../data/eventConfig';

const NAV_ITEMS = [
  { label: 'Home', href: '/#home' },
  { label: 'About', href: '/#about' },
  { label: 'Events', href: '/#events' },
  { label: 'Highlights', href: '/#highlights' }
];

export default function Navbar() {
  const prefersReduced = useReducedMotion();
  const [open, setOpen] = useState(false);
  const [scrolled, setScrolled] = useState(false);

  useEffect(() => {
    const onScroll = () => setScrolled(window.scrollY > 20);
    onScroll();
    window.addEventListener('scroll', onScroll, { passive: true });
    return () => window.removeEventListener('scroll', onScroll);
  }, []);

  return (
    <header
      className={`sticky top-0 z-40 transition-all duration-300 ${
        scrolled
          ? 'bg-white/75 backdrop-blur-xl border-b border-white/80 shadow-sm'
          : 'bg-transparent border-b border-transparent'
      }`}
    >
      <div className="max-w-6xl mx-auto px-4 sm:px-6 h-16 flex items-center justify-between">
        <Link to="/" className="flex items-center gap-2.5 font-display font-extrabold text-lg tracking-tight text-[#1E293B]">
          <BootfeetLogo className="w-8 h-8" />
          <span>{EVENT_META.name}</span>
        </Link>

        <nav className="hidden md:flex items-center gap-7 text-sm font-medium text-[#64748B]">
          {NAV_ITEMS.map((item) => (
            <a key={item.label} href={item.href} className="hover:text-[#1E293B] transition-colors">
              {item.label}
            </a>
          ))}
        </nav>

        <div className="hidden md:flex items-center gap-4">
          <Link to="/status" className="text-sm font-medium text-[#64748B] hover:text-[#1E293B] transition-colors">
            My Registrations
          </Link>
          <Link to="/login" className="text-sm font-medium text-[#64748B] hover:text-[#1E293B] transition-colors">
            Login
          </Link>
          <motion.div whileHover={prefersReduced ? {} : { y: -2 }}>
            <Link
              to="/register"
              className="inline-block border border-[#1E293B]/25 bg-white/80 text-[#1E293B] text-sm font-semibold px-5 py-2 rounded-full hover:bg-[#1E293B] hover:text-white transition-colors shadow-sm"
            >
              Register
            </Link>
          </motion.div>
        </div>

        <button
          type="button"
          onClick={() => setOpen((v) => !v)}
          aria-label="Toggle navigation menu"
          className="md:hidden p-2 rounded-xl glass-card text-[#1E293B]"
        >
          {open ? <X className="w-5 h-5" /> : <Menu className="w-5 h-5" />}
        </button>
      </div>

      <AnimatePresence>
        {open && (
          <motion.div
            initial={prefersReduced ? false : { opacity: 0, height: 0 }}
            animate={{ opacity: 1, height: 'auto' }}
            exit={prefersReduced ? {} : { opacity: 0, height: 0 }}
            transition={{ duration: 0.25 }}
            className="md:hidden overflow-hidden bg-white/90 backdrop-blur-xl border-b border-white px-4 py-4 space-y-2.5"
          >
            {NAV_ITEMS.map((item) => (
              <a
                key={item.label}
                href={item.href}
                onClick={() => setOpen(false)}
                className="block text-sm font-medium text-[#1E293B] py-1.5"
              >
                {item.label}
              </a>
            ))}
            <Link
              to="/status"
              onClick={() => setOpen(false)}
              className="block text-sm font-medium text-[#64748B] py-1.5"
            >
              My Registrations
            </Link>
            <Link
              to="/login"
              onClick={() => setOpen(false)}
              className="block text-sm font-medium text-[#64748B] py-1.5"
            >
              Login
            </Link>
            <Link
              to="/register"
              onClick={() => setOpen(false)}
              className="block text-center bg-[#1E293B] text-white text-sm font-semibold px-5 py-2.5 rounded-full"
            >
              Register
            </Link>
          </motion.div>
        )}
      </AnimatePresence>
    </header>
  );
}
