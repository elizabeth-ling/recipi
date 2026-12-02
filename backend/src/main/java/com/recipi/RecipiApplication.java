package com.recipi;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;

// No in-memory user (and no generated password in the log): auth is JWT only.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class RecipiApplication {

    public static void main(String[] args) {
        SpringApplication.run(RecipiApplication.class, args);
    }
}
