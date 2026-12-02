package com.recipi.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Daily: deletes refresh tokens that expired more than 7 days ago (08-security.md). */
@Component
public class RefreshTokenCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenCleanupJob.class);

    private final AuthService auth;

    public RefreshTokenCleanupJob(AuthService auth) {
        this.auth = auth;
    }

    @Scheduled(cron = "0 17 3 * * *", zone = "UTC")
    public void run() {
        int deleted = auth.deleteExpiredRefreshTokens();
        log.info("Deleted {} expired refresh token(s)", deleted);
    }
}
