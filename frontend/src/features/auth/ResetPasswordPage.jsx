import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, useSearchParams } from 'react-router-dom';
import { z } from 'zod';
import { authApi } from '../../api/auth';
import { getErrorMessage } from '../../api/client';
import { BrandLogo } from '../../components/BrandLogo';
import { Button } from '../../components/Button';
import { Input } from '../../components/Input';

const forgotSchema = z.object({
  email: z.string().trim().email('Enter a valid email address'),
});

const resetSchema = z
  .object({
    newPassword: z.string().min(8, 'Password must be at least 8 characters').max(128),
    confirmPassword: z.string().min(1, 'Confirm your password'),
  })
  .refine((data) => data.newPassword === data.confirmPassword, {
    message: 'Passwords do not match',
    path: ['confirmPassword'],
  });

export function ResetPasswordPage() {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token');
  const [sent, setSent] = useState(false);
  const [resetDone, setResetDone] = useState(false);
  const [serverError, setServerError] = useState('');

  const forgotForm = useForm({
    resolver: zodResolver(forgotSchema),
    defaultValues: { email: '' },
  });

  const resetForm = useForm({
    resolver: zodResolver(resetSchema),
    defaultValues: { newPassword: '', confirmPassword: '' },
  });

  const onForgotSubmit = async (values) => {
    setServerError('');
    try {
      await authApi.forgotPassword(values);
      setSent(true);
    } catch (err) {
      setServerError(getErrorMessage(err, 'Could not send reset link'));
    }
  };

  const onResetSubmit = async (values) => {
    setServerError('');
    try {
      await authApi.resetPassword({ token, newPassword: values.newPassword });
      setResetDone(true);
    } catch (err) {
      setServerError(getErrorMessage(err, 'Invalid or expired reset link'));
    }
  };

  return (
    <div className="bg-ambient-glow flex min-h-screen flex-col items-center justify-center bg-canvas px-4 py-10">
      <div className="mb-6">
        <BrandLogo size="lg" />
      </div>

      <div className="w-full max-w-md rounded-2xl border border-border bg-surface p-7 shadow-2xl sm:p-8">
        {token ? (
          <>
            <h1 className="text-2xl font-bold text-ink">Set new password</h1>
            <p className="mt-1 text-sm text-ink-muted">
              Choose a strong password for your Infoveri account.
            </p>

            {serverError && (
              <div
                role="alert"
                className="mt-4 rounded-lg border border-danger/40 bg-danger-bg px-3.5 py-2.5 text-sm text-danger"
              >
                {serverError}
              </div>
            )}

            {resetDone ? (
              <div
                role="status"
                className="mt-5 rounded-lg border border-success/40 bg-success-bg px-4 py-3 text-sm text-ink"
              >
                Your password has been updated. You can now sign in.
              </div>
            ) : (
              <form
                onSubmit={resetForm.handleSubmit(onResetSubmit)}
                noValidate
                className="mt-6 space-y-4"
              >
                <Input
                  label="New password"
                  type="password"
                  autoComplete="new-password"
                  error={resetForm.formState.errors.newPassword?.message}
                  {...resetForm.register('newPassword')}
                />
                <Input
                  label="Confirm password"
                  type="password"
                  autoComplete="new-password"
                  error={resetForm.formState.errors.confirmPassword?.message}
                  {...resetForm.register('confirmPassword')}
                />
                <Button
                  type="submit"
                  loading={resetForm.formState.isSubmitting}
                  className="w-full"
                >
                  Save password
                </Button>
              </form>
            )}
          </>
        ) : (
          <>
            <h1 className="text-2xl font-bold text-ink">Reset password</h1>
            <p className="mt-1 text-sm text-ink-muted">
              Enter your official email. We will send a reset link that expires in 30 minutes.
            </p>

            {serverError && (
              <div
                role="alert"
                className="mt-4 rounded-lg border border-danger/40 bg-danger-bg px-3.5 py-2.5 text-sm text-danger"
              >
                {serverError}
              </div>
            )}

            {sent ? (
              <div
                role="status"
                className="mt-5 rounded-lg border border-success/40 bg-success-bg px-4 py-3 text-sm text-ink"
              >
                If an account with that email exists, a reset link has been sent.
              </div>
            ) : (
              <form
                onSubmit={forgotForm.handleSubmit(onForgotSubmit)}
                noValidate
                className="mt-6 space-y-4"
              >
                <Input
                  label="Email"
                  type="email"
                  placeholder="name@department.gov.in"
                  autoComplete="email"
                  error={forgotForm.formState.errors.email?.message}
                  {...forgotForm.register('email')}
                />
                <Button
                  type="submit"
                  loading={forgotForm.formState.isSubmitting}
                  className="w-full"
                >
                  Send reset link
                </Button>
              </form>
            )}
          </>
        )}

        <div className="mt-5">
          <Link to="/login" className="text-sm font-medium text-cyan hover:underline">
            Back to sign in
          </Link>
        </div>
      </div>
    </div>
  );
}
