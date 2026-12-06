package com.doublentrywallet.account_service.core.controller;

import org.apache.hc.core5.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.doublentrywallet.account_service.core.model.request.AccountRequest;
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
    

    // @PostMapping("/register")
    // public String registerAccount(@RequestBody AccountRequest accountRequest) {
    //     log.info("Account registration has started: Auth Controller");
    //     ResponseStatus<?> rs = authService.registerAccount(accountRequest);
    //     return null;
    // }

    @PostMapping("/otp/send")
    public ResponseEntity<ResponseStatus<?>> initialSetup(@RequestBody AccountRequest accountRequest) {
        log.info("Initial setup has started: Auth Controller");
        ResponseStatus<?> rs = authService.initialSetup(accountRequest);
        log.info("Initial setup has completed: Auth Controller");
        return ResponseEntity.status(HttpStatusCode.valueOf(rs.getStatusCode())).body(rs);
    }
}
