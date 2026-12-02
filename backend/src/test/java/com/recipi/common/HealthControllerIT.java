package com.recipi.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.recipi.support.IntegrationTest;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class HealthControllerIT extends IntegrationTest {

    @Test
    void returnsUpWithVersionAndCommit() {
        ResponseEntity<JsonNode> response =
                http.get().uri("/api/health").retrieve().toEntity(JsonNode.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        JsonNode body = response.getBody();
        assertThat(body).isNotNull();
        assertThat(body.path("status").asText()).isEqualTo("UP");
        assertThat(body.path("version").asText()).isEqualTo("0.1.0");
        assertThat(body.path("commit").asText()).isNotBlank();
    }

    @Test
    void echoesValidRequestIdHeader() {
        String requestId = "2b1f0c1e-0000-4000-8000-000000000001";

        ResponseEntity<String> response =
                http.get()
                        .uri("/api/health")
                        .header(RequestIdFilter.HEADER, requestId)
                        .retrieve()
                        .toEntity(String.class);

        assertThat(response.getHeaders().getFirst(RequestIdFilter.HEADER)).isEqualTo(requestId);
    }

    @Test
    void generatesRequestIdWhenHeaderMissingOrInvalid() {
        ResponseEntity<String> missing =
                http.get().uri("/api/health").retrieve().toEntity(String.class);
        ResponseEntity<String> invalid =
                http.get()
                        .uri("/api/health")
                        .header(RequestIdFilter.HEADER, "not-a-uuid")
                        .retrieve()
                        .toEntity(String.class);

        for (ResponseEntity<String> response : List.of(missing, invalid)) {
            String header = response.getHeaders().getFirst(RequestIdFilter.HEADER);
            assertThat(header).isNotNull();
            assertThat(UUID.fromString(header).toString()).isEqualTo(header);
        }
    }

    @Test
    void doesNotServeActuatorOnApiPort() {
        ResponseEntity<String> response =
                http.get().uri("/actuator/health").retrieve().toEntity(String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
