package com.legaldms.dmsbackend.repository;

import com.legaldms.dmsbackend.domain.Document;
import com.legaldms.dmsbackend.domain.ClassificationLevel;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentRepository extends JpaRepository<Document, UUID>, JpaSpecificationExecutor<Document> {

    Page<Document> findByCaseId(UUID caseId, Pageable pageable);

    Page<Document> findByCaseIdIn(Collection<UUID> caseIds, Pageable pageable);

    Page<Document> findByCaseIdInAndClassificationNot(Collection<UUID> caseIds, ClassificationLevel classification,
                                                      Pageable pageable);

    long countByCaseId(UUID caseId);

    long countByCaseIdIn(Collection<UUID> caseIds);

    long countByCaseIdInAndClassificationNot(Collection<UUID> caseIds, ClassificationLevel classification);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Document d where d.id = :id")
    Optional<Document> findByIdForUpdate(@Param("id") UUID id);
}
