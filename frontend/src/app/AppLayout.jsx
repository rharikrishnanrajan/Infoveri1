import { Outlet, useLocation } from 'react-router-dom';
import { BottomNav } from '../components/BottomNav';
import { Sidebar } from '../components/Sidebar';
import { TopBar } from '../components/TopBar';

function getBreadcrumb(pathname) {
  if (pathname === '/') return 'Dashboard';
  if (pathname.startsWith('/cases/new')) return 'Create case';
  if (pathname.startsWith('/cases/')) return 'Case documents';
  if (pathname.startsWith('/cases')) return 'Cases';
  if (pathname.startsWith('/documents/upload')) return 'Upload document';
  if (pathname.startsWith('/documents/')) return 'Document detail';
  if (pathname.startsWith('/search')) return 'Search';
  if (pathname.startsWith('/approvals')) return 'Approvals';
  if (pathname.startsWith('/shared')) return 'Shared with me';
  if (pathname.startsWith('/audit')) return 'Audit log';
  if (pathname.startsWith('/reports')) return 'Reports';
  if (pathname.startsWith('/retention')) return 'Retention and legal hold';
  if (pathname.startsWith('/admin/users')) return 'Users and roles';
  if (pathname.startsWith('/profile')) return 'Profile and security';
  return 'Infoveri';
}

export function AppLayout() {
  const { pathname } = useLocation();
  const breadcrumb = getBreadcrumb(pathname);

  return (
    <div className="flex min-h-screen bg-canvas text-ink">
      <Sidebar />
      <div className="bg-ambient-glow flex min-w-0 flex-1 flex-col">
        <TopBar breadcrumb={breadcrumb} />
        <main className="mx-auto w-full max-w-7xl flex-1 px-4 pb-24 pt-2 sm:px-8 md:pb-10">
          <Outlet />
        </main>
      </div>
      <BottomNav />
    </div>
  );
}
