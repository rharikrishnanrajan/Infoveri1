import { zodResolver } from '@hookform/resolvers/zod';
import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router-dom';
import { z } from 'zod';
import { getErrorMessage } from '../../api/client';
import { Button } from '../../components/Button';
import { Input } from '../../components/Input';
import { useAuth } from '../../hooks/useAuth';

const loginSchema = z.object({
  identifier: z.string().trim().min(1, 'Email or badge ID is required'),
  password: z.string().min(1, 'Password is required'),
});

export function LoginPage() {
  const { isAuthenticated, login } = useAuth();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const [serverError, setServerError] = useState('');

  const {
    register,
    handleSubmit,
    formState: { errors, isSubmitting },
  } = useForm({
    resolver: zodResolver(loginSchema),
    defaultValues: { identifier: '', password: '' },
  });

  if (isAuthenticated) {
    const redirect = searchParams.get('redirect') || '/';
    return <Navigate to={redirect} replace />;
  }

  const onSubmit = async (values) => {
    setServerError('');
    try {
      await login(values);
      const redirect = searchParams.get('redirect') || '/';
      navigate(redirect, { replace: true });
    } catch (err) {
      setServerError(getErrorMessage(err, 'Invalid credentials'));
    }
  };

  return (
    <div className="grid min-h-screen bg-canvas lg:grid-cols-2">
      <div className="bg-login-glow hidden flex-col justify-center px-12 py-16 lg:flex xl:px-20">
        <p className="text-xs font-bold uppercase tracking-[0.2em] text-cyan">INFOVERI</p>
        <h1 className="mt-4 max-w-lg text-4xl font-bold leading-tight tracking-tight text-ink xl:text-[44px]">
          Legal and investigation documents, protected end to end
        </h1>
        <p className="mt-5 max-w-md text-base leading-relaxed text-ink-muted">
          Every upload is hashed, every version is kept, and every action is written to a
          tamper-evident audit trail.
        </p>
        <ul className="mt-8 space-y-3 text-sm font-medium text-ink">
          <li>Role-based access per case</li>
          <li>SHA-256 integrity checks and digital signatures</li>
          <li>Hash-chained audit log</li>
        </ul>
      </div>

      <div className="flex items-center justify-center px-4 py-10 sm:px-8">
        <div className="w-full max-w-md rounded-2xl border border-border bg-surface p-7 shadow-2xl sm:p-8">
          <p className="mb-2 text-xs font-bold uppercase tracking-[0.18em] text-cyan lg:hidden">
            INFOVERI
          </p>
          <h2 className="text-2xl font-bold text-ink">Sign in</h2>
          <p className="mt-1 text-sm text-ink-muted">Use your official credentials.</p>

          {serverError && (
            <div
              role="alert"
              className="mt-5 rounded-lg border border-danger/40 bg-danger-bg px-3.5 py-2.5 text-sm text-danger"
            >
              {serverError}
            </div>
          )}

          <form onSubmit={handleSubmit(onSubmit)} noValidate className="mt-6 space-y-4">
            <Input
              label="Email or badge ID"
              placeholder="name@department.gov.in"
              autoComplete="username"
              autoCorrect="off"
              autoCapitalize="none"
              spellCheck={false}
              error={errors.identifier?.message}
              {...register('identifier')}
            />

            <Input
              label="Password"
              type="password"
              placeholder="Password"
              autoComplete="current-password"
              error={errors.password?.message}
              {...register('password')}
            />

            <Button type="submit" loading={isSubmitting} className="mt-2 w-full">
              Sign in
            </Button>
          </form>

          <div className="mt-4">
            <Link to="/forgot-password" className="text-sm font-medium text-cyan hover:underline">
              Forgot password?
            </Link>
          </div>

          <p className="mt-6 border-t border-border pt-4 text-xs text-ink-muted">
            Access is logged and monitored.
          </p>
        </div>
      </div>
    </div>
  );
}
