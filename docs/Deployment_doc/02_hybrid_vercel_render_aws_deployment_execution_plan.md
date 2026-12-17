# MySchool Care — 7-Step Hybrid Deployment & CI/CD Execution Plan (Vercel + Render + AWS)

**Document ID:** `DEP-PLAN-02`  
**Status:** Approved Strategy — Ready for Step-by-Step Execution  
**Companion Architecture Doc:** [Deployment_Architecture_MySchool_Care.md](./Deployment_Architecture_MySchool_Care.md)  
**Scope:** Environment portability, Docker packaging, Flyway migrations, Vercel + Render (`dev` & `testing`), AWS ECS/RDS/S3 + Terraform + Cloudflare (`production`), and GitHub Actions CI/CD. *(Testing/k6/Prometheus/Grafana is covered separately after this setup.)*

---

## 1. Strategic Overview & Zero-Code-Change Routing Principle

Our deployment strategy balances **fast, low-cost iteration today** with **enterprise-grade AWS infrastructure for live client onboarding**:

| Environment | Git Branch | Frontend Host | Backend Host | Database | Object Storage | Domain |
|---|---|---|---|---|---|---|
| **Development (`dev`)** | `dev_main` | **Vercel** | **Render** (Docker) | Separate Dev PostgreSQL | Dev Bucket (S3-compatible) | `dev.myschoolcare.com` |
| **Testing (`testing`)** | `testing` | **Vercel** | **Render** (Docker) | Separate Testing PostgreSQL | Testing Bucket (S3-compatible) | `test.myschoolcare.com` |
| **Production (`prod`)** | `main` | **Cloudflare / AWS** (or Vercel Enterprise Edge) | **AWS ECS Fargate** (Private Subnets + ALB) | **AWS RDS PostgreSQL** (Private Subnets) | **AWS S3** (Private Bucket + IAM Role) | `app.myschoolcare.com` / `*.myschoolcare.com` |

### The Golden Rule: Zero Code Changes Across Environments
Neither the Frontend nor the Backend may contain environment-specific URLs, branch checks, or provider-specific hacks. Moving from **Render/Vercel (`dev` & `testing`)** to **AWS (`production`)** happens strictly through **environment variables and infrastructure config**:
- **Frontend API Routing:** Uses `BACKEND_INTERNAL_URL` (Next.js server rewrites `/api/*`) and `NEXT_PUBLIC_APP_URL` — pointing to Render Dev in `dev`, Render Testing in `testing`, and AWS ALB in `prod`.
- **Backend CORS & Links:** Configured via `CORS_ALLOWED_ORIGINS` and `APP_FRONTEND_URL` (no hardcoded `localhost:4000` in production).
- **Storage Provider Independence:** Configured via `STORAGE_S3_ENDPOINT`, `STORAGE_S3_BUCKET`, `STORAGE_S3_REGION`, and credentials (optional custom endpoint for S3-compatible Dev/Testing, native AWS S3 + IAM Task Role in Production).
- **Database Migrations:** **Flyway** (`classpath:db/migration`) executes deterministic, versioned SQL scripts (`V1__...`, `V2__...`) on startup across every environment.

```mermaid
flowchart LR
    DEV_B["Branch: dev_main\n(Auto-Deploy)"] -->|"GitHub Actions CI/CD"| DEV_ENV["Dev Environment\nVercel + Render + Dev DB\n(dev.myschoolcare.com)"]
    DEV_B -->|"Pull Request + Review"| TEST_B["Branch: testing\n(PR Approved)"]
    TEST_B -->|"Promote Same Artifact"| TEST_ENV["Testing Environment\nVercel + Render + Test DB\n(test.myschoolcare.com)"]
    TEST_B -->|"Release PR + Approval"| MAIN_B["Branch: main\n(Manual Gate)"]
    MAIN_B -->|"GitHub Env Approval"| PROD_ENV["Production Environment\nCloudflare + AWS ECS + RDS + S3"]
```

---

## 2. Step 1 — Prepare Deployment Foundation (Start Here)

**Goal:** Make the repository 100% container-ready, secret-free, migration-driven, and portable before connecting Render, Vercel, or AWS.

### 2.1 Finalize Multi-Stage `Dockerfile` for Spring Boot (`backend/Dockerfile`)
- **Stage 1 (Build):** `eclipse-temurin:21-jdk-alpine` runs `./mvnw clean package -DskipTests` (CI already runs tests prior to Docker build).
- **Stage 2 (Runtime):** `eclipse-temurin:21-jre-alpine` runs as a **non-root user** (`appuser`), exposes port `${PORT:8085}`, and launches with container-aware JVM flags (`-XX:MaxRAMPercentage=75.0 -Djava.security.egd=file:/dev/./urandom`).
- **Port Compatibility:** Render injects `PORT` dynamically, while AWS ECS uses `8085`. Configure `server.port=${PORT:8085}` in `application.properties` so the exact same image works on both Render and AWS ECS.

### 2.2 Externalize All Environment Configurations & Remove Hardcoded Secrets
Audit `backend/src/main/resources/application.properties` and ensure **zero live credentials** remain as fallback defaults:
- `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`
- `JWT_SECRET` (must be injected; fail startup if missing in `prod`/`staging`)
- `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`
- `STORAGE_S3_ENDPOINT`, `STORAGE_S3_BUCKET`, `STORAGE_S3_REGION`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`
- `CORS_ALLOWED_ORIGINS` (comma-separated list parsed in `CorsConfig.java`)
- `APP_FRONTEND_URL` (used in onboarding invitation & password-reset emails)
- Maintain clean Spring profiles:
  - `application-dev.properties` (local development convenience)
  - `application-prod.properties` (shared hardened cloud settings used by Render Dev, Render Testing, and AWS Prod with `spring.jpa.hibernate.ddl-auto=validate`)

### 2.3 Configure Flyway Database Migrations
- Add `org.flywaydb:flyway-core` and `org.flywaydb:flyway-database-postgresql` to `backend/pom.xml`.
- Create `backend/src/main/resources/db/migration/V1__baseline_schema.sql` representing the exact current PostgreSQL schema (`users`, `organizations`, `organization_enabled_applications`, `subscription_plans`, `memberships`, `roles`, `permissions`, `role_permissions`, `school_groups`, `group_role_mapping`, `membership_group_mapping`, `otp_tokens`, `refresh_tokens`, etc.).
- Set:
  - `spring.flyway.enabled=true`
  - `spring.flyway.baseline-on-migrate=true` (so existing Dev/Neon DBs baseline safely without data loss)
  - `spring.jpa.hibernate.ddl-auto=validate` in cloud profiles (`dev_cloud`, `testing`, `prod`) so Hibernate verifies schema integrity against Flyway without ever mutating tables automatically.
- **Strict Rule:** Every future application module (`STUDENT_MANAGEMENT`, `ADMISSIONS`, `ATTENDANCE`, `FEES_FINANCE`) ships its schema changes strictly as new immutable `V<N>__<module>_tables.sql` scripts.

### 2.4 Make File Storage Provider-Independent
- Abstract file operations behind a `StorageService` interface (`upload`, `generatePresignedDownloadUrl`, `delete`).
- Use **AWS SDK v2 `S3Client` / `S3Presigner`**:
  - When `STORAGE_S3_ENDPOINT` is non-empty (Dev/Testing on S3-compatible object storage), configure `.endpointOverride(URI.create(endpoint))` + static credentials.
  - When `STORAGE_S3_ENDPOINT` is empty (AWS Production), use standard AWS S3 regional resolution + ECS IAM Task Role (`DefaultCredentialsProvider`) — **zero static keys needed in Production**.

### 2.5 Define Health-Check Endpoints (Required by Render & AWS ALB)
- Add `spring-boot-starter-actuator` and expose `/actuator/health`, `/actuator/health/liveness`, and `/actuator/health/readiness`:
  - `management.endpoint.health.probes.enabled=true`
  - Permit `/actuator/health/**` in `SecurityConfig` so Render health checks and AWS ALB Target Group checks succeed with `200 OK` without exposing sensitive internals (`show-details=never` publicly).
- **Output of Step 1:** One immutable Spring Boot Docker image + Next.js build capable of running identically on any cloud environment via environment variables.

### 2.6 Environment Variable & Zero-Code-Change Routing Contract

| Variable | Local (`dev` profile) | Dev (`dev_main` on Render/Vercel) | Testing (`testing` on Render/Vercel) | Production (`main` on AWS) |
|---|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` | `prod` | `prod` | `prod` |
| `PORT` | `8085` | `8085` (or Render `$PORT`) | `8085` (or Render `$PORT`) | `8085` |
| `SPRING_DATASOURCE_URL` | Local / Dev Neon URL | Dev PostgreSQL JDBC URL (`sslmode=require`) | Testing PostgreSQL JDBC URL (`sslmode=require`) | AWS RDS Private Endpoint (`sslmode=require`) |
| `DB_POOL_MAX_SIZE` | `10` | `15` | `20` | `25`–`30` |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:4000` | `https://dev.myschoolcare.com` | `https://test.myschoolcare.com` | `https://app.myschoolcare.com` |
| `APP_FRONTEND_URL` | `http://localhost:4000` | `https://dev.myschoolcare.com` | `https://test.myschoolcare.com` | `https://app.myschoolcare.com` |
| `STORAGE_S3_ENDPOINT` | S3-compatible endpoint | Dev S3-compatible endpoint | Testing S3-compatible endpoint | *(Empty -> Native AWS S3)* |
| `STORAGE_S3_BUCKET` | `sms-local-dev` | `sms-dev-bucket` | `sms-test-bucket` | `myschoolcare-prod-storage` |
| `JWT_SECRET` | Local dev secret | Dev-only 256-bit secret | Testing-only 256-bit secret | AWS Secrets Manager 256-bit secret |
| `BACKEND_INTERNAL_URL` *(Frontend)* | `http://localhost:8085` | `https://<render-dev>.onrender.com` | `https://<render-test>.onrender.com` | `https://<aws-alb-internal-or-api-domain>` |

---

## 3. Step 2 — Deploy Development (`dev_main` -> Vercel + Render)

**Goal:** Continuous, live online Development environment for daily integration testing.

1. **Database:** Provision a dedicated **Development PostgreSQL** database (separate instance/database from Testing and Production).
2. **Backend (Render Web Service - Docker):**
   - Connect GitHub repo, branch: `dev_main`, root/Dockerfile: `backend/Dockerfile`.
   - Set `SPRING_PROFILES_ACTIVE=prod` (or `cloud`), `PORT=8085`, `DB_POOL_MAX_SIZE=15`, `CORS_ALLOWED_ORIGINS=https://dev.myschoolcare.com`, `APP_FRONTEND_URL=https://dev.myschoolcare.com`, plus Dev DB/S3/JWT/SMTP secrets.
   - Configure Render Health Check Path: `/actuator/health/readiness`.
3. **Frontend (Vercel):**
   - Connect GitHub repo, root directory: `frontend`, Production/Preview branch mapped to `dev_main`.
   - Set `BACKEND_INTERNAL_URL=https://<render-dev-backend>.onrender.com` (used by `next.config.mjs` rewrites for `/api/*` so cookies/headers and routing never require code edits).
   - Bind custom domain: `dev.myschoolcare.com` with automatic HTTPS.
4. **Routing Check:** Verify `https://dev.myschoolcare.com` -> Vercel Next.js -> `/api/v1/*` proxy -> Render Dev Backend -> Dev PostgreSQL & Flyway `V1` migration.
- **Output of Step 2:** Working online Development environment auto-deploying from `dev_main`.

---

## 4. Step 3 — Deploy Testing (`testing` -> Vercel + Render)

**Goal:** Isolated pre-release verification environment promoted only via reviewed & approved Pull Requests.

1. **Database & Storage Isolation:**
   - Provision a completely separate **Testing PostgreSQL** database and separate **Testing S3-compatible bucket**.
   - Never share JWT secrets, DB credentials, or buckets with `dev`.
2. **Backend (Render Web Service - Docker):**
   - Connected to branch `testing` (auto-deploy disabled or triggered by GitHub Actions only after PR approval & CI pass).
   - Environment variables point strictly to Testing DB, Testing S3 bucket, `CORS_ALLOWED_ORIGINS=https://test.myschoolcare.com`, and `APP_FRONTEND_URL=https://test.myschoolcare.com`.
3. **Frontend (Vercel):**
   - Separate Vercel project (or dedicated branch domain mapping) for `testing` branch bound to `test.myschoolcare.com`.
   - `BACKEND_INTERNAL_URL` points to the Render Testing backend URL.
4. **Governance:** Direct pushes to `testing` are blocked; changes enter `testing` exclusively from `dev_main` via reviewed PRs.
- **Output of Step 3:** Independent Testing environment mirroring Production behavior for QA, client demos, and upcoming k6 benchmarking.

---

## 5. Step 4 — Prepare Production Architecture (Parallel AWS Design)

**Goal:** Design the complete enterprise AWS Production architecture in parallel with feature development—without incurring AWS billing until client onboarding.

```mermaid
flowchart TD
    CF["Cloudflare DNS + WAF + HTTPS\n(app.myschoolcare.com)"] --> ALB["AWS Application Load Balancer\n(Public Subnets, TLS Termination)"]
    ALB --> ECS["AWS ECS Fargate Tasks\n(Private Subnets, Port 8085, Java 21)"]
    ECS --> RDS[("AWS RDS PostgreSQL\n(Private Isolated Subnets, Multi-AZ)")]
    ECS --> S3[("AWS S3 Private Bucket\n(IAM Task Role Access)")]
    ECS --> SM["AWS Secrets Manager / SSM\n(JWT, SMTP, DB Creds)"]
```

### Key AWS Production Design Decisions
1. **AWS Account & Access Strategy:** Dedicated AWS Organization / Production account with MFA-enforced root user, IAM Identity Center (SSO) / least-privilege admin roles, and OIDC federation for GitHub Actions (zero long-lived AWS IAM access keys stored in GitHub!).
2. **VPC & Subnets (2 Availability Zones):**
   - **Public Subnets:** ALB + NAT Gateway (only ingress/egress edge).
   - **Private App Subnets:** ECS Fargate tasks (no public IPs).
   - **Private DB Subnets:** RDS PostgreSQL (no internet route; accepts traffic **only** from ECS Security Group on port `5432`).
3. **Compute (AWS ECS Fargate):**
   - Serverless containers running the exact same GHCR/ECR Docker image tested on Render.
   - Auto-scaling target tracking on CPU/Memory + ALB health checks on `/actuator/health/readiness`.
4. **Database (AWS RDS PostgreSQL):**
   - Encrypted at rest (KMS), SSL/TLS enforced (`rds.force_ssl=1`), automated daily snapshots (7–30 day retention), point-in-time recovery (PITR), and Multi-AZ standby option for client SLAs.
5. **Storage (AWS S3):**
   - Block all public access, enable SSE-S3/KMS encryption and versioning, and access exclusively via ECS Task IAM Role + short-lived presigned URLs.
6. **Cloudflare DNS & HTTPS:**
   - Cloudflare manages `myschoolcare.com` DNS (`dev` -> Vercel, `test` -> Vercel, `app` -> AWS ALB), WAF rate-limiting, DDoS protection, and Full (Strict) TLS.
7. **Backup, RPO & RTO Targets:**
   - **RPO:** `<= 5 minutes` (RDS PITR transaction logs).
   - **RTO:** `<= 30 minutes` (ECS task re-deployment + RDS point-in-time restore).

### 5.2 AWS Security Group & Network Isolation Matrix

| Layer | Subnet Tier | Inbound Allowed From | Outbound Allowed To | Public IP? |
|---|---|---|---|---|
| **Cloudflare Edge** | Global CDN/WAF | Public Internet (`443`) | AWS ALB (`443`) | Yes |
| **Application Load Balancer** | Public Subnets (AZ1, AZ2) | Cloudflare IP Ranges (`443`) | ECS Security Group (`8085`) | Yes |
| **ECS Fargate Backend** | Private App Subnets (AZ1, AZ2) | ALB Security Group (`8085`) only | RDS (`5432`), S3 / Secrets Manager via NAT/VPC Endpoints (`443`), SMTP (`587`) | **No** |
| **RDS PostgreSQL** | Private DB Subnets (AZ1, AZ2) | ECS Security Group (`5432`) only | None | **No** |

---

## 6. Step 5 — Prepare CI/CD for All Environments (GitHub Actions)

**Goal:** One unified, traceable GitHub Actions pipeline governing PR validation, image publishing, and environment promotion.

```mermaid
flowchart LR
    PR["Pull Request\n(feature -> dev_main -> testing -> main)"] --> CI["CI Workflow\nMaven Tests + Next.js Build + Docker Build"]
    CI -->|"Merge to dev_main"| IMG["Build & Push Docker Image\nGHCR (tag: sha-<commit>)"]
    IMG --> DEP_DEV["Deploy Dev\nRender Deploy Hook + Vercel"]
    CI -->|"Merge to testing"| DEP_TEST["Promote to Testing\nRender Deploy Hook + Vercel"]
    CI -->|"Merge to main"| GATE["GitHub Environment: production\n(Required Reviewers Approval)"]
    GATE -->|"Approved"| DEP_PROD["Deploy Production\nPush/Deploy AWS ECS + Flyway"]
```

### Pipeline Workflows (`.github/workflows/`)
1. **`ci-pr-verify.yml` (Runs on all PRs to `dev_main`, `testing`, `main`):**
   - Backend: `./mvnw test -o` (all unit & Spring Boot integration tests must pass).
   - Frontend: `npm ci && npm run build` (TypeScript, ESLint, and Next.js production bundle verification).
   - Docker sanity check: `docker build` succeeds without pushing.
2. **`cd-deploy.yml` (Runs on push/merge to `dev_main`, `testing`, `main`):**
   - Builds versioned Backend Docker image tagged `ghcr.io/<org>/myschoolcare-backend:<git-sha>` and `:<env>-latest`.
   - **On `dev_main`:** Triggers Render Dev deploy hook + Vercel Dev deployment.
   - **On `testing`:** Triggers Render Testing deploy hook + Vercel Testing deployment using the verified branch commit.
   - **On `main`:** Pauses at GitHub Environment `production` protection rule (requires explicit maintainer approval) -> authenticates to AWS via OIDC -> updates ECS Task Definition with the exact approved image tag -> waits for ECS service stability.
3. **Release Traceability:** Every deployed container carries `BUILD_SHA`, `BUILD_VERSION`, and `SPRING_PROFILES_ACTIVE`, visible in `/actuator/info` and release tags (`v1.0.0`, `v1.1.0`).

### 6.2 GitHub Branch & Environment Protection Matrix

| GitHub Environment | Triggering Branch | PR & Review Rule | Required Manual Gate | Secret Isolation |
|---|---|---|---|---|
| `development` | `dev_main` | Feature PR -> `dev_main` (CI must pass) | None (Auto-deploy) | Dev Render Hook, Dev Vercel, GHCR |
| `testing` | `testing` | PR from `dev_main` -> `testing` + **Reviewer Approval** | Optional QA sign-off | Testing Render Hook, Testing Vercel |
| `production` | `main` | Release PR from `testing` -> `main` + **Maintainer Approval** | **Mandatory GitHub Env Approval** | AWS OIDC Role ARN, Prod ECS/RDS/S3 |

---

## 7. Step 6 — Prepare Infrastructure as Code (Terraform)

**Goal:** Define repeatable AWS infrastructure in `infra/terraform/` now, without provisioning Production resources until client onboarding.

```text
infra/terraform/
├── modules/
│   ├── networking/       # VPC, Public/Private Subnets, NAT, ALB, Security Groups
│   ├── database/         # RDS PostgreSQL, Subnet Group, Parameter Group, KMS
│   ├── compute/          # ECS Cluster, Fargate Task Def, Service, AutoScaling, IAM Roles
│   ├── storage/          # Private S3 Bucket, Versioning, Lifecycle, Encryption
│   └── secrets/          # AWS Secrets Manager placeholders & IAM read policies
└── environments/
    ├── testing-aws/      # Optional AWS rehearsal state
    └── production/       # Isolated S3+DynamoDB remote state for live client onboarding
```

### Terraform Engineering Rules
- **Isolated State per Environment:** Each environment uses its own Terraform remote state key (`prod/terraform.tfstate`) with state locking.
- **Zero Secrets in Git:** Terraform creates secret *containers* in AWS Secrets Manager; actual secret values are populated securely out-of-band during Step 7.
- **No Premature Provisioning:** Run `terraform fmt`, `terraform validate`, and `terraform plan` in CI to verify syntax without creating paid AWS resources before client sign-off.

---

## 8. Step 7 — Production Activation Checklist (At Client Onboarding)

When the first school client onboarding is confirmed:
1. Run `terraform apply` in `infra/terraform/environments/production` to provision VPC, RDS PostgreSQL, S3 bucket, ALB, and ECS Cluster.
2. Populate Production secrets in AWS Secrets Manager (`SPRING_DATASOURCE_*`, `JWT_SECRET`, `MAIL_*`) and GitHub `production` Environment variables.
3. Configure Cloudflare DNS (`app.myschoolcare.com` -> AWS ALB) with Full (Strict) TLS and ACM certificate validation.
4. **Production Email & OTP Privacy Hardening (Before Client Onboarding):**
   - Switch from personal Gmail / Dev Brevo sender (`ayushrajtech01@gmail.com`) to **AWS SES** (`MAIL_PROVIDER=smtp`) with verified domain identity `noreply@myschoolcare.com` (SPF, DKIM, DMARC) — ensuring **no human inbox or `Sent` folder** ever retains school OTPs or setup links.
   - Ensure Production logs and API responses never expose raw `activationOtp` or reset tokens to Platform UI or server logs.
   - Finalize clean, simple plain-style email templates separated by purpose (`ONBOARDING_SETUP`, `STAFF_INVITE`, `PASSWORD_RESET`) without internal multi-tenant jargon.
5. Approve the `production` GitHub Actions deployment for the release tag; Flyway automatically executes `V1__...` migrations on the clean Production RDS instance.
6. Verify `/actuator/health/readiness`, run smoke checks (Super Admin login -> Onboard first school -> Principal login -> Entitlement check), and confirm RDS automated backup & CloudWatch/alerting readiness.
7. Hand over workspace credentials and onboard the live client.

### 8.2 Rollback & Flyway Migration Safety Strategy
1. **Backward-Compatible Migrations (Expand-and-Contract):**
   - Never drop or rename an actively used column in the same release as application code changes.
   - Add new columns as nullable or with defaults first (`V2__...`), deploy app code, and clean up deprecated columns in a later release (`V3__...`).
   - Why: If a Production release needs an instant container rollback to the previous `sha-<prev>` image, the older code continues working cleanly against the migrated database without downtime.
2. **Application Rollback:**
   - **Render (Dev/Testing):** Re-deploy the previous successful commit/image in Render dashboard or revert PR.
   - **AWS ECS (Production):** Roll back ECS Service to the previous Task Definition revision (`<task-family>:<rev-1>`) — zero rebuild required because immutable GHCR/ECR images are preserved by Git SHA.
3. **Database Disaster Recovery:**
   - Before any major Production migration, verify the latest automated RDS snapshot; if a critical data corruption occurs, restore via RDS Point-In-Time Recovery (PITR) to a new instance and swap endpoints cleanly.

---

## 9. Immediate Execution Order (Starting Next)

When you say go, we will execute **Step 1 (Deployment Foundation)** in small, verified increments:
1. Add `flyway-core` + `flyway-database-postgresql` + `spring-boot-starter-actuator` to `backend/pom.xml`, and create `V1__baseline_schema.sql`.
2. Externalize hardcoded credentials/CORS/port defaults in `application.properties` & `CorsConfig.java`, and add `StorageService` endpoint abstraction.
3. Create `backend/Dockerfile`, `.dockerignore`, and verify `next.config.mjs` `BACKEND_INTERNAL_URL` routing for Vercel <-> Render/AWS.
4. Add `.github/workflows/ci-pr-verify.yml` and `cd-deploy.yml`, then connect **Step 2 (Dev on Vercel + Render)** and **Step 3 (Testing on Vercel + Render)**.
