#!/bin/sh
set -eu

echo "Configuring MinIO at ${MINIO_ENDPOINT}"
mc alias set etx "${MINIO_ENDPOINT}" "${MINIO_ROOT_USER}" "${MINIO_ROOT_PASSWORD}"

# Public bucket for published activity media (served to anonymous visitors).
mc mb --ignore-existing etx/activity-media
mc anonymous set download etx/activity-media

# Private bucket for provider verification documents. Never public.
mc mb --ignore-existing etx/provider-documents
mc anonymous set none etx/provider-documents

# Private bucket for review attachments / content reports if needed.
mc mb --ignore-existing etx/private-attachments
mc anonymous set none etx/private-attachments

echo "Buckets ready:"
mc ls etx
