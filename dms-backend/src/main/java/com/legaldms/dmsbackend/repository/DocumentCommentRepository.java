package com.legaldms.dmsbackend.repository;

import com.legaldms.dmsbackend.domain.DocumentComment;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentCommentRepository extends JpaRepository<DocumentComment, UUID> {

    Page<DocumentComment> findByDocumentIdOrderByCreatedAtDesc(UUID documentId, Pageable pageable);

    List<DocumentComment> findByDocumentIdOrderByCreatedAtAsc(UUID documentId);
}
