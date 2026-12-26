package com.codethon.library.repository;

import com.codethon.library.domain.AccountStatus;
import com.codethon.library.domain.Role;
import com.codethon.library.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);
    Optional<User> findByCollegeIdIgnoreCase(String collegeId);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByCollegeIdIgnoreCase(String collegeId);
    boolean existsByRole(Role role);
    long countByRole(Role role);
    long countByRoleAndAccountStatus(Role role, AccountStatus status);
    long countByAccountStatus(AccountStatus status);

    @Query("""
            SELECT u FROM User u
            WHERE (:role IS NULL OR u.role = :role)
              AND (:status IS NULL OR u.accountStatus = :status)
              AND (:q IS NULL OR :q = ''
                   OR LOWER(u.fullName) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(u.email) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(COALESCE(u.collegeId, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(COALESCE(u.department, '')) LIKE LOWER(CONCAT('%', :q, '%')))
            """)
    Page<User> searchUsers(
            @Param("role") Role role,
            @Param("status") AccountStatus status,
            @Param("q") String q,
            Pageable pageable
    );
}
