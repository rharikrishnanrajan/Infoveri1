import { zodResolver } from '@hookform/resolvers/zod';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { z } from 'zod';
import { casesApi } from '../../api/cases';
import { getErrorMessage } from '../../api/client';
import { documentsApi } from '../../api/documents';
import { useToast } from '../../app/ToastContext';
import { Button } from '../../components/Button';
import { Card } from '../../components/Card';
import { Checkbox } from '../../components/Checkbox';
import { FileDropzone } from '../../components/FileDropzone';
import { Input } from '../../components/Input';
import { PageHeader } from '../../components/PageHeader';
import { Select } from '../../components/Select';
import {
  ALLOWED_UPLOAD_EXTENSIONS,
  ALLOWED_UPLOAD_MIME_TYPES,
  CLASSIFICATION_LABELS,
  CLASSIFICATION_LEVELS,
  DOCUMENT_TYPES,
  DOCUMENT_TYPE_LABELS,
  MAX_UPLOAD_BYTES,
} from '../../lib/constants';
import { formatFileSize } from '../../lib/formatters';

const uploadSchema = z.object({
  caseId: z.string().min(1, 'Select a case'),
  docType: z.enum(DOCUMENT_TYPES),
  title: z.string().trim().min(1, 'Title is required').max(300),
  classification: z.enum(['PUBLIC', 'CONFIDENTIAL', 'SECRET']),
  tagsText: z.string().optional(),
});

export function validateUploadFile(file) {
  if (!file) return 'Select a file to upload';
  if (file.size > MAX_UPLOAD_BYTES) {
    return `File exceeds maximum size of ${formatFileSize(MAX_UPLOAD_BYTES)}`;
  }
  const lower = (file.name || '').toLowerCase();
  const hasAllowedExt = ALLOWED_UPLOAD_EXTENSIONS.some((ext) => lower.endsWith(ext));
  const hasAllowedMime = !file.type || ALLOWED_UPLOAD_MIME_TYPES.includes(file.type);
  if (!hasAllowedExt && !hasAllowedMime) {
    return 'Unsupported file type. Allowed: PDF, JPEG, PNG, TXT, DOC, DOCX';
  }
  return '';
}

export function UploadDocumentPage() {
  const navigate = useNavigate();
  const toast = useToast();
  const [searchParams] = useSearchParams();
  const initialCaseId = searchParams.get('caseId') || '';

  const [file, setFile] = useState(null);
  const [fileError, setFileError] = useState('');
  const [signWithKey, setSignWithKey] = useState(false);
  const [progress, setProgress] = useState(0);
  const [serverError, setServerError] = useState('');

  const { data: casesData } = useQuery({
    queryKey: ['cases', 'upload-picker'],
    queryFn: () => casesApi.list({ page: 0, size: 100 }),
  });

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(uploadSchema),
    defaultValues: {
      caseId: initialCaseId,
      docType: 'FIR',
      title: '',
      classification: 'CONFIDENTIAL',
      tagsText: '',
    },
  });

  const handleFileSelect = (selected) => {
    setFile(selected);
    setFileError(selected ? validateUploadFile(selected) : '');
  };

  const onSubmit = async (values) => {
    const err = validateUploadFile(file);
    if (err) {
      setFileError(err);
      return;
    }
    setServerError('');
    setProgress(0);
    const tags = (values.tagsText || '')
      .split(',')
      .map((t) => t.trim())
      .filter(Boolean);

    try {
      const created = await documentsApi.upload({
        metadata: {
          caseId: values.caseId,
          docType: values.docType,
          title: values.title,
          classification: values.classification,
          tags,
        },
        file,
        onUploadProgress: (evt) => {
          if (evt.total) {
            setProgress(Math.round((evt.loaded / evt.total) * 100));
          }
        },
      });
      toast.success('Document uploaded and SHA-256 hash recorded');
      if (signWithKey) {
        toast.info('Sign this version from the document page using your private key.');
      }
      navigate(`/documents/${created.id}`);
    } catch (e) {
      setServerError(getErrorMessage(e, 'Upload failed'));
    }
  };

  return (
    <div>
      <PageHeader
        title="Upload document"
        subtitle="The file is hashed and stored privately. An audit entry is recorded."
      />

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="lg:col-span-2">
          <Card>
            {serverError && (
              <div
                role="alert"
                className="mb-5 rounded-lg border border-danger/40 bg-danger-bg px-3.5 py-2.5 text-sm text-danger"
              >
                {serverError}
              </div>
            )}

            <form onSubmit={handleSubmit(onSubmit)} noValidate className="space-y-4">
              <FileDropzone
                file={file}
                onFileSelect={handleFileSelect}
                error={fileError}
                disabled={isSubmitting}
              />

              <Select
                label="Case"
                required
                error={errors.caseId?.message}
                {...register('caseId')}
              >
                <option value="">Select case…</option>
                {(casesData?.content || []).map((c) => (
                  <option key={c.id} value={c.id}>
                    {c.caseNumber} — {c.title}
                  </option>
                ))}
              </Select>

              <Select
                label="Document type"
                required
                error={errors.docType?.message}
                {...register('docType')}
              >
                {DOCUMENT_TYPES.map((t) => (
                  <option key={t} value={t}>
                    {DOCUMENT_TYPE_LABELS[t] || t}
                  </option>
                ))}
              </Select>

              <Input
                label="Title"
                placeholder="e.g. Witness statement W2"
                required
                error={errors.title?.message}
                {...register('title')}
              />

              <Select
                label="Classification"
                required
                error={errors.classification?.message}
                {...register('classification')}
              >
                {CLASSIFICATION_LEVELS.map((level) => (
                  <option key={level} value={level}>
                    {CLASSIFICATION_LABELS[level]}
                  </option>
                ))}
              </Select>

              <Input
                label="Tags"
                placeholder="comma separated"
                {...register('tagsText')}
              />

              {isSubmitting && progress > 0 && (
                <div role="status" className="space-y-1">
                  <div className="flex justify-between text-xs text-ink-muted">
                    <span>Uploading…</span>
                    <span>{progress}%</span>
                  </div>
                  <div className="h-1.5 overflow-hidden rounded-full bg-surface-input">
                    <div
                      className="h-full bg-cyan transition-all"
                      style={{ width: `${progress}%` }}
                    />
                  </div>
                </div>
              )}

              <div className="flex flex-wrap gap-3 pt-2">
                <Button type="submit" loading={isSubmitting}>
                  Upload
                </Button>
                <Link to="/cases">
                  <Button variant="secondary">Cancel</Button>
                </Link>
              </div>
            </form>
          </Card>
        </div>

        <Card title="What happens on upload" className="h-fit">
          <ol className="list-inside list-decimal space-y-2 text-sm text-ink-muted">
            <li>SHA-256 hash is calculated</li>
            <li>File is stored in a private bucket</li>
            <li>Version is recorded</li>
            <li>Audit entry is written</li>
          </ol>

          <div className="mt-5 border-t border-border pt-4">
            <Checkbox
              label="Sign this document with my digital key"
              checked={signWithKey}
              onChange={(e) => setSignWithKey(e.target.checked)}
            />
            {signWithKey && (
              <p className="mt-1 text-xs text-ink-subtle">
                {/* TODO: Wire Web Crypto PKCS#8 private key signing directly in upload flow */}
                After upload, sign the version SHA-256 on the document detail page; your private key
                never leaves the browser.
              </p>
            )}
          </div>
        </Card>
      </div>
    </div>
  );
}
