import { useMutation, useQuery } from '@tanstack/react-query';
import { ShieldAlert, ShieldCheck } from 'lucide-react';
import { useSearchParams } from 'react-router-dom';
import { auditApi } from '../../api/audit';
import { getErrorMessage } from '../../api/client';
import { useToast } from '../../app/ToastContext';
import { Button } from '../../components/Button';
import { DataTable } from '../../components/DataTable';
import { EmptyState } from '../../components/EmptyState';
import { HashText } from '../../components/HashText';
import { PageHeader } from '../../components/PageHeader';
import { Pagination } from '../../components/Pagination';
import { TableSkeleton } from '../../components/Skeleton';
import { useDebounce } from '../../hooks/useDebounce';
import { formatDateTime } from '../../lib/formatters';

export function AuditLogPage() {
  const toast = useToast();
  const [searchParams, setSearchParams] = useSearchParams();

  const user = searchParams.get('user') || '';
  const action = searchParams.get('action') || '';
  const caseId = searchParams.get('caseId') || '';
  const from = searchParams.get('from') || '';
  const page = Number(searchParams.get('page') || 0);

  const debouncedUser = useDebounce(user, 300);
  const debouncedAction = useDebounce(action, 300);

  const verifyQuery = useQuery({
    queryKey: ['audit', 'verify'],
    queryFn: () => auditApi.verifyAuditChain(),
  });

  const reverifyMutation = useMutation({
    mutationFn: () => auditApi.verifyAuditChain(),
    onSuccess: (res) => {
      if (res.isValid) {
        toast.success('Audit chain verified: no tampering detected');
      } else {
        toast.error(`Audit chain broken at entry #${res.firstBrokenId}`);
      }
    },
    onError: (err) => toast.error(getErrorMessage(err, 'Verification failed')),
  });

  const auditQuery = useQuery({
    queryKey: ['audit', 'list', { debouncedUser, debouncedAction, caseId, from, page }],
    queryFn: () =>
      auditApi.listAudit({
        user: debouncedUser || undefined,
        action: debouncedAction || undefined,
        caseId: caseId || undefined,
        from: from || undefined,
        page,
        size: 20,
      }),
  });

  const updateParam = (key, value) => {
    const next = new URLSearchParams(searchParams);
    if (value) next.set(key, value);
    else next.delete(key);
    if (key !== 'page') next.delete('page');
    setSearchParams(next, { replace: true });
  };

  const chainResult = reverifyMutation.data || verifyQuery.data;
  const isValid = chainResult?.isValid !== false;

  return (
    <div>
      <PageHeader
        title="Audit log"
        subtitle="Append-only. Each entry stores the hash of the one before it."
      />

      <div
        role="status"
        className={`mb-5 flex flex-wrap items-center justify-between gap-4 rounded-xl border px-5 py-4 ${
          isValid ? 'border-cyan/30 bg-cyan/5' : 'border-danger/40 bg-danger-bg'
        }`}
      >
        <div className="flex items-center gap-3">
          {isValid ? (
            <ShieldCheck className="h-5 w-5 text-cyan shrink-0" aria-hidden="true" />
          ) : (
            <ShieldAlert className="h-5 w-5 text-danger shrink-0" aria-hidden="true" />
          )}
          <p className={`text-sm font-semibold ${isValid ? 'text-cyan' : 'text-danger'}`}>
            {verifyQuery.isLoading
              ? 'Verifying audit chain…'
              : isValid
              ? 'Audit chain verified: no tampering detected'
              : `Audit chain integrity issue detected (first broken ID: ${chainResult?.firstBrokenId})`}
          </p>
        </div>
        <Button
          size="sm"
          loading={reverifyMutation.isPending}
          onClick={() => reverifyMutation.mutate()}
        >
          Re-verify now
        </Button>
      </div>

      <div className="mb-5 grid gap-3 sm:grid-cols-4">
        <input
          type="search"
          aria-label="Filter by user"
          value={user}
          onChange={(e) => updateParam('user', e.target.value)}
          placeholder="User email or ID"
          className="min-h-11 rounded-lg border border-border bg-surface-input px-3.5 text-sm text-ink placeholder:text-ink-subtle focus:border-cyan focus:outline-none"
        />
        <input
          type="search"
          aria-label="Filter by action"
          value={action}
          onChange={(e) => updateParam('action', e.target.value)}
          placeholder="Action"
          className="min-h-11 rounded-lg border border-border bg-surface-input px-3.5 text-sm text-ink placeholder:text-ink-subtle focus:border-cyan focus:outline-none"
        />
        <input
          type="search"
          aria-label="Filter by case ID"
          value={caseId}
          onChange={(e) => updateParam('caseId', e.target.value)}
          placeholder="Case UUID"
          className="min-h-11 rounded-lg border border-border bg-surface-input px-3.5 text-sm text-ink placeholder:text-ink-subtle focus:border-cyan focus:outline-none"
        />
        <input
          type="date"
          aria-label="From date"
          value={from}
          onChange={(e) => updateParam('from', e.target.value)}
          className="min-h-11 rounded-lg border border-border bg-surface-input px-3.5 text-sm text-ink focus:border-cyan focus:outline-none"
        />
      </div>

      {auditQuery.isError && (
        <div
          role="alert"
          className="mb-5 rounded-xl border border-danger/40 bg-danger-bg p-4 text-sm text-danger"
        >
          {getErrorMessage(auditQuery.error, 'Failed to load audit log')}
        </div>
      )}

      {auditQuery.isLoading ? (
        <TableSkeleton rows={6} />
      ) : (
        <>
          <DataTable
            caption="Audit log"
            rows={auditQuery.data?.content || []}
            emptyState={
              <EmptyState
                title="No audit entries"
                description="No entries match your current filter."
              />
            }
            columns={[
              {
                key: 'occurredAt',
                label: 'Time',
                render: (row) => (
                  <span className="text-ink-muted">{formatDateTime(row.occurredAt)}</span>
                ),
              },
              {
                key: 'userEmail',
                label: 'User',
                render: (row) => row.userEmail || 'System',
              },
              {
                key: 'action',
                label: 'Action',
                render: (row) => row.action,
              },
              {
                key: 'entityType',
                label: 'Entity',
                render: (row) => `${row.entityType || '—'}`,
              },
              {
                key: 'rowHash',
                label: 'Entry hash',
                render: (row) => <HashText hash={row.rowHash} head={4} tail={0} />,
              },
            ]}
          />
          <Pagination
            page={auditQuery.data?.page || 0}
            totalPages={auditQuery.data?.totalPages || 0}
            totalElements={auditQuery.data?.totalElements || 0}
            onPageChange={(p) => updateParam('page', String(p))}
          />
        </>
      )}
    </div>
  );
}
