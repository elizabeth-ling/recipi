package com.recipi.common;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.boot.info.GitProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public liveness endpoint for the web app, E2E and deploy checks. */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    static final String UNKNOWN = "dev";

    private final HealthResponse response;

    public HealthController(
            ObjectProvider<BuildProperties> buildProperties,
            ObjectProvider<GitProperties> gitProperties) {
        BuildProperties build = buildProperties.getIfAvailable();
        GitProperties git = gitProperties.getIfAvailable();
        String version = build != null && build.getVersion() != null ? build.getVersion() : UNKNOWN;
        String commit =
                git != null && git.getShortCommitId() != null ? git.getShortCommitId() : UNKNOWN;
        this.response = new HealthResponse("UP", version, commit);
    }

    @GetMapping
    public HealthResponse health() {
        return response;
    }

    public record HealthResponse(String status, String version, String commit) {}
}
