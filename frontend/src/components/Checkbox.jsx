import { forwardRef, useId } from 'react';

export const Checkbox = forwardRef(function Checkbox(
  { label, id, className = '', ...rest },
  ref
) {
  const generatedId = useId();
  const checkboxId = id || generatedId;

  return (
    <label
      htmlFor={checkboxId}
      className={`inline-flex min-h-11 cursor-pointer items-center gap-3 text-sm text-ink ${className}`}
    >
      <input
        ref={ref}
        type="checkbox"
        id={checkboxId}
        className="h-4 w-4 rounded border-border bg-surface-input accent-cyan"
        {...rest}
      />
      <span>{label}</span>
    </label>
  );
});
