# Technical Architecture: Multi-Tenant Application Delivery, Dynamic RBAC & Modular Integration

**Document ID:** `PLAT-ARCH-01`  
**Status:** Proposed Architecture for Review (No Code Changes Yet per Rule 1)  
**Business Requirements Reference:** [01_enterprise_tenant_rbac_dynamic_ui_and_guard_requirements.md](../requirements/01_enterprise_tenant_rbac_dynamic_ui_and_guard_requirements.md)  
**Governing Rules & Principles:**  
- [01_rules_and_regulations.md](../../01_rules_and_regulations.md) (SOLID, DRY, `/api/v1/*`, Layered Integrity, Zero Unilateral Decisions)  
- [09_engineering_learnings_and_decoupling_guide.md](../../09_engineering_learnings_and_decoupling_guide.md) (4 Decoupling Rules, Zero Cross-Context SQL JOINs, `AbstractRoutingDataSource` Readiness)  
- [10_modular_monolith_architecture_and_visibility_guide.md](../../10_modular_monolith_architecture_and_visibility_guide.md) (Modular Monolith Domain Boundaries)  
- [09_ui_ux_design_system_and_layout_guide.md](../../09_ui_ux_design_system_and_layout_guide.md) (Sharp Enterprise UI Tokens: `#172b4d`, `6px` button radius, Title/Sentence case)  
- [02_availability_first_feature_flags_and_scale.md](../technical_discussions/02_availability_first_feature_flags_and_scale.md) (L1 Cache, Singleflight, Fail-Closed Auth)

---

## 1. Architectural Purpose & Scope

This document defines the **canonical technical blueprint** that every business application on **My School Care** must follow so that:
1. **Every new application** (`STUDENT_MANAGEMENT`, `ADMISSIONS`, `ACADEMIC_MANAGEMENT`, `ATTENDANCE`, `FEES_FINANCE`, `EXAMINATIONS`, `STAFF_MANAGEMENT`, `LIBRARY`, `COMMUNICATION`, `REPORTS_ANALYTICS`) plugs cleanly into the platform with zero ad-hoc security or UI hacks.
2. **All tenant customization works out of the box:** School Principals create arbitrary custom roles, and the UI + Backend dynamically adapt (App Launcher, Sidebar, Submenus, Read-Only vs. Actionable UI, and API authorization).
3. **Zero cross-module coupling:** Modules never bypass domain boundaries with cross-context foreign keys or SQL `JOIN`s, keeping the monolith ready for future dedicated tenant databases or microservice extraction.

---

## 2. High-Level Modular Monolith Architecture

Every application lives as a **self-contained domain package** under `com.student.management.<module>` in the backend and `src/modules/<module>` (or `src/app/[slug]/<module>`) in the frontend, communicating with `platform`, `iam`, and `applications` only through **public service interfaces, DTOs, annotations, and Domain Events**.

```mermaid
flowchart TD
    subgraph Frontend["Next.js 15 App Shell (Port 4000 -> Proxy /api/v1/*)"]
        UI_Shell["Workspace Shell & Metadata Sidebar Registry"]
        UI_Can["Action Guard (&lt;Can permission=...&gt;) &amp; Route Guard"]
        UI_Apps["App Pages: Students | Admissions | Attendance | Academics | Finance"]
        UI_Shell --> UI_Can --> UI_Apps
    end

    subgraph SecurityPlane["Backend Cross-Cutting Security Plane (Port 8085)"]
        F1["JwtAuthFilter + TenantContextHolder"]
        F2["@RequiresApplication Aspect (Feature Flag Gate)"]
        F3["@PreAuthorize('@perm.has(...)') (RBAC Gate)"]
        F1 --> F2 --> F3
    end

    subgraph CorePlatform["Core Platform & Governance Modules"]
        PLAT["platform (Organizations, Feature Flags, Plans)"]
        IAM["iam (Users, ACTIVE Memberships, Roles, Groups, Permissions)"]
        ENT["applications (Module Registry, L1 Flag Cache, Entitlements)"]
    end

    subgraph BusinessApps["Plug-and-Play School Business Modules"]
        STU["student (SIS)"]
        ADM["admissions"]
        ACA["academics"]
        ATT["attendance"]
        FIN["finance"]
    end

    UI_Apps -->|"/api/v1/{slug}/..."| F1
    F3 --> BusinessApps
    F2 -. "Reads orgFlagsCache" .-> ENT
    F3 -. "Reads effectivePermissions" .-> IAM
    ADM -. "Domain Event: AdmissionApprovedEvent" .-> STU
    STU -. "Domain Event: StudentEnrolledEvent" .-> FIN
    PLAT -. "Evicts orgFlagsCache" .-> ENT
    IAM -. "Evicts userAuthAppsCache" .-> ENT
```

---

## 3. Standard Backend Package Template (Per Application)

Per [01_rules_and_regulations.md](../../01_rules_and_regulations.md) (SOLID + Layered Integrity) and [09_engineering_learnings_and_decoupling_guide.md](../../09_engineering_learnings_and_decoupling_guide.md) (4 Decoupling Rules), every application module must follow this exact internal structure:

```text
backend/src/main/java/com/student/management/<app_name>/
├── controller/
│   └── <Entity>Controller.java        # @RequestMapping("${api.prefix:/api/v1}/{slug}/<app>")
│                                      # @RequiresApplication("<APP_CODE>")
│                                      # @PreAuthorize("@perm.has('<app>:<action>')")
├── service/
│   ├── <Entity>Service.java           # Public interface (ISP / DIP)
│   └── impl/
│       └── <Entity>ServiceImpl.java   # Business rules, duplicate checks, Domain Event publishing
├── repository/
│   └── <Entity>Repository.java        # Spring Data JPA; EVERY query scoped by organizationId
├── entity/
│   └── <Entity>.java                  # Stores organizationId (BIGINT), createdBy (Long), updatedBy (Long)
├── dto/
│   ├── request/                       # Jakarta @Valid, @NotBlank, @Email, etc.
│   └── response/                      # Read-only projections; never expose JPA entities
├── mapper/                            # MapStruct / explicit mapper
└── event/                             # Domain events published/consumed via ApplicationEventPublisher
```

### Mandatory Persistence Rules (Rule 4.1 & Decoupling Rules 1–3)
1. **No Cross-Module Foreign Keys or SQL `JOIN`s:**
   - Business tables (e.g., `students`, `attendance_records`, `fee_invoices`) store `organization_id BIGINT NOT NULL` and `user_id BIGINT` as **scalar identifiers**, never `@ManyToOne` to `Organization` or `User`.
   - Every repository method must include `organizationId` in its `WHERE` clause (e.g., `findByIdAndOrganizationId(Long id, Long organizationId)`).
2. **Audit Fields Use User IDs:**
   - `created_by` and `updated_by` store immutable user IDs (`Long`) resolved from `SecurityContextHolder`, preventing ambiguity when two staff members share the same display name.
3. **Standardized API Versioning & Error Envelopes:**
   - All endpoints use `@RequestMapping("${api.prefix:/api/v1}/...")`.
   - All validation, concurrency (`409 Conflict`), and authorization (`403 Forbidden`) exceptions flow through `GlobalExceptionHandler`.

---

## 4. End-to-End Request & Security Execution Flow

This flow directly satisfies **Guard Levels 1–6** in [01_enterprise_tenant_rbac_dynamic_ui_and_guard_requirements.md](../requirements/01_enterprise_tenant_rbac_dynamic_ui_and_guard_requirements.md) and **Test Scenarios `T-01` through `T-21`**.

```mermaid
sequenceDiagram
    actor User as School Staff (Browser)
    participant FE as Next.js App + &lt;Can&gt; Guard
    participant Filter as JwtAuth &amp; TenantContextFilter
    participant AppAspect as @RequiresApplication Aspect
    participant PermEval as @PreAuthorize("@perm.has(...)")
    participant Svc as App Service (@Transactional)
    participant Repo as Tenant-Scoped JPA Repo

    User->>FE: Opens App / Clicks Action Button
    Note over FE: Level 4: Sidebar &amp; &lt;Can&gt; already filtered UI\nusing effectivePermissions &amp; isAuthorized
    FE->>Filter: HTTP Request /api/v1/{slug}/students + JWT
    Filter->>Filter: Level 1: Validate JWT (Reject Anonymous)
    Filter->>Filter: Level 2: Resolve orgId from {slug} &amp; verify ACTIVE Membership
    alt Invalid JWT, Unknown Slug, or Inactive Membership
        Filter-->>FE: 401 / 403 Fail-Closed Response
    else Valid Caller &amp; ACTIVE Membership
        Filter->>AppAspect: Invoke Controller Method
        AppAspect->>AppAspect: Level 3: Check module.isAvailable() &amp; orgFlagsCache[orgId]
        alt Feature Flag OFF or Cold-Start DB Error
            AppAspect-->>FE: 403 Application Not Entitled
        else Feature Flag ON
            AppAspect->>PermEval: Evaluate @PreAuthorize("@perm.has('student:create')")
            PermEval->>PermEval: Level 5: Check User's effectivePermissions in orgId
            alt Missing Permission or RBAC Service Error
                PermEval-->>FE: 403 Insufficient Permission (Fail-Closed)
            else Permission Granted
                PermEval->>Svc: Execute Business Logic
                Svc->>Repo: Level 6: Query/Save with WHERE organization_id = orgId
                Repo-->>Svc: Tenant-Isolated Entity
                Svc-->>FE: 200 OK / 201 Created DTO
            end
        end
    end
```

### Why `@RequiresApplication` + `@PreAuthorize` Must Both Run
- **`@RequiresApplication("FEES_FINANCE")`** enforces the **Commercial / Platform Feature Flag** boundary: even if a user somehow retained an old permission, if the school's `FEES_FINANCE` flag is `OFF`, every finance endpoint rejects with `403`.
- **`@PreAuthorize("@perm.has('finance:collect')")`** enforces the **School Principal's RBAC** boundary: even when `FEES_FINANCE` is `ON` for the school, a read-only Auditor (`finance:read` only) calling `POST /collect` is rejected with `403`.

---

## 5. Granular Permission Catalog & Tenant-Scoped Role Builder Flow

To support **Use Cases 1–4** (Accountant, Teacher with Read-Only Academics, Auditor, Junior Clerk vs. Senior Head) without ever changing code for custom tenant roles:

1. **System Permission Registry (`PermissionInitializer`):**
   Every `ApplicationModule` owns a deterministic set of atomic permissions:
   - `:read` (View lists, profiles, schedules, ledgers — enables **Read-Only Mode**)
   - `:create` / domain verb (`attendance:mark`, `finance:collect`)
   - `:update` (Edit existing records)
   - `:delete` / `:void` (Archive or void transactions)
   - `:export` (Download CSV/PDF/audit reports)
   - `:approve` (Workflow sign-off, e.g., `admission:approve`)
   - `:manage` (Module configuration, bulk actions, academic setup)

2. **Tenant-Scoped Permission Picker (IAM Role Builder):**
   When a School Principal opens **IAM -> Roles & Capabilities -> Create/Edit Role**:

```mermaid
flowchart LR
    P["Principal Opens Role Builder"] --> Q1["GET /api/v1/iam/permissions?orgSlug={slug}"]
    Q1 --> Q2["Load org.enabledApplicationCodes\n(from orgFlagsCache)"]
    Q2 --> Q3["Filter System Permissions:\nInclude IAM_GOVERNANCE + Only Enabled Apps"]
    Q3 --> Q4["Return Categorized Permissions to UI\n(Grouped by Application Module)"]
```

- **Result:** School B (which only enabled `ATTENDANCE` and `ACADEMIC_MANAGEMENT`) only sees `attendance:*`, `academic:*`, and `iam:*` / `rbac:*` checkboxes. It never sees `finance:*` or `library:*`.
- **Zero Privilege Creep on Upgrade (Use Case 6):** When Platform later enables `FEES_FINANCE` for School B, `finance:*` permissions appear in the Principal's Role Builder immediately, while existing staff receive **zero** finance permissions until the Principal explicitly assigns them.

---

## 6. Cross-Application Integration Architecture (Domain Events)

Because business modules must remain decoupled (no cross-module `JOIN`s or direct repository injection), cross-application workflows communicate via **Spring Domain Events (`ApplicationEventPublisher`)**:

```mermaid
flowchart LR
    ADM["Admissions Module\n(Approves Application)"] -->|"Publishes AdmissionApprovedEvent\n(orgId, applicantData, approvedBy)"| BUS["Spring ApplicationEventPublisher"]
    BUS -->|"@TransactionalEventListener"| STU["Student Management (SIS)\n(Creates Student Profile &amp; Enrollment)"]
    STU -->|"Publishes StudentEnrolledEvent\n(orgId, studentId, gradeId)"| BUS
    BUS -->|"@TransactionalEventListener"| FIN["Fees &amp; Finance\n(Generates Term Fee Invoice)"]
```

### Why This Matters for Stability & Future Scale
- If School B enables `STUDENT_MANAGEMENT` and `ATTENDANCE` **without** `FEES_FINANCE`, `StudentEnrolledEvent` is either a no-op for Finance or skipped cleanly because `FEES_FINANCE` is not enabled for `orgId`.
- Each module owns its own tables and transactions; failures in downstream optional listeners can be logged/retried without corrupting the primary enrollment.

---

## 7. Frontend Architecture: Metadata Registry, `<Can>`, and Sharp UI Standards

Per [09_ui_ux_design_system_and_layout_guide.md](../../09_ui_ux_design_system_and_layout_guide.md) and [01_enterprise_tenant_rbac_dynamic_ui_and_guard_requirements.md](../requirements/01_enterprise_tenant_rbac_dynamic_ui_and_guard_requirements.md):

### 7.1 Centralized Navigation & Entitlement Context
1. On workspace load, the frontend calls `GET /api/v1/applications/entitlements?orgSlug={slug}` **once** and stores:
   - `authorizedAppCodes`: `Set<String>` (applications where `isAuthorized === true`)
   - `effectivePermissions`: `Set<String>` (user's exact permissions in this school)
2. **Metadata-Driven Sidebar & Submenus:**
   - Every sidebar group and submenu item is declared in a single registry (`src/config/navigationRegistry.js`) with `{ id, label, route, appCode, anyPermissions }`.
   - The sidebar renderer runs a pure filter:
     1. Keep group only if `authorizedAppCodes.has(group.appCode)`.
     2. Keep child item only if `group.children` item's `anyPermissions` intersects `effectivePermissions`.
     3. Prune parent group if `visibleChildren.length === 0`.

### 7.2 Reusable Guards (`<RouteGuard>` & `<Can>`)
- **`<RouteGuard appCode="..." anyPermissions={[...]}>`:** Wraps every application page (`/{slug}/students`, `/{slug}/finance`, etc.). Direct URL navigation without permission renders a clean `403 Access Restricted` card with a sharp `#172b4d` **"Back to Dashboard"** button.
- **`<Can permission="...">`:** Wraps `+ New`, `Edit`, `Delete`, `Void`, `Mark`, `Approve`, and `Export` controls.
- **Automatic Read-Only Mode Badge:** If a page detects `hasPermission("<app>:read")` and **zero** write permissions for that module, it displays a subtle `View-Only Access` pill in the page header.
- **Visual Consistency:** All primary action buttons strictly use `#172b4d` (Deep Enterprise Midnight Navy) with `border-radius: 6px`, `#e2e8f0` 1px borders, `#ffffff` cards on `#f8fafc` canvas, and Title/Sentence case headings.

---

## 8. Key Architectural Decision Points (ADRs) & Tradeoffs

| Decision Point | Chosen Approach | Alternatives Rejected | Why This Choice Wins for Our Platform |
|---|---|---|---|
| **ADR-1: Authorization Unit** | **Atomic Permissions (`resource:action`)** | Role-name checks (`role == "TEACHER"`) | Tenants create arbitrary custom role names; capability checks work identically for every school without code changes. |
| **ADR-2: API Security Enforcement** | **Dual Gate: `@RequiresApplication` + `@PreAuthorize("@perm.has(...)")` (Fail-Closed)** | UI hiding alone, or single-layer check | Prevents URL/API bypasses, enforces commercial feature flags independently from school RBAC, and guarantees fail-closed behavior on errors. |
| **ADR-3: Cross-Module Data Access** | **Scalar `organization_id` / `user_id` + Service DTOs (Zero Cross-Context SQL `JOIN`s)** | JPA `@ManyToOne` across `iam`, `platform`, and `student` | Preserves Modular Monolith boundaries and enables `AbstractRoutingDataSource` dedicated DB migration per enterprise school with zero query rewrites. |
| **ADR-4: Cross-Module Workflows** | **Spring Domain Events (`ApplicationEventPublisher`)** | Direct service-to-service circular calls | Prevents tight coupling when schools enable different subsets of applications (e.g., Students without Finance). |
| **ADR-5: Feature Flag & Permission Caching** | **Availability-First L1 `orgFlagsCache` (Stale-While-Error) + Fail-Closed User Permissions + Event Eviction** | Uncached DB hit per request, or stale user-permission fallback | Protects PostgreSQL under lakh-scale traffic while ensuring revoked user permissions take effect immediately and never fail open. |
| **ADR-6: RBAC vs. Record Scope** | **Keep RBAC for Capabilities (`attendance:mark`); separate Assignment Tables for Record Scope (Class/Section)** | Encoding class IDs inside RBAC role strings (`attendance:mark:class6A`) | Prevents role explosion (hundreds of roles per school) and keeps IAM clean while allowing teachers to be scoped to assigned classes later. |
| **ADR-7: Frontend UI Filtering** | **Single Metadata Registry + `<Can>` + `<RouteGuard>`** | Scattered `if (user.role === ...)` checks in JSX | Eliminates duplicated visibility logic (DRY), automatically prunes empty parent menus, and guarantees consistent Read-Only UX. |

---

## 9. Implementation Rollout Order (Safe Incremental Delivery)

When approved to begin implementation, modules will be delivered in this exact sequence to minimize risk:
1. **Phase 1 — Foundation Alignment:** Expand `PermissionInitializer` catalog for all planned modules, filter `GET /api/v1/iam/permissions` by school feature flags, and standardize `<Can>` + `<RouteGuard>` + metadata sidebar registry on the frontend.
2. **Phase 2 — First Business Application (`STUDENT_MANAGEMENT`):** Implement full CRUD + Read-Only/Actionable UI + `@RequiresApplication("STUDENT_MANAGEMENT")` + `@PreAuthorize` + automated unit/integration tests covering `T-01`..`T-21`.
3. **Phase 3 — Sequential Module Rollout:** `ADMISSIONS` -> `ACADEMIC_MANAGEMENT` -> `ATTENDANCE` (with Class/Section record scope) -> `FEES_FINANCE` -> `EXAMINATIONS` -> `STAFF_MANAGEMENT` -> `REPORTS_ANALYTICS`.
