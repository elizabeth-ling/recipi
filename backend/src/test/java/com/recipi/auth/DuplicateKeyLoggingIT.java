package com.recipi.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.recipi.support.IntegrationTest;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * A concurrent duplicate signup passes the exists-check and hits {@code users_email_uk} on insert.
 * Neither Hibernate's SQL error log nor the exception (logged by the global handler when unmapped)
 * may contain the email (AGENTS.md: never log emails).
 */
@ExtendWith(OutputCaptureExtension.class)
class DuplicateKeyLoggingIT extends IntegrationTest {

    @Test
    void uniqueViolationOnEmailDoesNotExposeTheEmail(CapturedOutput output) {
        String local = "race" + UUID.randomUUID().toString().substring(0, 8);
        String email = local + "@example.com";
        testData.user(local + "a", email, "First");

        DataIntegrityViolationException e =
                catchThrowableOfType(
                        DataIntegrityViolationException.class,
                        () -> testData.user(local + "b", email, "Second"));

        assertThat(e).isNotNull();
        assertThat(stackTrace(e)).contains("users_email_uk").doesNotContain(local);
        assertThat(output.getAll()).doesNotContain(local);
    }

    private static String stackTrace(Throwable e) {
        StringWriter out = new StringWriter();
        e.printStackTrace(new PrintWriter(out));
        return out.toString();
    }
}
