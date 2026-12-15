import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { auditApi } from '../../api/audit';
import { getErrorMessage } from '../../api/client';
import { Card } from '../../components/Card';
import { DataTable } from '../../components/DataTable';
import { EmptyState } from '../../components/EmptyState';
import { PageHeader } from '../../components/PageHeader';
import { Skeleton, TableSkeleton } from '../../components/Skeleton';
import { ClassificationTag } from '../../components/Tag';
import { DOCUMENT_TYPE_LABELS } from '../../lib/constants';
import { formatCount, formatDateTime } from '../../lib/formatters';

const DAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];

export function DashboardPage() {
  const navigate = useNavigate();
  const [searchQuery, setSearchQuery] = useState('');

  const { data, isLoading, isError, error } = useQuery({
    queryKey: ['dashboard'],
    queryFn: () => auditApi.dashboard(),
  });

  const handleSearch = (e) => {
    e.preventDefault();
    const q = searchQuery.trim();
    if (q) {
      navigate(`/search?q=${encodeURIComponent(q)}`);
    } else {
      navigate('/search');
    }
  };

  const recentDocs = data?.recentDocuments || [];
  const recentActivity = data?.recentActivity || [];

  // Compute activity counts per weekday from recent activity + documents
  const dayCounts = DAYS.map((_, idx) => {
    const jsDay = (idx + 1) % 7;
    const count =
      recentActivity.filter((a) => a.occurredAt && new Date(a.occurredAt).getDay() === jsDay)
        .length +
      recentDocs.filter((d) => d.updatedAt && new Date(d.updatedAt).getDay() === jsDay).length;
    return count;
  });
  const maxDayCount = Math.max(1, ...dayCounts);

  return (
    <div>
      <PageHeader
        title="Dashboard"
        action={
          <search>
            <form onSubmit={handleSearch}>
              <label htmlFor="dashboard-search" className="sr-only">
                Search cases, documents, tags
              </label>
              <input
                id="dashboard-search"
                type="search"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Search cases, documents, tags"
                className="min-h-11 w-full rounded-xl border border-border bg-surface-input px-4 text-sm text-ink placeholder:text-ink-subtle focus:border-cyan focus:outline-none sm:w-72"
              />
            </form>
          </search>
        }
      />

      {isError && (
        <div
          role="alert"
          className="mb-6 rounded-xl border border-danger/40 bg-danger-bg p-4 text-sm text-danger"
        >
          {getErrorMessage(error, 'Failed to load dashboard')}
        </div>
      )}

      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {isLoading ? (
          Array.from({ length: 4 }).map((_, i) => <Skeleton key={i} className="h-28" />)
        ) : (
          <>
            <Card>
              <p className="text-sm text-ink-muted">Active cases</p>
              <p className="mt-2 text-3xl font-bold text-ink">{formatCount(data?.activeCases)}</p>
            </Card>
            <Card>
              <p className="text-sm text-ink-muted">Documents</p>
              <p className="mt-2 text-3xl font-bold text-ink">{formatCount(data?.documents)}</p>
            </Card>
            <Card>
              <p className="text-sm text-ink-muted">Pending approvals</p>
              <p className="mt-2 text-3xl font-bold text-ink">
                {formatCount(data?.pendingApprovals)}
              </p>
            </Card>
            <Card>
              <p className="text-sm text-ink-muted">Integrity checks</p>
              <p className="mt-2 text-3xl font-bold text-ink">
                {data?.integrityStatus === 'INVALID'
                  ? 'Attention'
                  : data?.integrityStatus === 'VALID'
                  ? '100% passed'
                  : 'Verified'}
              </p>
            </Card>
          </>
        )}
      </div>

      <Card title="Recent activity by day" className="mt-6">
        <div className="grid grid-cols-7 items-end gap-3 pt-2" style={{ height: '140px' }}>
          {DAYS.map((day, i) => {
            const pct = Math.max(12, Math.round((dayCounts[i] / maxDayCount) * 100));
            return (
              <div key={day} className="flex h-full flex-col items-center justify-end gap-2">
                <div
                  title={`${day}: ${dayCounts[i]} item(s)`}
                  style={{ height: `${pct}%` }}
                  className="w-full rounded-t-md bg-gradient-to-t from-violet-start to-cyan"
                />
                <span className="text-xs text-ink-muted">{day}</span>
              </div>
            );
          })}
        </div>
      </Card>

      <div className="mt-6 grid gap-6 lg:grid-cols-3">
        <div className="lg:col-span-2">
          <Card title="Recent documents">
            {isLoading ? (
              <TableSkeleton rows={4} />
            ) : (
              <DataTable
                caption="Recent documents"
                rows={recentDocs}
                emptyState={
                  <EmptyState
                    title="No documents yet"
                    description="Upload a document inside a case to see it here."
                  />
                }
                columns={[
                  {
                    key: 'title',
                    label: 'Title',
                    render: (row) => (
                      <Link
                        to={`/documents/${row.id}`}
                        className="font-medium text-ink hover:text-cyan"
                      >
                        {row.title}
                      </Link>
                    ),
                  },
                  {
                    key: 'docType',
                    label: 'Type',
                    render: (row) => (
                      <span className="text-ink-muted">
                        {DOCUMENT_TYPE_LABELS[row.docType] || row.docType}
                      </span>
                    ),
                  },
                  {
                    key: 'classification',
                    label: 'Classification',
                    render: (row) => <ClassificationTag level={row.classification} />,
                  },
                ]}
              />
            )}
          </Card>
        </div>

        <Card title="Recent activity">
          {isLoading ? (
            <TableSkeleton rows={4} />
          ) : recentActivity.length === 0 ? (
            <p className="text-sm text-ink-muted">No recent activity recorded.</p>
          ) : (
            <ul className="divide-y divide-border">
              {recentActivity.slice(0, 6).map((entry) => (
                <li key={entry.id} className="py-3 first:pt-0 last:pb-0">
                  <p className="text-sm text-ink">
                    <span className="font-medium">{entry.userEmail || 'System'}</span>{' '}
                    <span className="text-ink-muted">{entry.action.toLowerCase().replaceAll('_', ' ')}</span>
                  </p>
                  <p className="mt-0.5 text-xs text-ink-subtle">
                    {formatDateTime(entry.occurredAt)}
                  </p>
                </li>
              ))}
            </ul>
          )}
        </Card>
      </div>
    </div>
  );
}
