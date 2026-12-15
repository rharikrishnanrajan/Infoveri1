import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { z } from 'zod';
import { getErrorMessage } from '../../api/client';
import { usersApi } from '../../api/users';
import { useToast } from '../../app/ToastContext';
import { Button } from '../../components/Button';
import { Card } from '../../components/Card';
import { Checkbox } from '../../components/Checkbox';
import { HashText } from '../../components/HashText';
import { Input } from '../../components/Input';
import { Modal } from '../../components/Modal';
import { PageHeader } from '../../components/PageHeader';
import { StatusPill } from '../../components/StatusPill';
import { Textarea } from '../../components/Textarea';
import { useAuth } from '../../hooks/useAuth';
import { ROLE_LABELS } from '../../lib/constants';

const profileSchema = z.object({
  fullName: z.string().trim().min(1, 'Full name is required').max(200),
});

const passwordSchema = z.object({
  currentPassword: z.string().min(1, 'Current password is required'),
  newPassword: z.string().min(8, 'New password must be at least 8 characters').max(128),
});

export function ProfilePage() {
  const { user, refreshUser } = useAuth();
  const toast = useToast();
  const [keyModalOpen, setKeyModalOpen] = useState(false);
  const [publicKeyPem, setPublicKeyPem] = useState('');
  const [keySaving, setKeySaving] = useState(false);
  const [keyError, setKeyError] = useState('');

  const profileForm = useForm({
    resolver: zodResolver(profileSchema),
    values: { fullName: user?.fullName || '' },
  });

  const passwordForm = useForm({
    resolver: zodResolver(passwordSchema),
    defaultValues: { currentPassword: '', newPassword: '' },
  });

  const onSaveProfile = async (values) => {
    try {
      await usersApi.updateProfile({ fullName: values.fullName });
      await refreshUser();
      toast.success('Profile updated');
    } catch (err) {
      toast.error(getErrorMessage(err, 'Failed to update profile'));
    }
  };

  const onChangePassword = async (values) => {
    try {
      await usersApi.changePassword(values);
      passwordForm.reset();
      toast.success('Password updated');
    } catch (err) {
      toast.error(getErrorMessage(err, 'Failed to update password'));
    }
  };

  const onSaveSigningKey = async (e) => {
    e.preventDefault();
    setKeyError('');
    if (!publicKeyPem.trim()) {
      setKeyError('Paste an X.509 PEM public key');
      return;
    }
    setKeySaving(true);
    try {
      await usersApi.updateSigningKey(publicKeyPem.trim());
      await refreshUser();
      setPublicKeyPem('');
      setKeyModalOpen(false);
      toast.success('Signing key updated');
    } catch (err) {
      setKeyError(getErrorMessage(err, 'Invalid public key'));
    } finally {
      setKeySaving(false);
    }
  };

  const handleDownloadPublicKey = () => {
    if (!user?.signingPublicKey) return;
    const blob = new Blob([user.signingPublicKey], { type: 'application/x-pem-file' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'infoveri-signing-public-key.pem';
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div>
      <PageHeader title="Profile and security" subtitle="Your account and signing key" />

      <div className="grid gap-6 lg:grid-cols-2">
        <div className="space-y-6">
          <Card title="Account">
            <form onSubmit={profileForm.handleSubmit(onSaveProfile)} className="space-y-4">
              <Input
                label="Full name"
                error={profileForm.formState.errors.fullName?.message}
                {...profileForm.register('fullName')}
              />
              <Input label="Email" value={user?.email || ''} disabled readOnly />
              <Input
                label="Role"
                value={ROLE_LABELS[user?.role] || user?.role || ''}
                disabled
                readOnly
              />
              <Button
                type="submit"
                loading={profileForm.formState.isSubmitting}
                className="w-full"
              >
                Save changes
              </Button>
            </form>
          </Card>

          <Card title="Change password">
            <form onSubmit={passwordForm.handleSubmit(onChangePassword)} className="space-y-4">
              <Input
                label="Current password"
                type="password"
                autoComplete="current-password"
                error={passwordForm.formState.errors.currentPassword?.message}
                {...passwordForm.register('currentPassword')}
              />
              <Input
                label="New password"
                type="password"
                autoComplete="new-password"
                error={passwordForm.formState.errors.newPassword?.message}
                {...passwordForm.register('newPassword')}
              />
              <Button
                type="submit"
                loading={passwordForm.formState.isSubmitting}
                className="w-full"
              >
                Update password
              </Button>
            </form>
          </Card>
        </div>

        <div className="space-y-6">
          <Card title="Digital signing key">
            <p className="text-sm text-ink-muted">Used to sign documents. Fingerprint:</p>
            <div className="mt-2 flex items-center gap-3">
              <HashText hash={user?.keyFingerprint} head={8} tail={4} />
            </div>
            <div className="mt-3">
              <StatusPill
                status={user?.hasSigningKey ? 'ACTIVE' : 'PENDING'}
                label={user?.hasSigningKey ? 'Active' : 'Not configured'}
              />
            </div>
            <div className="mt-5 flex flex-wrap gap-3">
              <Button onClick={() => setKeyModalOpen(true)}>
                {user?.hasSigningKey ? 'Rotate key' : 'Add signing key'}
              </Button>
              <Button
                variant="secondary"
                disabled={!user?.signingPublicKey}
                onClick={handleDownloadPublicKey}
              >
                Download public key
              </Button>
            </div>
          </Card>

          <Card>
            <Checkbox
              label="Require two-step verification at sign-in"
              checked={Boolean(user?.twoFactorEnabled)}
              disabled
              onChange={() => {}}
            />
            <p className="mt-1 text-xs text-ink-subtle">
              Managed by your organization administrator.
            </p>
          </Card>
        </div>
      </div>

      <Modal
        open={keyModalOpen}
        onClose={() => setKeyModalOpen(false)}
        title="Update digital signing key"
      >
        <form onSubmit={onSaveSigningKey} className="space-y-4">
          <Textarea
            label="Public key (PEM)"
            rows={6}
            placeholder="-----BEGIN PUBLIC KEY-----&#10;...&#10;-----END PUBLIC KEY-----"
            value={publicKeyPem}
            onChange={(e) => setPublicKeyPem(e.target.value)}
            error={keyError}
          />
          <div className="flex justify-end gap-3">
            <Button variant="secondary" onClick={() => setKeyModalOpen(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={keySaving}>
              Save key
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
