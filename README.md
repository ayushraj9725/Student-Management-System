# MySchool Care — Multi-Tenant School & College ERP Platform

A modular, multi-tenant cloud platform built for **Tier-2 and Tier-3 schools and colleges**, enabling every institution to run an isolated workspace, activate only the applications they need, and control staff access with custom role-based permissions.

---

## MySchool Care project plan

Start with the [founder's project plan](./docs/project_plan/README.md). It explains why we are starting with private schools in Tier-2 and Tier-3 India, how a school or college runs its own workspace, and how we will judge whether the product helps its staff.

For a meeting, use the [client presentation](./docs/project_plan/03_client_presentation.md) or [sales and marketing guide](./docs/project_plan/04_sales_and_marketing.md). New colleagues can start with the [technical](./docs/project_plan/05_technical_induction.md) or [functional and business analysis](./docs/project_plan/06_functional_and_ba_induction.md) walkthrough.

---

## How the System Is Structured

```mermaid
flowchart LR
    P["Platform Control (/platform)\nOnboard Schools/Colleges\nPlans + Feature Flags"] --> A["OTP Activation (/setup-password)\nSchool Head Verifies Account"]
    A --> I["Tenant IAM (/[slug]/admin)\nCustom Roles, Groups & Permissions"]
    I --> W["School Workspace (/workspace)\nEntitled Apps & Daily Operations"]
```

1. **Platform Control Plane (`platform`):** Onboards institutions (`SCHOOL` or `COLLEGE`), manages `FREE` / `STANDARD` / `ENTERPRISE` subscription quotas, controls per-tenant application feature flags, and manages platform operators.
2. **IAM & Entitlement Engine (`iam` & `applications`):** JWT authentication with refresh token rotation, Brevo/SMTP OTP setup, portal scope isolation (`PLATFORM` vs `SCHOOL`), dynamic RBAC (`rbac:manage` + granular module permissions), and L1-cached fail-closed entitlements.
3. **Institutional Modules:**
   - **Student Management (`students`):** Institution-specific directory APIs for student entry, class or course settings, duplicate checks, search and status changes with history.
   - **Communication (`communication`):** Institutional announcements, inbox, and communication preferences (`/[slug]/communication`).
   - **Planned applications:** Admissions, Staff HR, Academics/Timetable, Attendance, Fees & Finance, Examinations, Library, and Reports & Analytics.

---

## Technology Stack

- **Backend:** Java 21, Spring Boot 4.1.1, Spring Security (JWT + Method Security), Spring Data JPA / Hibernate 7, Flyway Migrations (`V1`–`V9`)
- **Database:** PostgreSQL (Neon Serverless in dev/testing; H2 in-memory for automated test suite)
- **Frontend:** Next.js 15, React, TypeScript/JSX
- **Deployment & CI/CD:** Docker multi-stage build, GitHub Actions (`ci-pr-verify.yml`, `cd-deploy.yml`), Render (backend), Vercel (frontend)

---

## Documentation Directory

Full architecture, security, deployment, and module specifications live in [`docs/`](./docs/README.md):

- **[Project plan and team guides](./docs/project_plan/README.md)** — Workflows, delivery, training and [demonstration scope](./docs/project_plan/07_release_reference.md).
- **[Platform API Design & Lifecycle](./docs/platform/architecture/api_design/README.md)** — End-to-end Platform APIs, security guards, and DB flows.
- **[IAM API Design & Lifecycle](./docs/iam/architecture/api_design/README.md)** — Auth, RBAC, and Entitlements request lifecycle.
- **[Student Directory Implementation Plan](./docs/student_management/architecture/04_implementation_and_test_plan.md)** — Step-by-step build & verification plan.
- **[Coding Rules & Regulations](./docs/01_rules_and_regulations.md)** — Architecture rules, isolation standards, and testing discipline.

---

## Local Development & Verification

### 1. Backend (Spring Boot — Port `8085`)
Configure local environment variables or profile (`dev` with PostgreSQL/Neon, or `h2` for local in-memory verification):

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

Run the backend unit & integration test suite (uses in-memory H2):

```powershell
cd backend
.\mvnw.cmd test -Dspring.profiles.active=h2
```

### 2. Frontend (Next.js — Port `4000`)
```powershell
cd frontend
npm install
npm run dev
```

Build production bundle:

```powershell
cd frontend
npm run build
```

---

## Key Frontend Portals

| Route | Purpose |
| :--- | :--- |
| `/` | School workspace home & entitled applications launcher |
| `/platform` | Platform Control Plane (onboard schools/colleges, feature flags, operators) |
| `/setup-password` | OTP-verified onboarding activation & password setup |
| `/workspace` | Staff workspace |
| `/[slug]/admin` | School IAM & RBAC administration (roles, groups, staff permissions) |
| `/[slug]/communication` | School announcements & communication portal |
