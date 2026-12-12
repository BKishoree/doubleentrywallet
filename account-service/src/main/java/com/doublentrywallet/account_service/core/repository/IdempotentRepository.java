package com.doublentrywallet.account_service.core.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.doublentrywallet.account_service.core.entity.Idempotent;

import io.lettuce.core.dynamic.annotation.Param;

@Repository
public interface IdempotentRepository extends JpaRepository<Idempotent, UUID>{
    
    @Query("""
        SELECT COUNT(i) FROM Idempotent i WHERE i.idemKey = :idemKey AND i.phoneNumber = :phoneNumber 
        """)
    long getIdempotentKeyWithPhoneNumber(@Param("idemKey") String idemKey, @Param("phoneNumber") String phoneNumber);

    Optional<Idempotent> findByPhoneNumberAndIdemKey(String phoneNumber, String idemKey);
}
