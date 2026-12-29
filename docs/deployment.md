# Deployment Guide & Plan (Render)

## 1. Architecture Overview
The application deploys on **Render** using three managed services:

1. **PostgreSQL Database** (`expense-tracker-db`) — Managed PostgreSQL (Free / Starter).
2. **Backend Web Service** (`expense-tracker-backend`) — Dockerized Spring Boot 3.3.5 API built from `backend/Dockerfile`.
3. **Frontend Static Site** (`expense-tracker-frontend`) — React + Vite SPA built from `frontend/` (`dist/`).

---

## 2. Step-by-Step Deployment Plan

### Step 1: Provision PostgreSQL Database
1. In Render Dashboard → **New → PostgreSQL**.
2. Name: `expense-tracker-db`, Region: same region as backend, Plan: **Free** (30-day expiry on free tier).
3. Copy the **Internal Database URL**, **Username**, and **Password** for Step 2.

### Step 2: Deploy Backend Web Service (Docker)
1. In Render Dashboard → **New → Web Service**.
2. Connect the GitHub repository (`main` branch).
3. Settings:
   - **Root Directory**: `backend`
   - **Runtime**: `Docker`
   - **Dockerfile Path**: `Dockerfile`
4. Environment Variables:
   | Key | Value |
   |---|---|
   | `SPRING_PROFILES_ACTIVE` | `prod` |
   | `SPRING_JPA_HIBERNATE_DDL_AUTO` | `update` *(first deploy only; switch to `validate` afterward)* |
   | `DB_URL` | `jdbc:postgresql://<internal-host>:5432/<db-name>` |
   | `DB_USERNAME` | `<postgres-user>` |
   | `DB_PASSWORD` | `<postgres-password>` |
   | `JWT_SECRET` | Strong 32+ char random secret |
   | `ADMIN_EMAIL` | Your admin email |
   | `ADMIN_PASSWORD` | Your admin password |
   | `CORS_ALLOWED_ORIGINS` | `https://<your-frontend-name>.onrender.com` |
   | `MANAGEMENT_HEALTH_MAIL_ENABLED` | `false` *(required if no SMTP server is configured)* |
5. Deploy and verify health check:
   ```
   GET https://<your-backend>.onrender.com/actuator/health
   ```
   Expected response: `{"status":"UP","groups":["liveness","readiness"]}`.

### Step 3: Deploy Frontend Static Site
1. In Render Dashboard → **New → Static Site**.
2. Connect the GitHub repository (`main` branch).
3. Settings:
   - **Root Directory**: `frontend`
   - **Build Command**: `npm install && npm run build`
   - **Publish Directory**: `dist`
4. Environment Variables:
   | Key | Value |
   |---|---|
   | `VITE_API_BASE_URL` | `https://<your-backend>.onrender.com/api` *(must end with `/api`, no trailing slash)* |
5. Add a **Rewrite Rule** under **Redirects/Rewrites** for React Router SPA navigation:
   - Source: `/*`
   - Destination: `/index.html`
   - Action: `Rewrite`
6. After deployment, update `CORS_ALLOWED_ORIGINS` on the backend service to match the exact frontend URL and redeploy the backend.

---

## 3. Existing Database Migration Notes
If upgrading an existing PostgreSQL database to include category activation/deactivation:
```sql
ALTER TABLE category
ADD COLUMN IF NOT EXISTS active BOOLEAN NOT NULL DEFAULT TRUE;
```

## 4. Seed Data (Optional)
- **Production / Deployed DB (300 records, idempotent):** run `scripts/seed_expenses_prod_300.sql` against the deployed PostgreSQL database.
- **Local Performance Benchmark (100,000+ records):** run `scripts/seed_expenses.sql` locally only.

## 5. Rollback & Operations
- **Rollback:** Render Dashboard → service → **Events** → select previous successful deploy → **Rollback to this deploy**.
- **Monitoring:** `/actuator/health` and `/actuator/prometheus` (if enabled in profile).
- **Free-Tier Notes:** Services spin down after inactivity; local disk files (generated CSVs) are ephemeral unless moved to a persistent disk or object storage.
