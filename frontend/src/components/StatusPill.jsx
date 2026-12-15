const VARIANT_CLASSES = {
  success: 'bg-success-bg text-success',
  warning: 'bg-warning-bg text-warning',
  danger: 'bg-danger-bg text-danger',
  neutral: 'bg-white/5 text-ink-muted',
  cyan: 'bg-cyan/15 text-cyan',
};

const LABEL_TO_VARIANT = {
  VERIFIED: 'success',
  SIGNED: 'success',
  ACTIVE: 'success',
  APPROVED: 'success',
  VALID: 'success',
  PENDING: 'warning',
  PENDING_APPROVAL: 'warning',
  EXPIRING_SOON: 'warning',
  INVITED: 'warning',
  REJECTED: 'danger',
  DISABLED: 'danger',
  EXPIRED: 'danger',
  INVALID: 'danger',
};

export function StatusPill({ status, label, variant, className = '' }) {
  const key = (status || '').toUpperCase().replace(/\s+/g, '_');
  const resolvedVariant = variant || LABEL_TO_VARIANT[key] || 'neutral';
  const text = label || status || '—';
  return (
    <span
      className={`inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-medium ${
        VARIANT_CLASSES[resolvedVariant] || VARIANT_CLASSES.neutral
      } ${className}`}
    >
      {text}
    </span>
  );
}
