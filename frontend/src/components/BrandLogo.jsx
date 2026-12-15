import { Shield } from 'lucide-react';

export function BrandLogo({ size = 'md' }) {
  const boxSize = size === 'lg' ? 'h-9 w-9' : 'h-8 w-8';
  const textSize = size === 'lg' ? 'text-xl' : 'text-lg';
  return (
    <div className="inline-flex items-center gap-2.5">
      <span
        className={`inline-flex ${boxSize} items-center justify-center rounded-lg bg-gradient-to-br from-violet-end to-cyan text-canvas shadow-md`}
        aria-hidden="true"
      >
        <Shield className="h-4.5 w-4.5 stroke-[2.4]" />
      </span>
      <span className={`${textSize} font-bold tracking-tight text-ink`}>Infoveri</span>
    </div>
  );
}
