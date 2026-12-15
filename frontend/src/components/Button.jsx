import { Loader2 } from 'lucide-react';

const VARIANTS = {
  primary:
    'bg-cyan text-canvas font-semibold btn-cyan-glow hover:bg-cyan-hover disabled:opacity-50',
  secondary:
    'border border-border bg-surface-elevated text-ink font-medium hover:border-border-strong hover:bg-white/5 disabled:opacity-50',
  danger:
    'border border-danger/40 bg-danger-bg text-danger font-medium hover:bg-danger/25 disabled:opacity-50',
  ghost: 'text-ink-muted hover:bg-white/5 hover:text-ink disabled:opacity-50',
};

const SIZES = {
  sm: 'min-h-9 px-3 text-xs rounded-lg',
  md: 'min-h-11 px-4 text-sm rounded-lg',
  lg: 'min-h-12 px-5 text-sm rounded-xl',
};

export function Button({
  variant = 'primary',
  size = 'md',
  loading = false,
  disabled = false,
  type = 'button',
  className = '',
  children,
  ...rest
}) {
  return (
    <button
      type={type}
      disabled={disabled || loading}
      className={`inline-flex items-center justify-center gap-2 transition cursor-pointer disabled:cursor-not-allowed ${
        VARIANTS[variant] || VARIANTS.primary
      } ${SIZES[size] || SIZES.md} ${className}`}
      {...rest}
    >
      {loading && <Loader2 className="h-4 w-4 animate-spin" aria-hidden="true" />}
      {children}
    </button>
  );
}
