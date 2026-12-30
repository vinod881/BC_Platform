# Free deployment: Vercel + Render + TiDB Cloud

Browser -> Vercel (React) -> rewrite /api/* -> Render (Spring Boot, Docker) -> TiDB Cloud Starter (MySQL-compatible)

See the chat instructions for the exact click-by-click steps. Variables for the Render service:

| Name | Value |
|---|---|
| SPRING_PROFILES_ACTIVE | prod |
| PORT | 8080 |
| DB_HOST / DB_PORT / DB_NAME / DB_USER / DB_PASSWORD | from the TiDB "Connect" dialog (port 4000) |
| DB_SSL_MODE | REQUIRED |
| JWT_SECRET | 48+ random characters |
| BOOTSTRAP_ADMIN_USERNAME | demo |
| BOOTSTRAP_ADMIN_PASSWORD | Demo@Portfolio2026 |
| COOKIE_SECURE | true |
| API_DOCS_ENABLED | false |
| JAVA_OPTS | -XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k -Duser.timezone=Asia/Kolkata -Djava.awt.headless=true |
| SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE | 3 |
| SPRING_DATASOURCE_HIKARI_MINIMUM_IDLE | 1 |
