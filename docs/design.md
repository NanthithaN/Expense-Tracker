# Expense Tracker & Summary — Design Document

## 1. Component Diagram
```mermaid
flowchart LR
    UI["React SPA (Frontend)"] --> NG["Nginx Reverse Proxy & Rate Limiter"]
    NG --> API["Spring Boot Modular Monolith API"]
    API --> DB["PostgreSQL (users, category, rule, expense, summary_job)"]
    API --> Q["summary_job Table (Queue)"]
    W["Scheduled SummaryJobWorker"] --> Q
    W --> DB
    W --> SMTP["EmailService (Mailpit / SMTP)"]
    W --> FS["FileStorageService (Local / Non-AWS Object Store)"]
```

## 2. Summary Request Lifecycle Trace
1. User submits `POST /api/summaries` with `periodFrom`, `periodTo`, and `delivery` (`EMAIL` or `CSV`).
2. `SummaryController` delegates to `SummaryService.enqueue()`, inserting a `summary_job` row with status `QUEUED` and returning `202 Accepted` immediately.
3. `SummaryJobWorker` polls eligible jobs in batches and atomically claims each job (`QUEUED` → `PROCESSING`) using a lease (`locked_by`, `locked_until`).
4. `SummaryGeneratorTemplate` runs `SummaryCalculator.calculate()` (identical DB aggregation used by the Dashboard).
5. Delivery executes via `EmailSummaryGenerator` or `CsvSummaryGenerator`.
6. On success, the job transitions to `DONE` and sets `finished_at` (and `file_key` for CSV).
7. On failure, `attempt_count` increments with exponential backoff (`2s, 4s, 8s, 16s`). On attempt 5, status becomes `FAILED` for manual admin retry (`POST /api/admin/jobs/{id}/retry`).

## 3. Database Tables & Explicit Indexes
- Tables: `users`, `category`, `rule`, `expense`, `summary_job`.
- All monetary columns use `NUMERIC(12,2)` mapped to `BigDecimal`.
- **Exactly two explicitly configured query indexes**, both on `expense`:
  1. `idx_expense_owner_spent_on (owner_id, spent_on)` — date-range filtering, sorting, and cursor pagination.
  2. `idx_expense_owner_category (owner_id, category_id)` — category filtering and category-wise summary aggregations.
- No Flyway/Liquibase migrations are included; JPA `ddl-auto` is configured per environment (`update` in `dev`, `validate` in `staging`/`prod`).

## 4. API Contracts
- `POST /api/auth/login` (public) → `200 OK` JWT + user info
- `GET /actuator/health` (public) → `200 OK`
- `POST/GET/PUT/DELETE /api/expenses` → cursor pagination, filtering, ownership enforced (`403` on cross-user access)
- `GET/POST/PUT/DELETE /api/categories` → ownership enforced, `409` on duplicate or in-use delete
- `GET/POST/PUT/DELETE /api/rules`, `POST /api/rules/test` → keyword matching via Strategy pattern
- `POST /api/summaries` → `202 Accepted`; `GET /api/summaries`, `GET /api/summaries/{id}`, `GET /api/summaries/{id}/download`
- `GET /api/admin/jobs`, `GET /api/admin/jobs/{id}`, `POST /api/admin/jobs/{id}/retry` → `ROLE_ADMIN` only

## 5. Failure Handling & Security
- Global exception handler maps `400`, `401`, `403`, `404`, `409`, and `500` consistently without leaking stack traces.
- Passwords hashed with BCrypt; JWT stateless auth; no secrets committed to repository.
- Expired worker leases (`locked_until < now`) are safely reclaimed to prevent stuck `PROCESSING` jobs.

## 6. Lazy Loading & N+1 Prevention
- All `@ManyToOne` relationships use `FetchType.LAZY`.
- Repositories use `JOIN FETCH` when category/owner data is needed and DB-side aggregations (`SUM`, `COUNT`, `GROUP BY`) for dashboards and summaries.
