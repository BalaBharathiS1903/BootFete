const STATUS_STYLES = {
  PENDING: 'bg-[#FEF5E6] text-[#92400E] border-[#FDE68A]',
  CONFIRMED: 'bg-[#E8F6EE] text-[#166534] border-[#BBF7D0]',
  REJECTED: 'bg-[#FEECEE] text-[#991B1B] border-[#FECDD3]',
  CANCELLED: 'bg-[#F4F7FC] text-[#525E72] border-[#DCE3EE]',
  OPEN: 'bg-[#FEECEE] text-[#991B1B] border-[#FECDD3]',
  RESOLVED: 'bg-[#E8F6EE] text-[#166534] border-[#BBF7D0]',
  DISMISSED: 'bg-[#F4F7FC] text-[#525E72] border-[#DCE3EE]',
  LIVE: 'bg-[#E8F6EE] text-[#166534] border-[#BBF7D0]',
  PAUSED: 'bg-[#FEF5E6] text-[#92400E] border-[#FDE68A]',
  COMPLETED: 'bg-[#F4F7FC] text-[#525E72] border-[#DCE3EE]',
  DRAFT: 'bg-[#F4F7FC] text-[#525E72] border-[#DCE3EE]',
  SCHEDULED: 'bg-[#EBF1FA] text-[#2E4A7D] border-[#D2DFF2]',
  SUBMITTED_TO_ADMIN: 'bg-[#EBF1FA] text-[#2E4A7D] border-[#D2DFF2]',
  APPROVED: 'bg-[#E8F6EE] text-[#166534] border-[#BBF7D0]',
  CHANGES_REQUESTED: 'bg-[#FEF5E6] text-[#92400E] border-[#FDE68A]',
  DISQUALIFIED: 'bg-[#FEECEE] text-[#991B1B] border-[#FECDD3]',
  SUBMITTED: 'bg-[#E8F6EE] text-[#166534] border-[#BBF7D0]',
  AUTO_SUBMITTED: 'bg-[#FEF5E6] text-[#92400E] border-[#FDE68A]',
  IN_PROGRESS: 'bg-[#EBF1FA] text-[#2E4A7D] border-[#D2DFF2]',
  ACTIVE: 'bg-[#E8F6EE] text-[#166534] border-[#BBF7D0]',
  DISABLED: 'bg-[#FEECEE] text-[#991B1B] border-[#FECDD3]',
  CHECKED_IN: 'bg-[#E8F6EE] text-[#166534] border-[#BBF7D0]',
};

const LABELS = {
  PENDING: 'Pending Review',
  CONFIRMED: 'Confirmed',
  REJECTED: 'Rejected',
  CANCELLED: 'Cancelled',
  SUBMITTED_TO_ADMIN: 'Submitted to Admin',
  CHANGES_REQUESTED: 'Changes Requested',
  AUTO_SUBMITTED: 'Auto Submitted',
  IN_PROGRESS: 'In Progress',
  CHECKED_IN: 'Checked In',
};

export function StatusBadge({ status, className = '' }) {
  if (!status) return null;
  const key = String(status).toUpperCase();
  const style = STATUS_STYLES[key] || 'bg-[#F4F7FC] text-[#525E72] border-[#DCE3EE]';
  const label = LABELS[key] || key.replace(/_/g, ' ');
  return (
    <span
      className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-[11px] font-semibold border whitespace-nowrap ${style} ${className}`}
    >
      {label}
    </span>
  );
}

export function TagChip({ children, tone = 'neutral', className = '' }) {
  const tones = {
    neutral: 'bg-[#F4F7FC] text-[#525E72] border-[#E2E8F0]',
    obsidian: 'bg-[#363D4E] text-white border-[#363D4E]',
    info: 'bg-[#EBF1FA] text-[#2E4A7D] border-[#D2DFF2]',
    success: 'bg-[#E8F6EE] text-[#166534] border-[#BBF7D0]',
    warning: 'bg-[#FEF5E6] text-[#92400E] border-[#FDE68A]',
    danger: 'bg-[#FEECEE] text-[#991B1B] border-[#FECDD3]',
  };
  return (
    <span
      className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-md text-[11px] font-medium border whitespace-nowrap ${tones[tone] || tones.neutral} ${className}`}
    >
      {children}
    </span>
  );
}

export default StatusBadge;
