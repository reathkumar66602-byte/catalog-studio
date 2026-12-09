package com.catalogstudio.user.repository;

import com.catalogstudio.user.entity.User;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {
    Optional<User> findByEmailIgnoreCase(String email);
    Optional<User> findByUsernameIgnoreCase(String username);
    Optional<User> findByGoogleSub(String googleSub);
    Optional<User> findByUuid(UUID uuid);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByUsernameIgnoreCase(String username);
    boolean existsByMobile(String mobile);
    Page<User> findByRole(User.Role role, Pageable pageable);
    long countByStatus(User.UserStatus status);
    long countByRole(User.Role role);
    long countByRoleIn(Collection<User.Role> roles);

    List<User> findByStatusAndDeactivatedAtBefore(User.UserStatus status, Instant deactivatedAtBefore);
}
