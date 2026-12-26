# Setup Guide — CODETHON LIBRA

## Prerequisites
- **Java 21** (OpenJDK / Temurin)
- **Node.js 20+** and npm
- **MySQL 8.0+** (or **Docker Desktop** if running via Compose)

## Option A — Local Development (Installed MySQL 8)
1. Create a MySQL 8 database and user:
   ```sql
   CREATE DATABASE libra_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   CREATE USER 'libra_user'@'localhost' IDENTIFIED BY '<strong-password>';
   GRANT ALL PRIVILEGES ON libra_db.* TO 'libra_user'@'localhost';
   FLUSH PRIVILEGES;
   ```
2. Copy `.env.example` to `.env` (or export variables in your shell). Minimum required for backend:
   - `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`
   - `JWT_SECRET` (Base64-encoded random 256-bit+ key)
   - For first-time Admin creation: `LIBRA_ADMIN_BOOTSTRAP_ENABLED=true`, `LIBRA_ADMIN_EMAIL`, `LIBRA_ADMIN_NAME`, `LIBRA_ADMIN_PASSWORD`
3. Start backend (Flyway runs `V1` + `V2` automatically):
   ```powershell
   cd backend
   .\mvnw.cmd spring-boot:run
   ```
   After the initial Admin account is created, set `LIBRA_ADMIN_BOOTSTRAP_ENABLED=false` (the bootstrapper is also idempotent).
4. Start frontend:
   ```powershell
   cd frontend
   npm ci
   npm run dev
   ```
5. Open:
   - App: `http://localhost:5173`
   - Swagger UI: `http://localhost:8080/swagger-ui.html`
   - Health: `http://localhost:8080/api/v1/health`

## Option B — Docker Compose
See [DEPLOYMENT_GUIDE.md](DEPLOYMENT_GUIDE.md).
