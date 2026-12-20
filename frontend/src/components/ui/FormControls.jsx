const controlBase =
  'w-full px-3.5 py-2.5 rounded-[12px] border border-[#DCE3EE] bg-white text-[#1E2432] placeholder:text-[#5E6B80] transition focus:outline-none focus:border-[#363D4E] focus:ring-2 focus:ring-[#363D4E]/15';

export function Field({ id = undefined, label, required = undefined, hint = undefined, error = undefined, children, className = '' }) {
  return (
    <div className={className}>
      {label && (
        <label htmlFor={id} className="block text-xs font-semibold text-[#1E2432] mb-1.5">
          {label} {required && <span className="text-[#991B1B]">*</span>}
        </label>
      )}
      {children}
      {hint && !error && <p className="mt-1 text-[11px] text-[#5E6B80]">{hint}</p>}
      {error && <p id={id ? `${id}-error` : undefined} role="alert" className="mt-1 text-xs font-medium text-[#991B1B]">{error}</p>}
    </div>
  );
}

export function Input({ id = undefined, className = '', ...props }) {
  return <input id={id} className={`${controlBase} text-sm ${className}`} {...props} />;
}

export function Select({ id = undefined, className = '', children, ...props }) {
  return (
    <select id={id} className={`${controlBase} text-sm ${className}`} {...props}>
      {children}
    </select>
  );
}

export function Textarea({ id = undefined, className = '', rows = 3, ...props }) {
  return <textarea id={id} rows={rows} className={`${controlBase} text-xs ${className}`} {...props} />;
}

export function CheckboxField({ id = undefined, checked, onChange, label, className = '' }) {
  return (
    <label htmlFor={id} className={`inline-flex items-center gap-2 text-xs text-[#1E2432] cursor-pointer ${className}`}>
      <input
        id={id}
        type="checkbox"
        checked={checked}
        onChange={onChange}
        className="w-4 h-4 rounded border-[#CBD5E1] text-[#363D4E] focus:ring-[#363D4E]/30"
      />
      <span>{label}</span>
    </label>
  );
}
