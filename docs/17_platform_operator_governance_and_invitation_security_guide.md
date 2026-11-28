# Document 17: Platform Operator Governance, Secure Invitation Workflow & Enterprise Network Architecture

## 1. Executive Summary & Purpose
This specification documents the enterprise-grade platform governance architecture for **My School Care**. It defines how the internal platform team (Super Admins, Support Engineers, Onboarding Specialists, Billing Operators) is bootstrapped, securely invited, authenticated, and isolated from public tenant traffic.

It eliminates reliance on insecure development database seeding (`DataInitializer`) in production and establishes a cryptographic, multi-layer invitation and Zero-Trust access control model modeled after leading SaaS providers (AWS IAM, Stripe, Cloudflare, Datadog).

---

## 2. Root Super Admin Production Bootstrap (Zero Hardcoded Passwords)

In local development, `DataInitializer` seeds a baseline `superadmin` user. **In production, hardcoding credentials in source code is strictly prohibited.**

### Production Bootstrap Patterns

```mermaid
flowchart TD
    Start["Production Server Boots on Empty DB"] --> Check{"Does Any Platform Superadmin Exist?"}
    Check -- "Yes" --> Normal["Normal Operations (Ignore Bootstrap Env Vars)"]
    Check -- "No" --> ReadEnv["Read Encrypted Environment Variables from Cloud Secrets (AWS Secrets Manager / Vault)"]
    ReadEnv --> CreateRoot["Create Single Root Superadmin (BCrypt Hash)"]
    CreateRoot --> Flag["Set require_password_change = true"]
    Flag --> AuditLog["Log Immutable Audit Record: BOOTSTRAP_ROOT_ADMIN"]
    AuditLog --> Complete["First Login Forces Immediate Password Change + 2FA Setup"]
```

1. **Environment Variable Injection**:
   - At initial cluster deployment, the orchestrator (Kubernetes/Docker/ECS) injects:
     - `PLATFORM_BOOTSTRAP_ADMIN_EMAIL=security@myschoolcare.internal`
     - `PLATFORM_BOOTSTRAP_ADMIN_PASSWORD=<OneTimeHighEntropySecret>`
2. **Idempotent Single-Run**:
   - The bootstrap service checks `userRepository.countByRole("PLATFORM_SUPER_ADMIN") == 0`.
   - If true, it provisions the root administrator, hashes the password using BCrypt (cost factor 12), and immediately locks the bootstrap mechanism.
3. **Forced Rotation**:
   - On the root administrator's very first login, the session is gated: they must immediately set a permanent personal password and register multi-factor authentication (MFA/TOTP).

---

## 3. Platform Operator Roles & Least-Privilege Scopes

Platform operators govern the multi-tenant ecosystem. Access is partitioned into four functional roles adhering to the Principle of Least Privilege:

| Role Name | Authority Scope | Capabilities | Restrictions |
| :--- | :--- | :--- | :--- |
| **`PLATFORM_SUPER_ADMIN`** | Root Governance | Full platform administration, billing, tenant lifecycle, database governance, operator invitation & revocation. | None. Must have mandatory 2FA. |
| **`ONBOARDING_SPECIALIST`** | Tenant Provisioning | Provision new schools, toggle application modules, assist school heads with onboarding setup, generate activation OTPs. | Cannot modify subscription pricing tiers, delete schools, or alter system configs. |
| **`SUPPORT_ENGINEER`** | Troubleshooting & Ops | Read-only access to tenant metrics, system error traces, audit logs, and student rosters for support tickets. | Cannot modify data, alter subscription plans, or delete tenants. |
| **`BILLING_OPERATIONS`** | Commercials & Plans | Manage SaaS subscription plans, pricing, seat allocations, invoice statuses, and quota limits. | Zero access to school academic records or student PII. |

---

## 4. Cryptographic Secure Invitation Flow

Big tech companies never transmit passwords or create user accounts with default credentials. Instead, users are **invited** and create their own credentials through cryptographic tokens.

```mermaid
sequenceDiagram
    autonumber
    actor SA as Super Admin
    participant Panel as Platform Control UI (Port 4001)
    participant API as Platform Backend API
    participant DB as PostgreSQL
    participant Mail as Secure Mailer / SES
    actor OP as Invited Operator

    SA->>Panel: Fills Invite Form (Name, Work Email, Role)
    Panel->>API: POST /api/v1/platform/operators/invite
    Note over API: 1. Verify caller has PLATFORM_SUPER_ADMIN<br/>2. Ensure email does not exist in users<br/>3. Generate 32-byte SecureRandom Token
    API->>API: Compute SHA-256 Hash of Token
    API->>DB: INSERT INTO platform_operator_invitations (email, role, token_hash, expires_at: +48h, status: INVITED)
    API->>Mail: Send Email with Link: https://control.myschoolcare.in/platform/accept-invite?token=RAW_TOKEN
    API-->>Panel: 201 Created (Row appears as "INVITED" in UI)

    OP->>Panel: Clicks activation link in email
    Panel->>API: GET /api/v1/platform/operators/verify-invite?token=RAW_TOKEN
    API->>DB: Lookup by SHA-256(token). Check status == INVITED and expires_at > NOW()
    API-->>Panel: Token Valid: { email, fullName, role }

    OP->>Panel: Enters new password + Phone Number (Step 1)
    Panel->>API: POST /api/v1/platform/operators/send-phone-otp
    API->>DB: Store Phone OTP in otp_verifications
    OP->>Panel: Enters 6-digit SMS OTP (Step 2)
    Panel->>API: POST /api/v1/platform/operators/complete-activation { token, password, otp }
    API->>DB: 1. Verify SMS OTP<br/>2. Hash Password (BCrypt)<br/>3. INSERT INTO users (role, email, fullName)<br/>4. UPDATE invitation status = 'ACCEPTED'<br/>5. INSERT INTO audit_logs
    API-->>Panel: 200 OK (Account Activated)
```

---

## 5. Database Schema & Data Isolation

### Table 1: `platform_operator_invitations`
Stores active, accepted, and revoked invitations. The raw token is NEVER saved; only its SHA-256 cryptographic digest is stored.

```sql
CREATE TABLE platform_operator_invitations (
    id BIGSERIAL PRIMARY KEY,
    full_name VARCHAR(150) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    role VARCHAR(50) NOT NULL,
    token_hash VARCHAR(255) NOT NULL UNIQUE,
    status VARCHAR(30) NOT NULL DEFAULT 'INVITED', -- 'INVITED', 'ACCEPTED', 'REVOKED', 'EXPIRED'
    phone_number VARCHAR(20),
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    accepted_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(100) NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE,
    updated_by VARCHAR(100)
);

CREATE INDEX idx_operator_invitations_token ON platform_operator_invitations(token_hash);
CREATE INDEX idx_operator_invitations_email ON platform_operator_invitations(email);
```

### Table 2: `users` (Core IAM Identity Table)
When an invite is accepted, an activated row is created in `users`:
- `username`: Auto-derived from email prefix (e.g. `riya_sharma`).
- `email`: `riya.sharma@myschoolcare.in`.
- `password`: BCrypt-hashed password chosen by the operator.
- `role`: The assigned platform role (`SUPPORT_ENGINEER`, `ONBOARDING_SPECIALIST`, etc.).
- `is_super_admin`: `true` ONLY if role is `PLATFORM_SUPER_ADMIN`.
- `phone_number`: Verified mobile number for SMS 2FA.
- `two_factor_enabled`: `true`.

### Table 3: `audit_logs` (Immutable Governance Trail)
Every action taken by any operator or superadmin is appended immutably:
- `actor_username`: Operator who performed the action.
- `action`: `INVITE_OPERATOR`, `REVOKE_OPERATOR`, `CHANGE_ROLE`, `SUSPEND_TENANT`, `UPDATE_TIER`.
- `target_resource`: Affected user ID or tenant slug.
- `ip_address`: Remote IP address of the operator.
- `timestamp`: UTC timestamp.

---

## 6. Resolving `createdBy` and `updatedBy` Auditing Across Backend

### Root Cause in Existing Code
1. `BaseEntity` defined `createdBy` and `updatedBy` as `UUID`, but `User` has `Long id` and `String username`.
2. Lifecycle callbacks (`@PrePersist`, `@PreUpdate`) only touched `createdAt` and `updatedAt`.
3. Spring Data JPA `@EnableJpaAuditing` and `AuditorAware<String>` were completely missing.

### Target Fix Architecture
- Standardize `createdBy` and `updatedBy` in `BaseEntity` to `String` (representing username / principal).
- Implement `SpringSecurityAuditorAware`:
  ```java
  @Component
  public class SpringSecurityAuditorAware implements AuditorAware<String> {
      @Override
      public Optional<String> getCurrentAuditor() {
          Authentication auth = SecurityContextHolder.getContext().getAuthentication();
          if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
              return Optional.of("SYSTEM"); // Fallback for background tasks & initial bootstrapping
          }
          return Optional.of(auth.getName());
      }
  }
  ```
- Annotate `createdBy` with `@CreatedBy` and `updatedBy` with `@LastModifiedBy`.
- Enable JPA Auditing via `@EnableJpaAuditing(auditorAwareRef = "springSecurityAuditorAware")`.

---

## 7. Multi-Tier Network & Port Isolation (Zero-Trust Security)

To guarantee that internet bad actors cannot intercept or tamper with platform governance APIs:

```mermaid
flowchart TD
    subgraph Public Internet
        TenantUser["Tenant Users (Students, Teachers, Principals)"]
        Hacker["Unauthorized Public Scanner"]
    end

    subgraph Edge Layer (Cloudflare / Reverse Proxy)
        PublicDomain["myschoolcare.in (Port 4000)"]
        PrivateDomain["control.myschoolcare.in (Port 4001)"]
        Firewall{"IP Whitelist & Cloudflare Access Gateway"}
    end

    subgraph Private VPC / Protected Network
        TenantApp["Tenant Next.js Client"]
        PlatformApp["Platform Superadmin Console"]
        BackendAPI["Spring Boot API (Port 8085)"]
        DB[("PostgreSQL 16")]
    end

    TenantUser --> PublicDomain --> TenantApp --> BackendAPI
    Hacker -.->|"Attempt Access to /platform"| Firewall
    Firewall -- "BLOCKED (403 Forbidden)" --> Hacker
    Firewall -- "Corporate VPN / Allowlisted IP Only" --> PrivateDomain --> PlatformApp --> BackendAPI
    BackendAPI --> DB
```

### 1. Port & Subdomain Segregation
- **Port 4000 (`myschoolcare.in`)**: Publicly accessible tenant portal for school staff, teachers, and students.
- **Port 4001 (`control.myschoolcare.in`)**: Platform Control Plane. Completely hidden from public navigation.

### 2. Zero-Trust Access Control (ZTNA)
- In production, Port 4001 and `/api/v1/platform/*` are behind a private reverse proxy (Nginx / Cloudflare Access / AWS ALB):
  - **Static Corporate IP Allowlist**: Requests are only routed if originating from approved company IPs or VPN gateways.
  - **Mutual TLS / Cloudflare Zero Trust (WARP)**: Internal employees must authenticate with Google Workspace / Okta SSO at the cloud edge before the browser even opens the login gateway.
  - An outside attacker scanning port 8085 or `/platform` receives `403 Forbidden` or `Connection Refused` at the firewall level.

---

## 8. Summary of Engineering Mandates
1. **Never use `DataInitializer` for production credentials.** Use environment variable bootstrap on empty databases.
2. **Never send plaintext passwords.** Always dispatch secure single-use cryptographic invitation tokens with 48-hour expiration.
3. **Always enforce phone or authenticator 2FA** on operator activations and password resets.
4. **Isolate Platform Control Plane** behind private subnets, separate hostnames, and IP allowlists.
5. **Full Audit Logging**: Every entity mutation must resolve `createdBy` and `updatedBy` via `AuditorAware`.

---

## 9. Staged Identity Verification Strategy (Email-First, Zero-Cost Mock Phone OTP, Live Pre-Launch DLT)

To avoid disrupting working code or incurring telecom DLT costs during development:

```mermaid
flowchart LR
    DevPhase["Phase 1: Current Development<br/>• Email Invitation & Magic Links<br/>• Mock Phone OTP (Logged to Terminal)<br/>• ₹0 Gateway Cost"] --> PreLaunch["Phase 2: Pre-Launch Staging Verification<br/>• End-to-End Phone Verification Testing<br/>• Indian DLT Registration (+91 Template Approval)<br/>• Plug Fast2SMS / MSG91 API Key"] --> ProdPhase["Phase 3: Production Live<br/>• Dual-Factor: Email + Live SMS / TOTP Authenticator<br/>• Instant Kill-Switch for Revoked Operators"]
```

### 1. Zero Existing Code Disruption Mandate
- As per core governance rules, **never mutate or break existing working business logic**.
- All security and verification additions must follow the Open/Closed Principle (modular extensions via interfaces).
- Existing email-based invitation and activation flows remain the primary active flow.

### 2. Parallel Phone OTP Implementation Pipeline
- **Development/Testing Behavior**:
  - When an operator activation or password reset requires phone verification, the system generates the 6-digit OTP and logs it to the application terminal (`[SMS_MOCK_DISPATCH] Mobile: +91-XXXXX-XXXXX | Code: 489201`).
  - Developers and QA can test the exact multi-factor workflow without needing a third-party paid SMS balance.
- **Pre-Launch Verification (Live Switch)**:
  - Just before going live, an enterprise Indian SMS gateway (Fast2SMS / MSG91) API key and approved DLT Principal Entity ID are injected into `.env`.
  - The `SmsService` detects the presence of live credentials and automatically transitions from mock logging to real carrier delivery.

---

## 10. Complete Deprecation & Retirement Roadmap for `DataInitializer`

### Current State vs Target Production State
- **Current State (Dev Seed)**: `DataInitializer.java` runs on every application startup, checking counts and seeding `superadmin`, `delhi-public-school`, and test users.
- **Target Production State**: `DataInitializer.java` is completely deprecated and removed from production builds.

```mermaid
sequenceDiagram
    autonumber
    participant Env as Cloud Environment (K8s / ECS)
    participant Boot as EnvironmentBootstrapService
    participant DB as PostgreSQL 16
    actor SA as Root Super Admin

    Env->>Boot: Inject PLATFORM_ROOT_ADMIN_EMAIL & PLATFORM_ROOT_ADMIN_PASSWORD
    Boot->>DB: SELECT COUNT(*) FROM users WHERE role = 'PLATFORM_SUPER_ADMIN'
    alt Count is 0 (First Boot)
        Boot->>DB: INSERT root Super Admin (BCrypt Cost 12, require_password_change: true)
        Boot->>DB: INSERT INTO audit_logs (SYSTEM, ROOT_BOOTSTRAP_PROVISIONED)
        Boot-->>Env: Root Super Admin provisioned successfully
    else Count > 0
        Boot-->>Env: Super Admin already exists. Bootstrap ignored.
    end
    SA->>Boot: First Login with Bootstrap Credentials
    Boot-->>SA: Forced Password Change + MFA Prompt
    SA->>DB: Set Personal Secure Password
```

### Transition Steps to Zero-Seed Architecture:
1. **Step 1: Profile-Gate `DataInitializer`**:
   - Annotate `DataInitializer` with `@Profile("dev")` so it never runs in staging or production.
2. **Step 2: Implement `EnvironmentBootstrapService`**:
   - Runs on startup: if `userRepository.countByRole("PLATFORM_SUPER_ADMIN") == 0`, provisions a single root superadmin using environment variables `PLATFORM_ROOT_ADMIN_EMAIL` and `PLATFORM_ROOT_ADMIN_PASSWORD`.
3. **Step 3: All Future Operators Added via Platform Users UI**:
   - Once the root Super Admin logs in, they add internal team members exclusively through the **Platform Users** (`/platform` -> `Platform Users`) invitation interface.
   - Operators set their own passwords and verify credentials independently.
4. **Step 4: Final Retirement**:
   - Once all tenants and initial operators are managed via control plane APIs, `DataInitializer.java` is permanently deleted from the codebase.

