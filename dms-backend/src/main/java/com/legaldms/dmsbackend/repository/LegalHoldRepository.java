package com.legaldms.dmsbackend.repository;

import com.legaldms.dmsbackend.domain.LegalHold;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LegalHoldRepository extends JpaRepository<LegalHold, UUID> {

    Optional<LegalHold> findByDocumentIdAndReleasedAtIsNull(UUID documentId);

    List<LegalHold> findByDocumentIdInAndReleasedAtIsNull(Collection<UUID> documentIds);

    boolean existsByDocumentIdAndReleasedAtIsNull(UUID documentId);

    List<LegalHold> findByReleasedAtIsNullOrderByPlacedAtDesc();

    List<LegalHold> findByDocumentIdOrderByPlacedAtDesc(UUID documentId);
}
