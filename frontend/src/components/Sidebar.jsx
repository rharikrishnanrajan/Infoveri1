import {
  Archive,
  CheckSquare,
  FileBarChart2,
  FileText,
  Folder,
  LayoutGrid,
  LogOut,
  Search,
  Share2,
  ShieldCheck,
  Users,
} from 'lucide-react';
import { NavLink } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import { usePermissions } from '../hooks/usePermissions';
import { ROLE_LABELS } from '../lib/constants';
import { getInitials } from '../lib/formatters';
import { BrandLogo } from './BrandLogo';

function navItemClass({ isActive }) {
  return `flex items-center gap-3 rounded-xl px-3.5 py-2.5 text-sm font-medium transition ${
    isActive
      ? 'bg-nav-active text-ink'
      : 'text-ink-muted hover:bg-white/5 hover:text-ink'
  }`;
}

export function Sidebar() {
  const { user, logout } = useAuth();
  const { canViewAudit, canViewReports, canManageUsers } = usePermissions();

  return (
    <aside
      aria-label="Primary navigation"
      className="hidden md:flex md:w-[248px] md:shrink-0 md:flex-col md:border-r md:border-border md:bg-sidebar"
    >
      <div className="flex h-16 items-center px-5">
        <NavLink to="/" className="focus-visible:rounded-lg">
          <BrandLogo />
        </NavLink>
      </div>

      <nav className="flex-1 space-y-1 overflow-y-auto px-3 py-3">
        <NavLink to="/" end className={navItemClass}>
          <LayoutGrid className="h-4.5 w-4.5 shrink-0" aria-hidden="true" />
          Dashboard
        </NavLink>

        <NavLink to="/cases" className={navItemClass}>
          <Folder className="h-4.5 w-4.5 shrink-0" aria-hidden="true" />
          Cases
        </NavLink>

        <div className="space-y-1">
          <NavLink to="/documents/upload" className={navItemClass}>
            <FileText className="h-4.5 w-4.5 shrink-0" aria-hidden="true" />
            Documents
          </NavLink>
          <div className="space-y-0.5 pl-8">
            <NavLink to="/approvals" className={navItemClass}>
              <CheckSquare className="h-4 w-4 shrink-0" aria-hidden="true" />
              Approvals
            </NavLink>
            <NavLink to="/shared" className={navItemClass}>
              <Share2 className="h-4 w-4 shrink-0" aria-hidden="true" />
              Shared with me
            </NavLink>
          </div>
        </div>

        <NavLink to="/search" className={navItemClass}>
          <Search className="h-4.5 w-4.5 shrink-0" aria-hidden="true" />
          Search
        </NavLink>

        {canViewAudit && (
          <NavLink to="/audit" className={navItemClass}>
            <ShieldCheck className="h-4.5 w-4.5 shrink-0" aria-hidden="true" />
            Audit log
          </NavLink>
        )}

        {canViewReports && (
          <NavLink to="/reports" className={navItemClass}>
            <FileBarChart2 className="h-4.5 w-4.5 shrink-0" aria-hidden="true" />
            Reports
          </NavLink>
        )}

        <NavLink to="/retention" className={navItemClass}>
          <Archive className="h-4.5 w-4.5 shrink-0" aria-hidden="true" />
          Retention
        </NavLink>

        {canManageUsers && (
          <NavLink to="/admin/users" className={navItemClass}>
            <Users className="h-4.5 w-4.5 shrink-0" aria-hidden="true" />
            Users and roles
          </NavLink>
        )}
      </nav>

      <div className="border-t border-border p-4">
        <NavLink
          to="/profile"
          className="flex items-center gap-3 rounded-xl p-2 transition hover:bg-white/5"
        >
          <span className="inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-violet-start text-xs font-bold text-ink">
            {getInitials(user?.fullName)}
          </span>
          <div className="min-w-0 flex-1">
            <p className="truncate text-sm font-medium text-ink">
              {user?.fullName || 'User'}
            </p>
            <p className="truncate text-xs text-ink-muted">
              {ROLE_LABELS[user?.role] || user?.role}
            </p>
          </div>
        </NavLink>

        <button
          type="button"
          onClick={() => logout('/login')}
          className="mt-2 flex w-full cursor-pointer items-center gap-2.5 rounded-xl px-3 py-2 text-sm font-medium text-danger transition hover:bg-danger-bg"
        >
          <LogOut className="h-4 w-4 shrink-0" aria-hidden="true" />
          Log out
        </button>
      </div>
    </aside>
  );
}
