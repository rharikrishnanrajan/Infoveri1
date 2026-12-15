package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.domain.Document;
import com.legaldms.dmsbackend.domain.DocumentVersion;
import com.legaldms.dmsbackend.domain.LegalHold;
import com.legaldms.dmsbackend.domain.User;
import com.legaldms.dmsbackend.repository.DocumentVersionRepository;
import com.legaldms.dmsbackend.repository.LegalHoldRepository;
import com.legaldms.dmsbackend.repository.UserRepository;
import com.legaldms.dmsbackend.web.dto.CollaborationDtos;
import com.legaldms.dmsbackend.web.dto.DocumentDtos;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Builds document DTOs using batched lookups for versions, active legal holds
 * and user display names.
 */
@Service
public class DocumentMapper {

    private final DocumentVersionRepository versionRepository;
    private final LegalHoldRepository legalHoldRepository;
    private final UserRepository userRepository;

    public DocumentMapper(DocumentVersionRepository versionRepository, LegalHoldRepository legalHoldRepository,
                          UserRepository userRepository) {
        this.versionRepository = versionRepository;
        this.legalHoldRepository = legalHoldRepository;
        this.userRepository = userRepository;
    }

    public Map<UUID, User> loadUsers(Collection<UUID> userIds) {
        Set<UUID> ids = userIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return new HashMap<>();
        }
        Map<UUID, User> users = new HashMap<>();
        userRepository.findAllById(ids).forEach(user -> users.put(user.getId(), user));
        return users;
    }

    public List<DocumentDtos.DocumentListItemResponse> toListItems(List<Document> documents) {
        if (documents == null || documents.isEmpty()) {
            return List.of();
        }
        Set<UUID> documentIds = documents.stream().map(Document::getId).collect(Collectors.toSet());
        Set<UUID> versionIds = documents.stream()
                .map(Document::getCurrentVersionId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<UUID, DocumentVersion> versions = versionIds.isEmpty() ? Map.of()
                : versionRepository.findAllById(versionIds).stream()
                        .collect(Collectors.toMap(DocumentVersion::getId, Function.identity()));
        Map<UUID, LegalHold> holds = legalHoldRepository.findByDocumentIdInAndReleasedAtIsNull(documentIds).stream()
                .collect(Collectors.toMap(LegalHold::getDocumentId, Function.identity(), (a, b) -> a));
        Set<UUID> userIds = new LinkedHashSet<>();
        for (Document document : documents) {
            if (document.getCreatedBy() != null) {
                userIds.add(document.getCreatedBy());
            }
            DocumentVersion current = document.getCurrentVersionId() == null ? null
                    : versions.get(document.getCurrentVersionId());
            if (current != null) {
                if (current.getUploadedBy() != null) {
                    userIds.add(current.getUploadedBy());
                }
                if (current.getSignedBy() != null) {
                    userIds.add(current.getSignedBy());
                }
            }
        }
        Map<UUID, User> users = loadUsers(userIds);
        List<DocumentDtos.DocumentListItemResponse> result = new ArrayList<>(documents.size());
        for (Document document : documents) {
            DocumentVersion current = document.getCurrentVersionId() == null ? null
                    : versions.get(document.getCurrentVersionId());
            LegalHold hold = holds.get(document.getId());
            User creator = document.getCreatedBy() == null ? null : users.get(document.getCreatedBy());
            result.add(toListItem(document, current, hold, creator, users));
        }
        return result;
    }

    public DocumentDtos.DocumentListItemResponse toListItem(Document document) {
        return toListItems(List.of(document)).get(0);
    }

    public DocumentDtos.DocumentResponse toFull(Document document) {
        List<DocumentVersion> versions = versionRepository.findByDocumentIdOrderByVersionNoDesc(document.getId());
        DocumentVersion current = null;
        if (document.getCurrentVersionId() != null) {
            UUID currentId = document.getCurrentVersionId();
            current = versions.stream().filter(v -> v.getId().equals(currentId)).findFirst().orElse(null);
        }
        LegalHold hold = legalHoldRepository.findByDocumentIdAndReleasedAtIsNull(document.getId()).orElse(null);
        Set<UUID> userIds = new LinkedHashSet<>();
        if (document.getCreatedBy() != null) {
            userIds.add(document.getCreatedBy());
        }
        for (DocumentVersion version : versions) {
            if (version.getUploadedBy() != null) {
                userIds.add(version.getUploadedBy());
            }
            if (version.getSignedBy() != null) {
                userIds.add(version.getSignedBy());
            }
        }
        if (hold != null) {
            if (hold.getPlacedBy() != null) {
                userIds.add(hold.getPlacedBy());
            }
            if (hold.getReleasedBy() != null) {
                userIds.add(hold.getReleasedBy());
            }
        }
        Map<UUID, User> users = loadUsers(userIds);
        User creator = document.getCreatedBy() == null ? null : users.get(document.getCreatedBy());
        List<DocumentDtos.VersionResponse> versionResponses = versions.stream()
                .map(version -> toVersion(version, users))
                .toList();
        DocumentDtos.VersionResponse currentResponse = current == null ? null : toVersion(current, users);
        CollaborationDtos.LegalHoldResponse holdResponse = hold == null ? null : toLegalHold(hold, users);
        return new DocumentDtos.DocumentResponse(
                document.getId(),
                document.getCaseId(),
                document.getDocType(),
                document.getTitle(),
                document.getClassification(),
                tagsOf(document),
                document.getApprovalStatus(),
                document.getRetentionPolicyId(),
                document.getCurrentVersionId(),
                document.getCreatedBy(),
                creator == null ? null : creator.getFullName(),
                document.getCreatedAt(),
                document.getUpdatedAt(),
                currentResponse,
                versionResponses,
                holdResponse);
    }

    public DocumentDtos.VersionResponse toVersion(DocumentVersion version, Map<UUID, User> users) {
        User uploader = version.getUploadedBy() == null ? null : users.get(version.getUploadedBy());
        User signer = version.getSignedBy() == null ? null : users.get(version.getSignedBy());
        return new DocumentDtos.VersionResponse(
                version.getId(),
                version.getDocumentId(),
                version.getVersionNo(),
                version.getFileName(),
                version.getMimeType(),
                version.getSizeBytes(),
                version.getSha256(),
                version.getSignature(),
                version.getSignedBy(),
                signer == null ? null : signer.getFullName(),
                version.getSignedAt(),
                version.getUploadedBy(),
                uploader == null ? null : uploader.getFullName(),
                version.getUploadedAt());
    }

    public CollaborationDtos.LegalHoldResponse toLegalHold(LegalHold hold, Map<UUID, User> users) {
        User placer = hold.getPlacedBy() == null ? null : users.get(hold.getPlacedBy());
        User releaser = hold.getReleasedBy() == null ? null : users.get(hold.getReleasedBy());
        return new CollaborationDtos.LegalHoldResponse(
                hold.getId(),
                hold.getDocumentId(),
                hold.getReason(),
                hold.getPlacedBy(),
                placer == null ? null : placer.getFullName(),
                hold.getPlacedAt(),
                hold.getReleasedBy(),
                releaser == null ? null : releaser.getFullName(),
                hold.getReleasedAt(),
                hold.getReleasedAt() == null);
    }

    private DocumentDtos.DocumentListItemResponse toListItem(Document document, DocumentVersion current, LegalHold hold,
                                                             User creator, Map<UUID, User> users) {
        return new DocumentDtos.DocumentListItemResponse(
                document.getId(),
                document.getCaseId(),
                document.getDocType(),
                document.getTitle(),
                document.getClassification(),
                tagsOf(document),
                document.getApprovalStatus(),
                document.getCurrentVersionId(),
                current == null ? null : current.getVersionNo(),
                current == null ? null : current.getFileName(),
                current == null ? null : current.getMimeType(),
                current == null ? null : current.getSizeBytes(),
                current == null ? null : current.getSha256(),
                hold != null,
                hold == null ? null : hold.getId(),
                document.getCreatedBy(),
                creator == null ? null : creator.getFullName(),
                document.getCreatedAt(),
                document.getUpdatedAt());
    }

    public static List<String> tagsOf(Document document) {
        String[] tags = document.getTags();
        if (tags == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>(tags.length);
        for (String tag : tags) {
            if (tag != null) {
                result.add(tag);
            }
        }
        return result;
    }
}
