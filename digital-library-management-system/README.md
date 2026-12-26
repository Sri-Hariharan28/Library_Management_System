# CODETHON LIBRA — Digital Library Management System

**Capstone ID:** `TTT-JFS-03`  
A full-stack college library management platform built with **Vue 3 + Vuetify 3** (frontend), **Spring Boot 3.5.16 + Java 21** (backend), **MySQL 8 + Flyway** (database), **JWT + BCrypt** security, **Cashfree** payment gateway integration, and **Docker Compose** deployment.

## Architecture Overview
- `frontend/` — Vue 3 (`<script setup>`), Vite 6, Vue Router 4, Pinia 3, Vuetify 3, Axios, Vitest, Vue Test Utils. Deep Teal `#064E46` / Primary Teal `#0F766E` / Mint `#DDF4EE` design system with Light (default) & Dark themes.
- `backend/` — Java 21, Spring Boot 3.5.16, Spring Web, Spring Data JPA, Spring Security, JJWT `0.13.0` (8-hour tokens), Validation, Flyway `11.7.2`, MySQL Connector/J `9.7.0`, springdoc-openapi `2.10.2`.
- `database/` — Schema reference notes (single source of truth lives in `backend/src/main/resources/db/migration/`).
- `documentation/` — Complete technical, security, testing, API, setup, deployment, and traceability documentation + Postman collection.
- `docker-compose.yml` & `.env.example` — Containerized stack configuration.

## Quick Start (Local Development)
See [documentation/SETUP_GUIDE.md](documentation/SETUP_GUIDE.md) for detailed instructions.
1. Copy `.env.example` to `.env` and populate required MySQL, `JWT_SECRET`, and initial Admin bootstrap variables.
2. Start backend: `cd backend && ./mvnw spring-boot:run` (Windows: `.\mvnw.cmd spring-boot:run`).
3. Start frontend: `cd frontend && npm ci && npm run dev`.
4. Open Swagger UI at `http://localhost:8080/swagger-ui.html` and the app at `http://localhost:5173`.

## Running Tests
- **Backend (JUnit 5 + MockMvc + H2 MySQL-mode + Flyway):** `backend\mvnw.cmd -f backend\pom.xml test`
- **Frontend (Vitest + Vue Test Utils):** `npm --prefix frontend run test`
- **Frontend Build:** `npm --prefix frontend run build`

## Documentation Index
- [Initial Project Audit](documentation/INITIAL_PROJECT_AUDIT.md)
- [Official Problem Statement](documentation/official_problem_statement.md)
- [System Architecture](documentation/SYSTEM_ARCHITECTURE.md)
- [Database Design](documentation/DATABASE_DESIGN.md)
- [API Documentation](documentation/API_DOCUMENTATION.md)
- [Setup Guide](documentation/SETUP_GUIDE.md)
- [User Guide](documentation/USER_GUIDE.md)
- [Security](documentation/SECURITY.md)
- [Testing Report](documentation/TESTING_REPORT.md)
- [Deployment Guide](documentation/DEPLOYMENT_GUIDE.md)
- [Requirement Traceability Matrix](documentation/REQUIREMENT_TRACEABILITY_MATRIX.md)
- [Implementation Report](documentation/IMPLEMENTATION_REPORT.md)
