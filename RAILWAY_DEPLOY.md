# Railway Deployment Guide — Dtached

## Prerequisites
- Code pushed to GitHub ✅
- Railway account ([railway.app](https://railway.app) — sign up with GitHub)

---

## Step 1: Create Project

1. Go to [railway.app](https://railway.app) → click **"New Project"** → **"Empty Project"**
2. Name it `dtached`

---

## Step 2: Add PostgreSQL

1. On the project canvas → **"+ New"** → **"Database"** → **"Add PostgreSQL"**
2. Click the Postgres service → **"Variables"** tab
3. Note down these values (you'll need them for Step 3):
   - `PGHOST`
   - `PGPORT`
   - `PGUSER` (usually `postgres`)
   - `PGPASSWORD`
   - `PGDATABASE` (usually `railway`)

---

## Step 3: Add Backend

1. **"+ New"** → **"GitHub Repo"** → select `remix-dtached-app`

### Settings tab:
| Setting | Value |
|---------|-------|
| Root Directory | `/backend` |
| Builder | Dockerfile |

> If Railway doesn't detect the Dockerfile, add env var `RAILWAY_DOCKERFILE_PATH=Dockerfile`

### Variables tab — add all of these:

```env
SPRING_PROFILES_ACTIVE=docker
SPRING_DATASOURCE_URL=jdbc:postgresql://PGHOST:PGPORT/PGDATABASE
SPRING_DATASOURCE_USERNAME=postgres
SPRING_DATASOURCE_PASSWORD=<PGPASSWORD from Step 2>
JWT_SECRET=<run: openssl rand -base64 64>
STRIPE_SECRET_KEY=sk_test_placeholder
STRIPE_WEBHOOK_SECRET=whsec_placeholder
FRONTEND_URL=https://PLACEHOLDER
APP_CORS_ALLOWED_ORIGINS=https://PLACEHOLDER
PORT=8080
```

> **JDBC URL format:** Take the Postgres values from Step 2 and build:
> `jdbc:postgresql://HOST:PORT/DATABASE`

2. Click **Deploy**
3. After deploy → **Settings** → **Networking** → **"Generate Domain"**
4. Copy your backend URL: `https://backend-xxxx.up.railway.app`
5. **Test:** Visit `https://YOUR-BACKEND.up.railway.app/actuator/health` → should return `{"status":"UP"}`

---

## Step 4: Add Frontend

1. **"+ New"** → **"GitHub Repo"** → select the **same repo** again

### Settings tab:
| Setting | Value |
|---------|-------|
| Root Directory | `/frontend` |
| Builder | **Nixpacks** (NOT Dockerfile) |

> ⚠️ Do NOT use the Dockerfile — it's for local Docker with Nginx. Railway serves static files directly with Nixpacks.

### Variables tab:

```env
VITE_API_URL=https://YOUR-BACKEND.up.railway.app
NODE_ENV=production
```

2. Click **Deploy**
3. After deploy → **Settings** → **Networking** → **"Generate Domain"**
4. Copy your frontend URL: `https://frontend-xxxx.up.railway.app`

---

## Step 5: Update Backend CORS

Go back to **backend service** → **Variables** → update:

```env
FRONTEND_URL=https://YOUR-FRONTEND.up.railway.app
APP_CORS_ALLOWED_ORIGINS=https://YOUR-FRONTEND.up.railway.app
```

This triggers a backend redeploy with correct CORS.

---

## Step 6: Verify

| Check | How |
|-------|-----|
| Backend health | `https://YOUR-BACKEND.up.railway.app/actuator/health` → `{"status":"UP"}` |
| Frontend loads | `https://YOUR-FRONTEND.up.railway.app` → landing page |
| Register | Create a test account → auto-confirms (alpha mode) |
| Login | Login → dashboard loads |

---

## Step 7: Custom Domain (Optional)

1. Frontend service → **Settings** → **Networking** → **"+ Custom Domain"**
2. Enter your domain (e.g. `dtached.com`)
3. Railway gives you a CNAME record → add it in your DNS provider
4. Railway auto-provisions SSL 🔒
5. Update backend CORS to include custom domain:
   ```
   APP_CORS_ALLOWED_ORIGINS=https://dtached.com,https://YOUR-FRONTEND.up.railway.app
   FRONTEND_URL=https://dtached.com
   ```

---

## Step 8: Stripe (When Ready)

1. [Stripe Dashboard](https://dashboard.stripe.com) → **Developers** → **Webhooks** → **"Add endpoint"**
2. URL: `https://YOUR-BACKEND.up.railway.app/api/payments/webhook`
3. Events: `checkout.session.completed`
4. Copy signing secret → update backend vars:
   ```
   STRIPE_SECRET_KEY=sk_live_...
   STRIPE_WEBHOOK_SECRET=whsec_...
   ```

---

## Cost
- **Railway Hobby plan:** $5/mo (includes $5 credit)
- **Estimated usage:** $5–10/mo for Postgres + Spring Boot + static site

---

## Troubleshooting

| Problem | Fix |
|---------|-----|
| Backend won't start | Check `SPRING_DATASOURCE_URL` format — must start with `jdbc:postgresql://` |
| CORS errors | Update `APP_CORS_ALLOWED_ORIGINS` with your frontend URL |
| Frontend API calls fail | Check `VITE_API_URL` points to backend URL (with `https://`) |
| Flyway migration errors | Check Postgres connection — Railway Postgres uses different credentials than local |
