package com.roadflow.repository;

import com.roadflow.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    List<User> findByRole(com.roadflow.model.Role role);
    /** Token columns store SHA-256 hashes (see AuthService.hashToken). */
    Optional<User> findByVerificationToken(String verificationTokenHash);
    Optional<User> findByResetToken(String resetTokenHash);
    List<User> findByApprovalStatus(com.roadflow.model.ApprovalStatus approvalStatus);
}
