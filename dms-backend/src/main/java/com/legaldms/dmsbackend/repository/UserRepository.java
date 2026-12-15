package com.legaldms.dmsbackend.repository;

import com.legaldms.dmsbackend.domain.User;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface UserRepository extends JpaRepository<User, UUID>, JpaSpecificationExecutor<User> {

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByBadgeId(String badgeId);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByBadgeId(String badgeId);

    List<User> findAllByIdIn(Collection<UUID> ids);
}
