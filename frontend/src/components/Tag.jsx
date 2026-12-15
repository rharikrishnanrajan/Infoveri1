import { CLASSIFICATION_LABELS } from '../lib/constants';

const STYLES = {
  CONFIDENTIAL: {
    pill: 'bg-warning-bg text-warning',
    dot: 'bg-warning',
  },
  SECRET: {
    pill: 'bg-danger-bg text-danger',
    dot: 'bg-danger',
  },
  PUBLIC: {
    pill: 'bg-success-bg text-success',
    dot: 'bg-success',
  },
};

export function ClassificationTag({ level, className = '' }) {
  if (!level) return null;
  const style = STYLES[level] || STYLES.PUBLIC;
  const label = CLASSIFICATION_LABELS[level] || level;
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-medium ${style.pill} ${className}`}
    >
      <span className={`h-1.5 w-1.5 rounded-full ${style.dot}`} aria-hidden="true" />
      {label}
    </span>
  );
}
