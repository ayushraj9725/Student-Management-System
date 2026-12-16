# MySchool Care — End-to-End Routing & Environment Configuration Guide

**Document ID:** `DEP-ROUTE-04`  
**Scope:** Complete request routing, environment configuration, CORS, database/storage binding, and Vercel + Render + AWS setup across **Local**, **Dev**, **Testing**, and **Production**.  
**Live Dev Backend URL:** `https://student-management-system-erp-dno2.onrender.com`

---

## 1. Core Architectural Principle: Zero-Code-Change Routing

Our codebase never hardcodes environment-specific domains inside React components, Java services, or Git-tracked config files. Instead, **every environment routes dynamically** through two mechanisms:
1. **Frontend Same-Origin Proxy (`/api/v1/*`) + Next.js Server Rewrites (`BACKEND_INTERNAL_URL`):**
   - In deployed environments (Vercel Dev, Vercel Testing, AWS Production), the browser always calls `/api/v1/...` on its **own origin** (`https://<frontend-domain>/api/v1/...`).
   - Next.js (`frontend/next.config.mjs`) transparently forwards `/api/:path*` server-side to `process.env.BACKEND_INTERNAL_URL`.
   - **Benefits:** No mixed-content (`https` -> `http`) errors, no hardcoded backend URLs in client JavaScript bundles, and effortless switching between Render and AWS ALB.
2. **Backend Environment Variable Injection (`application.yml` + `application-<profile>.yml`):**
   - Spring Boot reads database URLs, storage endpoints, JWT secrets, CORS origins, and frontend links strictly from environment variables (`SPRING_DATASOURCE_URL`, `CORS_ALLOWED_ORIGINS`, `APP_FRONTEND_URL`, `STORAGE_S3_*`).

---

## 2. Where Every Request Is Called From (Code-Level Map)

| Layer | Exact File | What It Does |
|---|---|---|
| **1. Frontend API Client** | `frontend/src/services/apiClient.ts` | Builds `API_BASE`. On `localhost` / `127.0.0.1`, calls `http://<host>:8085/api/v1`. On deployed HTTPS domains (Vercel / Custom Domain), calls relative `/api/v1` (same-origin). Attaches `Authorization: Bearer <jwt>` and `X-Tenant-ID` headers. |
| **2. Next.js Rewrite Proxy** | `frontend/next.config.mjs` | Intercepts `/api/:path*` on Vercel/Next.js server and forwards it to `${BACKEND_INTERNAL_URL}/api/:path*` (fallback `http://127.0.0.1:8085`). |
| **3. Backend Security & CORS** | `backend/src/main/java/com/student/management/config/CorsConfig.java` & `SecurityConfig.java` | Reads `cors.allowed-origins` (`CORS_ALLOWED_ORIGINS`), validates JWT via `JwtAuthenticationFilter`, and permits `/actuator/health/**`, `/actuator/info`, and `/api/v1/auth/**`. |
| **4. Tenant Context Pinning** | `backend/src/main/java/com/student/management/shared/filter/TenantContextFilter.java` | Extracts cryptographically signed `org_id` from JWT (preventing tenant header spoofing) and binds `TenantContextHolder`. |
| **5. Backend Config Loader** | `backend/src/main/resources/application.yml` + `application-dev.yml` / `application-prod.yml` | Loads DB pool (`HikariCP`), `Flyway` migrations, `Storage` S3 endpoint, `SMTP` mail, and `APP_FRONTEND_URL` (used in invitation/reset emails). |

---

## 3. Environment-by-Environment Visual Routing Flows

### 3.1 Local Development Flow (`localhost:4000` -> `localhost:8085`)

- **Profile:** `SPRING_PROFILES_ACTIVE=dev` (default)
- **Secrets Source:** Gitignored `backend/.env` loaded via `spring.config.import` in `application-dev.yml`.
- **Database & Storage:** Dev Neon PostgreSQL + Dev Neon S3-compatible bucket.

```mermaid
flowchart LR
    B["Developer Browser\nhttp://localhost:4000"] -->|"apiClient.ts detects localhost\nCalls http://localhost:8085/api/v1/*"| BE["Local Spring Boot\nPort 8085 (profile: dev)"]
    BE -->|"Reads gitignored backend/.env"| ENV["Local .env File\n(Neon Dev DB, Neon S3, JWT, SMTP)"]
    BE -->|"HikariCP + SSL"| DB[("Neon Dev PostgreSQL\nschool-management-db")]
    BE -->|"S3 Protocol"| S3[("Neon Dev Storage\nschool-management-storage")]
```

#### How Local Routing Works Step-by-Step
1. Developer starts Frontend (`start_frontend.bat` -> `http://localhost:4000`) and Backend (`start_backend.bat` -> `http://localhost:8085`).
2. In `apiClient.ts`, `isLocalBrowser` evaluates to `true`, so requests go directly to `http://localhost:8085/api/v1/...`.
3. `CorsConfig` allows `http://localhost:4000` from `application-dev.yml`.
4. `application-dev.yml` loads `backend/.env` automatically so developers never need to pass long `-D` flags or commit secrets to Git.

---

### 3.2 Cloud Development Flow (`dev_main` on Vercel -> Render)

- **Branch:** `dev_main`
- **Backend Live URL:** `https://student-management-system-erp-dno2.onrender.com`
- **Frontend Host:** Vercel (`dev_main` branch -> `https://<vercel-dev>.vercel.app`, later `https://dev.myschoolcare.com`)
- **Profile:** `SPRING_PROFILES_ACTIVE=prod` + `JPA_DDL_AUTO=validate` + Flyway enabled

```mermaid
flowchart LR
    U["Developer / QA Browser\nhttps://<vercel-dev>.vercel.app"] -->|"Same-origin HTTPS\nGET /api/v1/applications/user-entitlements"| V["Vercel Next.js Server\n(branch: dev_main)"]
    V -->|"next.config.mjs rewrite\nBACKEND_INTERNAL_URL"| R["Render Backend Service\nhttps://student-management-system-erp-dno2.onrender.com"]
    R -->|"Reads Render Encrypted Env Vars"| RE["Render Env Vault\n(CORS, JWT, Neon Dev DB, Neon S3)"]
    R -->|"Flyway V1+V2 -> HikariCP"| DB[("Neon Dev PostgreSQL")]
    R -->|"STORAGE_S3_ENDPOINT"| S3[("Neon Dev Storage")]
```

#### How Dev Cloud Routing Works Step-by-Step
1. User opens the Vercel Dev URL (`https://<vercel-dev>.vercel.app`).
2. In the browser, `isLocalBrowser` is `false`, so `apiClient.ts` sends every API request to `/api/v1/...` on the same Vercel origin.
3. Vercel's Next.js edge/server matches `/api/:path*` in `next.config.mjs` and proxies the request over HTTPS to:
   `https://student-management-system-erp-dno2.onrender.com/api/:path*`
4. Render's Spring Boot container (running on `PORT=8085`) validates the JWT, resolves `TenantContextHolder`, runs Flyway migrations on startup, and queries Neon Dev PostgreSQL.
5. When Render sends onboarding or password-reset emails, it reads `APP_FRONTEND_URL` from Render's environment variables so email links point to the Vercel Dev URL.

---

### 3.3 Testing Environment Flow (`testing` on Vercel -> Render)

- **Branch:** `testing` (promoted only via reviewed & approved PR from `dev_main`)
- **Frontend Host:** Vercel (`testing` project/branch -> `https://test.myschoolcare.com`)
- **Backend Host:** Separate Render Docker Web Service (`myschoolcare-test-api`)
- **Database & Storage:** **Completely separate** Testing Neon PostgreSQL + Testing Neon Storage bucket + separate `JWT_SECRET`

```mermaid
flowchart LR
    QA["QA / Reviewers\nhttps://test.myschoolcare.com"] -->|"Same-origin /api/v1/*"| VT["Vercel Testing\n(branch: testing)"]
    VT -->|"BACKEND_INTERNAL_URL"| RT["Render Testing Service\n(myschoolcare-test-api)"]
    RT -->|"Flyway V1 -> V2 -> ... + validate"| TDB[("Testing Neon PostgreSQL\n(Isolated Test Data)")]
    RT -->|"Isolated Bucket"| TS3[("Testing Neon Storage")]
```

#### Key Isolation Guarantees in Testing
- A bug, schema test, or `k6` load test in Testing can **never** corrupt Dev data or leak Dev tokens because `SPRING_DATASOURCE_URL`, `STORAGE_S3_BUCKET`, and `JWT_SECRET` are 100% isolated in Render's Testing service.

---

### 3.4 Production Environment Flow (`main` on Cloudflare + AWS)

- **Branch:** `main` (protected + GitHub Actions `production` Environment manual approval gate)
- **Edge & DNS:** Cloudflare WAF + Full (Strict) TLS (`app.myschoolcare.com`)
- **Compute:** AWS ECS Fargate inside **Private App Subnets** behind AWS Application Load Balancer (ALB)
- **Database & Storage:** AWS RDS PostgreSQL (**Private DB Subnets**, Multi-AZ, PITR) + Private **AWS S3** (accessed via ECS IAM Task Role—zero static keys)

```mermaid
flowchart TD
    USR["School Admins, Teachers, Accountants\nhttps://app.myschoolcare.com"] -->|"TLS 1.3 + WAF"| CF["Cloudflare Edge DNS / WAF"]
    CF -->|"HTTPS 443"| FE["Frontend Edge (Vercel / CloudFront)\nBACKEND_INTERNAL_URL -> AWS ALB"]
    FE -->|"HTTPS 443 (API Calls)"| ALB["AWS Application Load Balancer\n(Public Subnets)"]
    ALB -->|"HTTP 8085 (Private VPC)"| ECS["AWS ECS Fargate Tasks\n(Private Subnets, Java 21)"]
    ECS -->|"5432 Private SG Only"| RDS[("AWS RDS PostgreSQL\n(Private DB Subnets, Multi-AZ)")]
    ECS -->|"IAM Task Role (No Static Keys)"| S3[("AWS S3 Private Bucket")]
    ECS -->|"Startup Secrets Injection"| SM["AWS Secrets Manager"]
```

---

## 4. Complete Environment Variable Matrix Across All 4 Stages

| Variable | Local (`dev`) | Dev (`dev_main` Render/Vercel) | Testing (`testing` Render/Vercel) | Production (`main` AWS) |
|---|---|---|---|---|
| **Frontend `BACKEND_INTERNAL_URL`** | `http://127.0.0.1:8085` | `https://student-management-system-erp-dno2.onrender.com` | `https://<render-test>.onrender.com` | `https://api.myschoolcare.com` *(AWS ALB)* |
| **Frontend `NEXT_PUBLIC_APP_URL`** | `http://localhost:4000` | `https://<vercel-dev>.vercel.app` | `https://test.myschoolcare.com` | `https://app.myschoolcare.com` |
| **Backend `SPRING_PROFILES_ACTIVE`** | `dev` | `prod` | `prod` | `prod` |
| **Backend `JPA_DDL_AUTO`** | `update` | `validate` | `validate` | `validate` |
| **Backend `FLYWAY_ENABLED`** | `false` *(optional)* | `true` | `true` | `true` |
| **Backend `CORS_ALLOWED_ORIGINS`** | `http://localhost:4000,...` | `https://<vercel-dev>.vercel.app` | `https://test.myschoolcare.com` | `https://app.myschoolcare.com` |
| **Backend `APP_FRONTEND_URL`** | `http://localhost:4000` | `https://<vercel-dev>.vercel.app` | `https://test.myschoolcare.com` | `https://app.myschoolcare.com` |
| **Backend `SPRING_DATASOURCE_URL`** | Dev Neon (`backend/.env`) | Dev Neon (Render Env) | Testing Neon (Render Env) | AWS RDS Private Endpoint |
| **Backend `STORAGE_S3_ENDPOINT`** | Neon Storage (`backend/.env`) | Neon Dev Storage | Neon Testing Storage | *(Empty -> Native AWS S3)* |

---

## 5. Step-by-Step Guide: Deploy Frontend Dev on Vercel Now

Your Render Dev backend (`https://student-management-system-erp-dno2.onrender.com`) is already live. Follow these exact steps to bring up **Frontend Dev on Vercel**:

### Step 1: Verify Backend Health First
Open in browser (or PowerShell):
```text
https://student-management-system-erp-dno2.onrender.com/actuator/health/readiness
```
Expected response:
```json
{"status":"UP"}
```

### Step 2: Create Vercel Project for `dev_main`
1. Go to **Vercel Dashboard -> Add New... -> Project**.
2. Import your GitHub repository: `ayushraj9725/Student-Management-System`.
3. Configure Project Settings:
   - **Framework Preset:** `Next.js`
   - **Root Directory:** `frontend` *(click Edit and select `frontend`)*
   - **Production Branch** *(or Dev deployment branch)*: Set to `dev_main` (in **Project Settings -> Git -> Production Branch**, set `dev_main` for this Dev Vercel project so every merge to `dev_main` deploys automatically!).

### Step 3: Add Environment Variables in Vercel
Before clicking **Deploy**, add these variables in Vercel:
- `BACKEND_INTERNAL_URL` = `https://student-management-system-erp-dno2.onrender.com`
- `NEXT_PUBLIC_APP_URL` = `http://localhost:4000` *(temporary until Vercel assigns your URL, then update to your `https://<name>.vercel.app` URL)*

### Step 4: Deploy & Capture Your Vercel URL
Click **Deploy**. Once finished, Vercel gives you a live HTTPS URL, e.g.:
`https://student-management-system-dev.vercel.app`

### Step 5: Connect Vercel URL Back to Render & Vercel
1. In **Vercel -> Environment Variables**, update `NEXT_PUBLIC_APP_URL` to `https://<your-vercel-dev>.vercel.app` and trigger a quick redeploy (if needed).
2. In **Render Dashboard (`student-management-system-erp-dno2`) -> Environment**, update:
   ```env
   CORS_ALLOWED_ORIGINS=https://<your-vercel-dev>.vercel.app
   APP_FRONTEND_URL=https://<your-vercel-dev>.vercel.app
   ```
   Render will automatically restart with the updated CORS origin.

### Step 6: End-to-End Smoke Verification
1. Open `https://<your-vercel-dev>.vercel.app` in Chrome.
2. Open DevTools -> **Network** tab and sign in.
3. Confirm API requests hit `https://<your-vercel-dev>.vercel.app/api/v1/auth/login` (same-origin `200 OK`) and **not** `http://...:8085`.
4. Verify `/platform` (Super Admin) and `/[slug]/admin` (School IAM) load cleanly against the Dev Neon database.

---

## 6. Deep-Dive Request Lifecycle (Login -> Tenant Workspace -> API Call)

Understanding how a real browser request travels from **Vercel -> Render -> Neon** makes debugging instant:

```mermaid
sequenceDiagram
    actor User as School User (Browser)
    participant Client as apiClient.ts (Browser)
    participant Vercel as Vercel Next.js Server (next.config.mjs)
    participant Render as Render Spring Boot (Cors + Security + TenantFilter)
    participant Neon as Neon PostgreSQL (Dev DB)

    User->>Client: Clicks Sign In
    Client->>Vercel: POST /api/v1/auth/login (Same-Origin HTTPS)
    Vercel->>Render: Rewrites to https://student-management-system-erp-dno2.onrender.com/api/v1/auth/login
    Render->>Neon: Verify user & ACTIVE membership
    Neon-->>Render: User + orgId + role
    Render-->>Vercel: 200 OK { accessToken (JWT with org_id), refreshToken }
    Vercel-->>Client: 200 OK (Stored in client session)

    User->>Client: Opens School Workspace
    Client->>Vercel: GET /api/v1/applications/user-entitlements (Authorization: Bearer JWT)
    Vercel->>Render: Rewrites to Render /api/v1/applications/user-entitlements
    Render->>Render: JwtAuthFilter + TenantContextFilter (Pins org_id from JWT)
    Render->>Render: ApplicationEntitlementServiceImpl (L1 Cache + RBAC Check)
    Render-->>Client: 200 OK { applications, effectivePermissions }
```

### Why `apiClient.ts` Uses Same-Origin `/api/v1` on Deployed Domains
1. **No Browser CORS Preflight Overhead on Same-Origin Calls:** Because the browser calls `https://<vercel-domain>/api/v1/...`, the browser treats it as same-origin, while Vercel's server forwards the request cleanly to Render.
2. **Backend `CORS_ALLOWED_ORIGINS` Still Matters:** If a tool, mobile client, or direct browser request calls `https://student-management-system-erp-dno2.onrender.com` directly, `CorsConfig` + `SecurityConfig` checks `CORS_ALLOWED_ORIGINS`. Keeping `CORS_ALLOWED_ORIGINS` matched to your Vercel URL ensures both proxied and direct requests succeed cleanly.
3. **Why `BACKEND_INTERNAL_URL` Must Never Have a Trailing Slash:**
   - Correct: `https://student-management-system-erp-dno2.onrender.com`
   - Incorrect: `https://student-management-system-erp-dno2.onrender.com/` (would produce `//api/...` in rewrites).

---

## 7. Future Custom Domain & DNS Cutover Plan (`myschoolcare.com`)

When you purchase `myschoolcare.com` (managed via **Cloudflare DNS**), no code changes are required—only DNS records + 2 environment variable updates:

| Subdomain | Environment | DNS Target (Cloudflare) | Proxy Mode | Frontend / Backend Env Update |
|---|---|---|---|---|
| `dev.myschoolcare.com` | **Development (`dev_main`)** | Vercel CNAME (`cname.vercel-dns.com`) | DNS Only / Full Strict | Update `CORS_ALLOWED_ORIGINS` & `APP_FRONTEND_URL` on Render Dev to `https://dev.myschoolcare.com` |
| `test.myschoolcare.com` | **Testing (`testing`)** | Vercel CNAME (`cname.vercel-dns.com`) | DNS Only / Full Strict | Update `CORS_ALLOWED_ORIGINS` & `APP_FRONTEND_URL` on Render Testing to `https://test.myschoolcare.com` |
| `app.myschoolcare.com` | **Production (`main`)** | AWS CloudFront / Vercel / ALB | Proxied (Full Strict) | Configured in Step 7 Terraform + AWS Secrets Manager |
| `api.myschoolcare.com` | **Production API (`main`)** | AWS ALB DNS Name | Proxied (Full Strict) | `BACKEND_INTERNAL_URL=https://api.myschoolcare.com` |

---

## 8. Troubleshooting Matrix (Routing, CORS & Deployment Issues)

| Symptom | Most Likely Root Cause | Exact Fix |
|---|---|---|
| **Browser calls `http://<domain>:8085/api/v1/...` and fails** | Old build or `NEXT_PUBLIC_API_URL` hardcoded with `:8085`. | Ensure latest `apiClient.ts` is deployed and `NEXT_PUBLIC_API_URL` is **unset** on Vercel so `/api/v1` same-origin proxy is used. |
| **`502 Bad Gateway` / `504` from Vercel `/api/*`** | `BACKEND_INTERNAL_URL` is missing, misspelled, has a trailing `/`, or Render Free instance is waking up from sleep (~30–50s cold start). | Verify `BACKEND_INTERNAL_URL=https://student-management-system-erp-dno2.onrender.com` in Vercel, redeploy Vercel, and warm `/actuator/health/readiness`. |
| **`403` CORS Error in Browser Console** | Request hit Render directly and `CORS_ALLOWED_ORIGINS` does not include the exact `https://...vercel.app` origin. | Update `CORS_ALLOWED_ORIGINS` in Render Environment to include the exact origin (no trailing slash). |
| **Invitation / Reset Password Email Links Point to `localhost:4000`** | `APP_FRONTEND_URL` on Render is still `http://localhost:4000`. | Set `APP_FRONTEND_URL=https://<your-vercel-dev>.vercel.app` in Render Environment. |
| **Cross-Tenant `X-Tenant-ID` Header Appears Ignored** | Expected security behavior! `TenantContextFilter` cryptographically pins `org_id` from the signed JWT for non-superadmin users. | Re-authenticate for the target school or inspect JWT claims. |
| **Vercel Build Fails Looking for `package.json`** | Vercel **Root Directory** was left at repo root instead of `frontend`. | Set **Root Directory = `frontend`** in Vercel Project Settings -> General. |
| **Vercel "Redeploy" Still Builds `main` After Switching Branch Tracking to `dev_main`** | Vercel's **Redeploy** button re-runs the *exact same commit* of the selected deployment. | Use **Deployments -> Create Deployment (`dev_main`)** or push a new commit to `dev_main` so Vercel builds from the newly tracked `dev_main` branch. |

