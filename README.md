# BC Manager

Admin-only management system for **BC (chit fund) groups**: groups, members, monthly collections, payments, winner selection and payouts, an office cash account, fines, receipts, reports, WhatsApp reminder links, backups and audit logs. There is no member login and no public registration.

**Live demo:** https://YOUR-APP.vercel.app  
**Demo login:** `demo` / `Demo@Portfolio2026` (fictional data, reset every night)

## Features
- Groups, seats and members; Excel member import
- Monthly collection sheets with paid/pending tracking, fines and auto-generated receipt numbers (PDF)
- Winner selection with the real payout amount, who paid it and when
- Office account: collected, paid out, office saving, balance, cash held by each admin
- Dashboard with totals and charts, Excel reports and monthly exports
- Reminder queue and WhatsApp / e-mail provider integrations (off by default)
- Admin roles, forced password change at first login, account lock after failed attempts, audit log
- Scheduled jobs: reminders and automatic database backups

## Tech stack
| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.5, Spring Data JPA / Hibernate, Maven |
| Security | Spring Security, JWT access token (15 min) + rotating refresh token in an HttpOnly cookie, BCrypt |
| Database | MySQL 8.4, Flyway migrations (V1-V6) |
| Reports | Apache POI (Excel), OpenPDF (PDF) |
| Frontend | React 18, TypeScript, Vite, MUI v6, TanStack Query, Recharts |
| Infrastructure | Docker, Docker Compose, Caddy (automatic HTTPS), Vercel |

## Architecture
```
Browser
   |  https://your-app.vercel.app
   v
Vercel  ── serves the React build (frontend/dist)
   |  rewrite  /api/*  ->  https://api.<vm-ip>.sslip.io/api/*   (same-origin for the browser,
   |                                                              so the Strict cookie keeps working)
   v
Caddy (VM, ports 80/443, automatic Let's Encrypt certificate)
   |  only /api/* and /actuator/health are forwarded
   v
Spring Boot API (container, port 8080, not published)
   |  JDBC, Docker private network
   v
MySQL 8.4 (container, not published, data in a Docker volume)
```
More detail: `docs/ARCHITECTURE.md`. Deployment steps: `docs/DEPLOYMENT.md`.

## Run locally (Docker)
```bash
cp .env.example .env      # set DB_PASSWORD, DB_ROOT_PASSWORD, JWT_SECRET, BOOTSTRAP_ADMIN_PASSWORD
docker compose up --build
```
Open http://localhost:8080. The first admin is created from `BOOTSTRAP_ADMIN_*` and must change the password at first login.

## Run locally (development)
```bash
cd backend && mvn spring-boot:run -Dspring-boot.run.profiles=dev     # API on :8080, needs a local MySQL
cd frontend && npm install && npm run dev                            # UI on :5173, proxies /api
```
Tests: `cd backend && mvn clean verify` (the integration test needs Docker).

## Security notes
- Secrets come only from environment variables; none are committed.
- The database and API ports are never published; only HTTPS (443) is public.
- Cookie: `HttpOnly; Secure; SameSite=Strict; Path=/api/auth`. Swagger is disabled in production.
- Notification provider keys are read from the environment only and never stored in the database.
