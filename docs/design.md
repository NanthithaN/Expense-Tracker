# Expense Tracker & Summary — Design Document

## 1. Overview
A production-oriented modular monolith for tracking daily expenses in INR (`NUMERIC(12,2)` / `BigDecimal`), automatically categorizing them using admin-managed keyword rules across main and sub-categories, enforcing role-based approval workflows, and generating asynchronous period summaries via Email (Mailpit / SMTP) or invoice-style CSV downloads.

## 2. Component Diagram (with Data Flow)
```mermaid
flowchart TB
    UI["React SPA (Vite)\nDashboard · Expenses · Categories · Rules · Summaries · Admin Jobs"]
    NG["Nginx Reverse Proxy\n& Rate Limiter (login: 5r/m, api: 60r/m)"]
    API["Spring Boot REST API\n(Controllers → Services → Repositories)"]
    SEC["JWT Auth Filter & RBAC\n(ADMIN / USER, stateless)"]
    Q[("summary_job Table\n(Persistent DB Queue)")]
    W["SummaryJobWorker\n(@Scheduled every 2s · lease lock · 5 retries)"]
    CALC["SummaryCalculator\n(DB-side SUM / COUNT / GROUP BY)"]
    DB[("PostgreSQL 16\nusers · category · rule · expense · financial_setting")]
    EMAIL["EmailService Interface\n(Mailpit local / SMTP prod)"]
    FS["FileStorageService Interface\n(Local Disk / Persistent Storage)"]

    UI -->|"HTTPS JSON + Bearer JWT"| NG
    NG -->|"Proxied /api/* requests"| SEC
    SEC -->|"Authenticated principal"| API
    API -->|"CRUD & filtered queries"| DB
    API -->|"Dashboard totals"| CALC
    CALC -->|"Aggregate SQL"| DB
    API -->|"1. INSERT QUEUED job\n2. Return 202 Accepted"| Q
    W -->|"3. Poll & atomic claimJob\n(locked_by, locked_until)"| Q
    W -->|"4. Compute totals"| CALC
    W -->|"5a. EMAIL delivery"| EMAIL
    W -->|"5b. CSV write (file_key)"| FS
    W -->|"6. Update DONE / retry backoff / FAILED"| Q
    UI -.->|"GET /api/summaries/{id}/download"| API
    API -.->|"Stream CSV"| FS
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

**Why 2 Extra Tables Were Added (beyond the starter spec):**
The capstone spec starts with 4 tables (`category`, `rule`, `expense`, `summary_job`). We added **2 extra tables** to support real multi-user authentication and admin financial tracking:
1. **`users`** — Stores accounts, BCrypt-hashed passwords, roles (`ADMIN` / `USER`), and `assigned_category_id`. Without it, `owner_id` on `category`, `rule`, `expense`, and `summary_job` would have no foreign-key target, and JWT login / RBAC / category-to-user assignment would not be possible.
2. **`financial_setting`** — Stores admin-configured financial values (such as `TOTAL_INCOME`) as a clean key-value table using `NUMERIC(12,2)`, so the admin dashboard can calculate `netSavings`, `savingsRate`, and `HIGH`/`LOW` spending status dynamically without hardcoding numbers in code.

**Why This Schema Was Chosen:**
- **Monetary accuracy:** `NUMERIC(12,2)` in PostgreSQL paired with `BigDecimal` in Java avoids floating-point rounding errors so dashboard and summary totals always match to the paisa.
- **Hierarchy without extra join tables:** Self-referencing `category.parent_id` handles both main categories (`parent_id IS NULL`) and sub-categories cleanly.
- **Safe history preservation:** `category.active` (default `true`) lets admins deactivate categories/sub-categories without deleting historical `expense` rows or breaking foreign keys.
- **Full auditability:** `expense.set_by` (`RULE` / `USER`), `expense.rule_id`, and `expense.approved` preserve how every expense was categorized and approved.

**Why a Database Table (`summary_job`) Was Chosen as the Queue (instead of RabbitMQ):**
- **Zero extra infrastructure:** Reuses the existing PostgreSQL database, keeping the app a simple modular monolith with no separate broker to deploy, monitor, or pay for (ideal for Render's free tier).
- **Durability & crash safety:** Jobs are persisted immediately on `POST /api/summaries` (`202 Accepted`) and survive server restarts.
- **Atomic claiming & observability:** `claimJob` uses a conditional `UPDATE` with `locked_by` and `locked_until` so two workers never process the same job twice and crashed leases recover automatically. Every job's `status`, `attempt_count`, `next_attempt_at`, `last_error`, and `error_history` is queryable with plain SQL and visible in the **Admin Jobs** UI.
- **Trade-off acknowledged:** Polling PostgreSQL every 2 seconds wouldn't scale to thousands of jobs/sec like RabbitMQ or Kafka, but for tens to hundreds of summary requests per hour it is simpler, cheaper, and reliable. Because the worker is decoupled behind `SummaryService`/`SummaryJobWorker`, swapping in RabbitMQ later would not require changing the API or UI.

**Exactly two explicitly configured query indexes** (both on `expense`):
1. `idx_expense_owner_spent_on (owner_id, spent_on)` — date-range filtering, sorting, and cursor pagination.
2. `idx_expense_owner_category (owner_id, category_id)` — category filtering and category-wise aggregations.

## 5. Design Patterns & Principles
- **Strategy**: `CategorizationStrategy` → `KeywordCategorizationStrategy` (sub-category rules checked before main-category rules; case-insensitive comma-separated keywords).
- **Template Method**: `SummaryGeneratorTemplate` → `CsvSummaryGenerator`, `EmailSummaryGenerator`.
- **Producer-Consumer**: `SummaryService` (producer) → `summary_job` DB table (queue) → `SummaryJobWorker` (consumer).
- **DTO & Layered Architecture**: Controllers never expose JPA entities; all dependencies use constructor injection.
- **Lazy Loading & N+1 Prevention**: All `@ManyToOne` mappings use `FetchType.LAZY`, paired with `JOIN FETCH` queries and DB-side aggregations (`SUM`, `COUNT`, `GROUP BY`).

## 6. Complete API Contracts
All endpoints except `/actuator/health`, `/api/auth/login`, and `/api/auth/register` require `Authorization: Bearer <jwt>`.
Global error format (`ApiErrorResponse`):
```json
{ "timestamp": "2026-12-29T10:00:00Z", "status": 400, "error": "Bad Request", "message": "Validation failed", "path": "/api/expenses", "fieldErrors": { "amount": "must be greater than 0" } }
```

### Auth & Health
| Method | Path | Access | Request Body / Params | Success Response | Errors |
|---|---|---|---|---|---|
| `GET` | `/actuator/health` | Public | — | `200` `{"status":"UP","groups":["liveness","readiness"]}` | `503` |
| `POST` | `/api/auth/register` | Public | `{ "name", "email", "password" }` | `201` `{ "token", "user": { "id", "name", "email", "role", "assignedCategoryId", "assignedCategoryName" } }` | `400`, `409` |
| `POST` | `/api/auth/login` | Public | `{ "email", "password" }` | `200` `{ "token", "user": { "id", "name", "email", "role", "assignedCategoryId", "assignedCategoryName" } }` | `400`, `401` |

### Dashboard
| Method | Path | Access | Request Body / Params | Success Response | Errors |
|---|---|---|---|---|---|
| `GET` | `/api/dashboard` | Auth | `?fromDate=YYYY-MM-DD&toDate=YYYY-MM-DD` | `200` `{ "periodFrom", "periodTo", "totalSpending", "totalExpenses", "totalIncome", "netSavings", "savingsRate", "expenseStatus", "categoryName", "categoryBreakdown": [...], "topExpenses": [...] }` | `400`, `401` |

### Expenses
| Method | Path | Access | Request Body / Params | Success Response | Errors |
|---|---|---|---|---|---|
| `GET` | `/api/expenses` | Auth | `?fromDate&toDate&categoryId&userName&approved&minAmount&maxAmount&search&cursor&size` | `200` `{ "items": [ExpenseResponse], "nextCursor", "hasNext" }` | `400`, `401` |
| `GET` | `/api/expenses/{id}` | Auth | Path `id` | `200` `ExpenseResponse` | `401`, `403`, `404` |
| `POST` | `/api/expenses` | Auth | `{ "description", "amount", "spentOn", "categoryId" (optional) }` | `201` `ExpenseResponse` | `400`, `401`, `403`, `404`, `409` |
| `PUT` | `/api/expenses/{id}` | Auth | `{ "description", "amount", "spentOn", "categoryId" (optional) }` | `200` `ExpenseResponse` | `400`, `401`, `403`, `404`, `409` |
| `DELETE` | `/api/expenses/{id}` | Auth | Path `id` | `204` No Content | `401`, `403`, `404`, `409` |
| `PUT` | `/api/expenses/{id}/approve` | `ADMIN` | `?approved=true\|false` | `200` `ExpenseResponse` | `401`, `403`, `404` |

### Categories & Sub-Categories
| Method | Path | Access | Request Body / Params | Success Response | Errors |
|---|---|---|---|---|---|
| `GET` | `/api/categories` | Auth | — | `200` `[{ "id", "ownerId", "name", "color", "parentId", "parentName", "active" }]` *(USER receives active sub-categories of assigned active main category)* | `401` |
| `POST` | `/api/categories` | `ADMIN` | `{ "name", "color" (#RRGGBB), "parentId" (optional) }` | `201` `CategoryResponse` | `400`, `401`, `403`, `404`, `409` |
| `PUT` | `/api/categories/{id}` | `ADMIN` | `{ "name", "color", "parentId" (optional) }` | `200` `CategoryResponse` | `400`, `401`, `403`, `404`, `409` |
| `PUT` | `/api/categories/{id}/active` | `ADMIN` | `?active=true\|false` | `200` `CategoryResponse` | `401`, `403`, `404` |
| `DELETE` | `/api/categories/{id}` | `ADMIN` | Path `id` | `204` No Content | `401`, `403`, `404`, `409` |

### Rules
| Method | Path | Access | Request Body / Params | Success Response | Errors |
|---|---|---|---|---|---|
| `GET` | `/api/rules` | Auth | — | `200` `[{ "id", "ownerId", "keyword", "categoryId", "categoryName", "active" }]` *(`active` reflects effective status of rule + category + parent)* | `401` |
| `POST` | `/api/rules` | `ADMIN` | `{ "keyword" (comma-separated, optional), "categoryId", "active" }` | `201` `RuleResponse` | `400`, `401`, `403`, `404`, `409` |
| `PUT` | `/api/rules/{id}` | `ADMIN` | `{ "keyword", "categoryId", "active" }` | `200` `RuleResponse` | `400`, `401`, `403`, `404`, `409` |
| `DELETE` | `/api/rules/{id}` | `ADMIN` | Path `id` | `204` No Content | `401`, `403`, `404`, `409` |
| `POST` | `/api/rules/test` | Auth | `{ "description", "keyword" (optional) }` | `200` `{ "matched", "ruleId", "matchedKeyword", "categoryId", "categoryName" }` | `400`, `401` |

### Asynchronous Summaries
| Method | Path | Access | Request Body / Params | Success Response | Errors |
|---|---|---|---|---|---|
| `POST` | `/api/summaries` | Auth | `{ "periodFrom", "periodTo", "delivery": "EMAIL"\|"CSV" }` | `202` `SummaryJobResponse` (`status: "QUEUED"`) | `400`, `401` |
| `GET` | `/api/summaries` | Auth | — | `200` `[SummaryJobResponse]` | `401` |
| `GET` | `/api/summaries/{id}` | Auth | Path `id` | `200` `SummaryJobResponse` | `401`, `403`, `404` |
| `GET` | `/api/summaries/{id}/download` | Auth | Path `id` | `200` `text/csv` attachment | `401`, `403`, `404`, `409` |

### Admin Management & Jobs (DLQ)
| Method | Path | Access | Request Body / Params | Success Response | Errors |
|---|---|---|---|---|---|
| `GET` | `/api/admin/users` | `ADMIN` | — | `200` `[UserResponse]` | `401`, `403` |
| `POST` | `/api/admin/users` | `ADMIN` | `{ "name", "email", "password", "role", "assignedCategoryId" }` | `201` `UserResponse` | `400`, `401`, `403`, `409` |
| `PUT` | `/api/admin/users/{id}` | `ADMIN` | `{ "name", "email", "password", "role", "assignedCategoryId" }` | `200` `UserResponse` | `400`, `401`, `403`, `404`, `409` |
| `DELETE` | `/api/admin/users/{id}` | `ADMIN` | Path `id` | `204` No Content | `401`, `403`, `404`, `409` |
| `GET` | `/api/admin/income` | `ADMIN` | — | `200` `{ "totalIncome" }` | `401`, `403` |
| `PUT` | `/api/admin/income` | `ADMIN` | `{ "totalIncome" }` | `200` `{ "totalIncome" }` | `400`, `401`, `403` |
| `GET` | `/api/admin/jobs` | `ADMIN` | `?status=QUEUED\|PROCESSING\|DONE\|FAILED` | `200` `[SummaryJobResponse]` | `401`, `403` |
| `GET` | `/api/admin/jobs/{id}` | `ADMIN` | Path `id` | `200` `SummaryJobResponse` | `401`, `403`, `404` |
| `POST` | `/api/admin/jobs/{id}/retry` | `ADMIN` | Path `id` | `200` `SummaryJobResponse` (`status: "QUEUED"`) | `401`, `403`, `404`, `409` |

## 7. Technology Choices, Expected Volume, Failure Handling & Security
- **Technology Choices & Reasons:**
  - **Spring Boot 3.3.5 (Java 21):** Mature ecosystem for REST APIs, Spring Security/JWT, JPA/Hibernate, and `@Scheduled` background workers.
  - **PostgreSQL 16:** Strong ACID transactions, exact `NUMERIC(12,2)` arithmetic, reliable foreign-key integrity, and support for atomic queue claiming (`summary_job`).
  - **React + Vite (SPA):** Fast builds, responsive UI (desktop sidebar + mobile menu), single `apiClient.js` module, and clean loading/error/empty states.
  - **Nginx:** Reverse proxy with built-in rate limiting (`login_limit: 5r/m`, `api_limit: 60r/m`).
  - **Mailpit / Local Disk behind interfaces (`EmailService`, `FileStorageService`):** Zero-cost local dev integrations that swap cleanly to real SMTP/object storage in production via config.
- **Expected Volume & How the App Copes in Production:**
  - Designed and benchmarked with **100,000+ expense rows over 2 years** (`scripts/seed_expenses.sql`) and tested with **k6** (`scripts/load_test.js`, p95 latency report).
  - Keeps screens fast via **cursor pagination** (`spent_on DESC, id DESC`, max 100/page) instead of slow `OFFSET`, **DB-side aggregations** (`SUM`, `COUNT`, `GROUP BY`) instead of loading rows into memory, **lazy loading + `JOIN FETCH`** to eliminate N+1 queries, and the **two explicit indexes** on `expense`.
- **Failure Handling:**
  - **Global JSON error handler (`GlobalExceptionHandler`):** Returns consistent `ApiErrorResponse` JSON for `400` (with `fieldErrors`), `401`, `403`, `404`, `409`, and `500` — never stack traces.
  - **Async job retries & DLQ:** Failed summary jobs record `last_error`, increment `attempt_count`, and retry with exponential backoff (`2s, 4s, 8s, 16s`). After **5 failed attempts**, jobs move to `FAILED` for Admin inspection and manual replay (`POST /api/admin/jobs/{id}/retry`).
  - **Optimistic UI rollback:** Admin approval toggles update immediately and roll back automatically if the API call fails.
- **Security & Secrets:**
  - Stateless JWT authentication (`Authorization: Bearer <token>`, **24h expiry**, `SessionCreationPolicy.STATELESS`); CSRF disabled safely because no session cookies are used.
  - BCrypt password hashing; role-based access control (`ADMIN` / `USER`) enforced on backend APIs and ownership checks on every read/write.
  - **No secrets or credentials in the repository:** `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `ADMIN_EMAIL`, `ADMIN_PASSWORD`, `SONAR_TOKEN`, and `MAIL_*` are all injected from environment variables (`.env` locally, gitignored; GitHub Secrets in CI; Render Environment in prod). Neither `application.yml` nor `application-dev.yml` contains hardcoded credentials or fallback secrets.
  - Environment profiles: `dev`, `staging`, `prod`.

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
