package com.legaldms.dmsbackend.repository;

import com.legaldms.dmsbackend.domain.DocumentVersion;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentVersionRepository extends JpaRepository<DocumentVersion, UUID> {

    List<DocumentVersion> findByDocumentIdOrderByVersionNoDesc(UUID documentId);

    Page<DocumentVersion> findByDocumentId(UUID documentId, Pageable pageable);

    List<DocumentVersion> findByDocumentIdOrderByVersionNoAsc(UUID documentId);

    Optional<DocumentVersion> findTopByDocumentIdOrderByVersionNoDesc(UUID documentId);

    Optional<DocumentVersion> findByIdAndDocumentId(UUID id, UUID documentId);

    boolean existsByDocumentIdAndVersionNo(UUID documentId, int versionNo);

    boolean existsByDocumentIdAndId(UUID documentId, UUID id);
}
