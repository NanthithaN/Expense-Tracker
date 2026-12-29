# Expense Tracker & Summary — Design Document

## 1. Overview
A production-oriented modular monolith for tracking daily expenses in INR (`NUMERIC(12,2)` / `BigDecimal`), automatically categorizing them using admin-managed keyword rules across main and sub-categories, enforcing role-based approval workflows, and generating asynchronous period summaries via Email (Mailpit / SMTP) or invoice-style CSV downloads.

## 2. Component Diagram
```mermaid
flowchart LR
    UI["React SPA (Vite)"] --> NG["Nginx Reverse Proxy & Rate Limiter"]
    NG --> API["Spring Boot Modular Monolith API"]
    API --> SEC["JWT Auth Filter & RBAC (ADMIN / USER)"]
    API --> DB["PostgreSQL (users, category, rule, expense, summary_job, financial_setting)"]
    API --> Q["summary_job Table (Persistent Queue)"]
    W["Scheduled SummaryJobWorker"] --> Q
    W --> DB
    W --> SMTP["EmailService (Mailpit / SMTP)"]
    W --> FS["FileStorageService (Local Disk / Persistent Storage)"]
```

## 3. End-to-End Request Flow (Summary Generation)
1. **Trigger (Producer)**: Client calls `POST /api/summaries` with `periodFrom`, `periodTo`, and `delivery` (`EMAIL` or `CSV`).
2. **Immediate Response**: `SummaryService.enqueue()` validates the date range, inserts a `summary_job` row with status `QUEUED`, and returns **`202 Accepted`** immediately off the request thread.
3. **Background Polling (Consumer)**: `SummaryJobWorker.pollAndProcess()` runs every 2 seconds (`@Scheduled`, `@Transactional`), queries eligible jobs, and atomically claims each job (`QUEUED → PROCESSING`) with a lease (`locked_by`, `locked_until`).
4. **Shared Calculation (Template Method)**: `SummaryGeneratorTemplate.generateAndDeliver()` invokes `SummaryCalculator` (same DB-side aggregation used by the Dashboard) so totals always match to the paisa.
5. **Delivery**:
   - `CsvSummaryGenerator`: writes invoice-style CSV (`Period`, line items with `Date, Main Category, Sub Category, Amount(INR)`, category summary, top 5 expenses, `TOTAL`) via `FileStorageService`.
   - `EmailSummaryGenerator`: sends formatted summary email via `EmailService` (Mailpit locally at `http://localhost:8025`).
6. **Completion / Retry / DLQ**:
   - On success: `status = DONE`, `finished_at` set, `file_key` stored (for CSV).
   - On failure: `attempt_count` increments with exponential backoff (`2s, 4s, 8s, 16s`). After **5 failed attempts**, `status = FAILED`, `last_error` and `finished_at` are recorded for inspection and manual replay in **Admin Jobs** (`POST /api/admin/jobs/{id}/retry`).

## 4. Database Schema & Explicit Indexes
No Flyway/Liquibase is used; Hibernate manages schema per environment (`update` in `dev`, `validate` in `staging`/`prod`).

| Table | Purpose | Key Columns |
|---|---|---|
| `users` | Accounts & roles | `id`, `name`, `email` (unique), `password` (BCrypt), `role` (`ADMIN`/`USER`), `assigned_category_id` (FK → `category.id`), `created_at` |
| `category` | Main & sub-categories | `id`, `owner_id` (FK → `users.id`), `name`, `color`, `parent_id` (FK → `category.id`, null for main), `active` (boolean, default `true`) |
| `rule` | Comma-separated keyword rules | `id`, `owner_id`, `keyword` (500 chars), `category_id` (1 rule per category/sub-category), `active` |
| `expense` | Expense ledger (`NUMERIC(12,2)`) | `id`, `owner_id`, `description`, `amount`, `currency` (`INR`), `spent_on`, `category_id`, `set_by` (`RULE`/`USER`), `rule_id`, `approved`, `created_at` |
| `summary_job` | Persistent async job queue | `id`, `owner_id`, `period_from`, `period_to`, `delivery`, `status`, `file_key`, `last_error`, `error_history`, `attempt_count`, `next_attempt_at`, `locked_by`, `locked_until`, `created_at`, `finished_at` |
| `financial_setting` | Admin financial config | `setting_key` (PK, e.g. `TOTAL_INCOME`), `amount` (`NUMERIC(12,2)`) |

**Exactly two explicitly configured query indexes** (both on `expense`):
1. `idx_expense_owner_spent_on (owner_id, spent_on)` — date-range filtering, sorting, and cursor pagination.
2. `idx_expense_owner_category (owner_id, category_id)` — category filtering and category-wise aggregations.

## 5. Design Patterns & Principles
- **Strategy**: `CategorizationStrategy` → `KeywordCategorizationStrategy` (sub-category rules checked before main-category rules; case-insensitive comma-separated keywords).
- **Template Method**: `SummaryGeneratorTemplate` → `CsvSummaryGenerator`, `EmailSummaryGenerator`.
- **Producer-Consumer**: `SummaryService` (producer) → `summary_job` DB table (queue) → `SummaryJobWorker` (consumer).
- **DTO & Layered Architecture**: Controllers never expose JPA entities; all dependencies use constructor injection.
- **Lazy Loading & N+1 Prevention**: All `@ManyToOne` mappings use `FetchType.LAZY`, paired with `JOIN FETCH` queries and DB-side aggregations (`SUM`, `COUNT`, `GROUP BY`).

## 6. API Contracts Summary
- **Public**: `GET /actuator/health`, `POST /api/auth/login`, `POST /api/auth/register`
- **Dashboard**: `GET /api/dashboard?fromDate=&toDate=` (Admin: global approved-only + income/savings/HIGH-LOW; User: assigned category & sub-categories)
- **Expenses**: `POST /api/expenses` (`201`), `GET /api/expenses` (filters: `fromDate`, `toDate`, `categoryId`, `userName`, `approved`, `minAmount`, `maxAmount`, `search`, cursor pagination), `GET/PUT/DELETE /api/expenses/{id}`, `PUT /api/expenses/{id}/approve?approved=true|false` (Admin)
- **Categories**: `GET /api/categories` (User receives active sub-categories of assigned active main category; Admin receives all), `POST/PUT/DELETE /api/categories` (Admin only; blocks converting assigned main category to sub-category; blocks deleting categories linked to expenses or rules), `PUT /api/categories/{id}/active?active=true|false` (Admin activate/deactivate; preserves historical expenses and rule records)
- **Rules**: `GET /api/rules` (computes effective `Active`/`Deactive` status from rule + category + parent status without overwriting `rule.active`), `POST/PUT/DELETE /api/rules` (Admin only, 1 rule per category/sub-category; rejects creating/editing rules for inactive categories; blocks deleting rules under deactivated categories; allows empty keyword config), `POST /api/rules/test`
- **Summaries**: `POST /api/summaries` (`202`), `GET /api/summaries`, `GET /api/summaries/{id}`, `GET /api/summaries/{id}/download`
- **Admin**: `GET/POST/PUT/DELETE /api/admin/users` (main-category assignment & safe deletion guard), `GET/PUT /api/admin/income`, `GET /api/admin/jobs`, `GET /api/admin/jobs/{id}`, `POST /api/admin/jobs/{id}/retry`

## 7. Security, Error Handling & Environment Config
- Stateless JWT authentication via `Authorization: Bearer <token>`; CSRF disabled safely (no session cookies).
- Global exception handler returns consistent JSON (`ApiErrorResponse`) for `400` (with `fieldErrors`), `401`, `403`, `404`, `409`, and `500` — never stack traces.
- Environment profiles: `dev`, `staging`, `prod`. Secrets (`DB_PASSWORD`, `JWT_SECRET`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `SONAR_TOKEN`, `SONAR_PROJECT_KEY`) are supplied via `.env` locally (gitignored) and GitHub Secrets in CI.

## 8. CI/CD Workflows (GitHub Actions)
- `pr-validation.yml`: Runs `mvn -B clean verify` against PostgreSQL 16 service on PRs to `main`.
- `code-coverage.yml`: Runs tests + JaCoCo verification (`>= 80%`) and uploads `backend/target/site/jacoco/`.
- `sonarqube.yml`: Builds/verifies with retry logic; skips remote SonarQube upload when `SONAR_HOST_URL` is not set (for local SonarQube 10.6 Community Edition).
- `commit-message-validation.yml`: Enforces Conventional Commits on pushes and PRs.

## 9. Deployment Plan (Render — No AWS)
- **Services**:
  1. **PostgreSQL** (Render Managed Postgres)
  2. **Backend Web Service** (Spring Boot, `SPRING_PROFILES_ACTIVE=prod`, env vars: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`)
  3. **Frontend Static Site** (React Vite build: `npm run build`, publish `dist/`, env var `VITE_API_BASE_URL`)
- **Free-tier notes**: Services sleep after inactivity; local disk storage is ephemeral (use persistent disk or non-AWS object storage in production); Mailpit is for local dev only (configure a real SMTP provider in prod).
- **Rollback**: In Render Dashboard → select previous successful deploy → **Rollback to this deploy**.
