# Architecture
Feature-based packages under `com.bcmanager`: auth, admin, audit, settings, group, member, collection, payment, winner, dashboard, notification, report, backup, common. Each feature has controller, service, repository, entity, DTOs and mapper.

## ER diagram
admins 1--* refresh_tokens; admins 1--* payments (paid_to); admins 1--* winners (selected_by); admins 1--* audit_logs
bc_groups 1--* members (unique seat per group); bc_groups 1--* monthly_collections (unique month per group)
monthly_collections 1--* payments (unique per member); members 1--* payments
monthly_collections 1--0..1 winners; one win per member per group
notifications *--1 monthly_collections / members (unique dedupe key); settings (key/value)

## APIs
See the Swagger UI at /swagger-ui.html, or the controllers: /api/auth, /api/admins, /api/groups, /api/groups/{id}/members, /api/members, /api/collections, /api/payments, /api/groups/{id}/winners, /api/dashboard, /api/notifications, /api/reports, /api/settings, /api/backups, /api/audit-logs.

## Security
JWT access token (15 min, memory only), rotating hashed refresh token in an HttpOnly SameSite=Strict cookie, BCrypt 12, lockout, forced first-login password change, roles SUPER_ADMIN and ADMIN.
