# Expense Tracker & Summary

A modular monolith Expense Tracker & Summary application built with **Spring Boot**, **React**, and **PostgreSQL**.

## Project Structure
- `backend/` — Spring Boot REST API, JPA entities, security (JWT/BCrypt), Strategy categorization, Template Method summary generation, database-backed background worker, unit & API integration tests.
- `frontend/` — React (Vite) SPA with centralized `PATHS`, centralized `apiClient`, safe `BigInt` paise math, protected & role-based routes, optimistic UI updates with rollback, and Vitest unit tests.
- `nginx/` — Nginx reverse proxy and rate-limiting configuration.
- `scripts/seed_expenses.sql` — Idempotent script to seed 100,000 realistic expense rows across 2 years.
- `.github/workflows/ci.yml` — Commit message validation, JaCoCo >= 80% coverage check, and optional SonarQube step.
- `docs/design.md` — Architecture, lifecycle trace, indexes, and API contracts.
- `AI_LOG.md` — Honest log of AI mistakes/corrections during development.

## PostgreSQL Configuration
Set the following environment variables (see `.env.example` for placeholders):
- `DB_URL=jdbc:postgresql://localhost:5432/expense_tracker`
- `DB_USERNAME=expense_user`
- `DB_PASSWORD=<your-password>`
- `JWT_SECRET=<at-least-32-character-secret>`

No Flyway/Liquibase is used. On a fresh local setup with `SPRING_PROFILES_ACTIVE=dev`, Hibernate creates/updates the schema automatically (`ddl-auto: update`). For `staging` and `prod`, `ddl-auto: validate` is used to avoid destructive changes.

## Running Locally (When Ready)
1. Copy `.env.example` to `.env` and fill in placeholder values.
2. Start PostgreSQL and Mailpit: `docker compose up -d postgres mailpit`
3. Run backend: `cd backend && mvn spring-boot:run`
4. Run frontend: `cd frontend && npm install && npm run dev`
5. (Optional) Seed 100,000 expenses: `psql -h localhost -U expense_user -d expense_tracker -f scripts/seed_expenses.sql`

## Running Tests
- Backend unit & API integration tests: `cd backend && mvn test` (or `mvn verify` for JaCoCo >= 80% check)
- Frontend unit tests: `cd frontend && npm test`
