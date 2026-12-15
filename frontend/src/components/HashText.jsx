import { Check, Copy } from 'lucide-react';
import { useState } from 'react';
import { shortenHash } from '../lib/formatters';

export function HashText({ hash, head = 4, tail = 4, className = '' }) {
  const [copied, setCopied] = useState(false);

  if (!hash) {
    return <span className="font-mono text-xs text-ink-subtle">—</span>;
  }

  const handleCopy = async () => {
    try {
      await navigator.clipboard.writeText(hash);
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch {
      // Ignore clipboard failures
    }
  };

  return (
    <span className={`inline-flex items-center gap-1.5 font-mono text-xs text-ink ${className}`}>
      <span title={hash}>{shortenHash(hash, head, tail)}</span>
      <button
        type="button"
        onClick={handleCopy}
        aria-label={copied ? 'Hash copied' : 'Copy full hash'}
        title={copied ? 'Copied!' : 'Copy full hash'}
        className="rounded p-1 text-ink-muted hover:bg-white/10 hover:text-cyan"
      >
        {copied ? (
          <Check className="h-3.5 w-3.5 text-success" aria-hidden="true" />
        ) : (
          <Copy className="h-3.5 w-3.5" aria-hidden="true" />
        )}
      </button>
    </span>
  );
}
