# Database
MySQL 8.4. The schema is owned by Flyway: the files here are reference copies of
`backend/src/main/resources/db/migration/` (V1__schema.sql, V2__default_settings.sql).
The application applies the real ones at startup; edit those, never these copies.
Never edit an applied migration; add V3__... instead.
