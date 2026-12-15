import { ChevronDown } from 'lucide-react';
import { forwardRef, useId } from 'react';

export const Select = forwardRef(function Select(
  { label, error, hint, id, className = '', containerClassName = '', children, ...rest },
  ref
) {
  const generatedId = useId();
  const selectId = id || generatedId;
  const errorId = `${selectId}-error`;

  return (
    <div className={`flex flex-col gap-1.5 ${containerClassName}`}>
      {label && (
        <label htmlFor={selectId} className="text-sm font-medium text-ink">
          {label}
          {rest.required && (
            <span className="ml-1 text-danger" aria-hidden="true">
              *
            </span>
          )}
        </label>
      )}
      <div className="relative">
        <select
          ref={ref}
          id={selectId}
          aria-invalid={error ? 'true' : undefined}
          aria-describedby={error ? errorId : undefined}
          className={`min-h-11 w-full appearance-none rounded-lg border bg-surface-input py-2.5 pl-3.5 pr-9 text-sm text-ink transition focus:border-cyan focus:outline-none disabled:cursor-not-allowed disabled:opacity-60 ${
            error ? 'border-danger' : 'border-border'
          } ${className}`}
          {...rest}
        >
          {children}
        </select>
        <ChevronDown
          className="pointer-events-none absolute right-3 top-1/2 h-4 w-4 -translate-y-1/2 text-ink-muted"
          aria-hidden="true"
        />
      </div>
      {hint && !error && <p className="text-xs text-ink-muted">{hint}</p>}
      {error && (
        <p id={errorId} role="alert" className="text-xs text-danger">
          {error}
        </p>
      )}
    </div>
  );
});
