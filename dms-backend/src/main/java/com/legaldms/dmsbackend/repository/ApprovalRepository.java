package com.legaldms.dmsbackend.repository;

import com.legaldms.dmsbackend.domain.Approval;
import com.legaldms.dmsbackend.domain.ApprovalStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApprovalRepository extends JpaRepository<Approval, UUID> {

    Page<Approval> findByReviewerIdAndStatusOrderByRequestedAtDesc(UUID reviewerId, ApprovalStatus status, Pageable pageable);

    boolean existsByDocumentIdAndStatus(UUID documentId, ApprovalStatus status);

    List<Approval> findByDocumentIdOrderByRequestedAtAsc(UUID documentId);

    long countByReviewerIdAndStatus(UUID reviewerId, ApprovalStatus status);
}
