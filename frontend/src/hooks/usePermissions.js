import { useMemo } from 'react';
import {
  canApproveOrReject,
  canCreateCase,
  canManageRetentionPolicies,
  canManageUsers,
  canViewAudit,
  canViewReports,
  hasCaseAccess,
  isAdmin,
  isAuditor,
} from '../lib/permissions';
import { useAuth } from './useAuth';

export function usePermissions() {
  const { user } = useAuth();
  return useMemo(
    () => ({
      user,
      isAdmin: isAdmin(user),
      isAuditor: isAuditor(user),
      canViewAudit: canViewAudit(user),
      canViewReports: canViewReports(user),
      canManageUsers: canManageUsers(user),
      canManageRetentionPolicies: canManageRetentionPolicies(user),
      canCreateCase: canCreateCase(user),
      canApproveOrReject: canApproveOrReject(user),
      hasCaseAccess,
    }),
    [user]
  );
}
