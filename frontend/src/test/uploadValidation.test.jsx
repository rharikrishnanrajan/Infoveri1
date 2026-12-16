import { describe, expect, it } from 'vitest';
import { validateUploadFile } from '../features/documents/UploadDocumentPage';
import { MAX_UPLOAD_BYTES } from '../lib/constants';

describe('Upload file validation', () => {
  it('accepts valid PDF within 50 MB', () => {
    const file = new File(['hello'], 'evidence.pdf', { type: 'application/pdf' });
    expect(validateUploadFile(file)).toBe('');
  });

  it('rejects unsupported file extensions and MIME types', () => {
    const file = new File(['MZ'], 'malware.exe', { type: 'application/x-msdownload' });
    expect(validateUploadFile(file)).toMatch(/unsupported file type/i);
  });

  it('rejects files larger than 50 MB', () => {
    const file = new File(['x'], 'huge.pdf', { type: 'application/pdf' });
    Object.defineProperty(file, 'size', { value: MAX_UPLOAD_BYTES + 1 });
    expect(validateUploadFile(file)).toMatch(/exceeds maximum size/i);
  });
});
