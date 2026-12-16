# Docker
- `../docker-compose.yml`: db (MySQL 8.4, not published), backend (Spring Boot, not published), frontend (nginx on APP_PORT).
- `../backend/Dockerfile`: multi-stage Maven build, JRE 21, non-root, mysql-client for backups.
- `../frontend/Dockerfile` and `../frontend/nginx.conf`: Vite build served by nginx, proxies /api to the backend.
- Volumes: db-data (database), backups (backup files), app-logs.
Start: `cp .env.example .env` (edit it), then `docker compose up --build`.
