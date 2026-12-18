package com.doublentrywallet.account_service.core.service.serviceImpl;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.doublentrywallet.account_service.core.entity.Account;
import com.doublentrywallet.account_service.core.entity.AccountIdentity;
import com.doublentrywallet.account_service.core.entity.AccountInfo;
import com.doublentrywallet.account_service.core.entity.DeviceInfo;
import com.doublentrywallet.account_service.core.entity.Idempotent;
import com.doublentrywallet.account_service.core.entity.VerificationToken;
import com.doublentrywallet.account_service.core.repository.AccountIdentityRepository;
import com.doublentrywallet.account_service.core.repository.AccountInfoRepository;
import com.doublentrywallet.account_service.core.repository.AccountRepository;
import com.doublentrywallet.account_service.core.repository.DeviceInfoRepository;
import com.doublentrywallet.account_service.core.repository.VerificationTokenRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProcessRegistrationServiceImpl {

    private final AccountInfoRepository accountInfoRepository;
    private final AccountRepository accountRepository;
    private final DeviceInfoRepository deviceInfoRepository;
    private final AccountIdentityRepository accountIdentityRepository;
    private final VerificationTokenRepository verificationTokenRepository;

    @Transactional(rollbackFor = Exception.class)
    public void processRegistration(
            Map<String, String> payload,
            Idempotent idempotent,
            String mpinHash,
            AtomicBoolean isCompleted) {

        AccountInfo accountInfo = accountInfoRepository.save(new AccountInfo());

        Account account = Account.builder()
                .firstName(payload.get("firstName"))
                .lastName(payload.get("lastName"))
                .phoneNumber(payload.get("phoneNumber"))
                .email(payload.get("email"))
                .accountInfo(accountInfo)
                .build();
        Account savedAccount = accountRepository.save(account);

        // Device creation
        DeviceInfo savedDeviceInfo = deviceInfoRepository.save(
                DeviceInfo.builder()
                        .account(savedAccount)
                        .deviceName(payload.get("deviceName"))
                        .osType(payload.get("osType"))
                        .osVersion(payload.get("osVersion"))
                        .hardwareDeviceId(payload.get("hardwareId"))
                        .build());

        AccountIdentity accountIdentity = accountIdentityRepository.save(
                AccountIdentity.builder()
                        .account(savedAccount)
                        .device(savedDeviceInfo)
                        .credentialHash(mpinHash)
                        .build());

        VerificationToken token = verificationTokenRepository
                .findLatestVerifiedToken(UUID.fromString(payload.get("verificationId")), payload.get("phoneNumber"))
                .orElse(null);

        token.setDevice(savedDeviceInfo);
        token.setAccount(savedAccount);

        verificationTokenRepository.save(token);
        isCompleted.compareAndSet(false, true);
    }
}
