package com.legaldms.dmsbackend.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.legaldms.dmsbackend.domain.AccessLevel;
import com.legaldms.dmsbackend.domain.ClassificationLevel;
import com.legaldms.dmsbackend.domain.UserRole;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccessPolicyTest {

    private final AccessPolicy policy = new AccessPolicy();

    private static AuthUser user(UserRole role) {
        return new AuthUser(UUID.randomUUID(), role.name().toLowerCase() + "@example.test", role.name(), role);
    }

    private static UUID otherId() {
        return UUID.randomUUID();
    }

    @Test
    void nullUserHasNoPermissions() {
        UUID lead = otherId();
        assertFalse(policy.isAdmin(null));
        assertFalse(policy.isAuditor(null));
        assertFalse(policy.canManageUsers(null));
        assertFalse(policy.canCreateCase(null));
        assertNull(policy.effectiveCaseAccess(null, lead, AccessLevel.EDIT));
        assertFalse(policy.canReadCase(null, lead, AccessLevel.EDIT));
        assertFalse(policy.canReadDocument(null, lead, AccessLevel.EDIT, ClassificationLevel.PUBLIC, AccessLevel.VIEW));
        assertFalse(policy.canApproveOrReject(null));
        assertFalse(policy.canDecideApproval(null, lead));
        assertFalse(policy.canSignVersion(null, lead, AccessLevel.EDIT, ClassificationLevel.PUBLIC));
    }

    @Test
    void adminHasFullPermissionsAndSeesSecret() {
        AuthUser admin = user(UserRole.ADMIN);
        UUID lead = otherId();
        assertTrue(policy.isAdmin(admin));
        assertFalse(policy.isAuditor(admin));
        assertTrue(policy.canManageUsers(admin));
        assertTrue(policy.canManageDepartments(admin));
        assertTrue(policy.canManageRetentionPolicies(admin));
        assertTrue(policy.canViewAudit(admin));
        assertTrue(policy.canViewReports(admin));
        assertTrue(policy.canCreateCase(admin));
        assertEquals(AccessLevel.EDIT, policy.effectiveCaseAccess(admin, lead, null));
        assertTrue(policy.canEditCase(admin, lead, null));
        assertTrue(policy.canReadDocument(admin, lead, null, ClassificationLevel.SECRET, null));
        assertTrue(policy.canCreateDocument(admin, lead, null, ClassificationLevel.SECRET));
        assertTrue(policy.canUploadVersion(admin, lead, null, ClassificationLevel.SECRET));
        assertTrue(policy.canEditDocument(admin, lead, AccessLevel.VIEW));
        assertTrue(policy.canManageShares(admin, lead, null));
        assertTrue(policy.canPlaceLegalHold(admin, lead, null));
        assertTrue(policy.canReleaseLegalHold(admin, lead, null));
        assertTrue(policy.canRequestApproval(admin, lead, null));
        assertTrue(policy.canApproveOrReject(admin));
    }

    @Test
    void auditorIsReadOnlyEverywhere() {
        AuthUser auditor = user(UserRole.AUDITOR);
        UUID lead = otherId();
        assertTrue(policy.isAuditor(auditor));
        assertFalse(policy.canManageUsers(auditor));
        assertFalse(policy.canManageDepartments(auditor));
        assertFalse(policy.canManageRetentionPolicies(auditor));
        assertTrue(policy.canViewAudit(auditor));
        assertTrue(policy.canViewReports(auditor));
        assertFalse(policy.canCreateCase(auditor));
        assertEquals(AccessLevel.VIEW, policy.effectiveCaseAccess(auditor, lead, AccessLevel.EDIT));
        assertTrue(policy.canReadCase(auditor, lead, null));
        assertTrue(policy.canReadDocument(auditor, lead, null, ClassificationLevel.SECRET, null));
        assertTrue(policy.canReadDocument(auditor, lead, null, ClassificationLevel.PUBLIC, null));
        // Even with an EDIT membership row the auditor remains read-only.
        assertFalse(policy.canCommentOnCase(auditor, lead, AccessLevel.EDIT));
        assertFalse(policy.canUploadToCase(auditor, lead, AccessLevel.EDIT));
        assertFalse(policy.canEditCase(auditor, lead, AccessLevel.EDIT));
        assertFalse(policy.canCreateDocument(auditor, lead, AccessLevel.EDIT, ClassificationLevel.PUBLIC));
        assertFalse(policy.canUploadVersion(auditor, lead, AccessLevel.EDIT, ClassificationLevel.PUBLIC));
        assertFalse(policy.canEditDocument(auditor, lead, AccessLevel.EDIT));
        assertFalse(policy.canCommentOnDocument(auditor, lead, AccessLevel.EDIT, ClassificationLevel.PUBLIC, null));
        assertFalse(policy.canSignVersion(auditor, lead, AccessLevel.EDIT, ClassificationLevel.PUBLIC));
        assertFalse(policy.canManageShares(auditor, lead, AccessLevel.EDIT));
        assertFalse(policy.canPlaceLegalHold(auditor, lead, AccessLevel.EDIT));
        assertFalse(policy.canReleaseLegalHold(auditor, lead, AccessLevel.EDIT));
        assertFalse(policy.canRequestApproval(auditor, lead, AccessLevel.EDIT));
        assertFalse(policy.canApproveOrReject(auditor));
    }

    @Test
    void caseAccessRequiresLeadMembershipOrPrivilegedRole() {
        AuthUser officer = user(UserRole.INVESTIGATING_OFFICER);
        UUID lead = otherId();
        assertFalse(policy.canAccessCase(officer, lead, null));
        assertFalse(policy.canReadCase(officer, lead, null));
        assertEquals(AccessLevel.VIEW, policy.effectiveCaseAccess(officer, lead, AccessLevel.VIEW));
        assertTrue(policy.canReadCase(officer, lead, AccessLevel.VIEW));
        assertEquals(AccessLevel.EDIT, policy.effectiveCaseAccess(officer, officer.id(), null));
        assertTrue(policy.canEditCase(officer, officer.id(), null));
        assertTrue(policy.canManageTeam(officer, officer.id(), null));
    }

    @Test
    void accessLevelsAreHierarchical() {
        AuthUser officer = user(UserRole.INVESTIGATING_OFFICER);
        UUID lead = otherId();
        assertTrue(policy.canReadCase(officer, lead, AccessLevel.VIEW));
        assertFalse(policy.canCommentOnCase(officer, lead, AccessLevel.VIEW));
        assertFalse(policy.canUploadToCase(officer, lead, AccessLevel.VIEW));
        assertFalse(policy.canEditCase(officer, lead, AccessLevel.VIEW));

        assertTrue(policy.canCommentOnCase(officer, lead, AccessLevel.COMMENT));
        assertFalse(policy.canUploadToCase(officer, lead, AccessLevel.COMMENT));
        assertFalse(policy.canEditCase(officer, lead, AccessLevel.COMMENT));
        assertTrue(policy.canCommentOnDocument(officer, lead, AccessLevel.COMMENT,
                ClassificationLevel.CONFIDENTIAL, null));
        assertFalse(policy.canCommentOnDocument(officer, lead, AccessLevel.VIEW,
                ClassificationLevel.CONFIDENTIAL, null));

        assertTrue(policy.canCommentOnCase(officer, lead, AccessLevel.UPLOAD));
        assertTrue(policy.canUploadToCase(officer, lead, AccessLevel.UPLOAD));
        assertFalse(policy.canEditCase(officer, lead, AccessLevel.UPLOAD));
        assertTrue(policy.canCreateDocument(officer, lead, AccessLevel.UPLOAD, ClassificationLevel.CONFIDENTIAL));
        assertTrue(policy.canUploadVersion(officer, lead, AccessLevel.UPLOAD, ClassificationLevel.PUBLIC));

        assertTrue(policy.canEditCase(officer, lead, AccessLevel.EDIT));
        assertTrue(policy.canManageTeam(officer, lead, AccessLevel.EDIT));
        assertTrue(policy.canRequestApproval(officer, lead, AccessLevel.EDIT));
        assertTrue(policy.canEditDocument(officer, lead, AccessLevel.EDIT));
        assertTrue(policy.canManageShares(officer, lead, AccessLevel.EDIT));
        assertTrue(policy.canPlaceLegalHold(officer, lead, AccessLevel.EDIT));
        assertTrue(policy.canReleaseLegalHold(officer, lead, AccessLevel.EDIT));
    }

    @Test
    void secretClassificationGateIsEnforced() {
        AuthUser officer = user(UserRole.FORENSIC_ANALYST);
        UUID lead = otherId();

        assertFalse(policy.canCreateDocument(officer, lead, AccessLevel.UPLOAD, ClassificationLevel.SECRET));
        assertFalse(policy.canUploadVersion(officer, lead, AccessLevel.UPLOAD, ClassificationLevel.SECRET));
        assertFalse(policy.canReadDocument(officer, lead, AccessLevel.VIEW, ClassificationLevel.SECRET, null));
        assertFalse(policy.canReadDocument(officer, lead, AccessLevel.COMMENT, ClassificationLevel.SECRET, null));
        assertFalse(policy.canReadDocument(officer, lead, AccessLevel.UPLOAD, ClassificationLevel.SECRET, null));
        assertFalse(policy.canCommentOnDocument(officer, lead, AccessLevel.COMMENT, ClassificationLevel.SECRET, null));

        assertTrue(policy.canReadDocument(officer, lead, AccessLevel.EDIT, ClassificationLevel.SECRET, null));
        assertTrue(policy.canCommentOnDocument(officer, lead, AccessLevel.EDIT, ClassificationLevel.SECRET, null));
        assertTrue(policy.canCreateDocument(officer, lead, AccessLevel.EDIT, ClassificationLevel.SECRET));
        assertTrue(policy.canUploadVersion(officer, lead, AccessLevel.EDIT, ClassificationLevel.SECRET));

        assertTrue(policy.canReadDocument(officer, officer.id(), null, ClassificationLevel.SECRET, null));
        assertTrue(policy.canCreateDocument(officer, officer.id(), null, ClassificationLevel.SECRET));

        // Without any case access the classification gate never opens.
        assertFalse(policy.canReadDocument(officer, lead, null, ClassificationLevel.CONFIDENTIAL, null));
        assertFalse(policy.canReadDocument(officer, lead, null, ClassificationLevel.PUBLIC, null));
        assertFalse(policy.canCreateDocument(officer, lead, null, ClassificationLevel.PUBLIC));
    }

    @Test
    void activeShareGrantsReadAndOnlyCommentWhenCommentShare() {
        AuthUser officer = user(UserRole.FORENSIC_ANALYST);
        UUID lead = otherId();
        assertTrue(policy.canReadDocument(officer, lead, null, ClassificationLevel.SECRET, AccessLevel.VIEW));
        assertTrue(policy.canReadDocument(officer, lead, null, ClassificationLevel.SECRET, AccessLevel.COMMENT));
        assertFalse(policy.canCommentOnDocument(officer, lead, null, ClassificationLevel.SECRET, AccessLevel.VIEW));
        assertTrue(policy.canCommentOnDocument(officer, lead, null, ClassificationLevel.SECRET, AccessLevel.COMMENT));

        // A share never grants edit, upload, signing or management rights.
        assertFalse(policy.canCreateDocument(officer, lead, null, ClassificationLevel.PUBLIC));
        assertFalse(policy.canUploadVersion(officer, lead, null, ClassificationLevel.PUBLIC));
        assertFalse(policy.canEditDocument(officer, lead, null));
        assertFalse(policy.canSignVersion(officer, lead, null, ClassificationLevel.PUBLIC));
        assertFalse(policy.canManageShares(officer, lead, null));
        assertFalse(policy.canPlaceLegalHold(officer, lead, null));
        assertFalse(policy.canRequestApproval(officer, lead, null));

        // Unexpected share levels do not grant read on their own.
        assertFalse(policy.canReadDocument(officer, lead, null, ClassificationLevel.PUBLIC, AccessLevel.EDIT));
        assertFalse(policy.canReadDocument(officer, lead, null, ClassificationLevel.PUBLIC, AccessLevel.UPLOAD));
    }

    @Test
    void signingRequiresUploadLevelCaseAccessAndNonAuditorRole() {
        AuthUser officer = user(UserRole.INVESTIGATING_OFFICER);
        UUID lead = otherId();
        assertFalse(policy.canSignVersion(officer, lead, null, ClassificationLevel.PUBLIC));
        assertFalse(policy.canSignVersion(officer, lead, AccessLevel.VIEW, ClassificationLevel.PUBLIC));
        assertFalse(policy.canSignVersion(officer, lead, AccessLevel.COMMENT, ClassificationLevel.PUBLIC));
        assertFalse(policy.canSignVersion(officer, lead, AccessLevel.VIEW, ClassificationLevel.SECRET));
        assertFalse(policy.canSignVersion(officer, lead, AccessLevel.UPLOAD, ClassificationLevel.SECRET));
        assertTrue(policy.canSignVersion(officer, lead, AccessLevel.UPLOAD, ClassificationLevel.PUBLIC));
        assertTrue(policy.canSignVersion(officer, lead, AccessLevel.EDIT, ClassificationLevel.SECRET));
        assertTrue(policy.canSignVersion(officer, officer.id(), null, ClassificationLevel.SECRET));
        assertFalse(policy.canSignVersion(user(UserRole.AUDITOR), lead, AccessLevel.EDIT, ClassificationLevel.PUBLIC));
    }

    @Test
    void shareRevocationAllowedForSharerOrCaseEditor() {
        AuthUser officer = user(UserRole.INVESTIGATING_OFFICER);
        AuthUser colleague = user(UserRole.PROSECUTOR);
        UUID lead = otherId();
        UUID sharedBy = officer.id();
        assertTrue(policy.canRevokeShare(officer, sharedBy, lead, null));
        assertTrue(policy.canRevokeShare(colleague, sharedBy, lead, AccessLevel.EDIT));
        assertTrue(policy.canRevokeShare(user(UserRole.ADMIN), sharedBy, lead, null));
        assertFalse(policy.canRevokeShare(colleague, sharedBy, lead, AccessLevel.VIEW));
        assertFalse(policy.canRevokeShare(user(UserRole.AUDITOR), sharedBy, lead, AccessLevel.EDIT));
        assertFalse(policy.canRevokeShare(officer, null, lead, null));
    }

    @Test
    void approvalsRestrictedToProsecutorCourtClerkAndAdmin() {
        assertTrue(policy.canApproveOrReject(user(UserRole.PROSECUTOR)));
        assertTrue(policy.canApproveOrReject(user(UserRole.COURT_CLERK)));
        assertTrue(policy.canApproveOrReject(user(UserRole.ADMIN)));
        assertFalse(policy.canApproveOrReject(user(UserRole.INVESTIGATING_OFFICER)));
        assertFalse(policy.canApproveOrReject(user(UserRole.FORENSIC_ANALYST)));
        assertFalse(policy.canApproveOrReject(user(UserRole.AUDITOR)));

        AuthUser prosecutor = user(UserRole.PROSECUTOR);
        AuthUser clerk = user(UserRole.COURT_CLERK);
        assertTrue(policy.canDecideApproval(prosecutor, prosecutor.id()));
        assertFalse(policy.canDecideApproval(prosecutor, clerk.id()));
        assertFalse(policy.canDecideApproval(clerk, prosecutor.id()));
        assertFalse(policy.canDecideApproval(prosecutor, null));
        assertFalse(policy.canDecideApproval(user(UserRole.INVESTIGATING_OFFICER),
                user(UserRole.INVESTIGATING_OFFICER).id()));
    }

    @Test
    void onlyAdminOfficerAndProsecutorCanCreateCases() {
        assertTrue(policy.canCreateCase(user(UserRole.ADMIN)));
        assertTrue(policy.canCreateCase(user(UserRole.INVESTIGATING_OFFICER)));
        assertTrue(policy.canCreateCase(user(UserRole.PROSECUTOR)));
        assertFalse(policy.canCreateCase(user(UserRole.COURT_CLERK)));
        assertFalse(policy.canCreateCase(user(UserRole.FORENSIC_ANALYST)));
        assertFalse(policy.canCreateCase(user(UserRole.AUDITOR)));
    }

    @Test
    void highestShareAccessPicksHighestActiveShare() {
        assertNull(policy.highestShareAccess(null));
        assertNull(policy.highestShareAccess(List.of()));
        assertNull(policy.highestShareAccess(java.util.Arrays.asList(null, AccessLevel.EDIT, AccessLevel.UPLOAD)));
        assertEquals(AccessLevel.VIEW, policy.highestShareAccess(List.of(AccessLevel.VIEW)));
        assertEquals(AccessLevel.COMMENT, policy.highestShareAccess(List.of(AccessLevel.VIEW, AccessLevel.COMMENT)));
        assertEquals(AccessLevel.COMMENT, policy.highestShareAccess(List.of(AccessLevel.COMMENT, AccessLevel.VIEW)));
    }
}
