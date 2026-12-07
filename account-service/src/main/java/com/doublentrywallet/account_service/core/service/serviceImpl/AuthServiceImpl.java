package com.doublentrywallet.account_service.core.service.serviceImpl;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.doublentrywallet.account_service.core.constant.CoreConstant;
import com.doublentrywallet.account_service.core.entity.VerificationToken;
import com.doublentrywallet.account_service.core.exceptions.DuplicateException;
import com.doublentrywallet.account_service.core.exceptions.RateLimitExceededException;
import com.doublentrywallet.account_service.core.exceptions.ValidationException;
import com.doublentrywallet.account_service.core.helper.AuthOtpHelper;
import com.doublentrywallet.account_service.core.helper.AuthOtpHelper.OtpData;
import com.doublentrywallet.account_service.core.model.request.AccountRequest;
import com.doublentrywallet.account_service.core.model.response.OtpSendResponse;
import com.doublentrywallet.account_service.core.model.response.ResponseStatus;
import com.doublentrywallet.account_service.core.repository.AccountRepository;
import com.doublentrywallet.account_service.core.repository.VerificationTokenRepository;
import com.doublentrywallet.account_service.core.service.AuthService;

import lombok.extern.slf4j.Slf4j;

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

    // Helper classes
    private final AuthOtpHelper authOtpHelper;

    // Libraries import
    private final StringRedisTemplate stringRedisTemplate;

    public AuthServiceImpl(AccountRepository accountRepository,
            VerificationTokenRepository verificationTokenRepository,
            StringRedisTemplate stringRedisTemplate,
            AuthOtpHelper authOtpHelper) {
        this.accountRepository = accountRepository;
        this.verificationTokenRepository = verificationTokenRepository;
        this.stringRedisTemplate = stringRedisTemplate;
        this.authOtpHelper = authOtpHelper;
    }

    @Override
    public ResponseStatus<?> initialSetup(AccountRequest request) {
        /*
         * Before that check validation of
         * 1.firstName and lastName follows alphabetical
         * dont have numeric, special characters and length above 2 characters
         * 2.email is optional contains alphanumeric, must contain @ with company domain
         * such as gmail.com, gmail.in. endevoi.co and can be duplicated with other
         * accounts
         * 3. phone number must not be duplicate, do not alphabetics or special
         * characters and
         * length above or equal to 5
         * 4. phone code is on hold and major factor for fintech application especially
         * for p2p developement;
         * Step -1: Register the user information into the database;
         * make sure the account is registered;
         * Step -2: Create an identity for the user and store it into the database;
         */
        List<String> errors = checkNamesValidation(request);
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }

        String rateLimitKey = CoreConstant.OTP_RATE_LIMIT.getValue() + ":" + request.phoneNumber();

        // 1. Increment rate limit counter with self-healing 5-minute TTL guard
        Long count = stringRedisTemplate.opsForValue().increment(rateLimitKey);
        Long ttlSeconds = stringRedisTemplate.getExpire(rateLimitKey);
        if ((count != null && count == 1) || (ttlSeconds != null && ttlSeconds == -1L)) {
            stringRedisTemplate.expire(rateLimitKey, Duration.ofMinutes(5));
        }

        // 2. Reject requests > 3 immediately in Redis (0 DB hits)
        if (count != null && count > 3) {
            throw new RateLimitExceededException("Too many OTP requests. Please try again after 5 minutes.");
        }

        // 3. Always check phone uniqueness on every allowed attempt
        boolean isPhoneNumberExists = accountRepository.existsByPhoneNumber(request.phoneNumber());
        if (isPhoneNumberExists) {
            throw new DuplicateException("Phone number already exists");
        }

        // 4. Generate OTP (HMAC-SHA256 bound to phoneNumber + REGISTRATION_OTP) and save to verifications
        OtpData otpData = authOtpHelper.generateOtpKey(request.phoneNumber(), "REGISTRATION_OTP");

        VerificationToken verificationToken = VerificationToken.builder()
                .account(null)
                .authAction("REGISTRATION_OTP")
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

}
