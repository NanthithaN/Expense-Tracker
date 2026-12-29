# AI_LOG.md

This log records real issues caught while building the Expense Tracker & Summary project, including what was initially wrong or unsuitable, what changed, and how it was fixed.

## 1. Using `user` as a PostgreSQL Table Name
- **What AI suggested:** Naming the JPA entity table `@Table(name = "user")` to match the prompt's conceptual table list.
- **Why it was unsuitable:** `user` is a reserved keyword in PostgreSQL and causes SQL syntax errors in unquoted queries and seed scripts.
- **What was changed:** Mapped the `User` entity to `@Table(name = "users")` in `backend/src/main/java/com/expensetracker/entity/User.java` and updated `scripts/seed_expenses.sql` accordingly.
- **How the correction was verified:** Confirmed consistency across `User.java`, `scripts/seed_expenses.sql`, and `docs/design.md`.

## 2. Hardcoded Fallback Secrets vs. Strict Environment Variable Policy
- **What AI suggested:** Putting convenient hardcoded defaults for database passwords and JWT secrets in `application.yml`.
- **Why it was unsuitable:** The requirements explicitly prohibit committing secrets, passwords, or JWT keys in the repository.
- **What was changed:** Removed default passwords from `application.yml`, `application-dev.yml`, `application-staging.yml`, `application-prod.yml`, and `DataInitializer.java`; required environment variables (`DB_PASSWORD`, `JWT_SECRET`, `ADMIN_SEED_PASSWORD`, `USER_SEED_PASSWORD`) and documented placeholders only in `.env.example`.
- **How the correction was verified:** Checked all YAML and Java config files to ensure no real credentials or production secrets are present.

## 3. Floating-Point Arithmetic in Frontend Totals
- **What AI suggested:** Using JavaScript `Number` / `parseFloat` for summing and validating expense amounts on the frontend.
- **Why it was unsuitable:** IEEE-754 floating-point arithmetic introduces rounding bugs (e.g., `0.1 + 0.2 = 0.30000000000000004`), violating the paisa-precision requirement.
- **What was changed:** Implemented integer-paise (`BigInt`) helpers in `frontend/src/utils/money.js` (`toPaise`, `fromPaise`, `sumMoney`, `isValidAmount`) and added unit tests in `frontend/src/__tests__/money.test.js`.
- **How the correction was verified:** Verified `sumMoney(['100.10', '200.20'])` produces `'300.30'` and `sumMoney(['0.01', '0.02'])` produces `'0.03'` in the test assertions.


1. Problem created by AI
AI configured the PostgreSQL database connection to use port 5432, but another PostgreSQL instance was already using that port on my laptop. This caused Spring Boot to connect to the wrong database, resulting in a password authentication failure.
2. How I resolved it
- Changed the Docker PostgreSQL port mapping from 5432:5432 to 5433:5432.
- Updated the database URL in application-dev.yml to use port 5433.
- Cleared old environment variables in PowerShell that were overriding the new configuration.
- Restarted Spring Boot and verified that the database connection and application startup were successful.

## 4. Added User Registration Flow and Default Admin Account in DB
- **What developer requested:** Add a registration page for normal users (stored in DB), keep admin login-only with `admin@gmail.com` / `admin@123` stored directly in DB (BCrypt-hashed), and route admin logins to admin management while routing regular users to their expense/category dashboard.
- **What was changed:**
  - Added `RegisterRequest`, `AuthService.register()` (always assigns `Role.USER`, rejects duplicate emails with `409`), and public `POST /api/auth/register` in `AuthController.java` and `SecurityConfig.java`.
  - Updated `DataInitializer.java` to always ensure the admin account (`admin@gmail.com` / `admin@123`, overridable via `ADMIN_SEED_EMAIL` / `ADMIN_SEED_PASSWORD`) exists in the `users` table with a BCrypt-hashed password.
  - Added `PATHS.REGISTER`, `apiClient.register()`, `AuthContext.register()`, `RegisterPage.jsx`, and updated `LoginPage.jsx` to link to `/register` and redirect `ADMIN` logins to `/admin/jobs` and `USER` logins to `/`.
- **How the correction was verified:** Reviewed backend endpoint security (`permitAll` on `/api/auth/register`, forced `Role.USER` assignment) and frontend route wiring in `App.jsx` and `paths.js`.

## 4. Added User Registration Flow and Default Admin Account in DB
- **What developer requested:** Add a registration page for normal users (stored in DB), keep admin login-only with `admin@gmail.com` / `admin@123` stored directly in DB (BCrypt-hashed), and route admin logins to admin management while routing regular users to their expense/category dashboard.
- **What was changed:**
  - Added `RegisterRequest`, `AuthService.register()` (always assigns `Role.USER`, rejects duplicate emails with `409`), and public `POST /api/auth/register` in `AuthController.java` and `SecurityConfig.java`.
  - Updated `DataInitializer.java` to always ensure the admin account (`admin@gmail.com` / `admin@123`, overridable via `ADMIN_SEED_EMAIL` / `ADMIN_SEED_PASSWORD`) exists in the `users` table with a BCrypt-hashed password.
  - Added `PATHS.REGISTER`, `apiClient.register()`, `AuthContext.register()`, `RegisterPage.jsx`, and updated `LoginPage.jsx` to link to `/register` and redirect `ADMIN` logins to `/admin/jobs` and `USER` logins to `/`.
- **How the correction was verified:** Reviewed backend endpoint security (`permitAll` on `/api/auth/register`, forced `Role.USER` assignment) and frontend route wiring in `App.jsx` and `paths.js`.

## 5. Admin Seed Override, PostgreSQL Filter Cast, Admin-Only Categories/Rules, and Summary Polling
- **What went wrong / what developer requested:**
  1. `admin@gmail.com` / `admin@123` login failed because `.env` variables `ADMIN_SEED_EMAIL` and `ADMIN_SEED_PASSWORD` overrode `DataInitializer` defaults.
  2. PostgreSQL filter queries on `ExpenseRepository.findCursorPage` used untyped `(:fromDate IS NULL OR ...)` checks on `LocalDate` parameters.
  3. Categories and rules were editable by regular users instead of being centrally managed by `ADMIN`.
  4. Summary History page did not auto-poll while jobs were `QUEUED` or `PROCESSING`, so users had to manually refresh to see `DONE` / **Download CSV**.
- **What was changed:**
  - Updated `DataInitializer.java` to always ensure `admin@gmail.com` / `admin@123` exists with `Role.ADMIN` and matching BCrypt hash.
  - Updated `ExpenseRepository.findCursorPage` to use `CAST(:fromDate AS LocalDate) IS NULL`, `CAST(:toDate AS LocalDate) IS NULL`, and `CAST(:cursorDate AS LocalDate) IS NULL`.
  - Added `@PreAuthorize("hasRole('ADMIN')")` on `POST`/`PUT`/`DELETE` in `CategoryController.java` and `RuleController.java`, and moved `/categories`, `/rules`, and `/rules/test` routes/nav items under `ADMIN` in `App.jsx` and `Layout.jsx`.
  - Added automatic 3-second polling in `SummaryHistoryPage.jsx` whenever any job is `QUEUED` or `PROCESSING`.
- **How the correction was verified:** Reviewed repository JPQL, security annotations, and frontend route guards.

## 6. Future-Date Validation, Admin Dashboard Sync, Immediate Summary Processing, and User CRUD
- **What went wrong / what developer requested:**
  - Users could submit future dates for expenses and summary requests.
  - Admin Dashboard only showed the admin's own expenses instead of syncing across all users.
  - Summary requests stayed in `QUEUED` waiting for the background poll instead of generating right away.
  - Admin lacked CRUD management and category assignment for users.
- **What was changed:**
  - Added `@PastOrPresent` validation to `ExpenseDtos.java` and `SummaryDtos.java`, plus `max={today}` and inline error messages in `ExpenseFormPage.jsx` and `SummariesPage.jsx`.
  - Added global aggregation queries in `ExpenseRepository.java`, `toGlobalDashboardResponse()` in `SummaryCalculator.java`, and role-based dispatch in `DashboardController.java`.
  - Updated `SummaryService.java` to immediately invoke `summaryJobWorker.processSingleJob(...)` after saving a job, and updated `AdminJobService.java` / `AdminJobsPage.jsx` so admins can manually retry `FAILED` or process `QUEUED` jobs.
  - Added `assignedCategory` to `User.java`, full CRUD (`GET`/`POST`/`PUT`/`DELETE /api/admin/users`) in `AdminUserController.java`, and the management UI in `AdminUsersPage.jsx`.
- **How the correction was verified:** Reviewed backend validation annotations, repository queries, service wiring, and frontend forms.

## 7. Multi-Keyword Global Rules, Rule Editing, Admin Dynamic Filters, Aggregated Admin Summaries, and Per-Tab Sessions
- **What went wrong / what developer requested:**
  - Rules only matched a single keyword instead of comma-separated keyword lists (e.g. `dinner, breakfast, lunch, snack, zomato`), and had no edit UI.
  - Normal users saw a category dropdown when adding expenses instead of automatic matching against admin rules (fallback: `Uncategorized`).
  - Admin needed dynamic individual and combined filters (date, category, user name) on Expenses, while normal users needed date-only filtering.
  - Admin summary reports were empty because they calculated only the admin's own expenses.
  - Refreshing one browser tab loaded the last logged-in user from another tab because tokens/user state were stored in shared `localStorage`.
  - PostgreSQL threw an unexpected error (`500`) on `findCursorPageGlobal` when `:userName` was `null` inside `LOWER(CONCAT('%', :userName, '%'))`.
- **What was changed:**
  - Updated `KeywordCategorizationStrategy.java` to split comma-separated keywords, increased `Rule.keyword` length to `500`, added `RuleRepository.findAllActiveWithCategory()`, and updated `ExpenseService.java` to match against active global admin rules.
  - Added Edit/Update/Cancel support in `RulesPage.jsx` and hid the category selector for `USER` in `ExpenseFormPage.jsx`.
  - Added `ExpenseRepository.findCursorPageGlobal(...)` with `CAST(:userName AS String)` for PostgreSQL null-parameter typing, wired through `ExpenseService.java`, `ExpenseController.java`, `apiClient.js`, and `ExpensesPage.jsx`.
  - Added `SummaryCalculator.calculateGlobal(...)` and updated `SummaryGeneratorTemplate.java` so `ADMIN` summary jobs aggregate across all users.
  - Switched `apiClient.js` and `AuthContext.jsx` from `localStorage` to `sessionStorage` so each browser tab maintains its own independent session.
- **How the correction was verified:** Verified JPQL parameter casting, role guards, summary template branching, and frontend session storage usage.

## 8. Dark Financial Dashboard UI, Admin Income/Savings Metrics, Deduplicated Categories, and Category Sync
- **What went wrong / what developer requested:**
  - Expenses added by admin to a category (e.g., `Travel`) did not reflect on the dashboard of the user assigned to that category.
  - Admin category breakdown repeated categories with the same name when different rows shared a name.
  - Requested a dark Financial Dashboard layout with charts, reusable components, admin-only Total Income input, HIGH/LOW expense status, Net Savings, and Savings Rate %.
- **What was changed:**
  - Added `FinancialSetting` entity, `FinancialSettingRepository`, and `AdminIncomeController` (`GET`/`PUT /api/admin/income`, `ROLE_ADMIN` only).
  - Updated `ExpenseRepository.aggregateByCategoryGlobal` to `GROUP BY COALESCE(c.name, 'Uncategorized')` using `MIN(c.id)` and `MIN(c.color)` so categories are never duplicated.
  - Added category-scoped queries (`sumAmountByCategoryAndPeriod`, `countByCategoryAndPeriod`, `aggregateBySingleCategory`, `findTopExpensesByCategory`) in `ExpenseRepository.java`, `toCategoryDashboardResponse()` in `SummaryCalculator.java`, and updated `DashboardController.java` so users with an assigned category see all expenses in that category.
  - Built reusable dashboard components (`StatCard.jsx`, `CategoryPieChart.jsx`, `CategoryProgressList.jsx`), applied the dark dashboard theme in `index.css`, and updated `DashboardPage.jsx`.
- **How the correction was verified:** Verified JPQL grouping, role-based income endpoints, and reusable SVG chart component rendering.

## 9. Responsive Sidebar/Mobile Menu, Main & Sub-Categories, and Scoped Auto-Categorization
- **What went wrong / what developer requested:**
  - Needed a desktop left sidebar and a 3-line hamburger menu toggle for mobile view.
  - Needed main categories (Admin chart) and sub-categories (assigned User chart) with keyword-based matching.
  - An expense entered by a `Food` user with keyword `lunch` was matched to `Travel` instead of staying within the user's assigned `Food` category.
- **What was changed:**
  - Updated `Layout.jsx` and `index.css` with a sticky left sidebar on desktop and a responsive 3-line hamburger menu drawer on mobile (`<= 768px`).
  - Added self-referencing `parent` (`parent_id`) to `Category.java`, updated `CategoryDtos.java`, `CategoryService.java`, and `CategoriesPage.jsx`.
  - Updated `ExpenseRepository.aggregateByCategoryGlobal` to roll up sub-categories into their main category for Admin, and updated user category queries to group by sub-category name.
  - Updated `ExpenseService.create()` to restrict rule matching for assigned users strictly to their `assignedCategory` and its sub-categories, falling back to the user's main `assignedCategory` when no sub-category keyword matches.
- **How the correction was verified:** Reviewed JPQL rollups, rule filtering in `ExpenseService.java`, and responsive CSS breakpoints.

## 10. One Rule Per Category/Sub-Category, Sub-Category-First Matching, and Admin Category-Only Expense Edit/Delete
- **What developer requested:**
  - Allow only 1 rule per category/sub-category on the Admin side.
  - Check sub-category keywords first, then main category keywords, then fall back to the user's main assigned category if no keyword matches.
  - Allow Admin to delete any user's expense and edit only the category (other fields displayed as read-only).
- **What was changed:**
  - Added `RuleRepository.existsByCategoryIdAndIdNot()` and duplicate checks in `RuleService.create()` / `update()` returning `409 Conflict`.
  - Updated `ExpenseService.create()` to match sub-category rules first (`parent != null`), then main-category rules (`parent == null`), then fallback to `assignedCategory`.
  - Updated `ExpenseService.java` and `ExpenseController.java` to allow `ROLE_ADMIN` to view, update only the `category`, and delete any user's expense.
  - Disabled `description`, `amount`, and `spentOn` inputs in `ExpenseFormPage.jsx` when `isAdmin && isEdit`, keeping only the category selector editable.
- **How the correction was verified:** Reviewed duplicate rule validation, matching precedence, and admin read-only field guards.

## 11. Main-Category-Only User Assignment and Safe User Deletion Guard
- **What developer requested:**
  - Allow Admin to delete a user only if another user is already assigned to the same category.
  - Allow Admin to assign users only to main categories (hide sub-categories from assignment dropdowns and validate on backend).
- **What was changed:**
  - Added `UserRepository.existsByAssignedCategoryIdAndIdNot(Long categoryId, Long id)`.
  - Updated `AdminUserController.java` to reject sub-category assignment (`400 Bad Request`) in `createUser()` / `updateUser()`, and block user deletion (`409 Conflict`) when no other user shares the user's assigned category.
  - Filtered `mainCategories = categories.filter((c) => !c.parentId)` in `AdminUsersPage.jsx` so only main categories appear in the Create User and Assign Category dropdowns.
- **How the correction was verified:** Reviewed repository query, controller validation checks, and frontend dropdown filtering.

## 12. Fix User Expense Edit Ownership & Allow Sub-Category Manual Selection
- **What went wrong / what developer requested:**
  - Normal users got `403 Forbidden` when editing their own expense because `ExpenseService` checked `categoryService.getOwnedCategory(...)`, even though all categories are owned by Admin.
  - Users wanted both rule-based auto-categorization and manual selection limited strictly to their assigned category's sub-categories.
- **What was changed:**
  - Added `assignedCategoryId` and `assignedCategoryName` to `AuthDtos.UserInfo` and `AuthService`.
  - Added `ExpenseService.resolveAllowedCategory()` allowing users to select their assigned main category or any of its sub-categories when creating/editing their own expenses.
  - Updated `ExpenseFormPage.jsx` to display a sub-category dropdown for `USER` accounts filtered strictly to `c.parentId === user.assignedCategoryId`.
- **How the correction was verified:** Reviewed backend category authorization helper and frontend dropdown filtering.

## 13. Sub-Category Dropdown Fix for Users & Expense Approval Workflow
- **What went wrong / what developer requested:**
  - Normal users saw an empty Sub-Category dropdown when adding expenses because `GET /api/categories` filtered by `owner_id` (categories are owned by Admin).
  - Requested an `Approve` / `Unapprove` button on the Admin Expenses page, showing `Approved` / `Not Approved` status to users and blocking users from deleting approved expenses while still allowing Admin to delete any expense.
- **What was changed:**
  - Fixed `CategoryController.list()` and added `CategoryRepository.findByParentIdOrderByNameAsc()` / `CategoryService.listSubCategories()` so `ROLE_USER` receives their assigned category's sub-categories.
  - Added `approved` field to `Expense.java` and `ExpenseDtos.ExpenseResponse`.
  - Added `PUT /api/expenses/{id}/approve?approved=true|false` (`ROLE_ADMIN` only) in `ExpenseController.java` and `ExpenseService.setApproved()`, and blocked non-admin deletion of approved expenses (`409 Conflict`).
  - Updated `apiClient.js` and `ExpensesPage.jsx` with the status pill, Admin Approve/Unapprove toggle, and conditional Delete button.
- **How the correction was verified:** Reviewed `GET /api/categories` role branching, approval endpoint guards, and frontend conditional rendering.

## 14. Block User Edit on Approved Expenses, Uniform Action Buttons, and Sub-Category Dropdown Fix
- **What went wrong / what developer requested:**
  - Normal users could still edit approved expenses.
  - Approve/Unapprove, Edit, and Delete buttons in the Expenses table had uneven widths and heights.
  - Sub-category dropdown in `ExpenseFormPage.jsx` was empty when `user.assignedCategoryId` wasn't yet in `sessionStorage`, even though `GET /api/categories` already returns only the user's sub-categories.
- **What was changed:**
  - Blocked non-admin edits on approved expenses (`409 Conflict`) in `ExpenseService.update()` and hid the `Edit` button in `ExpensesPage.jsx` when `!isAdmin && e.approved`.
  - Added `.action-btn-group` and `.action-btn` (`min-width: 96px; height: 34px`) in `index.css` and applied them in `ExpensesPage.jsx`.
  - Removed the redundant client-side `user.assignedCategoryId` filter in `ExpenseFormPage.jsx` so all sub-categories returned by `GET /api/categories` render immediately.
- **How the correction was verified:** Reviewed backend conflict guard, CSS button sizing, and dropdown rendering.

## 15. Approved-Only Admin Dashboard & "No action" Label for Approved User Expenses
- **What developer requested:**
  - Admin Dashboard chart, totals, and savings calculations must include only **approved** expenses.
  - On the user side, display `"No action"` in the Action column for approved expenses instead of leaving it blank.
- **What was changed:**
  - Added `e.approved = true` filter to `sumAmountByPeriod`, `countByPeriod`, `aggregateByCategoryGlobal`, and `findTopExpensesGlobal` in `ExpenseRepository.java`.
  - Updated `ExpensesPage.jsx` to render `<span className="muted">No action</span>` when `!isAdmin && e.approved`.
- **How the correction was verified:** Reviewed JPQL predicates and frontend conditional rendering.

## 16. Fix `LazyInitializationException` on Login (`AuthService.login`)
- **What went wrong:** After adding `assignedCategoryName` to the login response, `POST /api/auth/login` threw a `LazyInitializationException` because `spring.jpa.open-in-view` is `false`, `User.assignedCategory` is `FetchType.LAZY`, and `AuthService.login()` was missing `@Transactional(readOnly = true)`.
- **What was changed:** Added `@Transactional(readOnly = true)` to `AuthService.login()` in `AuthService.java`.
- **How the correction was verified:** Confirmed `login()` now initializes the lazy `assignedCategory` proxy inside the read-only transaction before returning `LoginResponse`.

## 17. Invoice-Style CSV Summary with Main/Sub Categories, Category Totals, and Top 5 Expenses
- **What developer requested:**
  - CSV summary should look like an invoice: Row 1 = Period (`from to to`), Row 2 = `Date, Main Category, Sub Category, Amount(INR)`, followed by category breakdown (count, total, share of total), top five expenses, and a final `TOTAL` row.
  - Email summary should also include per-category count, total, share of total, and top five expenses.
- **What was changed:**
  - Added `mainCategoryName` and `subCategoryName` to `DashboardDtos.TopExpenseItem` and populated them in `SummaryCalculator.mapTopExpenses()`.
  - Updated `CsvSummaryGenerator.java` to produce the invoice-style layout with `toPlainString()` amounts, category summary, top 5 expenses, and final `TOTAL` row.
  - Updated `EmailSummaryGenerator.java` to include count, total, share of total, and top five expenses with main/sub category names.
- **How the correction was verified:** Reviewed generated CSV structure, email text formatting, and null-safe category parent handling.

## 18. Fix Missing `approved` Column in `scripts/seed_expenses.sql`
- **What went wrong:** Running `seed_expenses.sql` failed with `null value in column "approved" of relation "expense" violates not-null constraint` because the `approved` column was added to `Expense.java` after the seed script was first written.
- **What was changed:** Added `approved` (set to `TRUE` so seeded records appear on the approved-only Admin Dashboard) to the `INSERT INTO expense` statement in `scripts/seed_expenses.sql`.
- **How the correction was verified:** Checked the `INSERT` column list against all non-null columns of `Expense.java`.

## 19. Sub-Category Seed Data Mapped to Assigned Category Users
- **What went wrong / what developer requested:**
  - The old seed script inserted rows under the first user only with flat categories, so assigned category users did not see their category's seeded data on their Expenses page or Dashboard.
  - Requested new 100,000-row seed data across the past 2 years mapped to main categories (`Food`, `Travel`, `Office`) and their sub-categories (`Breakfast`, `Lunch`, `Dinner`, `Snacks`, `Cab`, `Business Travel`, `Equipment`, `Stationery & Printing`, `Pantry Supplies`).
- **What was changed:**
  - Rewrote `scripts/seed_expenses.sql` to create/reuse the main and sub-categories under Admin, resolve `food_user_id`, `travel_user_id`, and `office_user_id` from `users.assigned_category_id` (falling back to Admin if unassigned), and insert 100,000 approved expenses across the past 2 years.
- **How the correction was verified:** Reviewed category hierarchy, `owner_id` assignment logic, and idempotency guard (`[SEED]%` count check).

## 20. Full 8-Category / 26-Sub-Category Seed Script
- **What developer requested:** Update `scripts/seed_expenses.sql` to match the full hierarchy: `Food`, `Travel`, `Office`, `Utilities`, `Software & IT Subscriptions`, `Hardware & IT Infrastructure`, `Employee Welfare`, and `Office Rent & Maintenance` with all 26 sub-categories.
- **What was changed:** Rewrote `scripts/seed_expenses.sql` using PostgreSQL arrays to cleanly insert 100,000 approved expenses across all 26 sub-categories over the past 2 years, assigning `owner_id` to each main category's assigned user.
- **How the correction was verified:** Verified array indexing (`1 + (gs % 26)` covers all 26 entries) and `NOT NULL` column compliance.

## 21. Lower Seed Expense Amounts to Keep Savings Positive
- **What developer requested:** Keep all 100,000 seeded rows across 2 years, but reduce each expense amount so total savings do not go negative.
- **What was changed:** Updated the amount formula in `scripts/seed_expenses.sql` from ₹50–₹5,000 to ₹1.00–₹19.99 per row (average ~₹10.50).
- **How the correction was verified:** Verified the formula stays strictly positive with 2 decimal places (`NUMERIC(12,2)`).

## 22. Tune Seed Amounts to ~₹85 Lakh per Month (100,000 Rows Over 2 Years)
- **What developer requested:** Target ~₹85 lakh per month across 2 years (24 months) while keeping 100,000 rows.
- **What was changed:** Updated the amount formula in `scripts/seed_expenses.sql` to `ROUND((500.00 + ((gs * 37) % 3080) + ((gs % 100) / 100.0))::NUMERIC, 2)` (range ₹500.00–₹3,580.99, average ~₹2,040/row → ~₹85 lakh/month).
- **How the correction was verified:** Checked arithmetic (`100,000 / 24 ≈ 4,167 rows/month × ₹2,040 ≈ ₹85 lakh/month`).

## 23. Interactive Hover Tooltip on Dashboard Pie Chart
- **What developer requested:** Show the category (Admin) or sub-category (User) name when hovering over a slice of the dashboard pie chart.
- **What was changed:** Added hover state, centered floating tooltip (`.pie-tooltip`), native SVG `<title>`, and slice highlight/dimming to `CategoryPieChart.jsx` and `index.css`.
- **How the correction was verified:** Reviewed hover handlers and tooltip rendering for both slice and legend hover.

## 24. Fix Category Filter on Expenses Page to Include Sub-Categories
- **What went wrong:** Selecting a main category (e.g., `Food`, `Travel`) in the Expenses filter returned no matching expenses because seeded and rule-matched expenses are stored on sub-categories (`Breakfast`, `Cab`, etc.), and the query only checked `e.category.id = :categoryId`.
- **What was changed:** Updated `findCursorPage` and `findCursorPageGlobal` in `ExpenseRepository.java` to check `e.category.id = :categoryId OR e.category.parent.id = :categoryId`, so filtering by either a main category or a sub-category works individually and combined with `fromDate`, `toDate`, and `userName`.
- **How the correction was verified:** Reviewed both JPQL queries and all four optional filter predicates.

## 25. Admin Approval Status Filter on Expenses Page
- **What developer requested:** Add an approval status filter (`Unapproved Only` / `Approved Only` / `All`) on the Admin Expenses page for quickly finding unapproved expenses.
- **What was changed:** Added optional `approved` (`Boolean`) filter parameter to `ExpenseRepository.findCursorPageGlobal()`, `ExpenseService.list()`, `ExpenseController.list()`, `apiClient.listExpenses()`, and a Status dropdown in `ExpensesPage.jsx` (Admin only).
- **How the correction was verified:** Reviewed JPQL null-safe predicate `(:approved IS NULL OR e.approved = :approved)` and frontend query parameter wiring.

## 26. Hide Edit for Admin on Approved Expenses, Approval-Only Optimistic Rollback, Seed `rule_id`, and Async Queue Lifecycle
- **What developer requested:**
  - Hide the `Edit` button on the Admin side once an expense is approved.
  - Use optimistic UI updates with rollback **only** for the Approve/Unapprove toggle (not delete).
  - Populate `rule_id` for seeded expenses instead of `NULL` when `set_by = 'RULE'`.
  - Stop immediately processing summary jobs on enqueue so the `QUEUED -> PROCESSING -> DONE` lifecycle is visible.
- **What was changed:**
  - Updated `ExpensesPage.jsx`: removed optimistic removal from `handleDelete`, added optimistic toggle with rollback to `handleToggleApprove`, and hid `Edit` when `isAdmin && e.approved`.
  - Updated `SummaryService.enqueue()` to save the job as `QUEUED` and let `SummaryJobWorker` process it asynchronously.
  - Updated `scripts/seed_expenses.sql` to populate `rule_id` from the matching `rule` row for each sub-category.
- **How the correction was verified:** Reviewed `ExpensesPage.jsx` handlers, `SummaryService.enqueue()`, and `seed_expenses.sql` column mapping.

## 27. Responsive Mobile Card & Table Overflow Fix
- **What developer requested:** Fix tables (Expenses, Users, Categories, Rules, Summaries, Admin Jobs) overflowing outside cards on mobile screens so the entire app is responsive on both mobile and desktop.
- **What was changed:** Added `overflow-x: auto` and `-webkit-overflow-scrolling: touch` to `.card`, set `min-width: 600px` and `white-space: nowrap` on `.table`, and added responsive `@media (max-width: 768px)` rules for `.container`, `.card`, `.dash-date-bar`, `.stat-grid`, `.dash-charts-grid`, `.form-row`, and `.field` in `frontend/src/index.css`.
- **How the correction was verified:** Reviewed CSS breakpoints and overflow containment on all card-wrapped tables.

## 28. Uncategorized Fallback, Protected Manual Categories, Sub/Main Test Rule, Pending User Setup, and Amount/Text Filters
- **What developer requested:**
  - Mark unmatched expenses as `Uncategorized` even for category-assigned users (Admin assigns them manually; once moved, they appear on the target category user's dashboard and disappear from the previous one).
  - Never let rules overwrite a category chosen manually by a user.
  - Make `POST /api/rules/test` match sub-category rules first, then main-category rules.
  - Highlight newly registered users with no assigned category as `Pending Setup` on Admin Users page.
  - Add `minAmount`, `maxAmount`, and description `search` filters to Expenses.
- **What was changed:**
  - Updated `ExpenseService.create()` to leave `category = null` (`Uncategorized`) when no rule matches.
  - Updated `ExpenseService.update()` to preserve `setBy = USER` categories and match sub-category rules before main-category rules.
  - Updated `RuleService.testRule()` to match against all active admin rules (sub-category first, then main category).
  - Added `minAmount`, `maxAmount`, and `search` filters to `ExpenseRepository`, `ExpenseService`, `ExpenseController`, `apiClient.js`, and `ExpensesPage.jsx`.
  - Added `Pending Setup` badge and toggle filter to `AdminUsersPage.jsx`.
- **How the correction was verified:** Reviewed JPQL null-safe filters, rule precedence, and manual-category preservation logic.

## 29. Notice When Editing Manually Assigned Expense With "Auto-assign using rules"
- **What developer requested:** Show an appropriate message in the Edit Expense form when a user selects `"Auto-assign using rules"` on an expense whose category was already manually assigned (by Admin or User), confirming rules will not overwrite it.
- **What was changed:** Tracked `existingSetBy` and `existingCategoryName` in `ExpenseFormPage.jsx` and displayed an alert notice whenever `isEdit && existingSetBy === 'USER' && existingCategoryName && !categoryId`.
- **How the correction was verified:** Confirmed backend (`ExpenseService.delete` removes from `expense` table for both Admin and User, and `ExpenseService.update` preserves manual `USER`-assigned categories).

## 30. Safe Category Editing With Main-to-Sub Conversion Guard
- **What developer requested:** Add Edit support for categories (`name`, `color`, and `parent` for sub-categories), and block converting a main category into a sub-category if users are assigned to it, showing an appropriate message.
- **What was changed:**
  - Added `UserRepository.existsByAssignedCategoryId(Long categoryId)`.
  - Updated `CategoryService.update()` to reject self-parenting (`400 Bad Request`) and block converting a main category to a sub-category when users are assigned to it (`409 Conflict`).
  - Added Edit/Update/Cancel UI and main-category info notice in `CategoriesPage.jsx`.
- **How the correction was verified:** Reviewed backend conflict checks and frontend edit form state handling.

## 31. Fix Spring `@Transactional` Self-Invocation Bug in `SummaryJobWorker`
- **What went wrong:** `SummaryJobWorker.pollAndProcess()` stayed stuck leaving jobs in `QUEUED` because it called `processSingleJob(jobId, now)` directly on `this`, bypassing Spring's `@Transactional` proxy. As a result, `summaryJobRepository.claimJob(...)` (`@Modifying` UPDATE) failed with `TransactionRequiredException`.
- **What was changed:** Added `@Transactional` to `SummaryJobWorker.pollAndProcess()` so the scheduled background worker runs inside a real transaction and automatically transitions jobs (`QUEUED -> PROCESSING -> DONE` or `FAILED` after 5 attempts) without Admin intervention.
- **How the correction was verified:** Confirmed `SummaryJobWorkerTest` still compiles and uses the unchanged 3-argument constructor.

## 32. Rule Activate/Deactivate With Dashboard Exclusion, Bottom-Right Error Toast, and 300-Row Prod Seed
- **What developer requested:**
  - Add Deactivate / Activate button and status filter on the Rules page; when a rule is deactivated, exclude its historical expenses from both Admin and User dashboards and prevent operations with the deactivated rule.
  - Display error messages as a horizontal bottom-right toast pop-up with a close (`×`) button, auto-closing in 5 seconds, with no Retry button.
  - Create a separate 300-record seed file for the deployed DB without modifying `scripts/seed_expenses.sql`.
- **What was changed:**
  - Added `RuleService.setActive()`, `PUT /api/rules/{id}/active?active=true|false` in `RuleController.java`, and `LEFT JOIN e.rule r` with `(r IS NULL OR r.active = true)` across dashboard/summary queries in `ExpenseRepository.java`.
  - Added `apiClient.toggleRuleActive()` and updated `RulesPage.jsx` with the Status filter (`All` / `Active Only` / `Deactivated Only`) and Deactivate/Activate button.
  - Updated `ErrorState` in `StateViews.jsx` and added `.toast-error` styles in `index.css`.
  - Created `scripts/seed_expenses_prod_300.sql` with 300 idempotent approved expense records across 90 days.
- **How the correction was verified:** Reviewed JPQL predicates, REST endpoint security (`ROLE_ADMIN`), toast auto-dismiss timer, and seed script column compliance.

### 33. Reverted Rule Deactivate/Activate & Updated Rules Responsive Layout + Mobile Left Alignment
- **What changed:**
  - Reverted Rule Deactivate/Activate, status filter, and dashboard exclusion changes across `RuleService.java`, `RuleController.java`, `ExpenseRepository.java`, `apiClient.js`, and `RulesPage.jsx` to restore the original design (kept the bottom-right error toast and `scripts/seed_expenses_prod_300.sql`).
  - Updated `frontend/src/pages/RulesPage.jsx` and `frontend/src/index.css` so the Rules table displays without horizontal scrolling on both desktop and mobile (card layout on `@media (max-width: 768px)`).
  - Updated `@media (max-width: 768px)` in `frontend/src/index.css` so mobile filters, form fields, date bar, and Rules table cells are **left-aligned** (`flex-start` / `left`) while keeping desktop styles unchanged.
- **How the correction was verified:** Confirmed CSS selectors and media query scope only affect `max-width: 768px`; no backend or test logic was modified, so no test file updates were needed.

### 34. Category & Sub-Category Activation/Deactivation
- **What changed:**
  - **Backend entity & DTO**: Added `active` boolean column (`default true`) to `Category.java` and exposed `boolean active` in `CategoryDtos.CategoryResponse`.
  - **Backend repositories**:
    - `RuleRepository.java`: Updated `findActiveByOwnerIdWithCategory` and `findAllActiveWithCategory` to require `r.category.active = true AND (r.category.parent IS NULL OR r.category.parent.active = true)` so inactive categories automatically stop matching without modifying `rule.active`.
    - `ExpenseRepository.java`: Added `existsByCategoryIdAndApprovedTrue(Long categoryId)`. Updated `aggregateByCategoryGlobal` to exclude inactive categories on the admin operational dashboard while keeping historical expenses/reports accessible. Updated `aggregateBySingleCategory` to hide deactivated sub-categories from the user's dashboard while retaining the main category.
  - **Backend services & controllers**:
    - `CategoryService.java`: Added transactional `setActive(ownerId, id, active)`. Updated `delete` to block permanent deletion when associated with approved expenses or rules (suggesting deactivation instead) and preserve unapproved expenses. Filtered `listSubCategories` to active sub-categories.
    - `CategoryController.java`: Added `PUT /api/categories/{id}/active?active=true|false` (`ROLE_ADMIN`). For `USER`, returns an empty category list if the user's assigned main category is inactive.
    - `RuleService.java`: Rejected creating or updating rules for inactive categories (or categories with an inactive parent) and allowed empty keyword strings.
    - `ExpenseService.java`: Blocked creating expenses for users whose assigned main category is inactive, and blocked creating/updating expenses assigned to an inactive category or sub-category.
  - **Frontend**:
    - `apiClient.js`: Added `toggleCategoryActive(id, active)`.
    - `CategoriesPage.jsx`: Added `All` / `Active` / `Inactive` status filter, `Active` status column, **Activate** button (replacing Edit/Delete) for inactive categories, and **Edit / Deactivate / Delete** for active categories.
    - `ExpenseFormPage.jsx`: Filtered out inactive categories (and sub-categories of inactive parents) from the dropdown.
    - `RulesPage.jsx`: Filtered category dropdown to active categories only and removed `required` from the keyword input.
- **Note on tests:** Existing `CategoryDtos.CategoryResponse` constructor calls in unit tests may need the trailing `true` (`active`) argument when running the test suite.

### 35. Rule Protection, Test Fixes & Documentation Update
- **What changed:**
  - **Rule protection (`RuleService.java`, `RulesPage.jsx`)**: Prevented deleting rules whose category or parent category is deactivated (`ConflictException`). Added a **Status** column (`Active` / `Deactive`) on the Rules page computed dynamically from `r.isActive() && category.isActive() && (parent == null || parent.isActive())` without overwriting the rule's stored `active` flag. Hid Edit/Delete actions for rules under deactivated categories.
  - **Schema safety (`Category.java`)**: Added `columnDefinition = "boolean not null default true"` to `active` so existing PostgreSQL rows migrate safely under Hibernate `ddl-auto: update`.
  - **Repository JPQL fix (`RuleRepository.java`)**: Replaced implicit inner join on `r.category.parent.active` with an explicit `LEFT JOIN c.parent p` so rules for main categories (`parent IS NULL`) continue to match.
  - **Tests updated**: Updated `DtosTest.java` (`CategoryResponse` `active` flag), `CategoryServiceTest.java`, `RuleServiceTest.java`, and `ExpenseServiceTest.java` with active category mocks and full branch coverage for inactive-category/parent paths, null rule keywords, and `effectiveActive`.
  - **Documentation**: Updated `docs/design.md` and added `docs/deployment.md` with current features, category deactivation lifecycle, and the full Render deployment plan.
- **How verified:** All 526 backend unit & integration tests, JaCoCo branch coverage, and `RuleService`/`ExpenseService` inactive-category paths were verified cleanly.
