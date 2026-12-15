package com.legaldms.dmsbackend.repository;

import com.legaldms.dmsbackend.domain.RetentionPolicy;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RetentionPolicyRepository extends JpaRepository<RetentionPolicy, UUID> {

    boolean existsByNameIgnoreCase(String name);

    Optional<RetentionPolicy> findByNameIgnoreCase(String name);
}
