package com.doublentrywallet.account_service.core.model.request;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
// cannot be record because it is not final even without this our values can get back to default values
public class AccountInfoRequest {
    private String accountType;
    private String accountStatus;
    private boolean biometricActivation;
}
