import { useState } from 'react';
import { Button } from '../../components/Button';
import { Card } from '../../components/Card';
import { Checkbox } from '../../components/Checkbox';
import { HashText } from '../../components/HashText';
import { Input } from '../../components/Input';
import { PageHeader } from '../../components/PageHeader';
import { Select } from '../../components/Select';
import { StatusPill } from '../../components/StatusPill';
import { Tabs } from '../../components/Tabs';
import { ClassificationTag } from '../../components/Tag';

export function DevComponentsPage() {
  const [tab, setTab] = useState('one');
  return (
    <div className="mx-auto max-w-4xl space-y-6 p-8">
      <PageHeader title="Component preview" subtitle="Development-only token and UI check" />
      <Card title="Buttons & Pills">
        <div className="flex flex-wrap items-center gap-3">
          <Button>Primary</Button>
          <Button variant="secondary">Secondary</Button>
          <Button variant="danger">Danger</Button>
          <ClassificationTag level="CONFIDENTIAL" />
          <ClassificationTag level="SECRET" />
          <ClassificationTag level="PUBLIC" />
          <StatusPill status="VERIFIED" label="Verified" />
          <StatusPill status="PENDING" label="Pending" />
          <HashText hash="a3f91234567890abcdefc21e" />
        </div>
      </Card>
      <Card title="Form Controls & Tabs">
        <div className="space-y-4">
          <Tabs
            value={tab}
            onChange={setTab}
            tabs={[
              { value: 'one', label: 'Tab one' },
              { value: 'two', label: 'Tab two' },
            ]}
          />
          <Input label="Case number" placeholder="e.g. CR-2026/0450" />
          <Select label="Classification">
            <option>Confidential</option>
            <option>Secret</option>
            <option>Public</option>
          </Select>
          <Checkbox label="Sign this document with my digital key" />
        </div>
      </Card>
    </div>
  );
}
