# MySchool Care — Deployment Execution Logbook (Living Document)

**Purpose:** Step-by-step chronological record of every deployment, configuration, CI/CD, and infrastructure change completed and verified across **Step 1 -> Step 7** of [02_hybrid_vercel_render_aws_deployment_execution_plan.md](./02_hybrid_vercel_render_aws_deployment_execution_plan.md).  
**Rule:** Each step is appended here **only after** implementation and verification pass.

---

## Agreed Standards
- **Configuration Format:** All Spring Boot configuration files standardized in **YAML** (`application.yml`, `application-dev.yml`, `application-prod.yml`, `application-h2.yml`) — replacing legacy `.properties` files.
- **Database Migrations:** **Flyway** (`backend/src/main/resources/db/migration/V1__...sql`).
- **Environments:**
  - `dev` (`dev_main` branch -> Vercel + Render + Dev PostgreSQL)
  - `testing` (`testing` branch -> Vercel + Render + Testing PostgreSQL)
  - `production` (`main` branch -> Cloudflare + AWS ECS Fargate + RDS PostgreSQL + S3 via Terraform)

---

## Proposed Repository Structure for Deployment Files

```text
Student_management_system/
├── .github/
│   └── workflows/
│       ├── ci-pr-verify.yml               # PR checks: Maven tests + Next.js build + Docker build
│       └── cd-deploy.yml                  # GHCR image push + Dev/Testing/Prod promotion
├── backend/
│   ├── Dockerfile                         # Multi-stage Java 21 build + non-root runtime
│   ├── .dockerignore
│   └── src/main/resources/
│       ├── application.yml                # Base YAML config (env vars, Flyway, Actuator, Hikari)
│       ├── application-dev.yml            # Local dev overrides
│       ├── application-prod.yml           # Cloud hardened profile (Render Dev/Testing & AWS Prod)
│       ├── application-h2.yml             # In-memory H2 test profile
│       └── db/migration/
│           └── V1__baseline_schema.sql    # Flyway baseline schema
├── frontend/
│   ├── .env.example                       # Documented frontend env vars (BACKEND_INTERNAL_URL, etc.)
│   └── next.config.mjs                    # Portable /api/* rewrite via BACKEND_INTERNAL_URL
├── Deployment/
│   ├── docker/
│   │   ├── docker-compose.local.yml       # Optional local full-stack parity check
│   │   └── .env.example                   # Documented backend env vars (zero real secrets)
│   ├── render/
│   │   └── render.yaml                    # Render Blueprint reference for Dev & Testing services
│   ├── vercel/
│   │   └── vercel.json                    # Vercel routing/headers reference (if needed)
│   └── terraform/
│       ├── modules/
│       │   ├── networking/                # AWS VPC, Public/Private Subnets, ALB, Security Groups
│       │   ├── database/                  # AWS RDS PostgreSQL
│       │   ├── compute/                   # AWS ECS Cluster, Fargate Service, IAM Task Roles
│       │   ├── storage/                   # AWS S3 Private Bucket
│       │   └── secrets/                   # AWS Secrets Manager placeholders
│       └── environments/
│           └── production/                # Isolated Terraform state for client onboarding
└── docs/Deployment_doc/
    ├── Deployment_Architecture_MySchool_Care.md
    ├── 02_hybrid_vercel_render_aws_deployment_execution_plan.md
    └── 03_deployment_execution_log.md     # <-- This living logbook
```

### Detailed Folder & File Purpose Breakdown (Tabular Guide)

#### 1. CI/CD Automation (`.github/workflows/`)
| Folder / File | Purpose | How It Helps Us |
|---|---|---|
| **`.github/workflows/ci-pr-verify.yml`** | Runs automated quality gates on every Pull Request (`feature -> dev_main -> testing -> main`). | Catches broken Maven unit/integration tests, Next.js TypeScript/build errors, or broken Dockerfiles **before** code is merged into any environment branch. |
| **`.github/workflows/cd-deploy.yml`** | Builds versioned Docker images (`sha-<commit>`), pushes to GHCR, and triggers environment deployments. | Automates `dev_main` -> Dev, promotes `testing` after PR approval, and enforces a manual GitHub Environment approval gate before touching Production AWS. |

#### 2. Backend Packaging, YAML Config & Migrations (`backend/`)
| Folder / File | Purpose | How It Helps Us |
|---|---|---|
| **`backend/Dockerfile`** | Multi-stage build (Java 21 JDK compile -> slim Java 21 JRE non-root runtime). | Guarantees the exact same container runs identically on Render (`dev` & `testing`), local Docker, and AWS ECS Fargate (`prod`) with minimal image size. |
| **`backend/.dockerignore`** | Excludes `target/`, `.git/`, IDE files, and local logs from Docker build context. | Keeps Docker builds fast and prevents leaking local artifacts into production images. |
| **`backend/src/main/resources/application.yml`** | Base Spring Boot YAML configuration (shared app name, Flyway, Actuator probes, HikariCP, env-var placeholders). | Replaces `.properties` with clean, readable YAML; removes hardcoded secrets so every environment injects its own credentials safely. |
| **`backend/src/main/resources/application-dev.yml`** | Local developer profile overrides (`dev`). | Lets developers run locally on `localhost:8085` without affecting cloud settings. |
| **`backend/src/main/resources/application-prod.yml`** | Hardened cloud profile used by Render (`dev`/`testing`) and AWS ECS (`prod`). | Enforces `ddl-auto=validate`, `open-in-view=false`, strict SSL DB connections, and environment-injected CORS/JWT/S3/Mail settings. |
| **`backend/src/main/resources/application-h2.yml`** | In-memory H2 profile for automated tests. | Keeps Maven unit & Spring Boot integration tests fast and isolated from live cloud databases. |
| **`backend/src/main/resources/db/migration/V1__baseline_schema.sql`** | Flyway baseline SQL schema migration. | Tracks every table/index change in Git and applies schema updates deterministically across Dev, Testing, and Production PostgreSQL databases. |

#### 3. Frontend Portability (`frontend/`)
| Folder / File | Purpose | How It Helps Us |
|---|---|---|
| **`frontend/.env.example`** | Documents required frontend environment variables (`BACKEND_INTERNAL_URL`, `NEXT_PUBLIC_APP_URL`). | Makes Vercel setup for `dev` and `testing` repeatable in minutes without guessing variable names. |
| **`frontend/next.config.mjs`** | Configures `/api/*` server-side rewrites using `process.env.BACKEND_INTERNAL_URL`. | Enables **zero-code-change routing**: Vercel Dev points to Render Dev, Vercel Testing points to Render Testing, and Prod points to AWS ALB seamlessly. |

#### 4. Platform Infrastructure & Cloud Templates (`Deployment/`)
| Folder / File | Purpose | How It Helps Us |
|---|---|---|
| **`Deployment/docker/docker-compose.local.yml`** | Optional local Compose file (Backend + Postgres) to test the Docker image before pushing. | Lets us verify container startup, Flyway, and `/actuator/health` locally in 1 command. |
| **`Deployment/docker/.env.example`** | Template listing all backend environment variables (with dummy placeholders). | Serves as the exact checklist of secrets to paste into Render, GitHub Environments, and AWS Secrets Manager. |
| **`Deployment/render/render.yaml`** | Render Blueprint reference defining the Dockerized Backend service, health check path, and env vars. | Standardizes `dev` and `testing` Render setup so both environments stay identical. |
| **`Deployment/vercel/vercel.json`** | Optional Vercel security headers / routing configuration. | Keeps frontend security headers (CSP/Frame/CORS) version-controlled alongside code. |
| **`Deployment/terraform/modules/networking/`** | AWS VPC, Public/Private Subnets, NAT Gateway, ALB, and Security Groups. | Isolates ECS and RDS inside private subnets with zero public DB exposure. |
| **`Deployment/terraform/modules/database/`** | AWS RDS PostgreSQL, Subnet Group, Parameter Group (`force_ssl`), and KMS encryption. | Provides repeatable, encrypted, automated-backup Production database setup. |
| **`Deployment/terraform/modules/compute/`** | AWS ECS Cluster, Fargate Service, Task Definition, AutoScaling, and IAM Task Roles. | Runs our Spring Boot Docker container serverlessly in AWS with zero static AWS keys. |
| **`Deployment/terraform/modules/storage/`** | Private AWS S3 bucket with versioning and encryption. | Stores student/staff documents securely in Production with IAM role access. |
| **`Deployment/terraform/modules/secrets/`** | AWS Secrets Manager placeholders & ECS read policies. | Keeps Production DB, JWT, and SMTP secrets out of Git and out of plain env files. |
| **`Deployment/terraform/environments/production/`** | Production Terraform root composition + isolated remote state config. | Prepared now so we can spin up Production AWS cleanly in one step when client onboarding is confirmed. |

#### 5. Deployment Documentation (`docs/Deployment_doc/`)
| Folder / File | Purpose | How It Helps Us |
|---|---|---|
| **`Deployment_Architecture_MySchool_Care.md`** | Master conceptual deployment & release architecture specification. | Defines overall principles, security, RPO/RTO, and release governance. |
| **`02_hybrid_vercel_render_aws_deployment_execution_plan.md`** | 7-step execution plan for Vercel + Render (`dev`/`testing`) and AWS (`production`). | Acts as our blueprint from Step 1 (Foundation) through Step 7 (Production Activation). |
| **`03_deployment_execution_log.md`** | Living step-by-step execution logbook (this file). | Records each completed step, files changed, and verification checks as we build. |

---

## Completed Steps Log

### Step 1A — YAML Config Migration, Externalized Secrets, Flyway & Actuator Health Probes (**DONE & VERIFIED**)
- **Date:** 2026-12-15
- **Changes Made:**
  1. Converted all Spring Boot `.properties` files to YAML:
     - `backend/src/main/resources/application.yml` (base config with `${...}` env-var placeholders, HikariCP pool bounds, `open-in-view: false`, Flyway settings, Actuator probes, virtual threads, and `${PORT:8085}`)
     - `backend/src/main/resources/application-dev.yml` (local dev profile)
     - `backend/src/main/resources/application-prod.yml` (hardened cloud profile for Render & AWS with `ddl-auto: validate` and `flyway.enabled: true`)
     - `backend/src/main/resources/application-h2.yml` (H2 test profile with `flyway.enabled: false`)
     - Removed legacy `application*.properties` files.
  2. Added `spring-boot-starter-actuator`, `flyway-core`, and `flyway-database-postgresql` to `backend/pom.xml`.
  3. Created `backend/src/main/resources/db/migration/V1__baseline_schema.sql` from `schema.sql`.
  4. Permitted `/actuator/health/**` and `/actuator/info` in `SecurityConfig.java` for Render & AWS ALB health probes (`show-details: never`).
- **Verification:**
  - Ran `ApplicationEntitlementServiceTest`, `RbacControllerSecurityAndConcurrencyTest`, `TenantRbacAndEntitlementIntegrationTest`, and `RbacServiceTest` -> **32/32 PASSED** (`0` failures, `0` errors, `0` skipped).

### Step 1B — Backend Docker Packaging, Portable Frontend Routing & Cloud Templates (**DONE & VERIFIED**)
- **Date:** 2026-12-15
- **Changes Made:**
  1. Created multi-stage `backend/Dockerfile` (Java 21 JDK build -> non-root JRE runtime, dynamic `${PORT:8085}`, container-aware `-XX:MaxRAMPercentage=75.0`, and `/actuator/health/readiness` Docker `HEALTHCHECK`) plus `backend/.dockerignore`.
  2. Updated `frontend/next.config.mjs` to route `/api/*` via `BACKEND_INTERNAL_URL` (with `BACKEND_URL` and `127.0.0.1:8085` fallback) and updated `frontend/src/services/apiClient.ts` so deployed HTTPS domains (`dev.myschoolcare.com`, `test.myschoolcare.com`, `app.myschoolcare.com`) automatically use same-origin `/api/v1` without mixed-content or hardcoded host issues.
  3. Created `frontend/.env.example`, `Deployment/docker/docker-compose.local.yml`, `Deployment/docker/.env.example`, and `Deployment/render/render.yaml` (Render Blueprint for `dev_main` and `testing` backend services).
- **Verification:**
  - Ran `npm run build` in `frontend/` -> **PASSED** (`Compiled successfully in 3.0s`, `Generating static pages (8/8)`).

### Step 1B.1 — Provider-Neutral Storage Vars & Zero-Secret Git Cleanup (**DONE & VERIFIED**)
- **Date:** 2026-12-15
- **Changes Made:**
  1. Renamed `AWS_*` storage env vars to provider-neutral `STORAGE_S3_*` (`STORAGE_S3_ENDPOINT`, `STORAGE_S3_BUCKET`, `STORAGE_S3_REGION`, `STORAGE_S3_ACCESS_KEY`, `STORAGE_S3_SECRET_KEY`) across `application.yml`, `application-dev.yml`, `render.yaml`, `docker-compose.local.yml`, and `Deployment/docker/.env.example`.
  2. Removed all hardcoded local Neon DB, SMTP, Neon Storage, and JWT credentials from `application-dev.yml` so zero secrets exist in Git (all secrets are injected via local env vars locally, Render encrypted Env Vars for Dev/Testing, and AWS Secrets Manager for Production).

### Step 1C — GitHub Actions CI/CD Workflows & Full H2 Suite Verification (**DONE & VERIFIED**)
- **Date:** 2026-12-15
- **Changes Made:**
  1. Created `.github/workflows/ci-pr-verify.yml` (runs on PRs to `dev_main`, `testing`, `main`): executes full backend Maven suite with `SPRING_PROFILES_ACTIVE=h2`, Next.js `npm ci && npm run build`, and `backend/Dockerfile` build verification.
  2. Created `.github/workflows/cd-deploy.yml` (runs on push to `dev_main`, `testing`, `main`): verifies tests & build, publishes SHA-tagged immutable Docker images to GHCR (`ghcr.io`), triggers Render/Vercel hooks for `dev` & `testing`, and gates `production` behind manual GitHub Environment approval + AWS OIDC ECS deploy.
  3. Fixed an outdated exception message assertion in `AuthServiceTest.java` (`Platform Operators` vs `Platform Super Administrators`) discovered when running the full 10-class test suite.
- **Verification:**
  - Ran the **entire** backend Maven test suite (`./mvnw.cmd test -o -Dspring.profiles.active=h2`) across all 10 test classes -> **56/56 PASSED** (`0` failures, `0` errors, `0` skipped).
  - Configured `application-dev.yml` with `spring.config.import: optional:file:.env[.properties],optional:file:./backend/.env[.properties]` and verified `backend/.env` is gitignored (`git check-ignore -v backend/.env`).

### Step 2A — Render Dev Backend Live & Frontend Routing Configured (**DONE**)
- **Date:** 2026-12-16
- **Live Dev Backend URL:** `https://student-management-system-erp-dno2.onrender.com`
- **Changes Made:**
  1. Added `spring-boot-starter-flyway` to `backend/pom.xml` and `V2__convert_audit_columns_to_bigint.sql` to resolve Spring Boot 4 Flyway auto-config and migrate legacy `created_by`/`updated_by` columns to `BIGINT`.
  2. Configured `frontend/.env.example` with `BACKEND_INTERNAL_URL=https://student-management-system-erp-dno2.onrender.com`.
  3. Created [04_routing_and_environment_configuration_guide.md](./04_routing_and_environment_configuration_guide.md) documenting Local, Dev, Testing, and Production routing flows and Vercel deployment steps (including **Environments -> Production -> Branch Tracking = `dev_main`** and triggering a fresh deployment rather than redeploying an older `main` commit).

### Step 2B — Vercel Dev Live, Portal Isolation & Pluggable EmailTransport (**DONE & VERIFIED**)
- **Date:** 2026-12-17
- **Live Dev Frontend URL:** `https://myschoolcare-dev.vercel.app`
- **Changes Made:**
  1. **Strict Platform vs. School Isolation:** Enforced `authScope = "SCHOOL"` rejection for Platform Operators in `AuthServiceImpl`, removed the `orgs[0]` random-school fallback and `PLATFORM_SUPER_ADMIN -> Principal` mapping in `HomeDashboard.jsx`, and removed `isSuperAdmin` bypasses in `[slug]/admin/page.jsx`.
  2. **Pluggable `EmailTransport` Strategy (OCP/DIP):** Extracted `EmailTransport` interface with `SmtpEmailTransport` (default for Local/AWS) and `BrevoEmailTransport` (HTTPS port `443` for Render Free Tier via `MAIL_PROVIDER=brevo` + `BREVO_API_KEY`), keeping `EmailNotificationServiceImpl` and all callers unchanged.
- **Verification:**
  - Full backend Maven suite (`-Dspring.profiles.active=h2`): **61/61 PASSED** (`0` failures, `0` errors, `0` skipped).
  - Frontend production build (`npm run build`): **PASSED**.
- **Production Deferral Note (Recorded for Step 7 Client Onboarding):**
  - Keep `BrevoEmailTransport` + `ayushrajtech01@gmail.com` for Dev/Testing; before live Production onboarding, switch to **AWS SES (`noreply@myschoolcare.com` with SPF/DKIM/DMARC, zero human `Sent` folder)**, suppress any raw OTP exposure in Prod logs/responses, and finalize simple purpose-separated templates (`ONBOARDING_SETUP`, `STAFF_INVITE`, `PASSWORD_RESET`).
