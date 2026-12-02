package com.recipi.support;

/** Container images shared by integration tests; keep in sync with docker-compose.yml. */
final class Images {

    /**
     * MinIO rebuilt from source by pgsty: upstream no longer publishes minio/minio images (ADR
     * 0002). Same tag as docker-compose.yml.
     */
    static final String MINIO = "pgsty/minio:RELEASE.2026-08-04T00-00-00Z";

    private Images() {}
}
