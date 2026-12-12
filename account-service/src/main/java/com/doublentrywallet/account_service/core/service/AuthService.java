package com.doublentrywallet.account_service.core.service;

import org.springframework.http.HttpHeaders;

import com.doublentrywallet.account_service.core.model.request.AccountRequest;
import com.doublentrywallet.account_service.core.model.request.OtpVerifyRequest;
import com.doublentrywallet.account_service.core.model.response.OtpSendResponse;
import com.doublentrywallet.account_service.core.model.response.ResponseStatus;

public interface AuthService {
    ResponseStatus<OtpSendResponse> initialSetup(AccountRequest request);
    ResponseStatus<?> verifyOtp(OtpVerifyRequest otpVerifyRequest, HttpHeaders httpHeaders);
}
