const ACCESS_ORDER = {
  VIEW: 1,
  COMMENT: 2,
  UPLOAD: 3,
  EDIT: 4,
};

export function hasCaseAccess(myAccess, required) {
  if (!myAccess || !required) return false;
  return (ACCESS_ORDER[myAccess] || 0) >= (ACCESS_ORDER[required] || 0);
}

export function isAdmin(user) {
  return user?.role === 'ADMIN';
}

export function isAuditor(user) {
  return user?.role === 'AUDITOR';
}

export function canViewAudit(user) {
  return user?.role === 'ADMIN' || user?.role === 'AUDITOR';
}

export function canViewReports(user) {
  return user?.role === 'ADMIN' || user?.role === 'AUDITOR';
}

export function canManageUsers(user) {
  return user?.role === 'ADMIN';
}

export function canManageRetentionPolicies(user) {
  return user?.role === 'ADMIN';
}

export function canCreateCase(user) {
  return user != null && user.role !== 'AUDITOR';
}

export function canApproveOrReject(user) {
  return user?.role === 'PROSECUTOR' || user?.role === 'COURT_CLERK' || user?.role === 'ADMIN';
}
