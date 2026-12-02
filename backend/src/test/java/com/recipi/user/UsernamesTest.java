package com.recipi.user;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class UsernamesTest {

    @Test
    void lowercasesAndTrims() {
        assertThat(Usernames.normalize("Alex")).isEqualTo("alex");
        assertThat(Usernames.normalize("  SAM_Lee ")).isEqualTo("sam_lee");
        assertThat(Usernames.normalize(null)).isNull();
    }

    @Test
    void lowercasesIndependentlyOfDefaultLocale() {
        java.util.Locale previous = java.util.Locale.getDefault();
        try {
            java.util.Locale.setDefault(java.util.Locale.forLanguageTag("tr"));
            assertThat(Usernames.normalize("IAN")).isEqualTo("ian");
        } finally {
            java.util.Locale.setDefault(previous);
        }
    }

    @Test
    void validatesPatternAfterNormalisation() {
        assertThat(Usernames.isValid(Usernames.normalize("Alex"))).isTrue();
        assertThat(Usernames.isValid("a_1")).isTrue();
        assertThat(Usernames.isValid("x".repeat(20))).isTrue();
        assertThat(Usernames.isValid(Usernames.normalize("ad min"))).isFalse();
        assertThat(Usernames.isValid("ab")).isFalse();
        assertThat(Usernames.isValid("x".repeat(21))).isFalse();
        assertThat(Usernames.isValid("alex!")).isFalse();
        assertThat(Usernames.isValid("élan")).isFalse();
    }

    @Test
    void knowsReservedNames() {
        assertThat(ReservedUsernames.isReserved("admin")).isTrue();
        assertThat(ReservedUsernames.isReserved("settings")).isTrue();
        assertThat(ReservedUsernames.isReserved("search")).isTrue();
        assertThat(ReservedUsernames.isReserved("alex")).isFalse();
    }
}
