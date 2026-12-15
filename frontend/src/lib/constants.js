export const USER_ROLES = [
  'ADMIN',
  'INVESTIGATING_OFFICER',
  'PROSECUTOR',
  'COURT_CLERK',
  'FORENSIC_ANALYST',
  'AUDITOR',
];

export const ROLE_LABELS = {
  ADMIN: 'Admin',
  INVESTIGATING_OFFICER: 'Investigating Officer',
  PROSECUTOR: 'Prosecutor',
  COURT_CLERK: 'Court Clerk',
  FORENSIC_ANALYST: 'Forensic Analyst',
  AUDITOR: 'Auditor (read-only)',
};

export const USER_STATUSES = ['ACTIVE', 'INVITED', 'DISABLED'];

export const CLASSIFICATION_LEVELS = ['PUBLIC', 'CONFIDENTIAL', 'SECRET'];

export const CLASSIFICATION_LABELS = {
  PUBLIC: 'Public',
  CONFIDENTIAL: 'Confidential',
  SECRET: 'Secret',
};

export const CASE_STATUSES = [
  'UNDER_INVESTIGATION',
  'CHARGE_SHEET_FILED',
  'IN_COURT',
  'CLOSED',
];

export const CASE_STATUS_LABELS = {
  UNDER_INVESTIGATION: 'Under investigation',
  CHARGE_SHEET_FILED: 'Charge sheet filed',
  IN_COURT: 'In court',
  CLOSED: 'Closed',
};

export const DOCUMENT_TYPES = [
  'FIR',
  'POLICE_REPORT',
  'INVESTIGATION_RECORD',
  'WITNESS_STATEMENT',
  'CHARGE_SHEET',
  'COURT_FILING',
  'EVIDENCE_RECORD',
  'FORENSIC_REPORT',
  'LEGAL_NOTICE',
  'JUDGMENT',
  'MEMO',
  'OTHER',
];

export const DOCUMENT_TYPE_LABELS = {
  FIR: 'FIR',
  POLICE_REPORT: 'Police report',
  INVESTIGATION_RECORD: 'Investigation record',
  WITNESS_STATEMENT: 'Witness statement',
  CHARGE_SHEET: 'Charge sheet',
  COURT_FILING: 'Court filing',
  EVIDENCE_RECORD: 'Evidence record',
  FORENSIC_REPORT: 'Forensic report',
  LEGAL_NOTICE: 'Legal notice',
  JUDGMENT: 'Judgment',
  MEMO: 'Memo',
  OTHER: 'Other',
};

export const ACCESS_LEVELS = ['VIEW', 'COMMENT', 'UPLOAD', 'EDIT'];

export const ACCESS_LEVEL_LABELS = {
  VIEW: 'View',
  COMMENT: 'Comment',
  UPLOAD: 'Upload',
  EDIT: 'Edit',
};

export const APPROVAL_STATUS_LABELS = {
  NOT_REQUESTED: 'Not requested',
  PENDING: 'Pending approval',
  APPROVED: 'Approved',
  REJECTED: 'Rejected',
};

export const ALLOWED_UPLOAD_EXTENSIONS = ['.pdf', '.jpg', '.jpeg', '.png', '.txt', '.doc', '.docx'];

export const ALLOWED_UPLOAD_MIME_TYPES = [
  'application/pdf',
  'image/jpeg',
  'image/png',
  'text/plain',
  'application/msword',
  'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
];

export const MAX_UPLOAD_BYTES = 50 * 1024 * 1024; // 50 MB
