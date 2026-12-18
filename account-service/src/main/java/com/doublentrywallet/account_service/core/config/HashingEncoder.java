package com.doublentrywallet.account_service.core.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class HashingEncoder {

    private final static int LOG_FACTOR = 12;

    @Bean PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(LOG_FACTOR);
    }
}
