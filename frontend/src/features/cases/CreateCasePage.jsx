import { zodResolver } from '@hookform/resolvers/zod';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useNavigate } from 'react-router-dom';
import { z } from 'zod';
import { casesApi } from '../../api/cases';
import { getErrorMessage, getFieldErrors } from '../../api/client';
import { usersApi } from '../../api/users';
import { useToast } from '../../app/ToastContext';
import { Button } from '../../components/Button';
import { Card } from '../../components/Card';
import { Input } from '../../components/Input';
import { PageHeader } from '../../components/PageHeader';
import { Select } from '../../components/Select';
import { Textarea } from '../../components/Textarea';
import { CLASSIFICATION_LABELS, CLASSIFICATION_LEVELS, ROLE_LABELS } from '../../lib/constants';

const createCaseSchema = z.object({
  caseNumber: z.string().trim().min(1, 'Case number is required').max(100),
  title: z.string().trim().min(1, 'Case title is required').max(300),
  description: z.string().max(5000).optional(),
  classification: z.enum(['PUBLIC', 'CONFIDENTIAL', 'SECRET']),
  leadOfficerId: z.string().min(1, 'Select a lead officer'),
});

export function CreateCasePage() {
  const navigate = useNavigate();
  const toast = useToast();
  const [serverError, setServerError] = useState('');

  const { data: officers = [] } = useQuery({
    queryKey: ['users', 'lookup'],
    queryFn: () => usersApi.lookup(),
  });

  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(createCaseSchema),
    defaultValues: {
      caseNumber: '',
      title: '',
      description: '',
      classification: 'CONFIDENTIAL',
      leadOfficerId: '',
    },
  });

  const onSubmit = async (values) => {
    setServerError('');
    try {
      const created = await casesApi.create(values);
      toast.success(`Case ${created.caseNumber} created`);
      navigate(`/cases/${created.id}`);
    } catch (err) {
      const fieldErrors = getFieldErrors(err);
      Object.entries(fieldErrors).forEach(([field, message]) => {
        setError(field, { message });
      });
      setServerError(getErrorMessage(err, 'Failed to create case'));
    }
  };

  return (
    <div>
      <PageHeader
        title="Create case"
        subtitle="Set up a new case file and decide who can access it"
      />

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="lg:col-span-2">
          <Card>
            {serverError && (
              <div
                role="alert"
                className="mb-5 rounded-lg border border-danger/40 bg-danger-bg px-3.5 py-2.5 text-sm text-danger"
              >
                {serverError}
              </div>
            )}

            <form onSubmit={handleSubmit(onSubmit)} noValidate className="space-y-4">
              <Input
                label="Case number"
                placeholder="e.g. CR-2026/0450"
                required
                error={errors.caseNumber?.message}
                {...register('caseNumber')}
              />

              <Input
                label="Case title"
                placeholder="Short descriptive title"
                required
                error={errors.title?.message}
                {...register('title')}
              />

              <Textarea
                label="Description"
                placeholder="Summary of the case"
                rows={4}
                error={errors.description?.message}
                {...register('description')}
              />

              <Select
                label="Classification"
                required
                error={errors.classification?.message}
                {...register('classification')}
              >
                {CLASSIFICATION_LEVELS.map((level) => (
                  <option key={level} value={level}>
                    {CLASSIFICATION_LABELS[level]}
                  </option>
                ))}
              </Select>

              <Select
                label="Lead officer"
                required
                error={errors.leadOfficerId?.message}
                {...register('leadOfficerId')}
              >
                <option value="">Select lead officer…</option>
                {officers.map((u) => (
                  <option key={u.id} value={u.id}>
                    {u.fullName} ({ROLE_LABELS[u.role] || u.role})
                  </option>
                ))}
              </Select>

              <div className="flex flex-wrap gap-3 pt-2">
                <Button type="submit" loading={isSubmitting}>
                  Create case
                </Button>
                <Link to="/cases">
                  <Button variant="secondary">Cancel</Button>
                </Link>
              </div>
            </form>
          </Card>
        </div>

        <Card title="Access" className="h-fit">
          <p className="text-sm leading-relaxed text-ink-muted">
            Only the lead officer can see this case until you add team members from the case page.
            Classification controls which roles can open its documents.
          </p>
        </Card>
      </div>
    </div>
  );
}
