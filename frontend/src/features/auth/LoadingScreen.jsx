import { Check, FileText, Shield } from 'lucide-react';

export function LoadingScreen() {
  return (
    <div
      role="status"
      aria-live="polite"
      className="bg-ambient-glow flex min-h-screen flex-col items-center justify-between bg-canvas px-6 py-10 text-center"
    >
      <div aria-hidden="true" />

      <div className="flex flex-col items-center">
        <div className="relative mb-6 flex h-24 w-24 items-center justify-center rounded-3xl border border-cyan/30 bg-surface-elevated shadow-[0_0_40px_rgba(0,229,255,0.18)]">
          <Shield className="h-14 w-14 text-cyan/80" strokeWidth={1.6} />
          <FileText className="absolute h-6 w-6 text-ink" strokeWidth={2} />
          <Check className="absolute bottom-5 right-5 h-5 w-5 rounded-full bg-success p-0.5 text-canvas" strokeWidth={3} />
        </div>

        <h1 className="text-3xl font-bold tracking-tight text-ink">
          Info<span className="text-cyan">veri</span>
        </h1>
        <p className="mt-2 text-xs font-semibold uppercase tracking-[0.22em] text-ink-muted">
          Secure Document Management
        </p>

        <div className="mt-8 h-1.5 w-64 overflow-hidden rounded-full bg-surface-elevated">
          <div className="h-full w-1/3 animate-pulse rounded-full bg-gradient-to-r from-violet-end to-cyan" />
        </div>
        <p className="mt-3 text-sm text-ink-muted">Verifying secure connection...</p>
      </div>

      <p className="text-xs text-ink-subtle">
        Encrypted storage · SHA-256 verified · Every action audited
      </p>
    </div>
  );
}
