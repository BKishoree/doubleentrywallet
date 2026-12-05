package com.doublentrywallet.account_service.core.repository;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.doublentrywallet.account_service.core.entity.AccountIdentity;

@Repository
public interface AccountIdentityRepository extends JpaRepository<AccountIdentity, UUID> {
}
