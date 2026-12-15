import { forwardRef, useId } from 'react';

export const Textarea = forwardRef(function Textarea(
  { label, error, hint, id, rows = 4, className = '', containerClassName = '', ...rest },
  ref
) {
  const generatedId = useId();
  const textareaId = id || generatedId;
  const errorId = `${textareaId}-error`;

  return (
    <div className={`flex flex-col gap-1.5 ${containerClassName}`}>
      {label && (
        <label htmlFor={textareaId} className="text-sm font-medium text-ink">
          {label}
          {rest.required && (
            <span className="ml-1 text-danger" aria-hidden="true">
              *
            </span>
          )}
        </label>
      )}
      <textarea
        ref={ref}
        id={textareaId}
        rows={rows}
        aria-invalid={error ? 'true' : undefined}
        aria-describedby={error ? errorId : undefined}
        className={`w-full rounded-lg border bg-surface-input px-3.5 py-2.5 text-sm text-ink placeholder:text-ink-subtle transition focus:border-cyan focus:outline-none disabled:cursor-not-allowed disabled:opacity-60 ${
          error ? 'border-danger' : 'border-border'
        } ${className}`}
        {...rest}
      />
      {hint && !error && <p className="text-xs text-ink-muted">{hint}</p>}
      {error && (
        <p id={errorId} role="alert" className="text-xs text-danger">
          {error}
        </p>
      )}
    </div>
  );
});
