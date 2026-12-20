import { AlertCircle, AlertTriangle, CheckCircle2, Info, X } from 'lucide-react';

const TONES = {
  success: {
    cls: 'bg-[#E8F6EE] border-[#BBF7D0] text-[#166534]',
    Icon: CheckCircle2,
  },
  error: {
    cls: 'bg-[#FEECEE] border-[#FECDD3] text-[#991B1B]',
    Icon: AlertCircle,
  },
  warning: {
    cls: 'bg-[#FEF5E6] border-[#FDE68A] text-[#92400E]',
    Icon: AlertTriangle,
  },
  info: {
    cls: 'bg-[#EBF1FA] border-[#D2DFF2] text-[#2E4A7D]',
    Icon: Info,
  },
};

export default function ToastBanner({ tone = 'info', message, onClose = undefined, className = '' }) {
  if (!message) return null;
  const { cls, Icon } = TONES[tone] || TONES.info;
  return (
    <div
      role={tone === 'error' ? 'alert' : 'status'}
      className={`feedback-banner p-3.5 rounded-[16px] border text-xs font-medium flex items-start justify-between gap-3 ${cls} ${className}`}
    >
      <div className="flex items-start gap-2.5">
        <Icon className="w-4 h-4 shrink-0 mt-0.5" />
        <span className="[overflow-wrap:anywhere]">{message}</span>
      </div>
      {onClose && (
        <button
          type="button"
          onClick={onClose}
          aria-label="Dismiss message"
          className="-m-2.5 p-3 rounded-full hover:bg-black/5 shrink-0"
        >
          <X className="w-3.5 h-3.5" />
        </button>
      )}
    </div>
  );
}
