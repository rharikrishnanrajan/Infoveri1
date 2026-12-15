import { Link } from 'react-router-dom';
import { BrandLogo } from './BrandLogo';
import { NotificationBell } from './NotificationPanel';

export function TopBar({ breadcrumb = 'Dashboard' }) {
  return (
    <header className="flex h-16 items-center justify-between gap-4 px-4 sm:px-8">
      <div className="flex items-center gap-3">
        <Link to="/" className="md:hidden">
          <BrandLogo />
        </Link>
        <nav aria-label="Breadcrumb" className="hidden items-center gap-1.5 text-sm md:flex">
          <Link to="/" className="text-ink-muted hover:text-ink">
            Infoveri
          </Link>
          <span className="text-ink-subtle" aria-hidden="true">
            /
          </span>
          <span className="font-semibold text-ink">{breadcrumb}</span>
        </nav>
      </div>

      <div className="flex items-center gap-3">
        <NotificationBell />
      </div>
    </header>
  );
}
