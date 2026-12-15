import {
  Archive,
  CheckSquare,
  FileBarChart2,
  FileText,
  Folder,
  LayoutGrid,
  LogOut,
  MoreHorizontal,
  Search,
  Share2,
  ShieldCheck,
  User,
  Users,
} from 'lucide-react';
import { useState } from 'react';
import { NavLink } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import { usePermissions } from '../hooks/usePermissions';
import { Modal } from './Modal';

function mobileTabClass({ isActive }) {
  return `flex flex-col items-center justify-center gap-1 py-2 text-[11px] font-medium transition ${
    isActive ? 'text-cyan' : 'text-ink-muted hover:text-ink'
  }`;
}

export function BottomNav() {
  const [moreOpen, setMoreOpen] = useState(false);
  const { logout } = useAuth();
  const { canViewAudit, canViewReports, canManageUsers } = usePermissions();

  return (
    <>
      <nav
        aria-label="Mobile navigation"
        className="fixed inset-x-0 bottom-0 z-30 grid grid-cols-5 border-t border-border bg-sidebar/95 backdrop-blur md:hidden"
      >
        <NavLink to="/" end className={mobileTabClass}>
          <LayoutGrid className="h-5 w-5" aria-hidden="true" />
          <span>Dashboard</span>
        </NavLink>
        <NavLink to="/cases" className={mobileTabClass}>
          <Folder className="h-5 w-5" aria-hidden="true" />
          <span>Cases</span>
        </NavLink>
        <NavLink to="/documents/upload" className={mobileTabClass}>
          <FileText className="h-5 w-5" aria-hidden="true" />
          <span>Documents</span>
        </NavLink>
        <NavLink to="/search" className={mobileTabClass}>
          <Search className="h-5 w-5" aria-hidden="true" />
          <span>Search</span>
        </NavLink>
        {canViewAudit ? (
          <button
            type="button"
            onClick={() => setMoreOpen(true)}
            className="flex cursor-pointer flex-col items-center justify-center gap-1 py-2 text-[11px] font-medium text-ink-muted hover:text-ink"
          >
            <MoreHorizontal className="h-5 w-5" aria-hidden="true" />
            <span>More</span>
          </button>
        ) : (
          <button
            type="button"
            onClick={() => setMoreOpen(true)}
            className="flex cursor-pointer flex-col items-center justify-center gap-1 py-2 text-[11px] font-medium text-ink-muted hover:text-ink"
          >
            <MoreHorizontal className="h-5 w-5" aria-hidden="true" />
            <span>More</span>
          </button>
        )}
      </nav>

      <Modal open={moreOpen} onClose={() => setMoreOpen(false)} title="More">
        <div className="grid gap-1.5">
          <NavLink
            to="/approvals"
            onClick={() => setMoreOpen(false)}
            className="flex min-h-11 items-center gap-3 rounded-xl px-3.5 text-sm font-medium text-ink hover:bg-white/5"
          >
            <CheckSquare className="h-4.5 w-4.5 text-cyan" aria-hidden="true" />
            Approvals
          </NavLink>
          <NavLink
            to="/shared"
            onClick={() => setMoreOpen(false)}
            className="flex min-h-11 items-center gap-3 rounded-xl px-3.5 text-sm font-medium text-ink hover:bg-white/5"
          >
            <Share2 className="h-4.5 w-4.5 text-cyan" aria-hidden="true" />
            Shared with me
          </NavLink>
          {canViewAudit && (
            <NavLink
              to="/audit"
              onClick={() => setMoreOpen(false)}
              className="flex min-h-11 items-center gap-3 rounded-xl px-3.5 text-sm font-medium text-ink hover:bg-white/5"
            >
              <ShieldCheck className="h-4.5 w-4.5 text-cyan" aria-hidden="true" />
              Audit log
            </NavLink>
          )}
          {canViewReports && (
            <NavLink
              to="/reports"
              onClick={() => setMoreOpen(false)}
              className="flex min-h-11 items-center gap-3 rounded-xl px-3.5 text-sm font-medium text-ink hover:bg-white/5"
            >
              <FileBarChart2 className="h-4.5 w-4.5 text-cyan" aria-hidden="true" />
              Reports
            </NavLink>
          )}
          <NavLink
            to="/retention"
            onClick={() => setMoreOpen(false)}
            className="flex min-h-11 items-center gap-3 rounded-xl px-3.5 text-sm font-medium text-ink hover:bg-white/5"
          >
            <Archive className="h-4.5 w-4.5 text-cyan" aria-hidden="true" />
            Retention & legal hold
          </NavLink>
          {canManageUsers && (
            <NavLink
              to="/admin/users"
              onClick={() => setMoreOpen(false)}
              className="flex min-h-11 items-center gap-3 rounded-xl px-3.5 text-sm font-medium text-ink hover:bg-white/5"
            >
              <Users className="h-4.5 w-4.5 text-cyan" aria-hidden="true" />
              Users and roles
            </NavLink>
          )}
          <NavLink
            to="/profile"
            onClick={() => setMoreOpen(false)}
            className="flex min-h-11 items-center gap-3 rounded-xl px-3.5 text-sm font-medium text-ink hover:bg-white/5"
          >
            <User className="h-4.5 w-4.5 text-cyan" aria-hidden="true" />
            Profile & security
          </NavLink>
          <button
            type="button"
            onClick={() => {
              setMoreOpen(false);
              logout('/login');
            }}
            className="mt-2 flex min-h-11 w-full cursor-pointer items-center gap-3 rounded-xl px-3.5 text-sm font-medium text-danger hover:bg-danger-bg"
          >
            <LogOut className="h-4.5 w-4.5" aria-hidden="true" />
            Log out
          </button>
        </div>
      </Modal>
    </>
  );
}
