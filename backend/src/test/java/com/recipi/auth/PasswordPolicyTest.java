package com.recipi.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.recipi.common.ApiException.FieldError;
import java.util.List;
import org.junit.jupiter.api.Test;

class PasswordPolicyTest {

    private final PasswordPolicy policy = new PasswordPolicy();

    @Test
    void acceptsLongUncommonPassword() {
        assertThat(policy.check("correct horse battery", "alex", "alex@example.com")).isEmpty();
    }

    @Test
    void rejectsShorterThanTenCharacters() {
        assertThat(messages(policy.check("short1234", "alex", "a@example.com")))
                .containsExactly("must be between 10 and 128 characters");
    }

    @Test
    void acceptsExactlyTenAndExactly128Characters() {
        assertThat(policy.check("plumtart19", "alex", "a@example.com")).isEmpty();
        assertThat(policy.check("p".repeat(127) + "q", "alex", "a@example.com")).isEmpty();
    }

    @Test
    void rejectsLongerThan128Characters() {
        assertThat(policy.check("x".repeat(129), "alex", "a@example.com")).hasSize(1);
    }

    @Test
    void countsCodePointsNotUtf16Units() {
        // Ten emoji are 20 UTF-16 units but 10 characters.
        assertThat(policy.check("🍅".repeat(10), "alex", "a@example.com")).isEmpty();
    }

    @Test
    void rejectsCommonPasswordsCaseInsensitively() {
        assertThat(messages(policy.check("1234567890", "alex", "a@example.com")))
                .containsExactly("is too common");
        assertThat(messages(policy.check("QwertyUIOP", "alex", "a@example.com")))
                .containsExactly("is too common");
        assertThat(policy.isCommon("basketball")).isTrue();
    }

    @Test
    void rejectsPasswordEqualToUsernameOrEmail() {
        assertThat(messages(policy.check("longusername", "longusername", "a@example.com")))
                .containsExactly("must not be your username or email");
        assertThat(messages(policy.check("Alex@Example.com", "alex", "alex@example.com")))
                .containsExactly("must not be your username or email");
    }

    @Test
    void reportsErrorsOnPasswordField() {
        assertThat(policy.check("1234567890", "alex", "a@example.com"))
                .extracting(FieldError::field)
                .containsOnly("password");
    }

    private static List<String> messages(List<FieldError> errors) {
        return errors.stream().map(FieldError::message).toList();
    }
}
