import { useState } from 'react';
import { auditApi } from '../../api/audit';
import { getErrorMessage } from '../../api/client';
import { documentsApi } from '../../api/documents';
import { useToast } from '../../app/ToastContext';
import { Button } from '../../components/Button';
import { Card } from '../../components/Card';
import { Input } from '../../components/Input';
import { PageHeader } from '../../components/PageHeader';
import { Select } from '../../components/Select';

function periodToRange(period) {
  if (period === 'all') return {};
  const days = Number(period);
  const now = new Date();
  const from = new Date(now.getTime() - days * 24 * 60 * 60 * 1000).toISOString();
  return { from, to: now.toISOString() };
}

function downloadBlob(blob, filename) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}

export function ReportsPage() {
  const toast = useToast();
  const [auditPeriod, setAuditPeriod] = useState('7');
  const [custodyDocId, setCustodyDocId] = useState('');
  const [integrityPeriod, setIntegrityPeriod] = useState('7');
  const [accessPeriod, setAccessPeriod] = useState('7');
  const [busy, setBusy] = useState('');

  const handleAuditCsv = async () => {
    setBusy('audit');
    try {
      const res = await auditApi.downloadAuditCsv(periodToRange(auditPeriod));
      downloadBlob(new Blob([res.data], { type: 'text/csv' }), 'audit-report.csv');
      toast.success('Audit report downloaded');
    } catch (err) {
      toast.error(getErrorMessage(err, 'Failed to export audit CSV'));
    } finally {
      setBusy('');
    }
  };

  const handleChainOfCustody = async () => {
    if (!custodyDocId.trim()) {
      toast.error('Enter a document UUID');
      return;
    }
    setBusy('custody');
    try {
      const data = await documentsApi.chainOfCustody(custodyDocId.trim());
      downloadBlob(
        new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' }),
        `chain-of-custody-${custodyDocId.trim()}.json`
      );
      toast.success('Chain of custody exported');
    } catch (err) {
      toast.error(getErrorMessage(err, 'Failed to export chain of custody'));
    } finally {
      setBusy('');
    }
  };

  const handleAuditJsonReport = async (key, actionFilter, period) => {
    setBusy(key);
    try {
      const range = periodToRange(period);
      const [verify, entries] = await Promise.all([
        auditApi.verifyAuditChain(),
        auditApi.listAudit({ ...range, action: actionFilter, page: 0, size: 100 }),
      ]);
      const payload = {
        generatedAt: new Date().toISOString(),
        chainVerification: verify,
        entries: entries.content || [],
      };
      downloadBlob(
        new Blob([JSON.stringify(payload, null, 2)], { type: 'application/json' }),
        `${key}-report.json`
      );
      toast.success('Report exported');
    } catch (err) {
      toast.error(getErrorMessage(err, 'Failed to export report'));
    } finally {
      setBusy('');
    }
  };

  return (
    <div>
      <PageHeader title="Reports" subtitle="Export records for audits and court" />

      <div className="grid gap-6 md:grid-cols-2">
        <Card title="Audit report">
          <p className="mb-4 text-sm text-ink-muted">
            Every action by every user, with the hash chain.
          </p>
          <Select
            label="Period"
            value={auditPeriod}
            onChange={(e) => setAuditPeriod(e.target.value)}
          >
            <option value="7">Last 7 days</option>
            <option value="30">Last 30 days</option>
            <option value="all">All time</option>
          </Select>
          <Button
            className="mt-4 w-full"
            loading={busy === 'audit'}
            onClick={handleAuditCsv}
          >
            Export CSV
          </Button>
        </Card>

        <Card title="Chain of custody">
          <p className="mb-4 text-sm text-ink-muted">
            History of a single document from upload to today.
          </p>
          <Input
            label="Document ID"
            placeholder="Paste document UUID"
            value={custodyDocId}
            onChange={(e) => setCustodyDocId(e.target.value)}
          />
          <Button
            className="mt-4 w-full"
            loading={busy === 'custody'}
            onClick={handleChainOfCustody}
          >
            Export JSON
          </Button>
        </Card>

        <Card title="Integrity summary">
          <p className="mb-4 text-sm text-ink-muted">
            Result of the latest hash and signature checks.
          </p>
          <Select
            label="Period"
            value={integrityPeriod}
            onChange={(e) => setIntegrityPeriod(e.target.value)}
          >
            <option value="7">Last 7 days</option>
            <option value="30">Last 30 days</option>
            <option value="all">All time</option>
          </Select>
          <Button
            className="mt-4 w-full"
            loading={busy === 'integrity'}
            onClick={() =>
              handleAuditJsonReport('integrity', 'DOCUMENT_INTEGRITY_VERIFIED', integrityPeriod)
            }
          >
            Export JSON
          </Button>
        </Card>

        <Card title="Access report">
          <p className="mb-4 text-sm text-ink-muted">
            Who opened or downloaded documents, with audit timestamps.
          </p>
          <Select
            label="Period"
            value={accessPeriod}
            onChange={(e) => setAccessPeriod(e.target.value)}
          >
            <option value="7">Last 7 days</option>
            <option value="30">Last 30 days</option>
            <option value="all">All time</option>
          </Select>
          <Button
            className="mt-4 w-full"
            loading={busy === 'access'}
            onClick={() => handleAuditJsonReport('access', 'DOCUMENT_DOWNLOADED', accessPeriod)}
          >
            Export JSON
          </Button>
        </Card>
      </div>
    </div>
  );
}
