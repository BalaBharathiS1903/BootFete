import { Link } from 'react-router-dom';

const VARIANTS = {
  primary:
    'bg-[#363D4E] text-white border border-transparent hover:bg-[#252B38] shadow-xs',
  subtle:
    'bg-[#DFE5EF] text-[#363D4E] border border-transparent hover:bg-[#D3DBE8]',
  secondary:
    'bg-white text-[#1E2432] border border-[#DCE3EE] hover:bg-[#F4F7FC] hover:border-[#CBD5E1]',
  danger:
    'bg-[#FEECEE] text-[#991B1B] border border-[#FECDD3] hover:bg-[#FDDCE0]',
  dangerSolid:
    'bg-[#991B1B] text-white border border-transparent hover:bg-[#7F1D1D]',
  success:
    'bg-[#E8F6EE] text-[#166534] border border-[#BBF7D0] hover:bg-[#D5EFE0]',
  ghost:
    'bg-transparent text-[#525E72] border border-transparent hover:bg-[#F4F7FC] hover:text-[#1E2432]',
};

const SIZES = {
  xs: 'px-3 py-1.5 text-[11px]',
  sm: 'px-3.5 py-2 text-xs',
  md: 'px-5 py-2.5 text-xs',
  lg: 'px-6 py-3 text-sm',
};

export default function Button({
  variant = 'primary',
  size = 'md',
  type = 'button',
  to = undefined,
  className = '',
  children,
  ...props
}) {
  const classes = `inline-flex items-center justify-center gap-1.5 rounded-full font-semibold transition duration-150 motion-safe:enabled:active:scale-[0.97] motion-reduce:transition-none focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-obsidian focus-visible:ring-offset-2 disabled:opacity-50 disabled:cursor-not-allowed ${VARIANTS[variant] || VARIANTS.primary} ${SIZES[size] || SIZES.md} ${className}`;
  if (to) return <Link data-variant={variant} to={to} className={classes} {...props}>{children}</Link>;
  return (
    <button
      type={type === "submit" || type === "reset" ? type : "button"}
      data-variant={variant}
      className={classes}
      {...props}
    >
      {children}
    </button>
  );
}
