# Deployment (portfolio demo)

Order: 1 VM + backend stack -> 2 demo data -> 3 Vercel -> 4 checks -> 5 nightly reset.

## 1. Backend + database on one VM
A VM with 1 GB RAM is enough for a demo only with swap; 2 GB is comfortable (Oracle Always Free Arm 2 cores / 12 GB, or any 2 GB VPS). Open inbound ports 80 and 443 in the cloud firewall (not 22 to the world if you can avoid it).

```bash
# on the VM (Ubuntu)
curl -fsSL https://get.docker.com | sh
sudo usermod -aG docker $USER && newgrp docker
git clone https://github.com/vinod881/BC_Platform.git && cd BC_Platform
cp .env.production.example .env.production
nano .env.production            # fill DB_PASSWORD, DB_ROOT_PASSWORD, JWT_SECRET, API_DOMAIN
openssl rand -base64 48         # use this output as JWT_SECRET
docker compose -f docker-compose.prod.yml --env-file .env.production up -d --build
docker compose -f docker-compose.prod.yml logs -f backend   # wait for "Started BcManagerApplication"
```
`API_DOMAIN` example for VM IP 203.0.113.10: `api.203-0-113-10.sslip.io` (free, no domain needed). Check: `curl https://api.203-0-113-10.sslip.io/actuator/health` -> `{"status":"UP"}`.

## 2. Demo data (after the first successful start)
```bash
./deploy/reset-demo.sh
```
Creates users `demo` and `partner` (password `Demo@Portfolio2026`), 2 groups, 22 members, 4 months, payments, 3 winners with payouts and an office expense. Dates are relative to today.

## 3. Frontend on Vercel
1. Edit `frontend/vercel.json`: replace `api.YOUR-VM-IP-WITH-DASHES.sslip.io` with your `API_DOMAIN`. Commit and push.
2. vercel.com -> Add New -> Project -> import `BC_Platform`.
3. Root Directory: `frontend`. Framework: Vite. Build `npm run build`. Output `dist`. No environment variables are needed.
4. Deploy. Open the Vercel URL and sign in as `demo`.

## 4. Checks
- Login works, and still works after 15+ minutes (refresh cookie): browser dev tools -> Application -> Cookies shows `refresh` on the Vercel domain with HttpOnly, Secure, SameSite=Strict.
- `https://<vercel-url>/swagger-ui.html` does not show Swagger.
- `docker compose -f docker-compose.prod.yml ps`: only caddy publishes ports.

## 5. Nightly reset
```bash
crontab -e
0 21 * * * /home/ubuntu/BC_Platform/deploy/reset-demo.sh >> /home/ubuntu/reset.log 2>&1   # 02:30 IST if the VM is on UTC
```
Update later with: `git pull && docker compose -f docker-compose.prod.yml --env-file .env.production up -d --build`.
