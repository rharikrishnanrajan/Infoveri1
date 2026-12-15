import { Link } from 'react-router-dom';
import { Button } from '../../components/Button';

export function ForbiddenPage() {
  return (
    <div className="bg-ambient-glow flex min-h-screen items-center justify-center bg-canvas px-4 py-12">
      <div className="w-full max-w-md rounded-2xl border border-border bg-surface p-8 shadow-2xl">
        <p className="text-4xl font-bold text-cyan">403</p>
        <h1 className="mt-2 text-2xl font-bold text-ink">Access denied</h1>
        <p className="mt-2 text-sm leading-relaxed text-ink-muted">
          You do not have permission to open this item. Request access from the case owner. This
          attempt has been logged.
        </p>
        <div className="mt-6 flex flex-wrap gap-3">
          <Link to="/">
            <Button>Dashboard</Button>
          </Link>
          <Link to="/cases">
            <Button variant="secondary">Cases</Button>
          </Link>
        </div>
      </div>
    </div>
  );
}

export function NotFoundPage() {
  return (
    <div className="bg-ambient-glow flex min-h-screen items-center justify-center bg-canvas px-4 py-12">
      <div className="w-full max-w-md rounded-2xl border border-border bg-surface p-8 shadow-2xl">
        <p className="text-4xl font-bold text-cyan">404</p>
        <h1 className="mt-2 text-2xl font-bold text-ink">Page not found</h1>
        <p className="mt-2 text-sm leading-relaxed text-ink-muted">
          The page or document you are looking for does not exist, or it was moved.
        </p>
        <div className="mt-6 flex flex-wrap gap-3">
          <Link to="/">
            <Button>Dashboard</Button>
          </Link>
          <Link to="/search">
            <Button variant="secondary">Search</Button>
          </Link>
        </div>
      </div>
    </div>
  );
}
