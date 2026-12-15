import { useQuery } from '@tanstack/react-query';
import { FolderOpen, Plus } from 'lucide-react';
import { Link, useSearchParams } from 'react-router-dom';
import { casesApi } from '../../api/cases';
import { getErrorMessage } from '../../api/client';
import { Button } from '../../components/Button';
import { DataTable } from '../../components/DataTable';
import { EmptyState } from '../../components/EmptyState';
import { PageHeader } from '../../components/PageHeader';
import { Pagination } from '../../components/Pagination';
import { Select } from '../../components/Select';
import { TableSkeleton } from '../../components/Skeleton';
import { ClassificationTag } from '../../components/Tag';
import { useDebounce } from '../../hooks/useDebounce';
import { usePermissions } from '../../hooks/usePermissions';
import { CASE_STATUSES, CASE_STATUS_LABELS } from '../../lib/constants';

export function CasesListPage() {
  const { canCreateCase } = usePermissions();
  const [searchParams, setSearchParams] = useSearchParams();

  const q = searchParams.get('q') || '';
  const status = searchParams.get('status') || '';
  const page = Number(searchParams.get('page') || 0);
  const debouncedQ = useDebounce(q, 300);

  const { data, isLoading, isError, error } = useQuery({
    queryKey: ['cases', { q: debouncedQ, status, page }],
    queryFn: () => casesApi.list({ q: debouncedQ, status, page, size: 20 }),
  });

  const updateParam = (key, value) => {
    const next = new URLSearchParams(searchParams);
    if (value) next.set(key, value);
    else next.delete(key);
    if (key !== 'page') next.delete('page');
    setSearchParams(next, { replace: true });
  };

  return (
    <div>
      <PageHeader
        title="Cases"
        action={
          canCreateCase && (
            <Link to="/cases/new">
              <Button>
                <Plus className="h-4 w-4" aria-hidden="true" />
                New case
              </Button>
            </Link>
          )
        }
      />

      <div className="mb-5 grid gap-3 sm:grid-cols-3">
        <div className="sm:col-span-2">
          <label htmlFor="cases-filter-q" className="sr-only">
            Filter by case number, title or officer
          </label>
          <input
            id="cases-filter-q"
            type="search"
            value={q}
            onChange={(e) => updateParam('q', e.target.value)}
            placeholder="Filter by case number, title or officer"
            className="min-h-11 w-full rounded-xl border border-border bg-surface-input px-4 text-sm text-ink placeholder:text-ink-subtle focus:border-cyan focus:outline-none"
          />
        </div>
        <Select
          aria-label="Status"
          value={status}
          onChange={(e) => updateParam('status', e.target.value)}
        >
          <option value="">All statuses</option>
          {CASE_STATUSES.map((s) => (
            <option key={s} value={s}>
              {CASE_STATUS_LABELS[s]}
            </option>
          ))}
        </Select>
      </div>

      {isError && (
        <div
          role="alert"
          className="mb-5 rounded-xl border border-danger/40 bg-danger-bg p-4 text-sm text-danger"
        >
          {getErrorMessage(error, 'Failed to load cases')}
        </div>
      )}

      {isLoading ? (
        <TableSkeleton rows={5} />
      ) : (
        <>
          <DataTable
            caption="Cases"
            rows={data?.content || []}
            emptyState={
              <EmptyState
                icon={<FolderOpen className="h-10 w-10" />}
                title="No cases found"
                description="No cases match your current filter or access scope."
                action={
                  canCreateCase && (
                    <Link to="/cases/new">
                      <Button>Create case</Button>
                    </Link>
                  )
                }
              />
            }
            columns={[
              {
                key: 'caseNumber',
                label: 'Case No.',
                render: (row) => (
                  <Link
                    to={`/cases/${row.id}`}
                    className="font-semibold text-cyan hover:underline"
                  >
                    {row.caseNumber}
                  </Link>
                ),
              },
              { key: 'title', label: 'Title' },
              {
                key: 'leadOfficerName',
                label: 'Officer',
                render: (row) => (
                  <span className="text-ink-muted">{row.leadOfficerName || '—'}</span>
                ),
              },
              {
                key: 'status',
                label: 'Status',
                render: (row) => CASE_STATUS_LABELS[row.status] || row.status,
              },
              {
                key: 'classification',
                label: 'Classification',
                render: (row) => <ClassificationTag level={row.classification} />,
              },
            ]}
          />
          <Pagination
            page={data?.page || 0}
            totalPages={data?.totalPages || 0}
            totalElements={data?.totalElements || 0}
            onPageChange={(nextPage) => updateParam('page', String(nextPage))}
          />
        </>
      )}
    </div>
  );
}
