import { AlertCircle, CheckCircle2, Info, X } from 'lucide-react';

const VARIANT_STYLES = {
  success: 'border-success/40 bg-surface-elevated text-ink',
  error: 'border-danger/40 bg-surface-elevated text-ink',
  info: 'border-cyan/40 bg-surface-elevated text-ink',
};

const VARIANT_ICONS = {
  success: <CheckCircle2 className="h-5 w-5 text-success shrink-0" aria-hidden="true" />,
  error: <AlertCircle className="h-5 w-5 text-danger shrink-0" aria-hidden="true" />,
  info: <Info className="h-5 w-5 text-cyan shrink-0" aria-hidden="true" />,
};

export function ToastContainer({ toasts, onDismiss }) {
  if (!toasts.length) return null;
  return (
    <div
      aria-live="polite"
      className="fixed bottom-20 right-4 z-50 flex w-full max-w-sm flex-col gap-2 md:bottom-5 md:right-5"
    >
      {toasts.map((toast) => (
        <div
          key={toast.id}
          role="status"
          className={`flex items-start gap-3 rounded-xl border p-4 shadow-xl ${
            VARIANT_STYLES[toast.variant] || VARIANT_STYLES.info
          }`}
        >
          {VARIANT_ICONS[toast.variant] || VARIANT_ICONS.info}
          <div className="min-w-0 flex-1">
            {toast.title && <p className="text-sm font-semibold text-ink">{toast.title}</p>}
            {toast.message && <p className="mt-0.5 text-sm text-ink-muted">{toast.message}</p>}
          </div>
          <button
            type="button"
            onClick={() => onDismiss(toast.id)}
            aria-label="Dismiss notification"
            className="rounded-lg p-1 text-ink-muted hover:bg-white/5 hover:text-ink"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      ))}
    </div>
  );
}
