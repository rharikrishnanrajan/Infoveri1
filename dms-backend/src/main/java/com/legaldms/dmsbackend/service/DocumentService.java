package com.legaldms.dmsbackend.service;

import com.legaldms.dmsbackend.audit.AuditActions;
import com.legaldms.dmsbackend.audit.AuditService;
import com.legaldms.dmsbackend.audit.SecurityMetrics;
import com.legaldms.dmsbackend.domain.AccessLevel;
import com.legaldms.dmsbackend.domain.ClassificationLevel;
import com.legaldms.dmsbackend.domain.Document;
import com.legaldms.dmsbackend.domain.DocumentVersion;
import com.legaldms.dmsbackend.domain.User;
import com.legaldms.dmsbackend.repository.DocumentRepository;
import com.legaldms.dmsbackend.repository.DocumentVersionRepository;
import com.legaldms.dmsbackend.repository.LegalHoldRepository;
import com.legaldms.dmsbackend.repository.RetentionPolicyRepository;
import com.legaldms.dmsbackend.repository.UserRepository;
import com.legaldms.dmsbackend.security.AccessPolicy;
import com.legaldms.dmsbackend.security.AuthUser;
import com.legaldms.dmsbackend.security.SignatureVerifier;
import com.legaldms.dmsbackend.storage.FileHashing;
import com.legaldms.dmsbackend.storage.StoragePaths;
import com.legaldms.dmsbackend.storage.StorageService;
import com.legaldms.dmsbackend.web.ApiException;
import com.legaldms.dmsbackend.web.dto.DocumentDtos;
import com.legaldms.dmsbackend.web.dto.PageResponse;
import jakarta.persistence.criteria.Predicate;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.apache.tika.Tika;

@Service
public class DocumentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);
    private static final long MAX_FILE_BYTES = 50L * 1024 * 1024;
    private static final String MIME_PDF = "application/pdf";
    private static final String MIME_JPEG = "image/jpeg";
    private static final String MIME_PNG = "image/png";
    private static final String MIME_TEXT = "text/plain";
    private static final String MIME_DOC = "application/msword";
    private static final String MIME_MSOFFICE = "application/x-tika-msoffice";
    private static final String MIME_OOXML = "application/x-tika-ooxml";
    private static final String MIME_DOCX =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    public record DownloadStream(DocumentVersion version, InputStream inputStream) {
    }

    private record PreparedUpload(Path tempFile, String sha256, String mimeType, String fileName, long sizeBytes) {
    }

    private final DocumentRepository documentRepository;
    private final DocumentVersionRepository versionRepository;
    private final LegalHoldRepository legalHoldRepository;
    private final RetentionPolicyRepository retentionPolicyRepository;
    private final UserRepository userRepository;
    private final CaseAccessService caseAccessService;
    private final DocumentAccessService documentAccessService;
    private final DocumentMapper documentMapper;
    private final AccessPolicy accessPolicy;
    private final AuditService auditService;
    private final SecurityMetrics securityMetrics;
    private final StorageService storageService;
    private final SignatureVerifier signatureVerifier;
    private final TransactionTemplate transactionTemplate;
    private final Tika tika = new Tika();

    public DocumentService(DocumentRepository documentRepository, DocumentVersionRepository versionRepository,
                           LegalHoldRepository legalHoldRepository, RetentionPolicyRepository retentionPolicyRepository,
                           UserRepository userRepository, CaseAccessService caseAccessService,
                           DocumentAccessService documentAccessService, DocumentMapper documentMapper,
                           AccessPolicy accessPolicy, AuditService auditService, SecurityMetrics securityMetrics,
                           StorageService storageService,
                           SignatureVerifier signatureVerifier, PlatformTransactionManager transactionManager) {
        this.documentRepository = documentRepository;
        this.versionRepository = versionRepository;
        this.legalHoldRepository = legalHoldRepository;
        this.retentionPolicyRepository = retentionPolicyRepository;
        this.userRepository = userRepository;
        this.caseAccessService = caseAccessService;
        this.documentAccessService = documentAccessService;
        this.documentMapper = documentMapper;
        this.accessPolicy = accessPolicy;
        this.auditService = auditService;
        this.securityMetrics = securityMetrics;
        this.storageService = storageService;
        this.signatureVerifier = signatureVerifier;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    public DocumentDtos.DocumentResponse createDocument(AuthUser actor, UUID caseId,
                                                        DocumentDtos.CreateDocumentForm form, MultipartFile file) {
        CaseAccessService.CaseContext context = caseAccessService.requireAccess(actor, caseId, AccessLevel.UPLOAD,
                "CREATE_DOCUMENT");
        if (!accessPolicy.canCreateDocument(actor, context.caseFile().getLeadOfficerId(),
                context.membershipAccess(), form.classification())) {
            caseAccessService.deny(actor, caseId, null, "CREATE_DOCUMENT");
        }
        if (form.retentionPolicyId() != null && !retentionPolicyRepository.existsById(form.retentionPolicyId())) {
            throw ApiException.badRequest("Retention policy not found");
        }
        PreparedUpload upload = prepareUpload(file);
        AtomicReference<String> uploadedPath = new AtomicReference<>();
        try {
            DocumentDtos.DocumentResponse response = transactionTemplate.execute(status -> {
                Instant now = Instant.now();
                Document document = new Document();
                document.setCaseId(caseId);
                document.setDocType(form.docType());
                document.setTitle(form.title().trim());
                document.setClassification(form.classification());
                document.setTags(normalizeTags(form.tags()));
                document.setApprovalStatus(com.legaldms.dmsbackend.domain.ApprovalStatus.NOT_REQUESTED);
                document.setRetentionPolicyId(form.retentionPolicyId());
                document.setCreatedBy(actor.id());
                document.setCreatedAt(now);
                document.setUpdatedAt(now);
                document = documentRepository.saveAndFlush(document);

                String storagePath = StoragePaths.buildPath(caseId, document.getId(), 1, upload.fileName());
                uploadedPath.set(storagePath);
                storageService.upload(storagePath, upload.tempFile(), upload.mimeType(), upload.sizeBytes());

                DocumentVersion version = new DocumentVersion();
                version.setDocumentId(document.getId());
                version.setVersionNo(1);
                version.setStoragePath(storagePath);
                version.setFileName(upload.fileName());
                version.setMimeType(upload.mimeType());
                version.setSizeBytes(upload.sizeBytes());
                version.setSha256(upload.sha256());
                version.setUploadedBy(actor.id());
                version.setUploadedAt(now);
                version = versionRepository.saveAndFlush(version);

                document.setCurrentVersionId(version.getId());
                document = documentRepository.saveAndFlush(document);

                Map<String, Object> details = new LinkedHashMap<>();
                details.put("documentId", document.getId());
                details.put("versionId", version.getId());
                details.put("versionNo", version.getVersionNo());
                details.put("fileName", version.getFileName());
                details.put("mimeType", version.getMimeType());
                details.put("sizeBytes", version.getSizeBytes());
                details.put("sha256", version.getSha256());
                details.put("docType", document.getDocType().name());
                details.put("classification", document.getClassification().name());
                auditService.log(actor, AuditActions.DOCUMENT_CREATED, "document", document.getId(), caseId, details);
                securityMetrics.recordDocumentUpload();
                return documentMapper.toFull(document);
            });
            return response;
        } catch (RuntimeException ex) {
            cleanupOrphan(uploadedPath.get(), ex);
            throw ex;
        } finally {
            deleteTempQuietly(upload.tempFile());
        }
    }

    public DocumentDtos.VersionResponse uploadVersion(AuthUser actor, UUID documentId, MultipartFile file) {
        DocumentAccessService.DocumentContext context = documentAccessService.loadUploadable(actor, documentId);
        if (legalHoldRepository.existsByDocumentIdAndReleasedAtIsNull(documentId)) {
            throw ApiException.conflict("Document is under an active legal hold and cannot be modified");
        }
        UUID caseId = context.caseFile().getId();
        PreparedUpload upload = prepareUpload(file);
        AtomicReference<String> uploadedPath = new AtomicReference<>();
        try {
            DocumentDtos.VersionResponse response = transactionTemplate.execute(status -> {
                Document document = documentRepository.findByIdForUpdate(documentId)
                        .orElseThrow(() -> ApiException.notFound("Document not found"));
                if (legalHoldRepository.existsByDocumentIdAndReleasedAtIsNull(documentId)) {
                    throw ApiException.conflict("Document is under an active legal hold and cannot be modified");
                }
                int nextVersionNo = versionRepository.findTopByDocumentIdOrderByVersionNoDesc(documentId)
                        .map(v -> v.getVersionNo() + 1)
                        .orElse(1);
                Instant now = Instant.now();
                String storagePath = StoragePaths.buildPath(caseId, documentId, nextVersionNo, upload.fileName());
                uploadedPath.set(storagePath);
                storageService.upload(storagePath, upload.tempFile(), upload.mimeType(), upload.sizeBytes());

                DocumentVersion version = new DocumentVersion();
                version.setDocumentId(documentId);
                version.setVersionNo(nextVersionNo);
                version.setStoragePath(storagePath);
                version.setFileName(upload.fileName());
                version.setMimeType(upload.mimeType());
                version.setSizeBytes(upload.sizeBytes());
                version.setSha256(upload.sha256());
                version.setUploadedBy(actor.id());
                version.setUploadedAt(now);
                version = versionRepository.saveAndFlush(version);

                document.setCurrentVersionId(version.getId());
                document = documentRepository.saveAndFlush(document);

                Map<String, Object> details = new LinkedHashMap<>();
                details.put("documentId", documentId);
                details.put("versionId", version.getId());
                details.put("versionNo", version.getVersionNo());
                details.put("fileName", version.getFileName());
                details.put("mimeType", version.getMimeType());
                details.put("sizeBytes", version.getSizeBytes());
                details.put("sha256", version.getSha256());
                auditService.log(actor, AuditActions.DOCUMENT_VERSION_UPLOADED, "document", documentId, caseId,
                        details);
                securityMetrics.recordDocumentUpload();
                Map<UUID, User> users = documentMapper.loadUsers(List.of(actor.id()));
                return documentMapper.toVersion(version, users);
            });
            return response;
        } catch (RuntimeException ex) {
            cleanupOrphan(uploadedPath.get(), ex);
            throw ex;
        } finally {
            deleteTempQuietly(upload.tempFile());
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<DocumentDtos.DocumentListItemResponse> listByCase(AuthUser actor, UUID caseId, int page,
                                                                          int size) {
        CaseAccessService.CaseContext context = caseAccessService.requireAccess(actor, caseId);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "createdAt"));
        boolean canSeeSecret = accessPolicy.canReadDocument(actor, context.caseFile().getLeadOfficerId(),
                context.membershipAccess(), ClassificationLevel.SECRET, null);
        Page<Document> documents;
        if (canSeeSecret) {
            documents = documentRepository.findByCaseId(caseId, pageable);
        } else {
            Specification<Document> spec = (root, query, cb) -> {
                List<Predicate> predicates = new ArrayList<>();
                predicates.add(cb.equal(root.get("caseId"), caseId));
                predicates.add(cb.notEqual(root.get("classification"), ClassificationLevel.SECRET));
                return cb.and(predicates.toArray(new Predicate[0]));
            };
            documents = documentRepository.findAll(spec, pageable);
        }
        return PageResponse.of(documentMapper.toListItems(documents.getContent()), documents.getNumber(),
                documents.getSize(), documents.getTotalElements());
    }

    @Transactional(readOnly = true)
    public DocumentDtos.DocumentResponse get(AuthUser actor, UUID documentId) {
        DocumentAccessService.DocumentContext context = documentAccessService.loadReadable(actor, documentId);
        return documentMapper.toFull(context.document());
    }

    @Transactional
    public DocumentDtos.DocumentResponse update(AuthUser actor, UUID documentId,
                                                DocumentDtos.UpdateDocumentRequest request) {
        DocumentAccessService.DocumentContext context = documentAccessService.loadEditable(actor, documentId);
        if (legalHoldRepository.existsByDocumentIdAndReleasedAtIsNull(documentId)) {
            throw ApiException.conflict("Document is under an active legal hold and cannot be modified");
        }
        if (request.title() == null && request.docType() == null && request.classification() == null
                && request.tags() == null && request.retentionPolicyId() == null) {
            throw ApiException.badRequest("No fields to update");
        }
        Document document = context.document();
        Map<String, Object> changed = new LinkedHashMap<>();
        if (request.title() != null) {
            if (request.title().isBlank()) {
                throw ApiException.badRequest("Title cannot be blank");
            }
            document.setTitle(request.title().trim());
            changed.put("title", document.getTitle());
        }
        if (request.docType() != null) {
            document.setDocType(request.docType());
            changed.put("docType", request.docType().name());
        }
        if (request.classification() != null) {
            document.setClassification(request.classification());
            changed.put("classification", request.classification().name());
        }
        if (request.tags() != null) {
            document.setTags(normalizeTags(request.tags()));
            changed.put("tags", DocumentMapper.tagsOf(document));
        }
        if (request.retentionPolicyId() != null) {
            if (!retentionPolicyRepository.existsById(request.retentionPolicyId())) {
                throw ApiException.badRequest("Retention policy not found");
            }
            document.setRetentionPolicyId(request.retentionPolicyId());
            changed.put("retentionPolicyId", request.retentionPolicyId());
        }
        document = documentRepository.saveAndFlush(document);
        auditService.log(actor, AuditActions.DOCUMENT_METADATA_UPDATED, "document", document.getId(),
                document.getCaseId(), changed);
        return documentMapper.toFull(document);
    }

    @Transactional(readOnly = true)
    public PageResponse<DocumentDtos.VersionResponse> listVersions(AuthUser actor, UUID documentId, int page,
                                                                   int size) {
        documentAccessService.loadReadable(actor, documentId);
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.DESC, "versionNo"));
        Page<DocumentVersion> versions = versionRepository.findByDocumentId(documentId, pageable);
        Set<UUID> userIds = new LinkedHashSet<>();
        for (DocumentVersion version : versions.getContent()) {
            if (version.getUploadedBy() != null) {
                userIds.add(version.getUploadedBy());
            }
            if (version.getSignedBy() != null) {
                userIds.add(version.getSignedBy());
            }
        }
        Map<UUID, User> users = documentMapper.loadUsers(userIds);
        return PageResponse.from(versions, version -> documentMapper.toVersion(version, users));
    }

    public DownloadStream download(AuthUser actor, UUID documentId, UUID versionId) {
        DocumentAccessService.DocumentContext context = documentAccessService.loadReadable(actor, documentId);
        DocumentVersion version = versionRepository.findByIdAndDocumentId(versionId, documentId)
                .orElseThrow(() -> ApiException.notFound("Version not found"));
        InputStream stream = storageService.download(version.getStoragePath());
        try {
            Map<String, Object> details = new LinkedHashMap<>();
            details.put("documentId", documentId);
            details.put("versionId", version.getId());
            details.put("versionNo", version.getVersionNo());
            details.put("fileName", version.getFileName());
            details.put("sha256", version.getSha256());
            details.put("sizeBytes", version.getSizeBytes());
            auditService.log(actor, AuditActions.DOCUMENT_DOWNLOADED, "document", documentId,
                    context.caseFile().getId(), details);
            return new DownloadStream(version, stream);
        } catch (RuntimeException ex) {
            try {
                stream.close();
            } catch (IOException ignored) {
                // Ignore close failure; rethrow the audit failure.
            }
            throw ex;
        }
    }

    @Transactional
    public DocumentDtos.VerifyIntegrityResponse verifyIntegrity(AuthUser actor, UUID documentId, UUID versionId) {
        DocumentAccessService.DocumentContext context = documentAccessService.loadReadable(actor, documentId);
        DocumentVersion version = versionRepository.findByIdAndDocumentId(versionId, documentId)
                .orElseThrow(() -> ApiException.notFound("Version not found"));
        String actual;
        try (InputStream in = storageService.download(version.getStoragePath())) {
            actual = FileHashing.sha256Hex(in);
        } catch (IOException ex) {
            throw new com.legaldms.dmsbackend.storage.StorageException("Failed to read stored document", ex);
        }
        String expected = version.getSha256();
        boolean matches = MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII),
                actual.getBytes(StandardCharsets.US_ASCII));
        Instant verifiedAt = Instant.now();
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("documentId", documentId);
        details.put("versionId", version.getId());
        details.put("versionNo", version.getVersionNo());
        details.put("expectedSha256", expected);
        details.put("actualSha256", actual);
        details.put("matches", matches);
        if (!matches) {
            securityMetrics.recordIntegrityFailure();
        }
        auditService.log(actor, AuditActions.DOCUMENT_INTEGRITY_VERIFIED, "document", documentId,
                context.caseFile().getId(), details);
        return new DocumentDtos.VerifyIntegrityResponse(documentId, version.getId(), expected, actual, matches,
                verifiedAt);
    }

    @Transactional
    public DocumentDtos.VersionResponse signVersion(AuthUser actor, UUID documentId, UUID versionId,
                                                    DocumentDtos.SignVersionRequest request) {
        DocumentAccessService.DocumentContext context = documentAccessService.loadSignable(actor, documentId);
        DocumentVersion version = versionRepository.findByIdAndDocumentId(versionId, documentId)
                .orElseThrow(() -> ApiException.notFound("Version not found"));
        User user = userRepository.findById(actor.id()).orElseThrow(() -> ApiException.notFound("User not found"));
        if (user.getSigningPublicKey() == null || user.getSigningPublicKey().isBlank()) {
            throw ApiException.badRequest("No signing public key is configured for this account");
        }
        if (!signatureVerifier.verify(version.getSha256(), request.signature(), user.getSigningPublicKey())) {
            throw ApiException.badRequest("Signature verification failed");
        }
        Instant now = Instant.now();
        version.setSignature(request.signature().trim());
        version.setSignedBy(actor.id());
        version.setSignedAt(now);
        version = versionRepository.saveAndFlush(version);
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("documentId", documentId);
        details.put("versionId", version.getId());
        details.put("versionNo", version.getVersionNo());
        details.put("sha256", version.getSha256());
        details.put("keyFingerprint", user.getKeyFingerprint());
        auditService.log(actor, AuditActions.DOCUMENT_SIGNED, "document", documentId,
                context.caseFile().getId(), details);
        Map<UUID, User> users = documentMapper.loadUsers(List.of(actor.id()));
        return documentMapper.toVersion(version, users);
    }

    private PreparedUpload prepareUpload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("A non-empty file is required");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw ApiException.payloadTooLarge("File exceeds the maximum allowed size of 50 MB");
        }
        Path temp = null;
        try {
            temp = Files.createTempFile("infoveri-upload-", ".tmp");
            String sha256;
            try (InputStream in = file.getInputStream()) {
                sha256 = FileHashing.copyAndSha256(in, temp);
            }
            long size = Files.size(temp);
            if (size == 0) {
                deleteTempQuietly(temp);
                throw ApiException.badRequest("A non-empty file is required");
            }
            if (size > MAX_FILE_BYTES) {
                deleteTempQuietly(temp);
                throw ApiException.payloadTooLarge("File exceeds the maximum allowed size of 50 MB");
            }
            String fileName = StoragePaths.sanitizeFileName(file.getOriginalFilename());
            String detected;
            try (InputStream in = Files.newInputStream(temp)) {
                // Tika inspects the actual bytes; the file name is only used as a hint
                // to resolve container formats (DOC/DOCX) that share a generic magic type.
                detected = tika.detect(in, fileName);
            }
            String mimeType = normalizeAllowedMime(detected, temp);
            if (mimeType == null) {
                deleteTempQuietly(temp);
                throw ApiException.badRequest("Unsupported file type; allowed types are PDF, JPEG, PNG, TXT, DOC and DOCX");
            }
            return new PreparedUpload(temp, sha256, mimeType, fileName, size);
        } catch (IOException ex) {
            deleteTempQuietly(temp);
            throw ApiException.internal("Could not process the uploaded file");
        } catch (RuntimeException ex) {
            deleteTempQuietly(temp);
            throw ex;
        }
    }

    static String normalizeAllowedMime(String detected, Path content) {
        if (detected == null) {
            return null;
        }
        String mime = detected.toLowerCase(Locale.ROOT);
        int semicolon = mime.indexOf(';');
        if (semicolon >= 0) {
            mime = mime.substring(0, semicolon).trim();
        }
        return switch (mime) {
            case MIME_PDF -> MIME_PDF;
            case MIME_JPEG -> MIME_JPEG;
            case MIME_PNG -> MIME_PNG;
            case MIME_TEXT -> MIME_TEXT;
            case MIME_DOC -> MIME_DOC;
            case MIME_MSOFFICE -> MIME_DOC;
            case MIME_DOCX, MIME_OOXML -> isWordprocessingOoxml(content) ? MIME_DOCX : null;
            default -> null;
        };
    }

    /**
     * tika-core identifies OOXML packages only as far as the container type, so
     * confirm that the archive actually contains WordprocessingML content rather
     * than an XLSX/PPTX renamed to .docx.
     */
    private static boolean isWordprocessingOoxml(Path content) {
        if (content == null) {
            return false;
        }
        try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(content.toFile())) {
            java.util.zip.ZipEntry document = zip.getEntry("word/document.xml");
            return document != null && !document.isDirectory();
        } catch (IOException | RuntimeException ex) {
            return false;
        }
    }

    private static String[] normalizeTags(List<String> tags) {
        if (tags == null) {
            return null;
        }
        Set<String> normalized = new LinkedHashSet<>();
        for (String tag : tags) {
            if (tag != null) {
                String trimmed = tag.trim();
                if (!trimmed.isEmpty()) {
                    normalized.add(trimmed);
                }
            }
        }
        return normalized.toArray(new String[0]);
    }

    private void cleanupOrphan(String storagePath, RuntimeException original) {
        if (storagePath == null) {
            return;
        }
        try {
            storageService.delete(storagePath);
        } catch (RuntimeException cleanupEx) {
            log.warn("Failed to delete uploaded object after database failure: {}", storagePath);
        }
    }

    private static void deleteTempQuietly(Path path) {
        if (path != null) {
            try {
                Files.deleteIfExists(path);
            } catch (IOException ignored) {
                // Best-effort cleanup of temporary upload files.
            }
        }
    }
}
