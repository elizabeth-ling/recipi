#!/bin/sh
# minio-init (docker-compose.yml): create the media bucket and make media/* public-read.
# Idempotent.
set -eu

mc alias set local http://minio:9000 "$S3_ACCESS_KEY" "$S3_SECRET_KEY"
mc mb --ignore-existing "local/$S3_BUCKET"
mc anonymous set download "local/$S3_BUCKET/media"

# CORS: MinIO has no per-bucket CORS API ("not implemented"); browser PUTs from
# WEB_ORIGIN are allowed server-wide via MINIO_API_CORS_ALLOW_ORIGIN on the minio
# service (ADR 0002). Production (R2) sets bucket CORS in M03/M12.

echo "minio-init: bucket $S3_BUCKET ready"
