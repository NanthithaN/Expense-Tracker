# Expense Tracker & Summary

A full-stack modular monolith for logging daily expenses, auto-categorizing them with keyword rules across main and sub-categories, approving expenses, and generating asynchronous period summaries via Email (Mailpit / SMTP) or invoice-style CSV downloads.

## Repository Structure
- `backend/` — Spring Boot 3.3.5 REST API, JPA entities, JWT/BCrypt security, Strategy categorization, Template Method summary generation, database-backed async worker, unit/repository/API integration tests, JaCoCo & PIT.
- `frontend/` — React (Vite) responsive SPA (desktop left sidebar + mobile 3-line menu), dark Financial Dashboard with hoverable pie chart, centralized `PATHS` & `apiClient`, safe `BigInt` paise math, optimistic approval rollback, and Playwright E2E tests.
- `nginx/` — Nginx reverse proxy & rate-limiting configuration (`login_limit: 5r/m`, `api_limit: 60r/m`).
- `scripts/seed_expenses.sql` — Idempotent script inserting **100,000 approved expenses** across the past 2 years (8 main categories, 26 sub-categories, `rule_id` populated).
- `scripts/load_test.js` — k6 load test script outputting p95 latency metrics to `scripts/k6-summary.json`.
- `.github/workflows/` — GitHub Actions CI (`pr-validation.yml`, `code-coverage.yml`, `sonarqube.yml`, `commit-message-validation.yml`).
- `docs/design.md` — Architecture, component diagram, lifecycle trace, schema, API contracts, and Render deployment plan.
- `docs/Expense-Tracker.postman_collection.json` — Ready-to-import Postman collection for all APIs.
- `AI_LOG.md` — Real issues caught and fixed during development.

## Environment Configuration
Copy `.env.example` to `.env` (never commit `.env`):
```env
SPRING_PROFILES_ACTIVE=dev
DB_URL=jdbc:postgresql://localhost:5432/expense_tracker
DB_USERNAME=expense_user
DB_PASSWORD=<your-password>
JWT_SECRET=<at-least-32-character-secret>
ADMIN_EMAIL=admin@gmail.com
ADMIN_PASSWORD=<your-admin-password>
MAIL_HOST=localhost
MAIL_PORT=1025
WORKER_ENABLED=true
```

## Quick Start (Local)
1. **Start PostgreSQL & Mailpit**:
   ```powershell
   docker compose up -d postgres mailpit
   ```
2. **Start Backend** (loads `.env` into shell):
   ```powershell
   cd backend
   Get-Content ..\.env | ForEach-Object {
     if ($_ -match '^\s*([^#][^=]+)=(.*)$') {
       [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), 'Process')
     }
   }
   mvn spring-boot:run
   ```
3. **Start Frontend**:
   ```powershell
   cd frontend
   npm install
   npm run dev
   ```
4. **URLs**:
   - Frontend: `http://localhost:5173`
   - Backend API: `http://localhost:8080`
   - Health Check: `http://localhost:8080/actuator/health`
   - Mailpit UI: `http://localhost:8025`

## Seed Data (100,000+ Expenses Over 2 Years)
```powershell
Get-Content scripts/seed_expenses.sql | docker exec -i expense-tracker-db psql -U expense_user -d expense_tracker
```
Verify:
```powershell
docker exec -it expense-tracker-db psql -U expense_user -d expense_tracker -c "SELECT COUNT(*), MIN(spent_on), MAX(spent_on) FROM expense WHERE description LIKE '[SEED]%';"
```

## Testing & Verification
- **Backend unit, repo & API integration tests + JaCoCo (`>= 80%`)**:
  ```powershell
  cd backend
  mvn clean verify
  ```
  Report: `backend/target/site/jacoco/index.html`
- **PIT mutation testing (service layer)**:
  ```powershell
  cd backend
  mvn test-compile org.pitest:pitest-maven:mutationCoverage
  ```
  Report: `backend/target/pit-reports/index.html`
- **Playwright E2E tests (3 runs, no fixed sleeps)**:
  ```powershell
  cd frontend
  npx playwright test --repeat-each=3
  npx playwright show-report
  ```
- **k6 Load test**:
  ```powershell
  k6 run -e ADMIN_EMAIL=admin@gmail.com -e ADMIN_PASSWORD=<password> scripts/load_test.js
  ```
  Report: `scripts/k6-summary.json`

## CI/CD Pipeline (GitHub Actions)
- `pr-validation.yml` — Runs `mvn -B clean verify` with PostgreSQL on PRs to `main`.
- `code-coverage.yml` — Generates and uploads JaCoCo report artifact.
- `sonarqube.yml` — Builds/verifies with retries; runs remote SonarQube only when `SONAR_HOST_URL` is configured.
- `commit-message-validation.yml` — Enforces Conventional Commits (`feat:`, `fix:`, `docs:`, `test:`, `ci:`, `chore:`, etc.).
