#!/bin/sh
# One database and one login per service. Runs once, when the volume is created.
set -eu

create() {
  psql -v ON_ERROR_STOP=1 -v name="$1" -v database="$1_db" -v password="$2" \
    -U "$POSTGRES_USER" -d postgres <<'SQL'
CREATE ROLE :"name" LOGIN PASSWORD :'password';
CREATE DATABASE :"database" OWNER :"name";
REVOKE CONNECT, TEMPORARY ON DATABASE :"database" FROM PUBLIC;
SQL
}

create catalog "$CATALOG_DB_PASSWORD"
create booking "$BOOKING_DB_PASSWORD"
create identity "$IDENTITY_DB_PASSWORD"
create payment "$PAYMENT_DB_PASSWORD"
create review "$REVIEW_DB_PASSWORD"
create notification "$NOTIFICATION_DB_PASSWORD"

# Search extensions for the discovery milestone.
psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d catalog_db \
  -c 'CREATE EXTENSION IF NOT EXISTS pg_trgm' -c 'CREATE EXTENSION IF NOT EXISTS unaccent'

# Last: the health check waits for this database.
create keycloak "$KEYCLOAK_DB_PASSWORD"
