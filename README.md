# Expense Tracker & Summary

A full-stack modular monolith for logging daily expenses in INR, auto-categorizing them with keyword rules across main and sub-categories, managing category activation/deactivation safely, enforcing approval workflows, and generating asynchronous period summaries via Email (Mailpit / SMTP) or invoice-style CSV downloads.

## Prerequisites & Dependencies
- **Java 21** (Eclipse Temurin recommended)
- **Maven 3.9+**
- **Node.js 20+** & **npm**
- **Docker Desktop** (for local PostgreSQL 16 & Mailpit)
- **k6** *(optional, for load testing)*

## Repository Structure
- `backend/` — Spring Boot 3.3.5 REST API, JPA entities, JWT/BCrypt security, Strategy categorization, Template Method summary generation, database-backed async worker, unit/repository/API integration tests, JaCoCo, PIT, and `Dockerfile` (for Render).
- `frontend/` — React (Vite) responsive SPA (desktop sidebar + mobile menu), dark Financial Dashboard with hoverable pie chart, centralized `PATHS` & `apiClient`, safe `BigInt` paise math, optimistic approval rollback, and Playwright E2E tests.
- `nginx/` — Nginx reverse proxy & rate-limiting configuration (`login_limit: 5r/m`, `api_limit: 60r/m`).
- `scripts/seed_expenses.sql` — Idempotent script inserting **100,000 approved expenses** across the past 2 years (8 main categories, 26 sub-categories, `rule_id` populated).
- `scripts/seed_expenses_prod_300.sql` — Smaller 300-row idempotent seed script for deployed databases.
- `scripts/load_test.js` — k6 load test script outputting p95 latency metrics to `scripts/k6-summary.json`.
- `.github/workflows/` — GitHub Actions CI (`pr-validation.yml`, `code-coverage.yml`, `sonarqube.yml`, `commit-message-validation.yml`).
- `docs/design.md` — Architecture, component diagram, lifecycle trace, DB schema, indexes, and complete API contracts.
- `docs/deployment.md` — Render deployment guide (PostgreSQL + Docker backend + Static Site frontend).
- `docs/Expense-Tracker.postman_collection.json` — Ready-to-import Postman collection for all APIs.
- `AI_LOG.md` — Real issues caught and fixed during development.

## Application Flow (How It Works)
1. **Authentication**: Users log in (`POST /api/auth/login`) or register (`POST /api/auth/register`) to receive a stateless JWT token.
2. **Categories & Rules (Admin)**: Admin manages main/sub-categories (including Activate/Deactivate without deleting historical expenses) and 1 keyword rule per category/sub-category.
3. **Expense Logging & Auto-Categorization**: When an expense is added without a manual category, `KeywordCategorizationStrategy` checks active sub-category rules first, then active main-category rules. Inactive categories are excluded automatically without overwriting `rule.active`.
4. **Approvals & Dashboard**: Admin approves/unapproves expenses (with optimistic UI rollback on failure). `SummaryCalculator` computes exact DB-side totals (`SUM`, `COUNT`, `GROUP BY`) shared by both Dashboard and Summaries.
5. **Async Summaries (Producer-Consumer)**: `POST /api/summaries` writes a `QUEUED` row to `summary_job` and returns **`202 Accepted`**. `SummaryJobWorker` polls every 2s (`QUEUED → PROCESSING → DONE`), retrying up to 5 times with exponential backoff (`2s, 4s, 8s, 16s`) before marking `FAILED` for Admin replay.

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

## Quick Start (From a Fresh Clone)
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
4. **Open in Browser**:
   - Frontend: `http://localhost:5173`
   - Backend API: `http://localhost:8080`
   - Health Check: `http://localhost:8080/actuator/health`
   - Mailpit UI (email summaries): `http://localhost:8025`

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
- **Frontend production build**:
  ```powershell
  cd frontend
  npm run build
  ```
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
- `pr-validation.yml` — Builds backend (`mvn -B clean verify`), runs PIT mutation check (`org.pitest:pitest-maven:mutationCoverage`), builds frontend (`npm run build`), and runs Playwright E2E tests (`--repeat-each=3`).
- `code-coverage.yml` — Generates and uploads JaCoCo report artifact.
- `sonarqube.yml` — Builds/verifies with retries; runs remote SonarQube only when `SONAR_HOST_URL` is configured.
- `commit-message-validation.yml` — Enforces Conventional Commits (`feat:`, `fix:`, `docs:`, `test:`, `ci:`, `chore:`, etc.).

## Deployment
See [docs/deployment.md](docs/deployment.md) for the complete Render deployment plan (PostgreSQL + Docker backend + Static Site frontend).
