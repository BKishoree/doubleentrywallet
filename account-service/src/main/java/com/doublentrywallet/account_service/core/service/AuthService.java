package com.doublentrywallet.account_service.core.service;

import java.util.Map;

import org.springframework.http.HttpHeaders;

import com.doublentrywallet.account_service.core.model.request.AccountRequest;
import com.doublentrywallet.account_service.core.model.request.OtpVerifyRequest;
import com.doublentrywallet.account_service.core.model.request.RegistrationRequest;
import com.doublentrywallet.account_service.core.model.response.OtpSendResponse;
import com.doublentrywallet.account_service.core.model.response.ResponseStatus;

public interface AuthService {
    ResponseStatus<OtpSendResponse> initialSetup(AccountRequest request);
    ResponseStatus<Map<String, String>> verifyOtp(OtpVerifyRequest otpVerifyRequest, HttpHeaders httpHeaders);
    ResponseStatus<?> register(String regToken, RegistrationRequest registrationRequest, HttpHeaders httpHeaders);
}
