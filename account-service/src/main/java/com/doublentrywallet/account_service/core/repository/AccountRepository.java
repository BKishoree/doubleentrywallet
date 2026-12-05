package com.doublentrywallet.account_service.core.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.doublentrywallet.account_service.core.entity.Account;


@Repository
public interface AccountRepository extends JpaRepository<Account, UUID>{
    boolean existsByPhoneNumber(String phoneNumber);
    Account getReferenceByPhoneNumber(String phoneNumber);

    @Query("""
        SELECT CASE WHEN COUNT(a.ai) > 0 THEN true ELSE false END 
        FROM Account a 
        JOIN a.accountInfo ai
        WHERE a.phoneNumber = :phoneNumber
        """)
    boolean authenticateAccountRegistration(@Param(value="phoneNumber") String phoneNumber);

}
