# any-book

Thư viện sách PDF cá nhân: đăng nhập Google, import/đọc PDF, dịch đoạn bôi đen sang tiếng Việt, theo dõi tiến độ đọc.

## Chuẩn bị
1. **Google OAuth**: Google Cloud Console → Credentials → OAuth client (Web). Thêm redirect URI
   `http://localhost:5173/login/oauth2/code/google`. Lấy client id/secret.
2. **Cloudflare R2**: tạo bucket (private) + API token (Object Read & Write). Đặt **CORS** cho bucket:
   ```json
   [{"AllowedOrigins":["http://localhost:5173"],"AllowedMethods":["GET","PUT"],"AllowedHeaders":["*"],"MaxAgeSeconds":3000}]
   ```
3. Copy `.env.example`, điền giá trị, rồi `export` các biến đó (hoặc `set -a; source .env; set +a`).

## Chạy
```bash
cd backend  && mvn spring-boot:run     # http://localhost:8080
cd frontend && pnpm install && pnpm dev # http://localhost:5173  (mở địa chỉ này)
```

## Quy tắc
- Chỉ các email trong `ALLOWED_EMAILS` được đăng nhập.
- Sách ở trạng thái **Đang đọc** không xóa được (API trả 409). Bấm "Đã xong" để mở khóa việc xóa.
- Trình duyệt chỉ nhận signed URL ngắn hạn của R2; bucket luôn private.
- Dịch: mặc định MyMemory (miễn phí, giới hạn quota); đặt `GOOGLE_TRANSLATE_API_KEY` để dùng Google Translate.

## Deploy (Docker, GitHub Actions, PostgreSQL)

Stack: `docker-compose.yml` runs `db` (PostgreSQL 16, named volume `pgdata`), `backend` (Spring Boot, `prod` profile, Flyway migrations) and `frontend` (nginx, proxies `/api`, `/oauth2`, `/login` to the backend). Local dev still uses H2 (`mvn spring-boot:run`, `pnpm dev`).

### CI/CD

- `.github/workflows/ci.yml`: `mvn test` and `pnpm build` on every push and pull request.
- `.github/workflows/release.yml`: on `main`, after CI is green, builds both images, pushes them to GHCR (`ghcr.io/<owner>/<repo>-backend|-frontend`, tags `<sha>` and `latest`), then deploys over SSH with `deploy/deploy.sh`.

GitHub setup: create an environment `production` and add these secrets: `DEPLOY_HOST`, `DEPLOY_USER`, `DEPLOY_SSH_KEY` (private key of the deploy user), `DEPLOY_DIR` (checkout path on the server). The workflow logs in to GHCR with `GITHUB_TOKEN`; no other secrets live in GitHub.

### First-time server setup (Linux)

1. Install Docker Engine and the Compose plugin; create a `deploy` user in the `docker` group and add the CI public key to its `authorized_keys`.
2. Clone the repo to `DEPLOY_DIR`, then `cp .env.example .env` and fill it: `POSTGRES_PASSWORD`, `FRONTEND_URL` (public https URL), Google, R2 and `ALLOWED_EMAILS` values. `IMAGE_PREFIX` and `TAG` are written by the deploy script.
3. Put a reverse proxy (Caddy or nginx + certbot) on the host in front of `127.0.0.1:${FRONTEND_PORT}` (default 8081). It terminates TLS and must send `X-Forwarded-Proto` and `Host`.
4. In Google Cloud Console add `<FRONTEND_URL>/login/oauth2/code/google` as an authorized redirect URI.
5. Push to `main`; the first deploy pulls the images and starts the stack.

### Rollback

`deploy.sh` keeps the previous `TAG` and returns to it when the backend is not healthy after 150 s. To roll back by hand: set `TAG=<old sha>` in `.env`, then `docker compose up -d`.

### Backup and restore

Nightly cron (keeps 7 days in `./backups`, override with `BACKUP_DIR`, `KEEP_DAYS`):

```
0 3 * * * /opt/any-book/deploy/backup.sh >> /var/log/any-book-backup.log 2>&1
```

Restore into an empty database:

```
docker compose up -d db
gzip -dc backups/anybook-YYYY-MM-DD.sql.gz | docker compose exec -T db psql -U anybook anybook
```
