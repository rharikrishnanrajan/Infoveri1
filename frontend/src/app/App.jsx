import { Route, Routes } from 'react-router-dom';
import { ApprovalsPage } from '../features/approvals/ApprovalsPage';
import { AuditLogPage } from '../features/audit/AuditLogPage';
import { ForbiddenPage, NotFoundPage } from '../features/auth/ErrorPages';
import { LoginPage } from '../features/auth/LoginPage';
import { ResetPasswordPage } from '../features/auth/ResetPasswordPage';
import { CaseDetailsPage } from '../features/cases/CaseDetailsPage';
import { CasesListPage } from '../features/cases/CasesListPage';
import { CreateCasePage } from '../features/cases/CreateCasePage';
import { DashboardPage } from '../features/dashboard/DashboardPage';
import { DevComponentsPage } from '../features/dev/DevComponentsPage';
import { DocumentDetailsPage } from '../features/documents/DocumentDetailsPage';
import { UploadDocumentPage } from '../features/documents/UploadDocumentPage';
import { ProfilePage } from '../features/profile/ProfilePage';
import { ReportsPage } from '../features/reports/ReportsPage';
import { RetentionPage } from '../features/retention/RetentionPage';
import { SearchPage } from '../features/search/SearchPage';
import { SharedWithMePage } from '../features/shares/SharedWithMePage';
import { UsersPage } from '../features/users/UsersPage';
import { AppLayout } from './AppLayout';
import { AuthProvider } from './AuthContext';
import { ProtectedRoute } from './ProtectedRoute';
import { ToastProvider } from './ToastContext';

export function App() {
  return (
    <AuthProvider>
      <ToastProvider>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/forgot-password" element={<ResetPasswordPage />} />
          <Route path="/reset-password" element={<ResetPasswordPage />} />
          <Route path="/403" element={<ForbiddenPage />} />
          {import.meta.env.DEV && (
            <Route path="/dev/components" element={<DevComponentsPage />} />
          )}

          <Route element={<ProtectedRoute />}>
            <Route element={<AppLayout />}>
              <Route path="/" element={<DashboardPage />} />
              <Route path="/cases" element={<CasesListPage />} />
              <Route
                element={
                  <ProtectedRoute
                    allowedRoles={[
                      'ADMIN',
                      'INVESTIGATING_OFFICER',
                      'PROSECUTOR',
                      'COURT_CLERK',
                      'FORENSIC_ANALYST',
                    ]}
                  />
                }
              >
                <Route path="/cases/new" element={<CreateCasePage />} />
              </Route>
              <Route path="/cases/:id" element={<CaseDetailsPage />} />
              <Route path="/documents/upload" element={<UploadDocumentPage />} />
              <Route path="/documents/:id" element={<DocumentDetailsPage />} />
              <Route path="/search" element={<SearchPage />} />
              <Route path="/approvals" element={<ApprovalsPage />} />
              <Route path="/shared" element={<SharedWithMePage />} />
              <Route path="/retention" element={<RetentionPage />} />
              <Route path="/profile" element={<ProfilePage />} />

              <Route element={<ProtectedRoute allowedRoles={['ADMIN', 'AUDITOR']} />}>
                <Route path="/audit" element={<AuditLogPage />} />
                <Route path="/reports" element={<ReportsPage />} />
              </Route>

              <Route element={<ProtectedRoute allowedRoles={['ADMIN']} />}>
                <Route path="/admin/users" element={<UsersPage />} />
              </Route>
            </Route>
          </Route>

          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      </ToastProvider>
    </AuthProvider>
  );
}

export default App;
