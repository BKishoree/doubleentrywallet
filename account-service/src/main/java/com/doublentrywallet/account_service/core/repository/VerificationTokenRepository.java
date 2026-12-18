package com.doublentrywallet.account_service.core.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.doublentrywallet.account_service.core.entity.VerificationToken;

import jakarta.transaction.Transactional;

@Repository
public interface VerificationTokenRepository extends JpaRepository<VerificationToken, UUID> {

        @Query("""
                        SELECT v FROM Verifications v
                        WHERE v.id = :verificationId
                          AND v.targetIdentifier = :targetIdentifier
                          AND v.status = 'PENDING'
                        ORDER BY v.createdAt DESC
                        LIMIT 1
                        """)
        Optional<VerificationToken> findLatestVerificationToken(
                        @Param("verificationId") UUID verificationId,
                        @Param("targetIdentifier") String targetIdentifier);

        @Query("""
                        SELECT v FROM Verifications v
                        WHERE v.id = :verificationId
                          AND v.targetIdentifier = :targetIdentifier
                          AND v.status = 'CONSUMED'
                        ORDER BY v.createdAt DESC
                        LIMIT 1
                        """)
        Optional<VerificationToken> findLatestVerifiedToken(
                        @Param("verificationId") UUID verificationId,
                        @Param("targetIdentifier") String targetIdentifier);

        @Transactional
        @Modifying
        @Query("UPDATE Verifications v SET v.status=:status where v.id = :verificationId")
        void updateVerificationToken(@Param("verificationId") UUID verificationId, @Param("status") String status);

}
