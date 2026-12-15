import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Download, ShieldCheck, Trash2, Upload } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link, Navigate, useParams } from 'react-router-dom';
import { getErrorMessage } from '../../api/client';
import { collaborationApi } from '../../api/collaboration';
import { documentsApi } from '../../api/documents';
import { usersApi } from '../../api/users';
import { useToast } from '../../app/ToastContext';
import { Button } from '../../components/Button';
import { Card } from '../../components/Card';
import { ConfirmDialog } from '../../components/ConfirmDialog';
import { DataTable } from '../../components/DataTable';
import { HashText } from '../../components/HashText';
import { Select } from '../../components/Select';
import { TableSkeleton } from '../../components/Skeleton';
import { StatusPill } from '../../components/StatusPill';
import { ClassificationTag } from '../../components/Tag';
import { Textarea } from '../../components/Textarea';
import { APPROVAL_STATUS_LABELS } from '../../lib/constants';
import { formatDate, formatDateTime, formatFileSize } from '../../lib/formatters';

function expiryToIso(daysValue) {
  if (!daysValue || daysValue === 'never') return null;
  const days = Number(daysValue);
  return new Date(Date.now() + days * 24 * 60 * 60 * 1000).toISOString();
}

export function DocumentDetailsPage() {
  const { id } = useParams();
  const toast = useToast();
  const queryClient = useQueryClient();

  const [previewUrl, setPreviewUrl] = useState(null);
  const [previewMime, setPreviewMime] = useState('');
  const [shareUserId, setShareUserId] = useState('');
  const [shareAccess, setShareAccess] = useState('VIEW');
  const [shareExpiry, setShareExpiry] = useState('7');
  const [revokeTarget, setRevokeTarget] = useState(null);
  const [commentBody, setCommentBody] = useState('');
  const [verifyResult, setVerifyResult] = useState(null);

  const docQuery = useQuery({
    queryKey: ['document', id],
    queryFn: () => documentsApi.get(id),
    retry: (count, err) => err?.response?.status !== 403 && err?.response?.status !== 404 && count < 2,
  });

  const sharesQuery = useQuery({
    queryKey: ['document', id, 'shares'],
    queryFn: () => collaborationApi.listDocumentShares(id),
    enabled: Boolean(docQuery.data),
  });

  const commentsQuery = useQuery({
    queryKey: ['document', id, 'comments'],
    queryFn: () => documentsApi.listComments(id),
    enabled: Boolean(docQuery.data),
  });

  const usersQuery = useQuery({
    queryKey: ['users', 'lookup'],
    queryFn: () => usersApi.lookup(),
    enabled: Boolean(docQuery.data),
  });

  const doc = docQuery.data;
  const currentVersion = doc?.currentVersion;

  useEffect(() => {
    if (!currentVersion?.id) return undefined;
    const mime = currentVersion.mimeType || '';
    const isPreviewable = mime === 'application/pdf' || mime.startsWith('image/');
    if (!isPreviewable) {
      setPreviewUrl(null);
      setPreviewMime(mime);
      return undefined;
    }

    let objectUrl = null;
    let cancelled = false;
    documentsApi
      .downloadVersion(id, currentVersion.id)
      .then((res) => {
        if (cancelled) return;
        const blob = new Blob([res.data], { type: mime });
        objectUrl = URL.createObjectURL(blob);
        setPreviewUrl(objectUrl);
        setPreviewMime(mime);
      })
      .catch(() => {
        if (!cancelled) setPreviewUrl(null);
      });

    return () => {
      cancelled = true;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [id, currentVersion?.id, currentVersion?.mimeType]);

  const verifyMutation = useMutation({
    mutationFn: (versionId) => documentsApi.verifyVersion(id, versionId),
    onSuccess: (res) => {
      setVerifyResult(res);
      if (res.valid) {
        toast.success('SHA-256 hash matches stored file');
      } else {
        toast.error('Integrity check mismatch detected!');
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, 'Verification failed')),
  });

  const shareMutation = useMutation({
    mutationFn: () =>
      collaborationApi.createShare(id, {
        userId: shareUserId,
        access: shareAccess,
        expiresAt: expiryToIso(shareExpiry),
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['document', id, 'shares'] });
      setShareUserId('');
      toast.success('Document shared');
    },
    onError: (err) => toast.error(getErrorMessage(err, 'Failed to share document')),
  });

  const revokeMutation = useMutation({
    mutationFn: (shareId) => collaborationApi.revokeShare(id, shareId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['document', id, 'shares'] });
      setRevokeTarget(null);
      toast.success('Share revoked');
    },
    onError: (err) => toast.error(getErrorMessage(err, 'Failed to revoke share')),
  });

  const requestApprovalMutation = useMutation({
    mutationFn: () => collaborationApi.requestApproval(id, {}),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['document', id] });
      toast.success('Approval requested');
    },
    onError: (err) => toast.error(getErrorMessage(err, 'Failed to request approval')),
  });

  const uploadVersionMutation = useMutation({
    mutationFn: (file) => documentsApi.uploadVersion(id, file),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['document', id] });
      toast.success('New version uploaded');
    },
    onError: (err) => toast.error(getErrorMessage(err, 'Failed to upload version')),
  });

  const commentMutation = useMutation({
    mutationFn: () => documentsApi.addComment(id, commentBody),
    onSuccess: () => {
      setCommentBody('');
      queryClient.invalidateQueries({ queryKey: ['document', id, 'comments'] });
      toast.success('Comment posted');
    },
    onError: (err) => toast.error(getErrorMessage(err, 'Failed to post comment')),
  });

  const handleDownload = async (version) => {
    try {
      const res = await documentsApi.downloadVersion(id, version.id);
      const blob = new Blob([res.data], { type: version.mimeType || 'application/octet-stream' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = version.fileName || 'document';
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      toast.error(getErrorMessage(err, 'Download failed'));
    }
  };

  if (docQuery.isError && docQuery.error?.response?.status === 403) {
    return <Navigate to="/403" replace />;
  }
  if (docQuery.isError && docQuery.error?.response?.status === 404) {
    return <Navigate to="/404" replace />;
  }

  return (
    <div>
      {doc?.caseId && (
        <Link
          to={`/cases/${doc.caseId}`}
          className="mb-2 inline-flex items-center gap-1.5 text-sm font-medium text-cyan hover:underline"
        >
          <ArrowLeft className="h-4 w-4" aria-hidden="true" />
          Back to case
        </Link>
      )}

      {docQuery.isLoading ? (
        <TableSkeleton rows={6} />
      ) : (
        <>
          <div className="mb-6 flex flex-wrap items-center justify-between gap-4">
            <div className="flex flex-wrap items-center gap-3">
              <h1 className="text-2xl font-bold text-ink sm:text-[28px]">{doc?.title}</h1>
              <ClassificationTag level={doc?.classification} />
              {doc?.activeLegalHold && (
                <StatusPill status="REJECTED" label="On legal hold" />
              )}
            </div>

            <div className="flex flex-wrap items-center gap-2">
              {currentVersion && (
                <Button variant="secondary" size="sm" onClick={() => handleDownload(currentVersion)}>
                  <Download className="h-4 w-4" aria-hidden="true" />
                  Download
                </Button>
              )}
              <label className="inline-flex min-h-9 cursor-pointer items-center gap-2 rounded-lg border border-border bg-surface-elevated px-3 text-xs font-medium text-ink hover:border-border-strong">
                <Upload className="h-4 w-4" aria-hidden="true" />
                <span>Upload new version</span>
                <input
                  type="file"
                  className="sr-only"
                  onChange={(e) => {
                    const f = e.target.files?.[0];
                    if (f) uploadVersionMutation.mutate(f);
                    e.target.value = '';
                  }}
                />
              </label>
            </div>
          </div>

          <div className="grid gap-6 lg:grid-cols-3">
            <div className="space-y-6 lg:col-span-2">
              <Card>
                {previewUrl && previewMime === 'application/pdf' ? (
                  <iframe
                    src={previewUrl}
                    title={doc?.title || 'Document preview'}
                    className="h-96 w-full rounded-lg border border-border bg-canvas"
                  />
                ) : previewUrl && previewMime.startsWith('image/') ? (
                  <img
                    src={previewUrl}
                    alt={doc?.title || 'Document preview'}
                    className="mx-auto max-h-96 rounded-lg object-contain"
                  />
                ) : (
                  <div className="flex h-64 flex-col items-center justify-center text-center text-sm text-ink-muted">
                    <p>Document preview</p>
                    {currentVersion && (
                      <p className="mt-1 text-xs text-ink-subtle">
                        {currentVersion.fileName} · {formatFileSize(currentVersion.sizeBytes)}
                      </p>
                    )}
                  </div>
                )}
              </Card>

              <Card title="Version history">
                <DataTable
                  caption="Version history"
                  rows={doc?.versions || []}
                  columns={[
                    {
                      key: 'versionNo',
                      label: 'Ver.',
                      render: (v) => `v${v.versionNo}`,
                    },
                    {
                      key: 'uploadedByName',
                      label: 'Uploaded by',
                      render: (v) => v.uploadedByName || '—',
                    },
                    {
                      key: 'uploadedAt',
                      label: 'Date',
                      render: (v) => formatDate(v.uploadedAt),
                    },
                    {
                      key: 'sha256',
                      label: 'Hash',
                      render: (v) => <HashText hash={v.sha256} />,
                    },
                    {
                      key: 'actions',
                      label: 'Actions',
                      render: (v) => (
                        <button
                          type="button"
                          onClick={() => handleDownload(v)}
                          className="text-xs font-medium text-cyan hover:underline"
                        >
                          Download
                        </button>
                      ),
                    },
                  ]}
                />
              </Card>

              <Card title="Comments">
                <form
                  onSubmit={(e) => {
                    e.preventDefault();
                    if (commentBody.trim()) commentMutation.mutate();
                  }}
                  className="mb-4 space-y-3"
                >
                  <Textarea
                    label="Add a comment"
                    rows={2}
                    placeholder="Write a note on this document…"
                    value={commentBody}
                    onChange={(e) => setCommentBody(e.target.value)}
                  />
                  <Button
                    type="submit"
                    size="sm"
                    loading={commentMutation.isPending}
                    disabled={!commentBody.trim()}
                  >
                    Post comment
                  </Button>
                </form>

                <ul className="divide-y divide-border">
                  {(commentsQuery.data?.content || []).length === 0 ? (
                    <li className="py-2 text-sm text-ink-muted">No comments yet.</li>
                  ) : (
                    (commentsQuery.data?.content || []).map((c) => (
                      <li key={c.id} className="py-3 first:pt-0 last:pb-0">
                        <div className="flex items-center justify-between gap-2">
                          <span className="text-sm font-medium text-ink">
                            {c.userFullName || c.userEmail}
                          </span>
                          <span className="text-xs text-ink-subtle">
                            {formatDateTime(c.createdAt)}
                          </span>
                        </div>
                        <p className="mt-1 text-sm text-ink-muted">{c.body}</p>
                      </li>
                    ))
                  )}
                </ul>
              </Card>
            </div>

            <div className="space-y-6">
              <Card title="Integrity">
                <p className="text-sm text-cyan">
                  {verifyResult
                    ? verifyResult.valid
                      ? 'Hash verified'
                      : 'Hash mismatch!'
                    : 'Hash recorded'}
                  {currentVersion?.signedByName ? ` · Signed by ${currentVersion.signedByName}` : ''}
                </p>
                {currentVersion && (
                  <Button
                    className="mt-4 w-full"
                    loading={verifyMutation.isPending}
                    onClick={() => verifyMutation.mutate(currentVersion.id)}
                  >
                    <ShieldCheck className="h-4 w-4" aria-hidden="true" />
                    Verify again
                  </Button>
                )}
              </Card>

              <Card title="Share">
                <form
                  onSubmit={(e) => {
                    e.preventDefault();
                    if (shareUserId) shareMutation.mutate();
                  }}
                  className="space-y-3"
                >
                  <Select
                    label="With"
                    value={shareUserId}
                    onChange={(e) => setShareUserId(e.target.value)}
                  >
                    <option value="">Select user…</option>
                    {(usersQuery.data || []).map((u) => (
                      <option key={u.id} value={u.id}>
                        {u.fullName}
                      </option>
                    ))}
                  </Select>

                  <Select
                    label="Access"
                    value={shareAccess}
                    onChange={(e) => setShareAccess(e.target.value)}
                  >
                    <option value="VIEW">View</option>
                    <option value="COMMENT">Comment</option>
                  </Select>

                  <Select
                    label="Access expires"
                    value={shareExpiry}
                    onChange={(e) => setShareExpiry(e.target.value)}
                  >
                    <option value="7">After 7 days</option>
                    <option value="30">After 30 days</option>
                    <option value="never">Never</option>
                  </Select>

                  <Button
                    type="submit"
                    className="w-full"
                    disabled={!shareUserId}
                    loading={shareMutation.isPending}
                  >
                    Share
                  </Button>
                </form>

                {(sharesQuery.data || []).filter((s) => !s.revokedAt).length > 0 && (
                  <ul className="mt-4 divide-y divide-border border-t border-border pt-3">
                    {(sharesQuery.data || [])
                      .filter((s) => !s.revokedAt)
                      .map((s) => (
                        <li
                          key={s.id}
                          className="flex items-center justify-between gap-2 py-2 text-xs"
                        >
                          <span className="truncate text-ink">
                            {s.sharedWithName || s.sharedWithEmail} ({s.access})
                          </span>
                          <button
                            type="button"
                            aria-label="Revoke share"
                            onClick={() => setRevokeTarget(s)}
                            className="rounded p-1 text-ink-muted hover:bg-danger-bg hover:text-danger"
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                          </button>
                        </li>
                      ))}
                  </ul>
                )}
              </Card>

              <Card title="Approval">
                <p className="text-sm text-ink-muted">
                  Status: {APPROVAL_STATUS_LABELS[doc?.approvalStatus] || doc?.approvalStatus}
                </p>
                {doc?.approvalStatus !== 'PENDING' && (
                  <Button
                    className="mt-4 w-full"
                    loading={requestApprovalMutation.isPending}
                    onClick={() => requestApprovalMutation.mutate()}
                  >
                    Request approval
                  </Button>
                )}
              </Card>
            </div>
          </div>
        </>
      )}

      <ConfirmDialog
        open={Boolean(revokeTarget)}
        onClose={() => setRevokeTarget(null)}
        onConfirm={() => revokeTarget && revokeMutation.mutate(revokeTarget.id)}
        title="Revoke share?"
        message="This user will immediately lose shared access to this document."
        confirmLabel="Revoke share"
        destructive
        loading={revokeMutation.isPending}
      />
    </div>
  );
}
