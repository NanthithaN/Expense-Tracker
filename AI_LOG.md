# AI Log — Expense Tracker & Summary

This log tracks the real mistakes the AI made (and approaches it suggested), the decisions I made as the developer, and why I chose each one.

---

### 1. Hardcoded Fallback Secrets & Credentials
- **AI Mistake / Suggestion:** Left fallback values in `application.yml` (`JWT_SECRET`) and `application-dev.yml` (`DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`).
- **Developer Decision:** Removed all hardcoded fallback secrets and credentials so everything is strictly loaded from environment variables (`.env` locally, GitHub Secrets in CI, Render Environment in prod).
- **Why I Chose That:** Prevents accidental use of publicly visible defaults in CI/production and keeps the repository strictly secret-free.

### 2. Committed k6 Output Containing a Live JWT
- **AI Mistake / Suggestion:** Allowed `load-summary.json` (which contained a Bearer JWT token from the k6 `setup()` response) to remain untracked by `.gitignore` and pushed to GitHub.
- **Developer Decision:** Untracked `load-summary.json`, added it to `.gitignore`, and kept all generated test/load reports ignored.
- **Why I Chose That:** Stops authentication tokens from leaking into Git history and clears SonarCloud's secret-detection Quality Gate failure.

### 3. Implicit Inner Join Breaking Main-Category Rules
- **AI Mistake / Suggestion:** Added `r.category.parent.active = true` as an implicit inner join in `RuleRepository`, which silently dropped rules for main categories (where `parent` is `NULL`).
- **Developer Decision:** Replaced the implicit join with an explicit `LEFT JOIN c.parent p` and checked `(p IS NULL OR p.active = true)`.
- **Why I Chose That:** Main categories have no parent (`NULL`); keeping them eligible preserves core auto-categorization and fixed failing repository and integration tests.

### 4. Missing Default Value on `category.active`
- **AI Mistake / Suggestion:** Added `@Column(nullable = false) private boolean active = true;` without a database column default, causing `An unexpected error occurred` on existing PostgreSQL rows.
- **Developer Decision:** Updated the column definition to `boolean not null default true` and added the `ALTER TABLE category ADD COLUMN IF NOT EXISTS active BOOLEAN NOT NULL DEFAULT TRUE;` migration step to the deployment guide.
- **Why I Chose That:** Guarantees existing local and Render PostgreSQL databases upgrade safely without breaking queries or losing data.

### 5. `SummaryJobWorker` Stuck in `QUEUED` (Self-Invocation)
- **AI Mistake / Suggestion:** Called a `@Transactional` method on `this` inside `SummaryJobWorker`, bypassing Spring's transaction proxy so jobs stayed stuck in `QUEUED`.
- **Developer Decision:** Placed `@Transactional` on `pollAndProcess()` and extracted `executeJob()` as a private helper.
- **Why I Chose That:** Ensures Spring applies the transaction boundary cleanly for atomic job claiming, status updates, and exponential backoff retries.

### 6. Rule Deactivation vs. Category Deactivation
- **AI Mistake / Suggestion:** Initially added a separate rule Activate/Deactivate workflow with dashboard exclusion for deactivated rules.
- **Developer Decision:** Reverted the separate rule deactivation workflow and instead drove rule eligibility directly from **Category / Sub-Category activation/deactivation** (computing effective `Active`/`Deactive` status without overwriting `rule.active` and blocking deletion of rules under inactive categories).
- **Why I Chose That:** Keeps a single source of truth — reactivating a category automatically restores its existing rule and dashboard visibility without losing historical data.

### 7. Soft Deletion of Categories & Rules (Preserving History)
- **AI Mistake / Suggestion:** Initially allowed hard deletion or left gaps when a category/sub-category or rule was still linked to historical expenses.
- **Developer Decision:** Blocked permanent deletion of categories/sub-categories tied to approved expenses or rules (using `active = false` soft deactivation instead) and blocked deleting rules whose category or parent category is deactivated.
- **Why I Chose That:** Preserves all foreign-key relationships and historical reimbursement reports without losing past data, while allowing instant reactivation whenever needed.

### 8. Database Table as Queue vs. RabbitMQ
- **AI Mistake / Suggestion:** Suggested evaluating RabbitMQ, an in-memory queue, or a PostgreSQL table for background summary jobs.
- **Developer Decision:** Chose a persistent PostgreSQL table (`summary_job`) with `SummaryJobWorker` polling every 2 seconds, atomic lease claiming (`locked_by`, `locked_until`), 5 retries with exponential backoff, and Admin DLQ replay.
- **Why I Chose That:** Zero extra broker infrastructure to deploy or pay for on Render's free tier, durable across restarts, and trivially inspectable with SQL.

### 9. PIT Mutation Testing Failing in GitHub Actions (`MINION_DIED`)
- **AI Mistake / Suggestion:** Added `mvn -B org.pitest:pitest-maven:mutationCoverage` without `jacoco:prepare-agent`, leaving `@{argLine}` unresolved and crashing the minion JVM.
- **Developer Decision:** Prepended `jacoco:prepare-agent` in the same Maven command with `-Dthreads=1` and `-DjvmArgs=-Xmx1024m,-Dnet.bytebuddy.experimental=true`.
- **Why I Chose That:** Populates `@{argLine}` in memory before PIT reads Surefire's configuration, making the CI mutation check pass reliably.

### 10. Render Docker Build Hitting Maven Central `429`
- **AI Mistake / Suggestion:** Used default `repo.maven.apache.org` in `backend/Dockerfile`, which failed on Render's shared build IP with `429 Too Many Requests` even after retries.
- **Developer Decision:** Configured Google's official Maven Central mirror (`maven-central.storage-download.googleapis.com`) via `/root/.m2/settings.xml` inside the Docker build stage only.
- **Why I Chose That:** Fixes Render builds permanently without affecting local Maven configuration or other environments.

### 11. PostgreSQL `null` Parameter Error in Cursor Pagination
- **AI Mistake / Suggestion:** Passed nullable JPQL parameters directly in `ExpenseRepository.findCursorPageGlobal`, causing PostgreSQL to fail type inference on `null`.
- **Developer Decision:** Added explicit `CAST(:userName AS String)`, `CAST(:search AS String)`, and `CAST(:fromDate AS LocalDate)` casts in JPQL queries.
- **Why I Chose That:** Gives PostgreSQL explicit parameter types for optional history filters while keeping a single fast query backed by our two explicit indexes.

### 12. Seed Script Duplication Flagged by SonarCloud
- **AI Mistake / Suggestion:** Kept a separate 300-row `scripts/seed_expenses_prod_300.sql` in Git alongside `scripts/seed_expenses.sql`, causing SonarCloud duplicated-lines-on-new-code to fail (> 3%).
- **Developer Decision:** Added `sonar.cpd.exclusions=scripts/*.sql` in `sonar-project.properties` and removed `seed_expenses_prod_300.sql` after loading those 300 rows into Render PostgreSQL.
- **Why I Chose That:** Keeps the required 100k local benchmark script intact while clearing the SonarCloud Quality Gate without touching deployed data.

### 13. Non-Root Docker Image & Accessible Form Labels
- **AI Mistake / Suggestion:** Generated the runtime Docker stage running as `root` and form `<label>` tags without `htmlFor`/`id` bindings on `CategoriesPage` and `ExpensesPage`.
- **Developer Decision:** Added a dedicated non-root `app` user in `backend/Dockerfile` (`--chown=app:app`) and wired `htmlFor`/`id` on all filter labels.
- **Why I Chose That:** Follows container security best practices and improves frontend accessibility with zero visual or behavioral change.

### 14. Static Rules & Categories UI Without Responsive Mobile Layout
- **AI Mistake / Suggestion:** Desktop-first tables overflowed horizontally on mobile screens and right-aligned labels misaligned action buttons.
- **Developer Decision:** Built a responsive card layout for Rules at `@media (max-width: 768px)` with left-aligned filters/inputs and aligned `Actions` rows, while leaving desktop unchanged.
- **Why I Chose That:** Makes the app usable on both phone and desktop widths with no horizontal scrolling.

### 15. `CategoryDtos.CategoryResponse` Breaking Existing Tests
- **AI Mistake / Suggestion:** Added `boolean active` to `CategoryResponse` without updating existing unit test instantiations (`DtosTest.java`, `CategoryServiceTest.java`, `RuleServiceTest.java`, `ExpenseServiceTest.java`).
- **Developer Decision:** Updated all affected test mocks/constructors and added explicit tests covering inactive categories, inactive parents, null rule keywords, and `effectiveActive` status computation.
- **Why I Chose That:** Restored 100% test pass rate across all 526 tests and maintained full branch/instruction coverage.
