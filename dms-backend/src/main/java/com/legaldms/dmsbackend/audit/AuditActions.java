package com.legaldms.dmsbackend.audit;

public final class AuditActions {

    private AuditActions() {
    }

    public static final String LOGIN_SUCCESS = "LOGIN_SUCCESS";
    public static final String LOGIN_FAILED = "LOGIN_FAILED";
    public static final String ACCESS_DENIED = "ACCESS_DENIED";
    public static final String ADMIN_BOOTSTRAP = "ADMIN_BOOTSTRAP";

    public static final String USER_INVITED = "USER_INVITED";
    public static final String USER_UPDATED = "USER_UPDATED";
    public static final String PROFILE_UPDATED = "PROFILE_UPDATED";
    public static final String PASSWORD_CHANGED = "PASSWORD_CHANGED";
    public static final String PASSWORD_RESET_REQUESTED = "PASSWORD_RESET_REQUESTED";
    public static final String PASSWORD_RESET_COMPLETED = "PASSWORD_RESET_COMPLETED";
    public static final String SIGNING_KEY_UPDATED = "SIGNING_KEY_UPDATED";
    public static final String DEPARTMENT_CREATED = "DEPARTMENT_CREATED";

    public static final String CASE_CREATED = "CASE_CREATED";
    public static final String CASE_UPDATED = "CASE_UPDATED";
    public static final String CASE_STATUS_CHANGED = "CASE_STATUS_CHANGED";
    public static final String CASE_MEMBER_ADDED = "CASE_MEMBER_ADDED";
    public static final String CASE_MEMBER_UPDATED = "CASE_MEMBER_UPDATED";
    public static final String CASE_MEMBER_REMOVED = "CASE_MEMBER_REMOVED";

    public static final String DOCUMENT_CREATED = "DOCUMENT_CREATED";
    public static final String DOCUMENT_VERSION_UPLOADED = "DOCUMENT_VERSION_UPLOADED";
    public static final String DOCUMENT_DOWNLOADED = "DOCUMENT_DOWNLOADED";
    public static final String DOCUMENT_METADATA_UPDATED = "DOCUMENT_METADATA_UPDATED";
    public static final String DOCUMENT_INTEGRITY_VERIFIED = "DOCUMENT_INTEGRITY_VERIFIED";
    public static final String DOCUMENT_SIGNED = "DOCUMENT_SIGNED";
    public static final String DOCUMENT_SHARED = "DOCUMENT_SHARED";
    public static final String SHARE_REVOKED = "SHARE_REVOKED";
    public static final String COMMENT_ADDED = "COMMENT_ADDED";

    public static final String APPROVAL_REQUESTED = "APPROVAL_REQUESTED";
    public static final String APPROVAL_APPROVED = "APPROVAL_APPROVED";
    public static final String APPROVAL_REJECTED = "APPROVAL_REJECTED";
    public static final String LEGAL_HOLD_PLACED = "LEGAL_HOLD_PLACED";
    public static final String LEGAL_HOLD_RELEASED = "LEGAL_HOLD_RELEASED";

    public static final String RETENTION_POLICY_CREATED = "RETENTION_POLICY_CREATED";
    public static final String RETENTION_POLICY_UPDATED = "RETENTION_POLICY_UPDATED";
    public static final String REPORT_GENERATED = "REPORT_GENERATED";
}
