import { motion, useReducedMotion } from 'framer-motion';

export function SurfaceCard({ children, className = '', ...props }) {
  return (
    <div
      className={`bg-white rounded-[22px] border border-[#E2E8F0] shadow-soft ${className}`}
      {...props}
    >
      {children}
    </div>
  );
}

export function WellColumn({
  icon: Icon,
  title,
  count = undefined,
  action = undefined,
  children,
  className = '',
}) {
  return (
    <section
      className={`bg-[#F4F7FC] border border-[#E2E8F0]/90 rounded-[22px] p-4 flex flex-col gap-3 ${className}`}
    >
      <div className="flex items-center justify-between gap-2 px-1">
        <div className="flex items-center gap-2.5">
          {Icon && (
            <span className="w-8 h-8 rounded-full bg-white border border-[#E2E8F0] shadow-xs flex items-center justify-center text-[#363D4E] shrink-0">
              <Icon className="w-4 h-4" />
            </span>
          )}
          <h3 className="font-display font-bold text-sm text-[#1E2432]">{title}</h3>
        </div>
        {count !== undefined && count !== null && (
          <span className="text-xs font-bold text-[#1E2432] tabular-nums">{count}</span>
        )}
      </div>
      {action}
      <div className="space-y-3">{children}</div>
    </section>
  );
}

const SPINE_COLORS = {
  obsidian: 'bg-[#363D4E]',
  info: 'bg-[#2E4A7D]',
  success: 'bg-[#166534]',
  warning: 'bg-[#B45309]',
  danger: 'bg-[#991B1B]',
};

export function BoardCard({
  accent = 'obsidian',
  interactive = false,
  className = '',
  children,
  onClick = undefined,
}) {
  const prefersReduced = useReducedMotion();
  const baseClass = `bg-white rounded-[16px] border border-[#E2E8F0] p-4 shadow-soft relative ${
    interactive ? 'cursor-pointer transition-shadow hover:shadow-lift hover:border-[#CBD5E1]' : ''
  } ${className}`;

  const content = (
    <div className="flex gap-3">
      <div
        aria-hidden="true"
        className={`w-1 shrink-0 rounded-full ${SPINE_COLORS[accent] || SPINE_COLORS.obsidian}`}
      />
      <div className="flex-1 min-w-0">{children}</div>
    </div>
  );

  if (interactive) {
    return (
      <motion.div
        whileHover={prefersReduced ? {} : { y: -3 }}
        transition={{ duration: 0.18 }}
        onClick={onClick}
        className={baseClass}
      >
        {content}
      </motion.div>
    );
  }

  return (
    <div onClick={onClick} className={baseClass}>
      {content}
    </div>
  );
}
