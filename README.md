# BC Manager

Admin-only management system for BC (chit fund) groups: groups, members, monthly collections, payments, winners, reports, WhatsApp reminder links, backups and audit logs. There is no member login and no registration page.

- **Backend:** Java 21, Spring Boot 3.5, Spring Security (JWT + rotating refresh tokens), Spring Data JPA, MySQL 8.4, Flyway, Apache POI, OpenPDF, springdoc (Swagger).
- **Frontend:** React 18, TypeScript, Vite, Material UI, TanStack Query, Recharts (light and dark mode).

## Run everything with Docker

```bash
cp .env.example .env
# edit .env: set DB_PASSWORD, DB_ROOT_PASSWORD, JWT_SECRET (openssl rand -base64 48) and BOOTSTRAP_ADMIN_PASSWORD
docker compose up --build
```

Open http://localhost:8080 (change `APP_PORT` in `.env` to use another port). Only the web container is published; the API and the database stay on the private Docker network. API documentation: http://localhost:8080/swagger-ui.html (set `API_DOCS_ENABLED=false` to hide it).

### First sign-in
The first administrator is created only when the database has no admins. Username and password come from `BOOTSTRAP_ADMIN_USERNAME` / `BOOTSTRAP_ADMIN_PASSWORD` in `.env` (defaults in `.env.example`: `admin` / `ChangeMe#2026Now`). That admin is a **super admin** and is **forced to change the password at first login**. If `BOOTSTRAP_ADMIN_PASSWORD` is empty, a random password is generated and printed once in the backend log (`docker compose logs backend`).

Create the second administrator from **Admins** after signing in.

## Run the backend locally
Needs JDK 21, Maven 3.9+, a MySQL 8 database and (for backups) the `mysql`/`mysqldump` command line tools.

```bash
mysql -uroot -p -e "CREATE DATABASE bcmanager CHARACTER SET utf8mb4; CREATE USER 'bcmanager'@'%' IDENTIFIED BY 'bcmanager-dev'; GRANT ALL ON bcmanager.* TO 'bcmanager'@'%';"
cd backend
mvn clean verify                        # compiles, runs all tests (integration test needs Docker)
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```
The `dev` profile uses the local database above, a development-only JWT secret and bootstrap password `DevAdmin@12345`.

## Run the frontend locally
```bash
cd frontend
npm install
npm run dev      # http://localhost:5173, proxies /api to http://localhost:8080
npm run build    # type-check and production build into dist/
```

## Security notes
- Passwords: BCrypt (cost 12), 10+ characters with upper, lower and digit; lockout for 15 minutes after 5 wrong attempts.
- Access token: 15 minutes, held in memory only. Refresh token: opaque, stored hashed, rotated on every use, delivered as an HttpOnly SameSite=Strict cookie. Re-using an old refresh token signs the admin out everywhere.
- Set `COOKIE_SECURE=true` when the site is served over HTTPS. Put a reverse proxy with HTTPS in front of the frontend container for use outside the office network.
- Backups contain all member data. Download them regularly and store them somewhere safe.

## Business rules in short
- A month is created automatically for every active member; previous months are never changed. Finished months lock automatically; only a super admin can unlock.
- Payment is PENDING or PAID. Marking paid records date, who received the money and a receipt number.
- One winner per month and one win per member per group. Payout = the amount collected that month.
- Members who paid or won cannot be deleted, only set inactive.
- Reminders are prepared daily at 07:00 (day before BC, BC day, day after, overdue) as ready-to-open WhatsApp links. The system never sends messages itself.
- Backups run nightly at 02:30 (`mysqldump`, gzip); restore takes a safety backup first and needs the word RESTORE typed.

## Monthly BC flow and Excel files

- Open a BC to see **Monthly BC**, **Members**, **Winners** and **Excel files** tabs. One chip per month (up to the BC duration).
- **Next month** copies every member and amount, resets all payments to Pending, makes the previous month read only (winner kept in history).
- Each finished month is written automatically to `exports/` (override with `EXPORT_DIR`). Missing files are re-created at startup and nightly.
- The dashboard shows Total BC, Members, Pending, Collected, Paid to Ajay and Paid to Akash. Ajay/Akash are the admins whose username or full name starts with that name; create admins with those names under Admins.

## Automatic notifications
Reminders, winner announcements, late fines, greetings and the monthly report run automatically. Provider keys and all options are described in `docs/NOTIFICATIONS.md`.
