package com.doublentrywallet.account_service.core.service;

import com.doublentrywallet.account_service.core.model.request.AccountRequest;
import com.doublentrywallet.account_service.core.model.response.ResponseStatus;

public interface AuthService {
    ResponseStatus<?> registerAccount(AccountRequest request);
}
