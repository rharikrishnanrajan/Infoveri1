import { FileText, Upload, X } from 'lucide-react';
import { useRef, useState } from 'react';
import { ALLOWED_UPLOAD_EXTENSIONS, MAX_UPLOAD_BYTES } from '../lib/constants';
import { formatFileSize } from '../lib/formatters';
import { Button } from './Button';

export function FileDropzone({ file, onFileSelect, error, disabled = false }) {
  const inputRef = useRef(null);
  const [dragging, setDragging] = useState(false);

  const handleFiles = (files) => {
    const selected = files?.[0];
    if (selected) onFileSelect(selected);
  };

  return (
    <div className="flex flex-col gap-1.5">
      <div
        onDragOver={(e) => {
          e.preventDefault();
          if (!disabled) setDragging(true);
        }}
        onDragLeave={() => setDragging(false)}
        onDrop={(e) => {
          e.preventDefault();
          setDragging(false);
          if (!disabled) handleFiles(e.dataTransfer.files);
        }}
        className={`flex flex-col items-center justify-center rounded-xl border-2 border-dashed px-6 py-8 text-center transition ${
          dragging
            ? 'border-cyan bg-cyan/5'
            : error
            ? 'border-danger bg-surface-input'
            : 'border-border-strong bg-surface-input'
        }`}
      >
        <input
          ref={inputRef}
          type="file"
          accept={ALLOWED_UPLOAD_EXTENSIONS.join(',')}
          onChange={(e) => handleFiles(e.target.files)}
          disabled={disabled}
          className="sr-only"
          aria-label="Choose document file"
        />

        {file ? (
          <div className="flex w-full max-w-md items-center justify-between gap-3 rounded-lg border border-border bg-surface p-3 text-left">
            <div className="flex min-w-0 items-center gap-3">
              <FileText className="h-5 w-5 shrink-0 text-cyan" aria-hidden="true" />
              <div className="min-w-0">
                <p className="truncate text-sm font-medium text-ink">{file.name}</p>
                <p className="text-xs text-ink-muted">{formatFileSize(file.size)}</p>
              </div>
            </div>
            <button
              type="button"
              onClick={() => {
                onFileSelect(null);
                if (inputRef.current) inputRef.current.value = '';
              }}
              aria-label="Remove selected file"
              className="rounded-lg p-1.5 text-ink-muted hover:bg-white/10 hover:text-ink"
            >
              <X className="h-4 w-4" />
            </button>
          </div>
        ) : (
          <>
            <Upload className="mb-3 h-7 w-7 text-ink-muted" aria-hidden="true" />
            <p className="text-sm text-ink-muted">Drag a PDF, image or Word file here</p>
            <p className="mt-1 text-xs text-ink-subtle">
              PDF, JPEG, PNG, TXT, DOC, DOCX · Max {formatFileSize(MAX_UPLOAD_BYTES)}
            </p>
            <Button
              type="button"
              className="mt-4"
              disabled={disabled}
              onClick={() => inputRef.current?.click()}
            >
              Choose file
            </Button>
          </>
        )}
      </div>
      {error && (
        <p role="alert" className="text-xs text-danger">
          {error}
        </p>
      )}
    </div>
  );
}
