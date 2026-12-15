export function Tabs({ tabs, value, onChange, className = '' }) {
  return (
    <div role="tablist" className={`flex flex-wrap items-center gap-2 ${className}`}>
      {tabs.map((tab) => {
        const active = tab.value === value;
        return (
          <button
            key={tab.value}
            type="button"
            role="tab"
            aria-selected={active}
            onClick={() => onChange(tab.value)}
            className={`min-h-10 cursor-pointer rounded-lg px-4 py-2 text-sm font-medium transition ${
              active
                ? 'bg-cyan text-canvas font-semibold btn-cyan-glow'
                : 'border border-border bg-surface text-ink-muted hover:border-border-strong hover:text-ink'
            }`}
          >
            {tab.label}
          </button>
        );
      })}
    </div>
  );
}
