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
