package com.doublentrywallet.account_service.core.service.serviceImpl;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.doublentrywallet.account_service.core.constant.CoreConstant;
import com.doublentrywallet.account_service.core.constant.CredentialTypeConstant;
import com.doublentrywallet.account_service.core.entity.Account;
import com.doublentrywallet.account_service.core.entity.AccountIdentity;
import com.doublentrywallet.account_service.core.entity.VerificationToken;
import com.doublentrywallet.account_service.core.exceptions.DuplicateException;
import com.doublentrywallet.account_service.core.exceptions.RateLimitExceededException;
import com.doublentrywallet.account_service.core.exceptions.ValidationException;
import com.doublentrywallet.account_service.core.helper.AuthOtpHelper;
import com.doublentrywallet.account_service.core.helper.ExceptionHelper;
import com.doublentrywallet.account_service.core.helper.AuthOtpHelper.OtpData;
import com.doublentrywallet.account_service.core.model.request.AccountRequest;
import com.doublentrywallet.account_service.core.model.request.VerificationTokenRepository;
import com.doublentrywallet.account_service.core.model.response.ResponseStatus;
import com.doublentrywallet.account_service.core.repository.AccountIdentityRepository;
import com.doublentrywallet.account_service.core.repository.AccountRepository;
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
    private final AccountIdentityRepository accountIdentityRepository;
    private final VerificationTokenRepository verificationTokenRepository;
    
    //Helper classes
    private final AuthOtpHelper authOtpHelper;
    private final ExceptionHelper exceptionHelper;

    // Libraries import
    private final StringRedisTemplate stringRedisTemplate;

    public AuthServiceImpl(AccountRepository accountRepository,
            AccountIdentityRepository accountIdentityRepository, 
            VerificationTokenRepository verificationTokenRepository, 
            StringRedisTemplate stringRedisTemplate, 
            AuthOtpHelper authOtpHelper, 
            ExceptionHelper exceptionHelper) {
        this.accountRepository = accountRepository;
        this.accountIdentityRepository = accountIdentityRepository;
        this.verificationTokenRepository = verificationTokenRepository;
        this.stringRedisTemplate = stringRedisTemplate;
        this.authOtpHelper = authOtpHelper;
        this.exceptionHelper = exceptionHelper;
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
        ResponseStatus<?> response = new ResponseStatus<>();
        List<String> errors = checkNamesValidation(request);
        if (errors.size() > 0) {
            throw new ValidationException(errors);
        }
        try {

            String rateLimitKey = CoreConstant.OTP_RATE_LIMIT.getValue() + ":" + request.phoneNumber();
            String otpKey = CoreConstant.OTP_PREFIX.getValue() + ":" + request.phoneNumber();

            // Check otp count for rate limit
            Long count = stringRedisTemplate.opsForValue().increment(rateLimitKey);

            // Check if the OTP key exists in Redis
            if (count != null && count == 1) {
                stringRedisTemplate.expire(rateLimitKey, Duration.ofMinutes(1));

                boolean isPhoneNumberExists = accountRepository.existsByPhoneNumber(request.phoneNumber());
                if (isPhoneNumberExists) {
                    throw new DuplicateException("Phone number already exists");
                }
            }

            // 3. Reject requests 4 through 100 immediately in memory/Redis (0 DB hits)
            if (count != null && count > 3) {
                throw new RateLimitExceededException("Too many OTP requests. Please try again after 5 minutes.");
            }

            // Generate OTP and store it in Redis with a 5-minute expiration
            OtpData otpData = authOtpHelper.generateOtpKey(otpKey);

            // Save creation otp in verifications
            VerificationToken verificationToken = VerificationToken.builder()
                                                    .acc


        } catch (ValidationException ex) {
            log.error("Validation error occurred: {}", String.valueOf(HttpStatus.BAD_REQUEST.value()));
            response = exceptionHelper.multipleErrorResponses(
                    HttpStatus.BAD_REQUEST.getReasonPhrase(),
                    HttpStatus.BAD_REQUEST.value(),
                    ex.getMessage(),
                    errors);
        } catch (DuplicateException ex) {
            log.error("Duplicate error occurred: {}", String.valueOf(HttpStatus.CONFLICT.value()));
            response = exceptionHelper.errorResponseStructure(
                    HttpStatus.CONFLICT.getReasonPhrase(),
                    HttpStatus.CONFLICT.value(),
                    ex.getMessage());
        } catch (RateLimitExceededException ex) {
            log.error("Rate limit exceeded error occurred: {}", String.valueOf(HttpStatus.TOO_MANY_REQUESTS.value()));
            response = exceptionHelper.errorResponseStructure(
                    HttpStatus.TOO_MANY_REQUESTS.getReasonPhrase(),
                    HttpStatus.TOO_MANY_REQUESTS.value(),
                    ex.getMessage());
        } catch (Exception ex) {
            log.error("An unexpected error occurred: {}", String.valueOf(HttpStatus.INTERNAL_SERVER_ERROR.value()));
            response = exceptionHelper.errorResponseStructure(
                    HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase(),
                    HttpStatus.INTERNAL_SERVER_ERROR.value(),
                    "An unexpected error occurred. Please try again later.");
        }
        return response;
    }

    private List<String> checkNamesValidation(AccountRequest request) {
        List<String> errors = new ArrayList<>();
        if (request == null) {
            errors.add("Request cannot be null");
        } else {
            if (request.firstName() == null || request.firstName().isBlank() || request.firstName().length() <= 2) {
                errors.add("First name is required and must be at above 2 characters long");
            }
            if (!Pattern.matches(nameRegex, request.firstName())) {
                errors.add("First name must contain only alphabetical characters");
            }
            if (request.lastName() == null || request.lastName().isBlank() || request.lastName().length() <= 2) {
                errors.add("Last name is optional and if and so must be at above 2 characters long");
            }
            if (!Pattern.matches(nameRegex, request.lastName())) {
                errors.add("Last name must contain only alphabetical characters");
            }

            if (!request.email().isBlank() && !Pattern.matches(emailRegex, request.email())) {
                errors.add("Email is invalid");
            }

            if (!phoneNumber.isBlank() && !Pattern.matches(phoneRegex, phoneNumber)) {
                errors.add("Phone number is invalid");
            }
        }
        return errors;
    }

}
