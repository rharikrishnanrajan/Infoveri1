import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { getErrorMessage } from '../../api/client';
import { collaborationApi } from '../../api/collaboration';
import { useToast } from '../../app/ToastContext';
import { Button } from '../../components/Button';
import { Card } from '../../components/Card';
import { Checkbox } from '../../components/Checkbox';
import { ConfirmDialog } from '../../components/ConfirmDialog';
import { DataTable } from '../../components/DataTable';
import { Input } from '../../components/Input';
import { Modal } from '../../components/Modal';
import { PageHeader } from '../../components/PageHeader';
import { TableSkeleton } from '../../components/Skeleton';
import { Textarea } from '../../components/Textarea';
import { usePermissions } from '../../hooks/usePermissions';
import { DOCUMENT_TYPES, DOCUMENT_TYPE_LABELS } from '../../lib/constants';

export function RetentionPage() {
  const toast = useToast();
  const queryClient = useQueryClient();
  const { canManageRetentionPolicies } = usePermissions();

  const [policyModalOpen, setPolicyModalOpen] = useState(false);
  const [policyName, setPolicyName] = useState('');
  const [policyYears, setPolicyYears] = useState('7');
  const [keepUntilClosed, setKeepUntilClosed] = useState(false);
  const [selectedDocTypes, setSelectedDocTypes] = useState(['FIR']);

  const [holdModalOpen, setHoldModalOpen] = useState(false);
  const [holdDocId, setHoldDocId] = useState('');
  const [holdReason, setHoldReason] = useState('');
  const [releaseTarget, setReleaseTarget] = useState(null);

  const policiesQuery = useQuery({
    queryKey: ['retention-policies'],
    queryFn: () => collaborationApi.listRetentionPolicies(),
  });

  const holdsQuery = useQuery({
    queryKey: ['legal-holds'],
    queryFn: () => collaborationApi.listLegalHolds(),
  });

  const createPolicyMutation = useMutation({
    mutationFn: () =>
      collaborationApi.createRetentionPolicy({
        name: policyName.trim(),
        appliesTo: selectedDocTypes,
        retentionYears: keepUntilClosed ? null : Number(policyYears),
        keepUntilCaseClosed: keepUntilClosed,
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['retention-policies'] });
      setPolicyModalOpen(false);
      setPolicyName('');
      toast.success('Retention policy created');
    },
    onError: (err) => toast.error(getErrorMessage(err, 'Failed to create policy')),
  });

  const placeHoldMutation = useMutation({
    mutationFn: () => collaborationApi.placeLegalHold(holdDocId.trim(), holdReason.trim()),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['legal-holds'] });
      setHoldModalOpen(false);
      setHoldDocId('');
      setHoldReason('');
      toast.success('Legal hold placed');
    },
    onError: (err) => toast.error(getErrorMessage(err, 'Failed to place legal hold')),
  });

  const releaseHoldMutation = useMutation({
    mutationFn: (documentId) => collaborationApi.releaseLegalHold(documentId),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['legal-holds'] });
      setReleaseTarget(null);
      toast.success('Legal hold released');
    },
    onError: (err) => toast.error(getErrorMessage(err, 'Failed to release legal hold')),
  });

  const toggleDocType = (type) => {
    setSelectedDocTypes((prev) =>
      prev.includes(type) ? prev.filter((t) => t !== type) : [...prev, type]
    );
  };

  return (
    <div>
      <PageHeader
        title="Retention and legal hold"
        subtitle="How long documents are kept, and what is frozen"
      />

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="lg:col-span-2">
          <Card
            title="Retention policies"
            action={
              canManageRetentionPolicies && (
                <Button variant="secondary" size="sm" onClick={() => setPolicyModalOpen(true)}>
                  Add policy
                </Button>
              )
            }
          >
            {policiesQuery.isLoading ? (
              <TableSkeleton rows={3} />
            ) : (
              <DataTable
                caption="Retention policies"
                rows={policiesQuery.data || []}
                columns={[
                  { key: 'name', label: 'Policy' },
                  {
                    key: 'appliesTo',
                    label: 'Applies to',
                    render: (p) =>
                      (p.appliesTo || []).map((t) => DOCUMENT_TYPE_LABELS[t] || t).join(', '),
                  },
                  {
                    key: 'keepFor',
                    label: 'Keep for',
                    render: (p) =>
                      p.keepUntilCaseClosed
                        ? 'Until case closed'
                        : p.retentionYears != null
                        ? `${p.retentionYears} years`
                        : '—',
                  },
                ]}
              />
            )}
          </Card>
        </div>

        <Card title="Documents on legal hold" className="h-fit">
          {holdsQuery.isLoading ? (
            <TableSkeleton rows={2} />
          ) : (holdsQuery.data || []).length === 0 ? (
            <p className="text-sm text-ink-muted">No documents currently on legal hold.</p>
          ) : (
            <ul className="divide-y divide-border">
              {holdsQuery.data.map((h) => (
                <li
                  key={h.id}
                  className="flex items-center justify-between gap-3 py-3 first:pt-0 last:pb-0"
                >
                  <div className="min-w-0">
                    <Link
                      to={`/documents/${h.documentId}`}
                      className="block truncate text-sm font-medium text-ink hover:text-cyan"
                    >
                      {h.documentId}
                    </Link>
                    <p className="truncate text-xs text-ink-muted">{h.reason}</p>
                  </div>
                  <Button
                    variant="secondary"
                    size="sm"
                    onClick={() => setReleaseTarget(h)}
                  >
                    Release
                  </Button>
                </li>
              ))}
            </ul>
          )}

          <Button className="mt-4 w-full" onClick={() => setHoldModalOpen(true)}>
            Place document on hold
          </Button>
          <p className="mt-3 text-xs leading-relaxed text-ink-muted">
            A document on hold cannot be deleted or archived, whatever its retention period.
          </p>
        </Card>
      </div>

      <Modal
        open={policyModalOpen}
        onClose={() => setPolicyModalOpen(false)}
        title="Add retention policy"
      >
        <form
          onSubmit={(e) => {
            e.preventDefault();
            createPolicyMutation.mutate();
          }}
          className="space-y-4"
        >
          <Input
            label="Policy name"
            required
            value={policyName}
            onChange={(e) => setPolicyName(e.target.value)}
          />
          <div>
            <p className="mb-1.5 text-sm font-medium text-ink">Applies to</p>
            <div className="grid max-h-40 grid-cols-2 gap-1 overflow-y-auto rounded-lg border border-border bg-surface-input p-2">
              {DOCUMENT_TYPES.map((t) => (
                <Checkbox
                  key={t}
                  label={DOCUMENT_TYPE_LABELS[t] || t}
                  checked={selectedDocTypes.includes(t)}
                  onChange={() => toggleDocType(t)}
                />
              ))}
            </div>
          </div>
          <Checkbox
            label="Keep until case closed"
            checked={keepUntilClosed}
            onChange={(e) => setKeepUntilClosed(e.target.checked)}
          />
          {!keepUntilClosed && (
            <Input
              label="Retention years"
              type="number"
              min="1"
              value={policyYears}
              onChange={(e) => setPolicyYears(e.target.value)}
            />
          )}
          <div className="flex justify-end gap-3 pt-2">
            <Button variant="secondary" onClick={() => setPolicyModalOpen(false)}>
              Cancel
            </Button>
            <Button
              type="submit"
              loading={createPolicyMutation.isPending}
              disabled={!policyName.trim() || selectedDocTypes.length === 0}
            >
              Save policy
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={holdModalOpen}
        onClose={() => setHoldModalOpen(false)}
        title="Place document on legal hold"
      >
        <form
          onSubmit={(e) => {
            e.preventDefault();
            placeHoldMutation.mutate();
          }}
          className="space-y-4"
        >
          <Input
            label="Document ID"
            required
            placeholder="Paste document UUID"
            value={holdDocId}
            onChange={(e) => setHoldDocId(e.target.value)}
          />
          <Textarea
            label="Reason"
            required
            rows={3}
            value={holdReason}
            onChange={(e) => setHoldReason(e.target.value)}
          />
          <div className="flex justify-end gap-3 pt-2">
            <Button variant="secondary" onClick={() => setHoldModalOpen(false)}>
              Cancel
            </Button>
            <Button
              type="submit"
              loading={placeHoldMutation.isPending}
              disabled={!holdDocId.trim() || !holdReason.trim()}
            >
              Place hold
            </Button>
          </div>
        </form>
      </Modal>

      <ConfirmDialog
        open={Boolean(releaseTarget)}
        onClose={() => setReleaseTarget(null)}
        onConfirm={() => releaseTarget && releaseHoldMutation.mutate(releaseTarget.documentId)}
        title="Release legal hold?"
        message="Releasing this legal hold will allow retention rules and edits to apply again."
        confirmLabel="Release hold"
        destructive
        loading={releaseHoldMutation.isPending}
      />
    </div>
  );
}
