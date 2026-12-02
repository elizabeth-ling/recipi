package com.recipi.support;

import com.recipi.user.User;
import com.recipi.user.UserRepository;
import java.time.Clock;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Builders that write straight to the database (no API calls, so no rate limits). Every user
 * created here has the password {@link #PASSWORD}.
 */
@Component
public class TestData {

    public static final String PASSWORD = "plum tart on sunday";

    private static final AtomicInteger SEQ = new AtomicInteger();
    private static volatile String passwordHash;

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public TestData(UserRepository users, PasswordEncoder encoder, Clock clock) {
        this.users = users;
        this.encoder = encoder;
        this.clock = clock;
    }

    public User user() {
        return user(
                "user"
                        + SEQ.incrementAndGet()
                        + "_"
                        + UUID.randomUUID().toString().substring(0, 6));
    }

    public User user(String username) {
        return user(username, username + "@example.com", "Test " + username);
    }

    public User user(String username, String email, String displayName) {
        User user = new User(email, username, displayName, hash(), clock.instant());
        return users.saveAndFlush(user);
    }

    private String hash() {
        if (passwordHash == null) {
            passwordHash = encoder.encode(PASSWORD);
        }
        return passwordHash;
    }
}
