package com.recipi.common;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.deser.std.StringDeserializer;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import java.io.IOException;
import java.text.Normalizer;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * JSON conventions from 03-api-contract.md and 08-security.md: timestamps as ISO-8601 UTC with
 * milliseconds and {@code Z}; every incoming string normalised to NFC, and strings containing NUL
 * rejected as {@code MALFORMED_REQUEST}. Trimming is per field (passwords are never trimmed).
 */
@Configuration
public class JacksonConfig {

    static final DateTimeFormatter INSTANT_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);

    @Bean
    Jackson2ObjectMapperBuilderCustomizer recipiJackson() {
        SimpleModule module = new SimpleModule("recipi");
        module.addSerializer(Instant.class, new MillisInstantSerializer());
        module.addDeserializer(String.class, new NfcStringDeserializer());
        // Consumer form: appends, keeping the modules Boot's own customizer collected.
        return builder -> builder.modulesToInstall(modules -> modules.add(module));
    }

    static final class MillisInstantSerializer extends StdSerializer<Instant> {
        MillisInstantSerializer() {
            super(Instant.class);
        }

        @Override
        public void serialize(Instant value, JsonGenerator gen, SerializerProvider provider)
                throws IOException {
            gen.writeString(INSTANT_FORMAT.format(value));
        }
    }

    static final class NfcStringDeserializer extends StringDeserializer {
        @Override
        public String deserialize(JsonParser p, DeserializationContext ctxt) throws IOException {
            String value = super.deserialize(p, ctxt);
            if (value == null) {
                return null;
            }
            if (value.indexOf('\u0000') >= 0) {
                throw InvalidFormatException.from(
                        p, "Strings must not contain NUL", value, String.class);
            }
            return Normalizer.normalize(value, Normalizer.Form.NFC);
        }
    }
}
