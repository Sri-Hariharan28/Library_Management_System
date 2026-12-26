# Deployment Guide — CODETHON LIBRA

## Docker Compose Deployment
> Note: Docker is not installed on the development machine where this project was generated, so container startup was not executed live here.

1. Copy `.env.example` to `.env` and set strong values for:
   - `MYSQL_DATABASE`, `MYSQL_USER`, `MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD`
   - `JWT_SECRET`
   - `LIBRA_ADMIN_BOOTSTRAP_ENABLED=true`, `LIBRA_ADMIN_EMAIL`, `LIBRA_ADMIN_NAME`, `LIBRA_ADMIN_PASSWORD` (for first boot; set to `false` afterward)
   - Cashfree credentials when ready
2. Build and start:
   ```bash
   docker compose up --build -d
   ```
3. Verify services:
   - Frontend (Nginx + SPA + `/api/` reverse proxy): `http://localhost`
   - Backend health: `http://localhost:8080/api/v1/health`
   - Swagger UI: `http://localhost:8080/swagger-ui.html`
4. Persistent MySQL data is stored in Docker volume `libra_mysql_data`.
