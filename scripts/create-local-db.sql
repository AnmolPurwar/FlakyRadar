-- One-time setup of the local development database for flakyradar-api.
-- Run as the postgres superuser (psql asks for its password):
--   psql -U postgres -f scripts/create-local-db.sql
-- The credentials match the defaults in flakyradar-api/src/main/resources/application.yml.
-- They are local-only development values, not secrets.

CREATE USER flakyradar WITH PASSWORD 'flakyradar';
CREATE DATABASE flakyradar OWNER flakyradar;
