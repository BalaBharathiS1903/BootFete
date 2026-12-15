import { motion, useReducedMotion } from 'framer-motion';

export const fadeUpVariants = {
  hidden: { opacity: 0, y: 40 },
  visible: {
    opacity: 1,
    y: 0,
    transition: { duration: 0.7, ease: [0.22, 1, 0.36, 1] }
  }
};

export const staggerContainer = {
  hidden: {},
  visible: {
    transition: { staggerChildren: 0.15 }
  }
};

export function FadeUp({ children, delay = 0, className = '' }) {
  const prefersReduced = useReducedMotion();

  if (prefersReduced) {
    return <div className={className}>{children}</div>;
  }

  return (
    <motion.div
      initial={{ opacity: 0, y: 40 }}
      whileInView={{ opacity: 1, y: 0 }}
      viewport={{ once: true, amount: 0.2 }}
      transition={{ duration: 0.7, delay, ease: [0.22, 1, 0.36, 1] }}
      className={className}
    >
      {children}
    </motion.div>
  );
}

export function BootfeetLogo({ className = 'w-8 h-8' }) {
  return (
    <svg viewBox="0 0 40 40" fill="none" className={className} aria-hidden="true">
      <rect width="40" height="40" rx="12" fill="#1E293B" />
      <path
        d="M12 12H22C25.3137 12 28 14.2386 28 17C28 18.85 26.78 20.46 25 21.24C27.1 21.95 28.5 23.77 28.5 25.9C28.5 28.72 25.8137 31 22.5 31H12V12Z"
        fill="#DCE8F7"
      />
      <circle cx="29" cy="11" r="3.5" fill="#93C5FD" />
    </svg>
  );
}
