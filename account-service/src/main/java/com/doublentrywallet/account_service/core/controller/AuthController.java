package com.doublentrywallet.account_service.core.controller;


import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.doublentrywallet.account_service.core.model.request.AccountRequest;
import com.doublentrywallet.account_service.core.model.request.OtpVerifyRequest;
import com.doublentrywallet.account_service.core.model.request.RegistrationRequest;
import com.doublentrywallet.account_service.core.model.response.OtpSendResponse;
import com.doublentrywallet.account_service.core.model.response.ResponseStatus;
import com.doublentrywallet.account_service.core.service.AuthService;

import lombok.extern.slf4j.Slf4j;

@RestController
@Slf4j
@RequestMapping("/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController (
        AuthService authService
    ) {
        this.authService = authService;
    }

    @PostMapping("/otp/send")
    public ResponseEntity<ResponseStatus<OtpSendResponse>> initialSetup(@RequestBody AccountRequest accountRequest) {
        log.info("Initial setup has started: Auth Controller");
        ResponseStatus<OtpSendResponse> rs = authService.initialSetup(accountRequest);
        log.info("Initial setup has completed: Auth Controller");
        return ResponseEntity.status(HttpStatusCode.valueOf(rs.getStatusCode())).body(rs);
    }

    @PostMapping("/otp/verify")
    public ResponseEntity<ResponseStatus<Map<String, String>>> verifyOtp(@RequestBody OtpVerifyRequest otpVerifyRequest, 
        @RequestHeader HttpHeaders httpHeaders
    ) {
        log.info("Verification otp method has started: Auth Controller");
        ResponseStatus<Map<String, String>> rs = authService.verifyOtp(otpVerifyRequest, httpHeaders);
        log.info("Verification otp method has completed: Auth Controller");
        return ResponseEntity.status(HttpStatusCode.valueOf(rs.getStatusCode())).body(rs);
    }

    @PostMapping("/reg/{reg_token}")
    public ResponseEntity<ResponseStatus<?>> register(@PathVariable("reg_token") String regToken, 
        @RequestBody RegistrationRequest registrationRequest, @RequestHeader HttpHeaders httpHeaders) {
        log.info("Registration method has started: Auth Controller");
        ResponseStatus<?> rs = authService.register(regToken, registrationRequest, httpHeaders);
        log.info("Registration method has completed: Auth Controller");
        return ResponseEntity.status(HttpStatusCode.valueOf(rs.getStatusCode())).body(rs);
    }
}
