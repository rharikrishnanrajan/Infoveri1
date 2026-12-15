package com.legaldms.dmsbackend.repository;

import com.legaldms.dmsbackend.domain.CaseMember;
import com.legaldms.dmsbackend.domain.CaseMemberId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CaseMemberRepository extends JpaRepository<CaseMember, CaseMemberId> {

    List<CaseMember> findByCaseIdOrderByAddedAtAsc(UUID caseId);

    Page<CaseMember> findByCaseId(UUID caseId, Pageable pageable);

    Optional<CaseMember> findByCaseIdAndUserId(UUID caseId, UUID userId);

    boolean existsByCaseIdAndUserId(UUID caseId, UUID userId);

    long countByCaseId(UUID caseId);

    List<CaseMember> findByUserId(UUID userId);
}
