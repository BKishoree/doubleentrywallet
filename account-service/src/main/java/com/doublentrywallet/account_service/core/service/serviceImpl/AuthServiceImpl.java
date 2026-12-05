package com.doublentrywallet.account_service.core.service.serviceImpl;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.doublentrywallet.account_service.core.constant.CredentialTypeConstant;
import com.doublentrywallet.account_service.core.entity.Account;
import com.doublentrywallet.account_service.core.entity.AccountIdentity;
import com.doublentrywallet.account_service.core.exceptions.DuplicateException;
import com.doublentrywallet.account_service.core.exceptions.ValidationException;
import com.doublentrywallet.account_service.core.helper.ExceptionHelper;
import com.doublentrywallet.account_service.core.model.request.AccountRequest;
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

    private final AccountRepository accountRepository;
    private final AccountIdentityRepository accountIdentityRepository;
    
    private final ExceptionHelper exceptionHelper;

    public AuthServiceImpl(AccountRepository accountRepository,
        AccountIdentityRepository accountIdentityRepository,
        ExceptionHelper exceptionHelper
    ) {
        this.accountRepository = accountRepository;
        this.accountIdentityRepository = accountIdentityRepository;
        this.exceptionHelper = exceptionHelper;
    }

    @Override
    public ResponseStatus<?> registerAccount(AccountRequest request) {
        /*
        Before that check validation of 
        1.firstName and lastName follows alphabetical 
        dont have numeric, special characters and length above 2 characters
        2.email is optional contains alphanumeric, must contain @ with company domain 
        such as gmail.com, gmail.in. endevoi.co and can be duplicated with other accounts
        3. phone number must not be duplicate, do not alphabetics or special characters and
        length above or equal to 5
        4. phone code is on hold and major factor for fintech application especially for p2p developement;
        Step -1: Register the user information into the database;
         make sure the account is registered;
        Step -2: Create an identity for the user and store it into the database;
        */
       ResponseStatus<?> response = new ResponseStatus<>();
       List<String> errors = checkNamesValidation(request);
       if(errors.size() > 0) {
            throw new ValidationException(errors);
       }
       try {
        
        boolean isPhoneNumberExists = accountRepository.existsByPhoneNumber(request.phoneNumber());
        boolean isRegistered = accountRepository.authenticateAccountRegistration(request.phoneNumber())
        if(isPhoneNumberExists && isRegistered) {
            throw new DuplicateException("Phone number already exists and registered");
        } else if(isPhoneNumberExists && !isRegistered) {

        } else {

            Account account = Account.builder()
                        .firstName(request.firstName())
                        .lastName(request.lastName())
                        .email(request.email())
                        .phoneNumber(request.phoneNumber())
                        .build();
        Account output = accountRepository.save(account);
        }
        



       } catch (ValidationException ex) {
            log.error("Validation error occurred: {}", String.valueOf(HttpStatus.BAD_REQUEST.value()));
            response = exceptionHelper.multipleErrorResponses(
                    "error",
                    String.valueOf(HttpStatus.BAD_REQUEST.value()),
                    ex.getMessage(),
                    errors
            );
       } catch (DuplicateException ex) {
            log.error("Duplicate error occurred: {}", String.valueOf(HttpStatus.CONFLICT.value()));
            response = exceptionHelper.errorResponseStructure(
                    "error",
                    String.valueOf(HttpStatus.CONFLICT.value()),
                    ex.getMessage()
            );
       } catch (Exception ex) {
            log.error("An unexpected error occurred: {}", ex.getMessage());
            response = exceptionHelper.errorResponseStructure(
                    "error",
                    String.valueOf(HttpStatus.INTERNAL_SERVER_ERROR.value()),
                    "An unexpected error occurred"
            );
       }
       return response;
    }


    private static boolean generateIdentity(Account account, CredentialTypeConstant credentialType) {
        // Generate a unique identity for the account:
        AccountIdentity identity = new AccountIdentity();
        // Set crediential type, device id, 
        // For mpin
        identity.setAccount(account);
        identity.setCredentialType(credentialType);
        // For mpin, no need of device_id
        identity.setDevice(null);
        // for login 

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

                if (!request.phoneNumber().isBlank() && !Pattern.matches(phoneRegex, request.phoneNumber())) {
                    errors.add("Phone number is invalid");
                }
        }
        return errors;
    }
    
}
