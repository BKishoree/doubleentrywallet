package com.doublentrywallet.account_service.core.service.serviceImpl;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;

import org.hibernate.TransactionException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.doublentrywallet.account_service.core.constant.CoreConstant;
import com.doublentrywallet.account_service.core.constant.IdempotentStatusConstant;
import com.doublentrywallet.account_service.core.entity.Idempotent;
import com.doublentrywallet.account_service.core.entity.VerificationToken;
import com.doublentrywallet.account_service.core.exceptions.DuplicateException;
import com.doublentrywallet.account_service.core.exceptions.InvalidOtpException;
import com.doublentrywallet.account_service.core.exceptions.RateLimitExceededException;
import com.doublentrywallet.account_service.core.exceptions.ValidationException;
import com.doublentrywallet.account_service.core.helper.AuthOtpHelper;
import com.doublentrywallet.account_service.core.helper.AuthOtpHelper.OtpData;
import com.doublentrywallet.account_service.core.model.request.AccountRequest;
import com.doublentrywallet.account_service.core.model.request.OtpVerifyRequest;
import com.doublentrywallet.account_service.core.model.request.RegistrationRequest;
import com.doublentrywallet.account_service.core.model.response.OtpSendResponse;
import com.doublentrywallet.account_service.core.model.response.ResponseStatus;
import com.doublentrywallet.account_service.core.repository.AccountRepository;
import com.doublentrywallet.account_service.core.repository.IdempotentRepository;
import com.doublentrywallet.account_service.core.repository.VerificationTokenRepository;
import com.doublentrywallet.account_service.core.service.AuthService;

import lombok.extern.slf4j.Slf4j;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
@Slf4j
public class AuthServiceImpl implements AuthService {

    @Value("${nameRegex}")
    private String nameRegex;

    @Value("${emailRegex}")
    private String emailRegex;

    @Value("${phoneRegex}")
    private String phoneRegex;

    // Repository interfaces
    private final AccountRepository accountRepository;
    private final VerificationTokenRepository verificationTokenRepository;
    private final IdempotentRepository idempotentRepository;

    private final ProcessRegistrationServiceImpl processRegistrationServiceImpl;

    // Helper classes
    private final AuthOtpHelper authOtpHelper;

    // Libraries import
    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper;
    private final PasswordEncoder passwordEncoder;

    public AuthServiceImpl(AccountRepository accountRepository,
            VerificationTokenRepository verificationTokenRepository,
            IdempotentRepository idempotentRepository,
            StringRedisTemplate stringRedisTemplate,
            ProcessRegistrationServiceImpl processRegistrationServiceImpl,
            AuthOtpHelper authOtpHelper,
            ObjectMapper objectMapper,
            PasswordEncoder passwordEncoder) {
        this.accountRepository = accountRepository;
        this.verificationTokenRepository = verificationTokenRepository;
        this.idempotentRepository = idempotentRepository;
        this.processRegistrationServiceImpl = processRegistrationServiceImpl;
        this.stringRedisTemplate = stringRedisTemplate;
        this.authOtpHelper = authOtpHelper;
        this.objectMapper = objectMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public ResponseStatus<OtpSendResponse> initialSetup(AccountRequest request) {
        List<String> errors = checkNamesValidation(request);
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }

        String rateLimitKey = CoreConstant.OTP_RATE_LIMIT.getValue() + ":" + request.phoneNumber();
        String payloadKey = rateLimitKey + ":payload";

        // 1. Increment rate limit counter with self-healing 5-minute TTL guard
        Long count = stringRedisTemplate.opsForValue().increment(rateLimitKey);
        Long ttlSeconds = stringRedisTemplate.getExpire(rateLimitKey);
        if ((count != null && count == 1) || (ttlSeconds != null && ttlSeconds == -1L)) {
            stringRedisTemplate.expire(rateLimitKey, Duration.ofMinutes(5));
        }

        // 2. Reject requests > 3 immediately in Redis (0 DB hits)
        if (count != null && count > 3) {
            Long remainingSeconds = stringRedisTemplate.getExpire(rateLimitKey);
            long retryAfter = (remainingSeconds != null && remainingSeconds > 0) ? remainingSeconds : 300L;
            throw new RateLimitExceededException("Too many OTP requests. Please try again after 5 minutes.");
        }

        // 3. Always check phone uniqueness on every allowed attempt
        boolean isPhoneNumberExists = accountRepository.existsByPhoneNumber(request.phoneNumber());
        if (isPhoneNumberExists) {
            throw new DuplicateException("Phone number already exists");
        }

        Map<String, String> payload = Map.of(
                "firstName", request.firstName(),
                "lastName", request.lastName(),
                "phoneNumber", request.phoneNumber(),
                "email", request.email() != null ? request.email() : null);

        String jsonPayload = objectMapper.writeValueAsString(payload);
        stringRedisTemplate.opsForValue().set(payloadKey, jsonPayload, Duration.ofMinutes(5));

        // 4. Generate OTP (HMAC-SHA256 bound to phoneNumber + REGISTRATION_OTP) and
        // save to verifications
        OtpData otpData = authOtpHelper.generateOtpKey(request.phoneNumber(), CoreConstant.REGISTRATION_OTP.getValue());

        VerificationToken verificationToken = VerificationToken.builder()
                .account(null)
                .authAction(CoreConstant.REGISTRATION_OTP.getValue())
                .status(CoreConstant.PENDING.getValue())
                .targetIdentifier(request.phoneNumber())
                .verificationHash(otpData.hash())
                .expiresAt(Instant.ofEpochSecond(otpData.expirationTime()))
                .build();
        VerificationToken savedToken = verificationTokenRepository.save(verificationToken);

        log.debug("Generated registration OTP for phone {}: {}", request.phoneNumber(), otpData.otp());

        OtpSendResponse otpResponse = new OtpSendResponse(
                savedToken.getId(),
                savedToken.getTargetIdentifier(),
                savedToken.getAuthAction(),
                otpData.expirationTime(),
                savedToken.getMaxAttempts());

        return ResponseStatus.<OtpSendResponse>builder()
                .status(HttpStatus.OK.getReasonPhrase())
                .statusCode(HttpStatus.OK.value())
                .message("OTP sent successfully")
                .data(otpResponse)
                .build();
    }

    private List<String> checkNamesValidation(AccountRequest request) {
        List<String> errors = new ArrayList<>();
        if (request == null) {
            errors.add("Request cannot be null");
            return errors;
        }

        if (request.firstName() == null || request.firstName().isBlank()) {
            errors.add("First name is required");
        } else {
            if (request.firstName().length() <= 2) {
                errors.add("First name must be above 2 characters long");
            }
            if (!Pattern.matches(nameRegex, request.firstName())) {
                errors.add("First name must contain only alphabetical characters");
            }
        }

        if (request.lastName() != null && !request.lastName().isBlank()) {
            if (request.lastName().length() <= 2) {
                errors.add("Last name must be above 2 characters long");
            }
            if (!Pattern.matches(nameRegex, request.lastName())) {
                errors.add("Last name must contain only alphabetical characters");
            }
        }

        if (request.email() != null && !request.email().isBlank() && !Pattern.matches(emailRegex, request.email())) {
            errors.add("Email is invalid");
        }

        if (request.phoneNumber() == null || request.phoneNumber().isBlank()) {
            errors.add("Phone number is required");
        } else if (!Pattern.matches(phoneRegex, request.phoneNumber())) {
            errors.add("Phone number is invalid");
        }

        return errors;
    }

    @Override
    public ResponseStatus<Map<String, String>> verifyOtp(OtpVerifyRequest otpVerifyRequest, HttpHeaders httpHeaders) {
        // Retrieve hardware info details
        String hardwareId = httpHeaders.getFirst("Dle-Device-HardwareId");

        // Get latest verfication code from db
        VerificationToken verificationToken = verificationTokenRepository
                .findLatestVerificationToken(otpVerifyRequest.verificationId(), otpVerifyRequest.phoneNumber())
                .orElseThrow(() -> new InvalidOtpException("Invalid or already verification request"));

        if (!CoreConstant.PENDING.getValue().equals(verificationToken.getStatus())) {
            throw new InvalidOtpException("Verification token is no longer active");
        }

        // First verify the expiration of the token
        if (Instant.now().isAfter(verificationToken.getExpiresAt())) {
            verificationToken.setStatus(CoreConstant.EXPIRED.getValue());
            verificationTokenRepository.save(verificationToken);
            throw new ValidationException("OTP has expired. Please try again");
        }

        // check verification
        Boolean verified = authOtpHelper.verifyOtp(otpVerifyRequest.phoneNumber(),
                CoreConstant.REGISTRATION_OTP.getValue(),
                otpVerifyRequest.otp(),
                verificationToken.getExpiresAt().getEpochSecond(), verificationToken.getVerificationHash());

        if (verified == null || !verified) {
            int maxAttempts = verificationToken.getMaxAttempts();
            int attempts = (verificationToken.getAttemptsCount() == null ? 0 : verificationToken.getAttemptsCount())
                    + 1;
            verificationToken.setAttemptsCount(attempts);

            if (attempts >= maxAttempts) {
                verificationToken.setStatus(CoreConstant.MAX_ATTEMPTS_EXCEEDED.getValue());
                verificationTokenRepository.save(verificationToken);
                throw new InvalidOtpException("Maximum OTP attempts exceeded. Please request a new OTP.");
            }

            verificationTokenRepository.save(verificationToken);
            throw new InvalidOtpException("Invalid OTP. Remaining attempts: " + (maxAttempts - attempts));
        }
        String rateLimitKey = CoreConstant.OTP_RATE_LIMIT.getValue() + ":" + otpVerifyRequest.phoneNumber();
        String otpPayloadKey = rateLimitKey + ":payload";
        String initialFormJson = stringRedisTemplate.opsForValue().get(otpPayloadKey);

        if (initialFormJson == null) {
            throw new ValidationException("Registration session expired. Please restart signup.");
        }

        verificationToken.setStatus(CoreConstant.CONSUMED.getValue());
        verificationToken.setConsumedAt(Instant.now());
        verificationTokenRepository.save(verificationToken);

        stringRedisTemplate.delete(List.of(rateLimitKey, otpPayloadKey));

        Map<String, String> registrationSession = objectMapper.readValue(initialFormJson, new TypeReference<>() {
        });
        registrationSession.put("verificationId", verificationToken.getId().toString());
        registrationSession.put("hardwareId", hardwareId);

        String registrationToken = UUID.randomUUID().toString();
        String regRedisKey = CoreConstant.REGISTRATION_TOKEN.getValue() + registrationToken;

        long ttlSeconds = 600;
        stringRedisTemplate.opsForValue().set(
                regRedisKey,
                objectMapper.writeValueAsString(registrationSession),
                Duration.ofSeconds(ttlSeconds));

        Instant expiresAt = Instant.now().plusSeconds(ttlSeconds);

        long bufferSeconds = 20; // Safety margin for slow network
        long remainingSeconds = Math.max(0, Duration.between(Instant.now(), expiresAt).getSeconds() - bufferSeconds);

        Map<String, String> responseData = Map.of(
                "registrationToken", registrationToken,
                "expiresInSeconds", String.valueOf(remainingSeconds));
        // limits but 570
        // is buffered
        // (600 - 30
        // buffer) to
        // avoid clocking
        // issues

        return ResponseStatus.<Map<String, String>>builder()
                .statusCode(HttpStatus.OK.value())
                .status(HttpStatus.OK.getReasonPhrase())
                .message("OTP verified successfully")
                .data(responseData)
                .build();
    }

    @Override
    public ResponseStatus<?> register(String regToken, RegistrationRequest registrationRequest,
            HttpHeaders httpHeaders) {
        log.info("Registration account has started - {}, AuthService Implementation", regToken);
        String hardwareId = httpHeaders.getFirst("Dle-Device-HardwareId");
        String deviceName = httpHeaders.getFirst("Dle-Device-name");
        String osType = httpHeaders.getFirst("Dle-Device-OsType");
        String osVersion = httpHeaders.getFirst("Dle-Device-OsVersion");
        String idempotentKey = httpHeaders.getFirst("Dle-Reg-Idem-Key");

        String mpin = registrationRequest.mpin();
        if (mpin == null || mpin.isBlank()) {
            throw new ValidationException("Please provide the mpin to create your account");
        }

        String regRedisKey = CoreConstant.REGISTRATION_TOKEN.getValue() + regToken;
        if (regToken == null || regToken.isBlank() || !stringRedisTemplate.hasKey(regRedisKey)) {
            throw new ValidationException("Registration Token is invalid or empty. Please request for token");
        }
        Map<String, String> regSession = objectMapper.readValue(
                stringRedisTemplate.opsForValue().get(regRedisKey),
                new TypeReference<Map<String, String>>() {
                });

        String storedHardwareId = regSession.get("hardwareId");
        if (!Objects.equals(storedHardwareId, hardwareId)) {
            throw new ValidationException(
                    "This device doesn't match the one used to verify your OTP. Please complete registration on your original device or request a new OTP.");
        }

        regSession.put("hardwareId", hardwareId);
        regSession.put("deviceName", deviceName);
        regSession.put("osType", osType);
        regSession.put("osVersion", osVersion);

        // Receiving the idem-key;
        Optional<Idempotent> op = idempotentRepository.findByPhoneNumberAndIdemKey(regSession.get("phoneNumber"),
                idempotentKey);
        
        // if(op.isPresent()) {
        //     if(op.get().getIdempotentStatus() == IdempotentStatusConstant.PROCESS) {

        //     }
        // }

        String mpinHash = passwordEncoder.encode(registrationRequest.mpin());
        Idempotent idempotent = null;
        AtomicBoolean isFailed = new AtomicBoolean(false);
        AtomicBoolean isCompleted = new AtomicBoolean(false);
        AtomicInteger attempts = new AtomicInteger(1);
        AtomicInteger maxAttempts = new AtomicInteger(3);
        if (op.isEmpty()) {
            idempotent = Idempotent.builder()
                    .idempotentKey(idempotentKey)
                    .phoneNumber(regSession.get("phoneNumber"))
                    .idempotentStatus(IdempotentStatusConstant.PROCESS)
                    .build();
        } else idempotent = op.get();
        
        while(true) {
            try {
                processRegistrationServiceImpl.processRegistration(regSession, idempotent, mpinHash, isCompleted);
                break;
            } catch(TransactionException | TransientDataAccessException tx) {
                if(attempts.get() >= maxAttempts.get()) {
                    throw tx;
                }
                attempts.compareAndSet(attempts.get(), attempts.get()+1);
            }
        }

        if (isCompleted.get()) {
            idempotent.setIdempotentStatus(IdempotentStatusConstant.COMPLETED);
        }
        try {
            idempotentRepository.save(idempotent);
        } catch (TransactionException tx) {
            throw new TransactionException("Idempotent key is invalid, please try again with new key");
        } 

        Map<String, Object> meta = new HashMap<>();
        String name = regSession.get("firstName") + ' ' + regSession.get("lastName");
        meta.put("name", name);
        meta.put("phoneNumber", regSession.get("phoneNumber"));

        log.info("Registered Account successfully: AuthService Implementation");
        return ResponseStatus.<String>builder()
                .status(HttpStatus.CREATED.getReasonPhrase())
                .statusCode(HttpStatus.CREATED.value())
                .data("Account Registered Successfully.")
                .meta(meta)
                .build();
    }

    public static void updateIdempotent(Idempotent idempotent, IdempotentStatusConstant code) {
        try {
            idempotent.setIdempotentStatus(code);
        } catch(Exception ex) {

        }
    }

}
