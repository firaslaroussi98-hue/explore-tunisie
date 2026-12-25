-- Creates one database + owner role per microservice.
-- Development convenience only: each service still connects with isolated credentials and
-- no service may read or write another service's schema.

CREATE ROLE catalog   LOGIN PASSWORD 'catalog_pw';
CREATE ROLE booking   LOGIN PASSWORD 'booking_pw';
CREATE ROLE identity  LOGIN PASSWORD 'identity_pw';
CREATE ROLE payment   LOGIN PASSWORD 'payment_pw';
CREATE ROLE review    LOGIN PASSWORD 'review_pw';
CREATE ROLE notification LOGIN PASSWORD 'notification_pw';
CREATE ROLE keycloak  LOGIN PASSWORD 'keycloak_pw';

CREATE DATABASE catalog_db      OWNER catalog;
CREATE DATABASE booking_db      OWNER booking;
CREATE DATABASE identity_db     OWNER identity;
CREATE DATABASE payment_db      OWNER payment;
CREATE DATABASE review_db       OWNER review;
CREATE DATABASE notification_db OWNER notification;
CREATE DATABASE keycloak_db     OWNER keycloak;

-- Extension used later for fuzzy/full-text search (harmless to enable now).
\connect catalog_db
CREATE EXTENSION IF NOT EXISTS pg_trgm;
