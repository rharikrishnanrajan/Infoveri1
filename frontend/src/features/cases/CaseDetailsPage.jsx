import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Trash2, Upload, UserPlus } from 'lucide-react';
import { useState } from 'react';
import { Link, Navigate, useParams } from 'react-router-dom';
import { casesApi } from '../../api/cases';
import { getErrorMessage } from '../../api/client';
import { usersApi } from '../../api/users';
import { useToast } from '../../app/ToastContext';
import { Button } from '../../components/Button';
import { Card } from '../../components/Card';
import { DataTable } from '../../components/DataTable';
import { EmptyState } from '../../components/EmptyState';
import { HashText } from '../../components/HashText';
import { Modal } from '../../components/Modal';
import { Pagination } from '../../components/Pagination';
import { Select } from '../../components/Select';
import { TableSkeleton } from '../../components/Skeleton';
import { StatusPill } from '../../components/StatusPill';
import { usePermissions } from '../../hooks/usePermissions';
import {
  ACCESS_LEVELS,
  ACCESS_LEVEL_LABELS,
  APPROVAL_STATUS_LABELS,
  CASE_STATUS_LABELS,
  CLASSIFICATION_LABELS,
  DOCUMENT_TYPE_LABELS,
} from '../../lib/constants';

export function CaseDetailsPage() {
  const { id } = useParams();
  const toast = useToast();
  const queryClient = useQueryClient();
  const { hasCaseAccess } = usePermissions();

  const [docPage, setDocPage] = useState(0);
  const [teamModalOpen, setTeamModalOpen] = useState(false);
  const [selectedUserId, setSelectedUserId] = useState('');
  const [selectedAccess, setSelectedAccess] = useState('VIEW');

  const caseQuery = useQuery({
    queryKey: ['case', id],
    queryFn: () => casesApi.get(id),
    retry: (count, err) => err?.response?.status !== 403 && err?.response?.status !== 404 && count < 2,
  });

  const docsQuery = useQuery({
    queryKey: ['case', id, 'documents', docPage],
    queryFn: () => casesApi.listDocuments(id, { page: docPage, size: 20 }),
    enabled: Boolean(caseQuery.data),
  });

  const membersQuery = useQuery({
    queryKey: ['case', id, 'members'],
    queryFn: () => casesApi.listMembers(id),
    enabled: Boolean(caseQuery.data),
  });

  const usersLookupQuery = useQuery({
    queryKey: ['users', 'lookup'],
    queryFn: () => usersApi.lookup(),
    enabled: teamModalOpen,
  });

  const upsertMemberMutation = useMutation({
    mutationFn: ({ userId, access }) => casesApi.upsertMember(id, userId, access),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['case', id, 'members'] });
      queryClient.invalidateQueries({ queryKey: ['case', id] });
      setTeamModalOpen(false);
      setSelectedUserId('');
      toast.success('Case team updated');
    },
    onError: (err) => toast.error(getErrorMessage(err, 'Failed to update team member')),
  });

  const removeMemberMutation = useMutation({
    mutationFn: (userId) => casesApi.removeMember(id, userId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['case', id, 'members'] });
      queryClient.invalidateQueries({ queryKey: ['case', id] });
      toast.success('Member removed');
    },
    onError: (err) => toast.error(getErrorMessage(err, 'Failed to remove member')),
  });

  if (caseQuery.isError && caseQuery.error?.response?.status === 403) {
    return <Navigate to="/403" replace />;
  }
  if (caseQuery.isError && caseQuery.error?.response?.status === 404) {
    return <Navigate to="/404" replace />;
  }

  const caseData = caseQuery.data;
  const canUpload = hasCaseAccess(caseData?.myAccess, 'UPLOAD');
  const canEdit = hasCaseAccess(caseData?.myAccess, 'EDIT');

  const handleExportCaseSummary = () => {
    if (!caseData) return;
    const payload = {
      case: caseData,
      members: membersQuery.data?.content || [],
      documents: docsQuery.data?.content || [],
      exportedAt: new Date().toISOString(),
    };
    const blob = new Blob([JSON.stringify(payload, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `case-${caseData.caseNumber.replaceAll(/[^A-Za-z0-9_-]/g, '_')}-summary.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div>
      <Link
        to="/cases"
        className="mb-2 inline-flex items-center gap-1.5 text-sm font-medium text-cyan hover:underline"
      >
        <ArrowLeft className="h-4 w-4" aria-hidden="true" />
        Back to cases
      </Link>

      {caseQuery.isLoading ? (
        <TableSkeleton rows={5} />
      ) : (
        <>
          <div className="mb-6">
            <h1 className="text-2xl font-bold text-ink sm:text-[28px]">
              Case {caseData?.caseNumber}
            </h1>
            <p className="mt-1 text-sm text-ink-muted">
              Investigating officer: {caseData?.leadOfficerName || '—'} · Status:{' '}
              {CASE_STATUS_LABELS[caseData?.status] || caseData?.status} · Classification:{' '}
              {CLASSIFICATION_LABELS[caseData?.classification] || caseData?.classification}
            </p>
          </div>

          <div className="grid gap-6 lg:grid-cols-3">
            <div className="lg:col-span-2">
              <Card
                title="Documents"
                action={
                  canUpload && (
                    <Link to={`/documents/upload?caseId=${id}`}>
                      <Button size="sm">
                        <Upload className="h-4 w-4" aria-hidden="true" />
                        Upload document
                      </Button>
                    </Link>
                  )
                }
              >
                {docsQuery.isLoading ? (
                  <TableSkeleton rows={4} />
                ) : (
                  <>
                    <DataTable
                      caption="Case documents"
                      rows={docsQuery.data?.content || []}
                      emptyState={
                        <EmptyState
                          title="No documents in this case"
                          description="Upload evidence or legal filings to start building the case record."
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
                          render: (row) => DOCUMENT_TYPE_LABELS[row.docType] || row.docType,
                        },
                        {
                          key: 'currentVersionNo',
                          label: 'Ver.',
                          render: (row) => `v${row.currentVersionNo || 1}`,
                        },
                        {
                          key: 'currentSha256',
                          label: 'SHA-256',
                          render: (row) => <HashText hash={row.currentSha256} />,
                        },
                        {
                          key: 'approvalStatus',
                          label: 'Status',
                          render: (row) => (
                            <StatusPill
                              status={
                                row.approvalStatus === 'NOT_REQUESTED'
                                  ? 'VERIFIED'
                                  : row.approvalStatus
                              }
                              label={
                                row.approvalStatus === 'NOT_REQUESTED'
                                  ? 'Verified'
                                  : APPROVAL_STATUS_LABELS[row.approvalStatus] || row.approvalStatus
                              }
                            />
                          ),
                        },
                      ]}
                    />
                    <Pagination
                      page={docsQuery.data?.page || 0}
                      totalPages={docsQuery.data?.totalPages || 0}
                      totalElements={docsQuery.data?.totalElements || 0}
                      onPageChange={setDocPage}
                    />
                  </>
                )}
              </Card>
            </div>

            <div className="space-y-6">
              <Card
                title="Case team"
                action={
                  canEdit && (
                    <Button
                      variant="secondary"
                      size="sm"
                      onClick={() => setTeamModalOpen(true)}
                    >
                      <UserPlus className="h-3.5 w-3.5" aria-hidden="true" />
                      Add
                    </Button>
                  )
                }
              >
                <ul className="divide-y divide-border">
                  {(membersQuery.data?.content || []).length === 0 ? (
                    <li className="py-2 text-sm text-ink-muted">No additional members yet.</li>
                  ) : (
                    (membersQuery.data?.content || []).map((m) => (
                      <li
                        key={m.userId}
                        className="flex items-center justify-between gap-2 py-2.5 first:pt-0 last:pb-0"
                      >
                        <div className="min-w-0">
                          <p className="truncate text-sm font-medium text-ink">
                            {m.userFullName || m.userEmail}
                          </p>
                          <p className="text-xs text-ink-muted">
                            {ACCESS_LEVEL_LABELS[m.access] || m.access}
                          </p>
                        </div>
                        {canEdit && (
                          <button
                            type="button"
                            aria-label={`Remove ${m.userFullName || m.userEmail}`}
                            onClick={() => removeMemberMutation.mutate(m.userId)}
                            className="rounded-lg p-1.5 text-ink-muted hover:bg-danger-bg hover:text-danger"
                          >
                            <Trash2 className="h-4 w-4" />
                          </button>
                        )}
                      </li>
                    ))
                  )}
                </ul>
              </Card>

              <Card title="Chain of custody">
                <p className="text-sm leading-relaxed text-ink-muted">
                  Every view, download and signature on this case is recorded and can be exported.
                </p>
                <Button className="mt-4 w-full" onClick={handleExportCaseSummary}>
                  Export report
                </Button>
              </Card>
            </div>
          </div>
        </>
      )}

      <Modal open={teamModalOpen} onClose={() => setTeamModalOpen(false)} title="Manage case team">
        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (!selectedUserId) return;
            upsertMemberMutation.mutate({ userId: selectedUserId, access: selectedAccess });
          }}
          className="space-y-4"
        >
          <Select
            label="User"
            required
            value={selectedUserId}
            onChange={(e) => setSelectedUserId(e.target.value)}
          >
            <option value="">Select user…</option>
            {(usersLookupQuery.data || []).map((u) => (
              <option key={u.id} value={u.id}>
                {u.fullName}
              </option>
            ))}
          </Select>

          <Select
            label="Access level"
            value={selectedAccess}
            onChange={(e) => setSelectedAccess(e.target.value)}
          >
            {ACCESS_LEVELS.map((lvl) => (
              <option key={lvl} value={lvl}>
                {ACCESS_LEVEL_LABELS[lvl]}
              </option>
            ))}
          </Select>

          <div className="flex justify-end gap-3 pt-2">
            <Button variant="secondary" onClick={() => setTeamModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={upsertMemberMutation.isPending}>
              Save member
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
