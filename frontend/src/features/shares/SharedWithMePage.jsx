import { useQuery } from '@tanstack/react-query';
import { Share2 } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { getErrorMessage } from '../../api/client';
import { collaborationApi } from '../../api/collaboration';
import { DataTable } from '../../components/DataTable';
import { EmptyState } from '../../components/EmptyState';
import { PageHeader } from '../../components/PageHeader';
import { Pagination } from '../../components/Pagination';
import { TableSkeleton } from '../../components/Skeleton';
import { StatusPill } from '../../components/StatusPill';
import { ACCESS_LEVEL_LABELS } from '../../lib/constants';
import { formatRelativeExpiry, isExpiringSoon } from '../../lib/formatters';

export function SharedWithMePage() {
  const [page, setPage] = useState(0);

  const { data, isLoading, isError, error } = useQuery({
    queryKey: ['shares', 'with-me', page],
    queryFn: () => collaborationApi.sharedWithMe({ page, size: 20 }),
  });

  return (
    <div>
      <PageHeader
        title="Shared with me"
        subtitle="Documents other people have given you access to"
      />

      {isError && (
        <div
          role="alert"
          className="mb-5 rounded-xl border border-danger/40 bg-danger-bg p-4 text-sm text-danger"
        >
          {getErrorMessage(error, 'Failed to load shared documents')}
        </div>
      )}

      {isLoading ? (
        <TableSkeleton rows={4} />
      ) : (
        <>
          <DataTable
            caption="Shared documents"
            rows={data?.content || []}
            rowKey={(r) => r.shareId}
            emptyState={
              <EmptyState
                icon={<Share2 className="h-10 w-10" />}
                title="No shared documents"
                description="Documents shared directly with you will appear here."
              />
            }
            columns={[
              {
                key: 'document',
                label: 'Document',
                render: (row) => (
                  <Link
                    to={`/documents/${row.document?.id}`}
                    className="font-medium text-ink hover:text-cyan"
                  >
                    {row.document?.title || 'Document'}
                  </Link>
                ),
              },
              {
                key: 'sharedByName',
                label: 'Shared by',
                render: (row) => (
                  <span className="text-ink-muted">{row.sharedByName || '—'}</span>
                ),
              },
              {
                key: 'access',
                label: 'Access',
                render: (row) => ACCESS_LEVEL_LABELS[row.access] || row.access,
              },
              {
                key: 'expiresAt',
                label: 'Expires',
                render: (row) => formatRelativeExpiry(row.expiresAt),
              },
              {
                key: 'status',
                label: 'Status',
                render: (row) => {
                  const soon = isExpiringSoon(row.expiresAt);
                  return (
                    <StatusPill
                      status={soon ? 'EXPIRING_SOON' : 'ACTIVE'}
                      label={soon ? 'Expiring soon' : 'Active'}
                    />
                  );
                },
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
  );
}
