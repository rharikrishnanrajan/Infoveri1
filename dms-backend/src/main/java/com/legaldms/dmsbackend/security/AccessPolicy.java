package com.legaldms.dmsbackend.security;

import com.legaldms.dmsbackend.domain.AccessLevel;
import com.legaldms.dmsbackend.domain.ClassificationLevel;
import com.legaldms.dmsbackend.domain.UserRole;
import java.util.Collection;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Single source of truth for all role, case, classification and share access
 * rules. Methods are pure so they can be exhaustively unit tested.
 */
@Component("accessPolicy")
public class AccessPolicy {

    public boolean isAdmin(AuthUser user) {
        return hasRole(user, UserRole.ADMIN);
    }

    public boolean isAuditor(AuthUser user) {
        return hasRole(user, UserRole.AUDITOR);
    }

    private boolean hasRole(AuthUser user, UserRole role) {
        return user != null && user.role() == role;
    }

    private boolean hasAnyRole(AuthUser user, UserRole... roles) {
        if (user == null) {
            return false;
        }
        for (UserRole role : roles) {
            if (user.role() == role) {
                return true;
            }
        }
        return false;
    }

    // ---- Administrative permissions -------------------------------------

    public boolean canManageUsers(AuthUser user) {
        return isAdmin(user);
    }

    public boolean canManageDepartments(AuthUser user) {
        return isAdmin(user);
    }

    public boolean canManageRetentionPolicies(AuthUser user) {
        return isAdmin(user);
    }

    public boolean canViewAudit(AuthUser user) {
        return isAdmin(user) || isAuditor(user);
    }

    public boolean canViewReports(AuthUser user) {
        return isAdmin(user) || isAuditor(user);
    }

    public boolean canCreateCase(AuthUser user) {
        return hasAnyRole(user, UserRole.ADMIN, UserRole.INVESTIGATING_OFFICER, UserRole.PROSECUTOR);
    }

    // ---- Case permissions ----------------------------------------------

    /**
     * Effective access to a case. AUDITOR is always read-only; ADMIN has full
     * edit access; the lead officer has full edit access; otherwise the
     * membership row decides (or null when the user has no access).
     */
    public AccessLevel effectiveCaseAccess(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess) {
        if (user == null) {
            return null;
        }
        if (user.role() == UserRole.AUDITOR) {
            return AccessLevel.VIEW;
        }
        if (user.role() == UserRole.ADMIN) {
            return AccessLevel.EDIT;
        }
        if (leadOfficerId != null && leadOfficerId.equals(user.id())) {
            return AccessLevel.EDIT;
        }
        return membershipAccess;
    }

    public boolean canAccessCase(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess) {
        return effectiveCaseAccess(user, leadOfficerId, membershipAccess) != null;
    }

    public boolean hasCaseAccess(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess,
                                 AccessLevel required) {
        AccessLevel effective = effectiveCaseAccess(user, leadOfficerId, membershipAccess);
        return effective != null && required != null && effective.compareTo(required) >= 0;
    }

    public boolean canReadCase(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess) {
        return canAccessCase(user, leadOfficerId, membershipAccess);
    }

    public boolean canCommentOnCase(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess) {
        return hasCaseAccess(user, leadOfficerId, membershipAccess, AccessLevel.COMMENT);
    }

    public boolean canUploadToCase(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess) {
        return hasCaseAccess(user, leadOfficerId, membershipAccess, AccessLevel.UPLOAD);
    }

    public boolean canEditCase(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess) {
        return hasCaseAccess(user, leadOfficerId, membershipAccess, AccessLevel.EDIT);
    }

    public boolean canManageTeam(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess) {
        return canEditCase(user, leadOfficerId, membershipAccess);
    }

    public boolean canRequestApproval(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess) {
        return canEditCase(user, leadOfficerId, membershipAccess);
    }

    // ---- Document permissions ------------------------------------------

    private boolean classificationGate(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess,
                                       ClassificationLevel classification) {
        if (user == null) {
            return false;
        }
        if (classification != ClassificationLevel.SECRET) {
            return true;
        }
        if (user.role() == UserRole.ADMIN || user.role() == UserRole.AUDITOR) {
            return true;
        }
        if (leadOfficerId != null && leadOfficerId.equals(user.id())) {
            return true;
        }
        return membershipAccess == AccessLevel.EDIT;
    }

    public boolean canCreateDocument(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess,
                                     ClassificationLevel classification) {
        return hasCaseAccess(user, leadOfficerId, membershipAccess, AccessLevel.UPLOAD)
                && classificationGate(user, leadOfficerId, membershipAccess, classification);
    }

    public boolean canUploadVersion(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess,
                                    ClassificationLevel classification) {
        return hasCaseAccess(user, leadOfficerId, membershipAccess, AccessLevel.UPLOAD)
                && classificationGate(user, leadOfficerId, membershipAccess, classification);
    }

    public boolean canEditDocument(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess) {
        return hasCaseAccess(user, leadOfficerId, membershipAccess, AccessLevel.EDIT);
    }

    /**
     * A user can read a document when they have case access and pass the
     * classification gate, or when they hold an active share (VIEW or COMMENT)
     * even without case access.
     */
    public boolean canReadDocument(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess,
                                   ClassificationLevel classification, AccessLevel activeShareAccess) {
        if (user == null) {
            return false;
        }
        if (activeShareAccess == AccessLevel.VIEW || activeShareAccess == AccessLevel.COMMENT) {
            return true;
        }
        return canAccessCase(user, leadOfficerId, membershipAccess)
                && classificationGate(user, leadOfficerId, membershipAccess, classification);
    }

    public boolean canCommentOnDocument(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess,
                                        ClassificationLevel classification, AccessLevel activeShareAccess) {
        if (user == null) {
            return false;
        }
        if (activeShareAccess == AccessLevel.COMMENT) {
            return true;
        }
        return hasCaseAccess(user, leadOfficerId, membershipAccess, AccessLevel.COMMENT)
                && classificationGate(user, leadOfficerId, membershipAccess, classification);
    }

    /**
     * Signing is a change to a version row, so it requires at least UPLOAD-level
     * case access. AUDITOR and share-only users can never sign.
     */
    public boolean canSignVersion(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess,
                                  ClassificationLevel classification) {
        if (user == null || isAuditor(user)) {
            return false;
        }
        return hasCaseAccess(user, leadOfficerId, membershipAccess, AccessLevel.UPLOAD)
                && classificationGate(user, leadOfficerId, membershipAccess, classification);
    }

    public boolean canManageShares(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess) {
        return canEditDocument(user, leadOfficerId, membershipAccess);
    }

    public boolean canRevokeShare(AuthUser user, UUID sharedBy, UUID leadOfficerId, AccessLevel membershipAccess) {
        if (user == null) {
            return false;
        }
        if (sharedBy != null && sharedBy.equals(user.id())) {
            return true;
        }
        return canEditDocument(user, leadOfficerId, membershipAccess);
    }

    public boolean canPlaceLegalHold(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess) {
        return canEditDocument(user, leadOfficerId, membershipAccess);
    }

    public boolean canReleaseLegalHold(AuthUser user, UUID leadOfficerId, AccessLevel membershipAccess) {
        return canEditDocument(user, leadOfficerId, membershipAccess);
    }

    public boolean canApproveOrReject(AuthUser user) {
        return hasAnyRole(user, UserRole.PROSECUTOR, UserRole.COURT_CLERK, UserRole.ADMIN);
    }

    public boolean canDecideApproval(AuthUser user, UUID reviewerId) {
        return user != null && reviewerId != null && reviewerId.equals(user.id()) && canApproveOrReject(user);
    }

    // ---- Share helpers -------------------------------------------------

    public AccessLevel highestShareAccess(Collection<AccessLevel> activeShareAccesses) {
        if (activeShareAccesses == null || activeShareAccesses.isEmpty()) {
            return null;
        }
        AccessLevel highest = null;
        for (AccessLevel access : activeShareAccesses) {
            if (access == null || (access != AccessLevel.VIEW && access != AccessLevel.COMMENT)) {
                continue;
            }
            if (highest == null || access.compareTo(highest) > 0) {
                highest = access;
            }
        }
        return highest;
    }
}
