import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CheckSquare } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { getErrorMessage } from '../../api/client';
import { collaborationApi } from '../../api/collaboration';
import { useToast } from '../../app/ToastContext';
import { Button } from '../../components/Button';
import { Card } from '../../components/Card';
import { ConfirmDialog } from '../../components/ConfirmDialog';
import { DataTable } from '../../components/DataTable';
import { EmptyState } from '../../components/EmptyState';
import { PageHeader } from '../../components/PageHeader';
import { Pagination } from '../../components/Pagination';
import { TableSkeleton } from '../../components/Skeleton';
import { Tabs } from '../../components/Tabs';
import { Textarea } from '../../components/Textarea';
import { usePermissions } from '../../hooks/usePermissions';
import { formatDate } from '../../lib/formatters';

export function ApprovalsPage() {
  const toast = useToast();
  const queryClient = useQueryClient();
  const { canApproveOrReject } = usePermissions();

  const [tab, setTab] = useState('PENDING');
  const [page, setPage] = useState(0);
  const [comment, setComment] = useState('');
  const [rejectTarget, setRejectTarget] = useState(null);

  const { data, isLoading, isError, error } = useQuery({
    queryKey: ['approvals', 'pending', page],
    queryFn: () => collaborationApi.pendingApprovals({ page, size: 20 }),
  });

  const approveMutation = useMutation({
    mutationFn: (approvalId) => collaborationApi.approve(approvalId, comment),
    onSuccess: () => {
      setComment('');
      queryClient.invalidateQueries({ queryKey: ['approvals'] });
      toast.success('Document approved');
    },
    onError: (err) => toast.error(getErrorMessage(err, 'Approval failed')),
  });

  const rejectMutation = useMutation({
    mutationFn: (approvalId) => collaborationApi.reject(approvalId, comment.trim()),
    onSuccess: () => {
      setComment('');
      setRejectTarget(null);
      queryClient.invalidateQueries({ queryKey: ['approvals'] });
      toast.success('Document rejected');
    },
    onError: (err) => toast.error(getErrorMessage(err, 'Rejection failed')),
  });

  const rows = (data?.content || []).filter((item) => item.status === tab);

  return (
    <div>
      <PageHeader title="Approvals" subtitle="Documents waiting for your review" />

      <Tabs
        className="mb-5"
        value={tab}
        onChange={setTab}
        tabs={[
          { value: 'PENDING', label: `Pending (${data?.totalElements || 0})` },
          { value: 'APPROVED', label: 'Approved' },
          { value: 'REJECTED', label: 'Rejected' },
        ]}
      />

      {isError && (
        <div
          role="alert"
          className="mb-5 rounded-xl border border-danger/40 bg-danger-bg p-4 text-sm text-danger"
        >
          {getErrorMessage(error, 'Failed to load approvals')}
        </div>
      )}

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="lg:col-span-2">
          {isLoading ? (
            <TableSkeleton rows={4} />
          ) : (
            <>
              <DataTable
                caption="Approvals"
                rows={rows}
                emptyState={
                  <EmptyState
                    icon={<CheckSquare className="h-10 w-10" />}
                    title="No approvals in this view"
                    description="Pending approval requests assigned to you will appear here."
                  />
                }
                columns={[
                  {
                    key: 'documentTitle',
                    label: 'Document',
                    render: (row) => (
                      <Link
                        to={`/documents/${row.documentId}`}
                        className="font-medium text-ink hover:text-cyan"
                      >
                        {row.documentTitle || row.documentId}
                      </Link>
                    ),
                  },
                  {
                    key: 'requestedByName',
                    label: 'Requested by',
                    render: (row) => (
                      <span className="text-ink-muted">{row.requestedByName || '—'}</span>
                    ),
                  },
                  {
                    key: 'requestedAt',
                    label: 'Date',
                    render: (row) => formatDate(row.requestedAt),
                  },
                  {
                    key: 'action',
                    label: 'Action',
                    render: (row) =>
                      tab === 'PENDING' && canApproveOrReject ? (
                        <div className="flex flex-wrap gap-2">
                          <Button
                            size="sm"
                            loading={approveMutation.isPending}
                            onClick={() => approveMutation.mutate(row.id)}
                          >
                            Approve
                          </Button>
                          <Button
                            variant="secondary"
                            size="sm"
                            onClick={() => {
                              if (!comment.trim()) {
                                toast.error('Enter a review comment before rejecting');
                                return;
                              }
                              setRejectTarget(row);
                            }}
                          >
                            Reject
                          </Button>
                        </div>
                      ) : (
                        <span className="text-xs text-ink-muted">{row.status}</span>
                      ),
                  },
                ]}
              />
              <Pagination
                page={data?.page || 0}
                totalPages={data?.totalPages || 0}
                totalElements={data?.totalElements || 0}
                onPageChange={setPage}
              />
            </>
          )}
        </div>

        <Card title="Review comment" className="h-fit">
          <Textarea
            label="Comment (required when rejecting)"
            rows={4}
            value={comment}
            onChange={(e) => setComment(e.target.value)}
            placeholder="Add notes for the requester…"
          />
        </Card>
      </div>

      <ConfirmDialog
        open={Boolean(rejectTarget)}
        onClose={() => setRejectTarget(null)}
        onConfirm={() => rejectTarget && rejectMutation.mutate(rejectTarget.id)}
        title="Reject document?"
        message={`Reject "${rejectTarget?.documentTitle || 'this document'}" with your review comment?`}
        confirmLabel="Reject"
        destructive
        loading={rejectMutation.isPending}
      />
    </div>
  );
}
