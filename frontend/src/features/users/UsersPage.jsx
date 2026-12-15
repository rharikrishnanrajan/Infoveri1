import { zodResolver } from '@hookform/resolvers/zod';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { getErrorMessage } from '../../api/client';
import { usersApi } from '../../api/users';
import { useToast } from '../../app/ToastContext';
import { Button } from '../../components/Button';
import { Card } from '../../components/Card';
import { DataTable } from '../../components/DataTable';
import { Input } from '../../components/Input';
import { Modal } from '../../components/Modal';
import { PageHeader } from '../../components/PageHeader';
import { Pagination } from '../../components/Pagination';
import { Select } from '../../components/Select';
import { TableSkeleton } from '../../components/Skeleton';
import { StatusPill } from '../../components/StatusPill';
import { ROLE_LABELS, USER_ROLES, USER_STATUSES } from '../../lib/constants';

const inviteSchema = z.object({
  email: z.string().trim().email('Valid email required'),
  fullName: z.string().trim().min(1, 'Full name required').max(200),
  role: z.enum(USER_ROLES),
  departmentId: z.string().optional(),
  badgeId: z.string().max(50).optional(),
});

export function UsersPage() {
  const toast = useToast();
  const queryClient = useQueryClient();
  const [page, setPage] = useState(0);
  const [inviteOpen, setInviteOpen] = useState(false);
  const [editingUser, setEditingUser] = useState(null);
  const [editRole, setEditRole] = useState('INVESTIGATING_OFFICER');
  const [editStatus, setEditStatus] = useState('ACTIVE');

  const usersQuery = useQuery({
    queryKey: ['admin', 'users', page],
    queryFn: () => usersApi.list({ page, size: 20 }),
  });

  const departmentsQuery = useQuery({
    queryKey: ['departments'],
    queryFn: () => usersApi.listDepartments(),
  });

  const inviteForm = useForm({
    resolver: zodResolver(inviteSchema),
    defaultValues: {
      email: '',
      fullName: '',
      role: 'INVESTIGATING_OFFICER',
      departmentId: '',
      badgeId: '',
    },
  });

  const inviteMutation = useMutation({
    mutationFn: (values) =>
      usersApi.invite({
        ...values,
        departmentId: values.departmentId || null,
        badgeId: values.badgeId || null,
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['admin', 'users'] });
      inviteForm.reset();
      setInviteOpen(false);
      toast.success('User invited');
    },
    onError: (err) => toast.error(getErrorMessage(err, 'Failed to invite user')),
  });

  const updateMutation = useMutation({
    mutationFn: () =>
      usersApi.update(editingUser.id, {
        role: editRole,
        status: editStatus,
      }),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['admin', 'users'] });
      setEditingUser(null);
      toast.success('User updated');
    },
    onError: (err) => toast.error(getErrorMessage(err, 'Failed to update user')),
  });

  return (
    <div>
      <PageHeader
        title="Users and roles"
        subtitle="Manage who can access which cases"
        action={<Button onClick={() => setInviteOpen(true)}>Invite user</Button>}
      />

      <div className="grid gap-6 lg:grid-cols-3">
        <div className="lg:col-span-2">
          {usersQuery.isLoading ? (
            <TableSkeleton rows={5} />
          ) : (
            <>
              <DataTable
                caption="Users"
                rows={usersQuery.data?.content || []}
                columns={[
                  { key: 'fullName', label: 'Name' },
                  {
                    key: 'role',
                    label: 'Role',
                    render: (u) => ROLE_LABELS[u.role] || u.role,
                  },
                  {
                    key: 'departmentName',
                    label: 'Department',
                    render: (u) => u.departmentName || '—',
                  },
                  {
                    key: 'status',
                    label: 'Status',
                    render: (u) => <StatusPill status={u.status} label={u.status} />,
                  },
                  {
                    key: 'actions',
                    label: 'Actions',
                    render: (u) => (
                      <button
                        type="button"
                        onClick={() => {
                          setEditingUser(u);
                          setEditRole(u.role);
                          setEditStatus(u.status);
                        }}
                        className="text-xs font-medium text-cyan hover:underline"
                      >
                        Edit
                      </button>
                    ),
                  },
                ]}
              />
              <Pagination
                page={usersQuery.data?.page || 0}
                totalPages={usersQuery.data?.totalPages || 0}
                totalElements={usersQuery.data?.totalElements || 0}
                onPageChange={setPage}
              />
            </>
          )}
        </div>

        <Card title="Roles" className="h-fit">
          <ul className="space-y-2.5 text-sm text-ink-muted">
            {USER_ROLES.map((r) => (
              <li key={r}>{ROLE_LABELS[r]}</li>
            ))}
          </ul>
        </Card>
      </div>

      <Modal open={inviteOpen} onClose={() => setInviteOpen(false)} title="Invite user">
        <form
          onSubmit={inviteForm.handleSubmit((v) => inviteMutation.mutate(v))}
          noValidate
          className="space-y-4"
        >
          <Input
            label="Full name"
            required
            error={inviteForm.formState.errors.fullName?.message}
            {...inviteForm.register('fullName')}
          />
          <Input
            label="Email"
            type="email"
            required
            error={inviteForm.formState.errors.email?.message}
            {...inviteForm.register('email')}
          />
          <Select label="Role" {...inviteForm.register('role')}>
            {USER_ROLES.map((r) => (
              <option key={r} value={r}>
                {ROLE_LABELS[r]}
              </option>
            ))}
          </Select>
          <Select label="Department" {...inviteForm.register('departmentId')}>
            <option value="">None</option>
            {(departmentsQuery.data || []).map((d) => (
              <option key={d.id} value={d.id}>
                {d.name}
              </option>
            ))}
          </Select>
          <Input label="Badge ID" {...inviteForm.register('badgeId')} />
          <div className="flex justify-end gap-3 pt-2">
            <Button variant="secondary" onClick={() => setInviteOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={inviteMutation.isPending}>
              Send invite
            </Button>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(editingUser)}
        onClose={() => setEditingUser(null)}
        title={`Edit ${editingUser?.fullName || 'user'}`}
      >
        <form
          onSubmit={(e) => {
            e.preventDefault();
            updateMutation.mutate();
          }}
          className="space-y-4"
        >
          <Select label="Role" value={editRole} onChange={(e) => setEditRole(e.target.value)}>
            {USER_ROLES.map((r) => (
              <option key={r} value={r}>
                {ROLE_LABELS[r]}
              </option>
            ))}
          </Select>
          <Select
            label="Status"
            value={editStatus}
            onChange={(e) => setEditStatus(e.target.value)}
          >
            {USER_STATUSES.map((s) => (
              <option key={s} value={s}>
                {s}
              </option>
            ))}
          </Select>
          <div className="flex justify-end gap-3 pt-2">
            <Button variant="secondary" onClick={() => setEditingUser(null)}>
              Cancel
            </Button>
            <Button type="submit" loading={updateMutation.isPending}>
              Save changes
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
