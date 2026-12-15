import { useQuery } from '@tanstack/react-query';
import { Search as SearchIcon } from 'lucide-react';
import { Fragment } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { auditApi } from '../../api/audit';
import { casesApi } from '../../api/cases';
import { getErrorMessage } from '../../api/client';
import { EmptyState } from '../../components/EmptyState';
import { PageHeader } from '../../components/PageHeader';
import { Pagination } from '../../components/Pagination';
import { Select } from '../../components/Select';
import { TableSkeleton } from '../../components/Skeleton';
import { ClassificationTag } from '../../components/Tag';
import { useDebounce } from '../../hooks/useDebounce';
import {
  CLASSIFICATION_LABELS,
  CLASSIFICATION_LEVELS,
  DOCUMENT_TYPES,
  DOCUMENT_TYPE_LABELS,
} from '../../lib/constants';

function SnippetText({ snippet }) {
  if (!snippet) return null;
  // Safely render only <b>...</b> tags produced by PostgreSQL ts_headline
  const parts = snippet.split(/(<b>.*?<\/b>)/gi);
  return (
    <p className="mt-2 text-sm text-ink-muted">
      {parts.map((part, idx) => {
        if (part.toLowerCase().startsWith('<b>') && part.toLowerCase().endsWith('</b>')) {
          return (
            <strong key={idx} className="font-semibold text-ink">
              {part.slice(3, -4)}
            </strong>
          );
        }
        return <Fragment key={idx}>{part}</Fragment>;
      })}
    </p>
  );
}

export function SearchPage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const q = searchParams.get('q') || '';
  const caseId = searchParams.get('caseId') || '';
  const type = searchParams.get('type') || '';
  const classification = searchParams.get('classification') || '';
  const from = searchParams.get('from') || '';
  const page = Number(searchParams.get('page') || 0);

  const debouncedQ = useDebounce(q, 300);

  const { data: casesData } = useQuery({
    queryKey: ['cases', 'search-filter'],
    queryFn: () => casesApi.list({ page: 0, size: 100 }),
  });

  const { data, isLoading, isError, error } = useQuery({
    queryKey: ['search', { q: debouncedQ, caseId, type, classification, from, page }],
    queryFn: () =>
      auditApi.search({
        q: debouncedQ,
        caseId: caseId || undefined,
        type: type || undefined,
        classification: classification || undefined,
        from: from || undefined,
        page,
        size: 20,
      }),
    enabled: debouncedQ.trim().length > 0,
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
        title="Search"
        subtitle="Full-text search across cases and documents you can access"
      />

      <search className="mb-6 space-y-3">
        <label htmlFor="fulltext-search" className="sr-only">
          Search query
        </label>
        <input
          id="fulltext-search"
          type="search"
          value={q}
          onChange={(e) => updateParam('q', e.target.value)}
          placeholder="Search document titles, extracted text, tags…"
          className="min-h-12 w-full rounded-xl border border-border bg-surface-input px-4 text-sm text-ink placeholder:text-ink-subtle focus:border-cyan focus:outline-none"
        />

        <div className="grid gap-3 sm:grid-cols-4">
          <Select
            aria-label="Case"
            value={caseId}
            onChange={(e) => updateParam('caseId', e.target.value)}
          >
            <option value="">Case: All</option>
            {(casesData?.content || []).map((c) => (
              <option key={c.id} value={c.id}>
                {c.caseNumber}
              </option>
            ))}
          </Select>

          <Select
            aria-label="Type"
            value={type}
            onChange={(e) => updateParam('type', e.target.value)}
          >
            <option value="">Type: All</option>
            {DOCUMENT_TYPES.map((t) => (
              <option key={t} value={t}>
                {DOCUMENT_TYPE_LABELS[t] || t}
              </option>
            ))}
          </Select>

          <Select
            aria-label="Classification"
            value={classification}
            onChange={(e) => updateParam('classification', e.target.value)}
          >
            <option value="">Classification: All</option>
            {CLASSIFICATION_LEVELS.map((l) => (
              <option key={l} value={l}>
                {CLASSIFICATION_LABELS[l]}
              </option>
            ))}
          </Select>

          <input
            type="date"
            aria-label="From date"
            value={from}
            onChange={(e) => updateParam('from', e.target.value)}
            className="min-h-11 w-full rounded-lg border border-border bg-surface-input px-3.5 text-sm text-ink focus:border-cyan focus:outline-none"
          />
        </div>
      </search>

      {isError && (
        <div
          role="alert"
          className="mb-5 rounded-xl border border-danger/40 bg-danger-bg p-4 text-sm text-danger"
        >
          {getErrorMessage(error, 'Search failed')}
        </div>
      )}

      {!debouncedQ.trim() ? (
        <EmptyState
          icon={<SearchIcon className="h-10 w-10" />}
          title="Enter a search term"
          description="Type keywords to search across document titles, content, and tags."
        />
      ) : isLoading ? (
        <TableSkeleton rows={4} />
      ) : (data?.content || []).length === 0 ? (
        <EmptyState
          title="No matching documents"
          description="Try broadening your keywords or clearing filters."
        />
      ) : (
        <>
          <p className="mb-3 text-sm text-ink-muted">
            {data?.totalElements || 0} result{data?.totalElements === 1 ? '' : 's'}
          </p>
          <div className="space-y-3">
            {data.content.map((hit) => (
              <article
                key={hit.documentId}
                className="rounded-xl border border-border bg-surface p-5"
              >
                <div className="flex flex-wrap items-center gap-3">
                  <Link
                    to={`/documents/${hit.documentId}`}
                    className="text-base font-semibold text-cyan hover:underline"
                  >
                    {hit.title}
                  </Link>
                  <ClassificationTag level={hit.classification} />
                </div>
                <p className="mt-1 text-xs text-ink-muted">
                  {DOCUMENT_TYPE_LABELS[hit.docType] || hit.docType} · Case {hit.caseNumber}
                </p>
                <SnippetText snippet={hit.snippet} />
              </article>
            ))}
          </div>
          <Pagination
            page={data?.page || 0}
            totalPages={data?.totalPages || 0}
            totalElements={data?.totalElements || 0}
            onPageChange={(p) => updateParam('page', String(p))}
          />
        </>
      )}
    </div>
  );
}
