package com.recipi.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class AppPropertiesTest {

    @ParameterizedTest
    @CsvSource({
        "http://localhost:3000, http://localhost:3000",
        "http://localhost:3000/, http://localhost:3000",
        "' https://Recipi.App/ ', https://recipi.app",
        "HTTPS://recipi.app:8443, https://recipi.app:8443",
    })
    void normalisesWebOriginToSchemeHostPort(String configured, String expected) {
        assertThat(new AppProperties(configured, true, null).webOrigin()).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "localhost:3000",
                "ftp://recipi.app",
                "https://recipi.app/app",
                "https://recipi.app?x=1",
                "https://recipi.app#top",
                "https://user@recipi.app",
                "https:///nohost",
            })
    void rejectsValuesThatAreNotAnOrigin(String configured) {
        assertThatThrownBy(() -> new AppProperties(configured, true, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("recipi.web-origin");
    }
}
