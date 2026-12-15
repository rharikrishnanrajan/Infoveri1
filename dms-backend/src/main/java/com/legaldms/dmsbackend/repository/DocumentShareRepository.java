package com.legaldms.dmsbackend.repository;

import com.legaldms.dmsbackend.domain.DocumentShare;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentShareRepository extends JpaRepository<DocumentShare, UUID> {

    @Query("""
            select s from DocumentShare s
            where s.sharedWith = :userId
              and s.revokedAt is null
              and (s.expiresAt is null or s.expiresAt > :now)
            order by s.createdAt desc
            """)
    Page<DocumentShare> findActiveSharedWith(@Param("userId") UUID userId, @Param("now") Instant now, Pageable pageable);

    @Query("""
            select s from DocumentShare s
            where s.documentId = :documentId
              and s.sharedWith = :userId
              and s.revokedAt is null
              and (s.expiresAt is null or s.expiresAt > :now)
            order by s.createdAt desc
            """)
    List<DocumentShare> findActiveShares(@Param("documentId") UUID documentId,
                                         @Param("userId") UUID userId,
                                         @Param("now") Instant now);

    @Query("""
            select s from DocumentShare s
            where s.sharedWith = :userId
              and s.revokedAt is null
              and (s.expiresAt is null or s.expiresAt > :now)
            order by s.createdAt desc
            """)
    List<DocumentShare> findActiveBySharedWith(@Param("userId") UUID userId, @Param("now") Instant now);

    List<DocumentShare> findByDocumentIdOrderByCreatedAtDesc(UUID documentId);

    @Query("""
            select s from DocumentShare s
            where s.revokedAt is null
              and s.expiresAt is not null
              and s.expiresAt > :now
              and s.expiresAt <= :cutoff
            """)
    List<DocumentShare> findExpiringBetween(@Param("now") Instant now, @Param("cutoff") Instant cutoff);
}
