package com.doublentrywallet.account_service.core.model.response;

public record RegistrationSessionResponse(
String firstName, 
String lastName, 
String phoneNumber, 
String email, 
String verificationId, 
String hardwareId 
) { 
    // private RegistrationSessionResponse setValues(String firstName, String lastName, String phone) {
        
    // }
}
