# Enterprise Multi-Tenant Dynamic Application, Menu & Action Governance — Platform Requirements

**Module Scope:** `platform`, `applications`, `iam`, and all future school applications (`student_management`, `admissions`, `attendance`, `academic_management`, `fees_finance`, `examinations`, `staff_management`, `library`, `communication`, `reports_analytics`).  
**Document Purpose:** Define the complete functional, architectural, and security requirements for how **Platform Feature Flags**, **School-Defined Custom RBAC Roles**, **Dynamic Sidebar/Menu Visibility**, **Read-Only vs. Actionable UI**, and **Backend API Guards** work together across every tenant at enterprise scale.

---

## 1. Executive Goal & Problem Statement

### 1.1 What We Are Building
Our platform serves thousands of independent schools (tenants) from a single shared codebase:
1. **At the Platform Level:** The Platform Super Admin / Platform Team controls which **Applications** a school has subscribed to or enabled via **Feature Flags** (for example: School A has `STUDENT_MANAGEMENT`, `FEES_FINANCE`, and `ATTENDANCE`; School B has only `ATTENDANCE` and `ACADEMIC_MANAGEMENT`).
2. **At Tenant Onboarding:** When a school is onboarded, the school's **Principal / School Admin** receives initial administrative access (`SCHOOL_ADMIN` with `rbac:manage` and permissions scoped to that school's enabled applications).
3. **Inside Each School (Self-Service Governance):** The Principal autonomously creates **any custom role** (with any name), groups staff into **Departments & Groups**, assigns **granular permissions** to roles, and maps roles to users/groups—without ever contacting platform engineering or deploying code changes.

### 1.2 The Core Problem We Must Solve Cleanly
When any staff member logs into their school workspace, the system must answer **four questions simultaneously and deterministically**:
1. **Which Applications** can this user see in the App Launcher and Workspace?
2. **Which Sidebar Menus & Submenus** inside each application should appear or remain hidden?
3. **Which Screens are Read-Only vs. Actionable** (e.g., Teacher can *mark* Attendance, can *view* Academic Timetable in read-only mode, and cannot see Edit/Delete/Setup buttons)?
4. **How does the Backend guarantee** that a curious or malicious user cannot bypass a hidden button or hidden menu by calling `GET / POST / PUT / DELETE` APIs directly?

### 1.3 Why Role-Name Hardcoding Fails in Enterprise SaaS
A naive system checks `if (role == "TEACHER")` or `if (role == "ACCOUNTANT")`. That breaks immediately in multi-tenant SaaS:
- School A names its finance staff role `BURSAR`.
- School B names its finance staff role `ACCOUNTS_CLERK_L1`.
- School C creates `SENIOR_TEACHER` (can edit timetables) and `SUBSTITUTE_TEACHER` (can only view timetable and mark attendance).
- School D creates `TRUSTEE_AUDITOR` (read-only + export across all modules, zero write actions).

If code checks role names, **every tenant custom role breaks**. Therefore, role names are strictly **display labels for humans**; **capabilities (`resource:action` permissions)** drive 100% of UI visibility and backend authorization.

---

## 2. How Big Enterprise SaaS Companies Solve This

Enterprise platforms such as **Salesforce**, **Workday**, **Rippling**, **Zoho**, and **AWS IAM** solve multi-tenant extensibility using a **3-Layer Capability Intersection Model**:

$$\text{Effective Access} = \text{Platform Availability} \;\cap\; \text{Tenant Feature Flags} \;\cap\; \text{User Effective RBAC Permissions}$$

### Key Enterprise Principles Adopted
1. **Atomic Capability Permissions (`resource:action`):**
   Every module exposes standardized, fine-grained permissions (`read`, `create`, `update`, `delete`, `export`, `approve`, `manage`, plus domain verbs like `attendance:mark` or `finance:collect`).
2. **Metadata-Driven Navigation & Action Registry:**
   The frontend does not write ad-hoc `if (role === ...)` logic. Every application card, sidebar group, submenu item, route, and action button declares its required `appCode` and `requiredPermissions`.
3. **Tenant-Scoped Permission Picker:**
   When a School Principal opens **Roles & Capabilities**, the system filters the available permission catalog by **that school's enabled feature flags**. School B (which has not enabled `FEES_FINANCE`) never sees `finance:*` permissions in its role builder.
4. **Defense-in-Depth (UI Hiding is UX, Backend Guards are Security):**
   Hiding a sidebar link or button improves UX, while backend `@RequiresApplication` + `@PreAuthorize` enforces security on every HTTP request—fail-closed.
5. **Separation of Capabilities (RBAC) vs. Record Scope (ABAC / Assignments):**
   RBAC answers *"Can this user mark attendance?"* (`attendance:mark`). Data/Record Scope answers *"For which classes or sections?"* (Teacher assigned to Class 6-A).

---

## 3. Level-by-Level Guard Architecture (6-Layer Defense)

Every user interaction passes through six distinct layers—from authentication down to data scope.

```mermaid
flowchart TD
    U["User Action or HTTP Request"] --> L1
    L1["Level 1: Authentication & Caller Identity\n(JWT Validated, Reject Anonymous)"] -->|Fail| D1["401 Unauthorized"]
    L1 -->|Pass| L2
    L2["Level 2: Explicit Tenant & ACTIVE Membership\n(orgId / orgSlug + MembershipStatus.ACTIVE)"] -->|Fail| D2["403 Forbidden / Empty Entitlements"]
    L2 -->|Pass| L3
    L3["Level 3: Platform & Tenant Feature Flag Gate\n(module.isAvailable AND org.enabledApps)"] -->|Disabled| D3["403 Module Not Entitled + Hidden in UI"]
    L3 -->|Enabled| L4
    L4["Level 4: Dynamic UI Visibility\n(Sidebar Pruning + Route Guard + Read-Only / Action UI)"] -->|No Permission| D4["Menu Hidden / 403 Screen / Buttons Hidden"]
    L4 -->|Has Permission| L5
    L5["Level 5: Backend API Enforcement\n(@RequiresApplication + @PreAuthorize)"] -->|Missing Perm| D5["403 Access Denied"]
    L5 -->|Authorized| L6
    L6["Level 6: Tenant & Record Scope Filter\n(organization_id = currentOrgId + Class/Dept Scope)"] --> OK["200 OK - Scoped Data Returned / Mutated"]
```

### Summary of All 6 Guard Levels

| Guard Level | Where It Runs | What It Verifies | Failure Behavior (Fail-Closed) |
|---|---|---|---|
| **Level 1: Identity** | Spring Security Filter | Valid JWT, non-expired, non-anonymous caller | `401 Unauthorized` |
| **Level 2: Tenant & Membership** | `ApplicationEntitlementServiceImpl` & `TenantContext` | Explicit `orgId`/`orgSlug` + `MembershipStatus.ACTIVE` (no `memberships.get(0)` fallback) | Deny all tenant apps; `403` |
| **Level 3: Feature Flag** | `ApplicationEntitlementServiceImpl` + `@RequiresApplication` | `module.isAvailable() && schoolEnabledApps.contains(appCode)` | App hidden in UI; `403` on API |
| **Level 4: Dynamic UI** | Workspace Sidebar, App Launcher, `<Can>` | `effectivePermissions` drives visible apps, submenus, and action buttons | Hide menu/button; show Read-Only or `403` page |
| **Level 5: Backend API** | Controller / Service `@PreAuthorize` | Exact permission string (`@perm.has('finance:collect')`) in active `orgId` | `403 Forbidden` |
| **Level 6: Data Scope** | Repository / Service Queries | `organization_id` predicate + future Class/Section/Department scope | Zero cross-tenant rows; scoped view |

---

## 4. Granular Permission Catalog Design

To let every school build **Read-Only**, **Operator**, **Editor**, **Approver**, **Auditor**, and **Admin** roles cleanly, every application module must register standardized granular permissions.

### 4.1 Standard Permission Matrix per Application

| Application (`appCode`) | Read-Only (`:read`) | Create / Operate | Update / Edit | Delete / Void | Export / Approve / Admin |
|---|---|---|---|---|---|
| **STUDENT_MANAGEMENT** | `student:read` | `student:create` | `student:update` | `student:delete` | `student:export`, `student:manage` |
| **ADMISSIONS** | `admission:read` | `admission:create` | `admission:update` | `admission:delete` | `admission:approve`, `admission:manage` |
| **ACADEMIC_MANAGEMENT** | `academic:read` | `academic:create` | `academic:update` | `academic:delete` | `academic:export`, `academic:manage` |
| **ATTENDANCE** | `attendance:read` | `attendance:mark` | `attendance:update` | `attendance:delete` | `attendance:export`, `attendance:manage` |
| **FEES_FINANCE** | `finance:read` | `finance:collect` | `finance:update` | `finance:void` | `finance:export`, `finance:manage` |
| **STAFF_MANAGEMENT** | `staff:read` | `staff:create` | `staff:update` | `staff:delete` | `staff:export`, `staff:manage` |
| **EXAMINATIONS** | `exam:read` | `exam:create` | `exam:marks_entry` | `exam:delete` | `exam:publish`, `exam:manage` |
| **IAM_GOVERNANCE** | `iam:read` | `iam:invite` | `iam:update` | `iam:suspend` | `rbac:manage` |

### 4.2 Why This Granularity Solves Every School Requirement
- **Read-Only View (`:read` only):** User can open the application, browse lists, inspect detail views, and search/filter. Every mutation button (`+ New`, `Edit`, `Delete`, `Mark`, `Collect`) is absent.
- **Operator View (`:read` + domain action like `:mark` or `:collect`):** User can perform daily operational tasks without modifying master configurations (e.g., Teacher marks daily attendance; Clerk collects fees without altering fee structures).
- **Auditor / Trustee View (`:read` + `:export`):** User can inspect and download reports across enabled modules without any write risk.
- **Module Head (`:read` + `:create` + `:update` + `:approve` + `:manage`):** Full operational ownership of that module without necessarily having `rbac:manage` or access to other modules.

### 4.3 Rule for the School Principal's Role Builder (Catalog Filtering)
When a Principal creates or edits a role in **IAM -> Roles & Capabilities**:
1. Backend queries `organization.enabledApplicationCodes` for the Principal's school.
2. Backend returns **only** the permissions whose owning `ApplicationModule` is enabled for that school (plus `IAM_GOVERNANCE` permissions).
3. **Why:** Prevents Principal confusion, keeps custom roles clean, and ensures no tenant configures permissions for unpurchased/disabled modules.
4. **When Platform Enables a New App Later:** If Platform turns ON `FEES_FINANCE` for School B later, `finance:*` permissions immediately become visible in School B's Role Builder, and School B's `SCHOOL_ADMIN` role can assign them (or receives the module's default admin permissions upon activation).

---

## 5. Dynamic Sidebar, Submenu & Read-Only vs. Actionable UI Specification

### 5.1 Metadata-Driven Sidebar & Submenu Filtering Flow

```mermaid
flowchart LR
    S1["1. Load Entitlements Response\n(applications + effectivePermissions)"] --> S2
    S2["2. Filter Sidebar Parent Groups\nCheck: app.isAuthorized == true"] --> S3
    S3["3. Filter Child Submenu Items\nCheck: item.anyPermissions intersects effectivePermissions"] --> S4
    S4{"4. Visible Children Count > 0?"}
    S4 -->|Yes| S5["Render Parent Group + Visible Children"]
    S4 -->|No| S6["Prune / Hide Entire Parent Group"]
```

### 5.2 Example Submenu Metadata Contract (Conceptual)
Every sidebar group and submenu item declares its exact requirements:

| Parent Menu (`appCode`) | Submenu Item | Required Permissions (Any Match) |
|---|---|---|
| **Student Management** (`STUDENT_MANAGEMENT`) | All Students | `student:read` |
| **Student Management** (`STUDENT_MANAGEMENT`) | Enroll Student | `student:create` |
| **Student Management** (`STUDENT_MANAGEMENT`) | Bulk Promotion & Setup | `student:manage` |
| **Fees & Finance** (`FEES_FINANCE`) | Fee Ledger & Dues | `finance:read`, `finance:collect` |
| **Fees & Finance** (`FEES_FINANCE`) | Collect Fee | `finance:collect` |
| **Fees & Finance** (`FEES_FINANCE`) | Fee Structure Setup | `finance:manage` |
| **Attendance** (`ATTENDANCE`) | Mark Daily Roll Call | `attendance:mark` |
| **Attendance** (`ATTENDANCE`) | Attendance Reports | `attendance:read`, `attendance:export` |
| **Academic Management** (`ACADEMIC_MANAGEMENT`) | Class Timetable & Schedule | `academic:read` |
| **Academic Management** (`ACADEMIC_MANAGEMENT`) | Manage Classes & Subjects | `academic:create`, `academic:update`, `academic:manage` |

### 5.3 Read-Only vs. Actionable UI Rules
Inside any application page:
1. **Page Entry Guard:**
   - Before rendering page content, verify `isAppAuthorized(appCode)` AND `hasAnyPermission(pageRequiredPermissions)`.
   - If either fails (for example, user typed the URL manually in the browser), render a clean **`403 Access Restricted`** state with a **"Back to Dashboard"** action—never render partial data and never crash.
2. **Action-Level Guard (`<Can permission="...">`):**
   - Primary CTA (`+ Enroll Student`, `+ Collect Fee`, `Mark Attendance`) renders **only** if `hasPermission("<app>:<action>")` is `true`.
   - Row-level actions (`Edit`, `Delete`, `Void`, `Approve`) render **only** if the user holds the matching `:update`, `:delete`, `:void`, or `:approve` permission.
   - Export button (`Download CSV / PDF`) renders **only** if `hasPermission("<app>:export")` is `true`.
3. **Read-Only Mode Indicator:**
   - When a user holds `:read` for a screen without any write permission (`:create`, `:update`, `:delete`, `:mark`, `:collect`), display a subtle **`View-Only Access`** badge in the page header so the user clearly understands why edit actions are not shown.

---

## 6. Real-World Business Use Cases & Visual Flows

### Use Case 1: School A Principal Onboards an Accountant (`FEES_FINANCE` Only)
- **School A Enabled Flags:** `STUDENT_MANAGEMENT`, `FEES_FINANCE`, `ATTENDANCE`, `IAM_GOVERNANCE`.
- **Principal's Configuration:** Creates custom role `SCHOOL_ACCOUNTANT` with `finance:read`, `finance:collect`, `finance:export`. Invites `ravi@schoola.edu` and assigns `SCHOOL_ACCOUNTANT`.
- **Expected Outcome:** When Ravi logs in, he sees **only Fees & Finance** in his workspace and sidebar. Student Management, Attendance, and IAM Governance do not exist in his navigation.

```mermaid
sequenceDiagram
    actor Ravi as Ravi (Accountant - School A)
    participant UI as Workspace Frontend
    participant Ent as ApplicationEntitlementService
    participant RBAC as RbacService
    participant API as FinanceController

    Ravi->>UI: Logs into School A (orgId=1)
    UI->>Ent: GET /api/applications/entitlements?orgSlug=school-a
    Ent->>Ent: Verify ACTIVE membership in orgId=1
    Ent->>Ent: Read L1 Cache orgFlagsCache[1] -> [STUDENT, FINANCE, ATTENDANCE]
    Ent->>RBAC: getMemberPermissionSummary(1, membershipId)
    RBAC-->>Ent: effectivePermissions = [finance:read, finance:collect, finance:export]
    Ent-->>UI: FEES_FINANCE.isAuthorized=true | STUDENT=false | ATTENDANCE=false
    UI->>UI: Sidebar filters out Student, Attendance, IAM -> Shows ONLY Fees & Finance
    Ravi->>UI: Clicks "Collect Fee"
    UI->>API: POST /api/school-a/finance/collect
    API->>API: @RequiresApplication("FEES_FINANCE") -> PASS
    API->>API: @PreAuthorize("@perm.has('finance:collect')") -> PASS
    API-->>UI: 200 OK (Receipt generated)
```

---

### Use Case 2: School B Principal Onboards a Teacher (`ATTENDANCE` Write + `ACADEMIC_MANAGEMENT` Read-Only)
- **School B Enabled Flags:** `ATTENDANCE`, `ACADEMIC_MANAGEMENT`, `IAM_GOVERNANCE`.
- **Principal's Configuration:** Creates custom role `TEACHER_STAFF` with `attendance:read`, `attendance:mark`, and `academic:read` (intentionally omitting `academic:create`, `academic:update`, `academic:delete`, `academic:manage`).
- **Expected Outcome:**
  - Teacher sees **Attendance Management** (with **Mark Roll Call** enabled) and **Academic Management** (strict **Read-Only** Timetable & Class Schedule).
  - If the Teacher opens **Academic Management**, no **+ Create Class**, **Edit Timetable**, or **Delete** buttons appear.
  - If the Teacher attempts a direct `POST /api/school-b/academics/timetable` via browser DevTools/curl, the backend rejects it with `403 Forbidden`.

```mermaid
flowchart TD
    T["Teacher Logs Into School B (orgId=2)"] --> ENT["Effective Permissions:\nattendance:read, attendance:mark, academic:read"]
    ENT --> ATT["Attendance Module\n(Flag ON + attendance:mark)"]
    ENT --> ACA["Academic Module\n(Flag ON + academic:read only)"]
    ENT --> FIN["Fees & Finance\n(Flag OFF in School B)"]

    ATT --> ATT_UI["UI Shows: Mark Roll Call + Reports\nButtons Enabled: Mark Attendance"]
    ACA --> ACA_UI["UI Shows: Timetable & Schedule\nBadge: View-Only Access\nCreate/Edit/Delete Buttons: HIDDEN"]
    FIN --> FIN_UI["Completely Hidden in Sidebar & Launcher"]
```

---

### Use Case 3: School Auditor / Trustee (Cross-Module Read-Only + Export)
- **Principal's Configuration:** Creates role `BOARD_AUDITOR` with `student:read`, `student:export`, `finance:read`, `finance:export`, `attendance:read`, `attendance:export`.
- **Expected Outcome:**
  - Auditor can open Student Directory, Fee Ledger, and Attendance Reports and export CSV/PDF reports.
  - All write buttons (`+ Enroll Student`, `Collect Fee`, `Mark Attendance`, `Edit`, `Delete`, `Void`) are hidden everywhere.
  - All `POST / PUT / PATCH / DELETE` endpoints reject the Auditor with `403 Forbidden`.

---

### Use Case 4: Junior Clerk vs. Senior Finance Head (Submenu-Level Gating in the Same App)
- Both users work inside **Fees & Finance** (`FEES_FINANCE`) in School A:
  - **Junior Clerk** holds only `finance:collect` and `finance:read`.
    - Sidebar under **Fees & Finance** shows: *Fee Ledger & Dues*, *Collect Fee*.
    - Sidebar hides: *Fee Structure Setup* (`finance:manage`), *Void / Cancel Receipt* (`finance:void`).
  - **Senior Finance Head** holds `finance:read`, `finance:collect`, `finance:update`, `finance:void`, `finance:export`, `finance:manage`.
    - Sidebar under **Fees & Finance** shows all submenus, including *Fee Structure Setup* and *Void Receipt*.

---

### Use Case 5: Mid-Session Permission Revocation or Feature Flag Disable
- **Scenario:** At 10:00 AM, a Teacher has `attendance:mark`. At 10:05 AM, the Principal removes `attendance:mark` from the Teacher's role (or Platform disables `ATTENDANCE` for School B).
- **Expected Outcome:**
  1. `RbacServiceImpl` (or Platform Organization Update) immediately invokes `evictOrgFlagsCache(orgId)`, clearing both `orgFlagsCache` and `userAuthAppsCache` for that school.
  2. At 10:05:01 AM, if the Teacher's browser still has the old button rendered and clicks **Submit Attendance**, the backend checks fresh permissions -> **`403 Forbidden`**.
  3. Frontend receives `403`, notifies the user, and refreshes `/api/applications/entitlements` so the sidebar and buttons immediately reflect the revoked state.

---

### Use Case 6: Tenant Onboarding & Mid-Lifecycle Feature Flag Expansion
- **Phase 1 (Initial Onboarding):** Platform Admin onboards **School C** with only `STUDENT_MANAGEMENT` and `ATTENDANCE`. School C's Principal receives `SCHOOL_ADMIN` + `rbac:manage` + permissions for those two enabled apps.
- **Phase 2 (School Grows & Upgrades):** Three months later, School C subscribes to `FEES_FINANCE` and `EXAMINATIONS`. Platform Admin toggles those flags **ON** for School C.
- **Expected Outcome:**
  1. Platform calls `evictOrgFlagsCache(schoolC.id)`.
  2. School C's Role Builder immediately unlocks `finance:*` and `exam:*` permissions.
  3. Existing Teachers/Clerks in School C **do not** automatically get `finance:*` or `exam:*` access (zero privilege creep)—only the Principal / authorized `SCHOOL_ADMIN` can assign those new permissions to staff roles.

```mermaid
flowchart TD
    P1["Platform Onboards School C\nFlags: STUDENT_MANAGEMENT, ATTENDANCE"] --> P2["Principal Gets SCHOOL_ADMIN\n(rbac:manage + Scoped App Perms)"]
    P2 --> P3["Principal Creates Custom Roles\n(Only sees student:* and attendance:*)"]
    P3 --> P4["3 Months Later: Platform Enables FEES_FINANCE\n+ Evicts orgFlagsCache(schoolC)"]
    P4 --> P5["Role Builder Unlocks finance:* for Principal\nExisting Staff Still Have Zero Finance Access"]
    P5 --> P6["Principal Assigns finance:collect to Clerk\nClerk Immediately Sees Fees & Finance"]
```

---

## 7. How Backend Verifies Every Request Step-by-Step

Frontend hiding is **never** trusted as a security boundary. Every protected backend controller endpoint enforces **two independent checks** before executing business logic:

```mermaid
sequenceDiagram
    participant Client as Browser / API Client
    participant Filter as JwtAuth & TenantContext Filter
    participant AppGuard as @RequiresApplication Aspect
    participant PermGuard as @PreAuthorize("@perm.has(...)")
    participant Service as Domain Service + Repository

    Client->>Filter: HTTP Request (JWT + Tenant Slug/Header)
    Filter->>Filter: Validate JWT & Set SecurityContext + TenantContextHolder
    Filter->>AppGuard: Intercept Controller Method
    AppGuard->>AppGuard: Check orgFlagsCache: Is App Flag ON for currentOrgId?
    alt Feature Flag is OFF or Org Unresolved
        AppGuard-->>Client: 403 Forbidden (Application Not Entitled)
    else Feature Flag is ON
        AppGuard->>PermGuard: Proceed to Method Security
        PermGuard->>PermGuard: Verify ACTIVE Membership + effectivePermissions contains required perm
        alt Permission Missing or RBAC Fails
            PermGuard-->>Client: 403 Forbidden (Insufficient Permission)
        else Permission Granted
            PermGuard->>Service: Execute Business Logic with organization_id = currentOrgId
            Service-->>Client: 200 OK (Tenant-Scoped Response)
        end
    end
```

### Mandatory Backend Coding Rules for All Future Modules
1. **Controller Class / Method Annotation:** Every business controller (`StudentController`, `FeeController`, `AttendanceController`, `AcademicController`) must carry `@RequiresApplication("<APP_CODE>")`.
2. **Action-Specific `@PreAuthorize`:**
   - `GET` endpoints require `@PreAuthorize("@perm.has('<app>:read')")` (or a listed read-capable permission).
   - `POST` endpoints require `@PreAuthorize("@perm.has('<app>:create')")` (or `:mark` / `:collect`).
   - `PUT` / `PATCH` endpoints require `@PreAuthorize("@perm.has('<app>:update')")`.
   - `DELETE` endpoints require `@PreAuthorize("@perm.has('<app>:delete')")` (or `:void`).
   - Export endpoints require `@PreAuthorize("@perm.has('<app>:export')")`.
3. **Never Trust Client-Supplied `orgId` Without Active Membership Validation:** Always resolve `orgId` via validated tenant context and confirm `MembershipStatus.ACTIVE`.
4. **Never Fail Open:** If RBAC lookup or org flag lookup throws an exception on a cold cache miss, deny access (`403`) rather than falling back to role names or default permissions.

### 7.2 Current Implementation Status vs. Target Enhancements

| Component | Current State (Already Built) | Target Enhancement (For Next Architecture Phase) |
|---|---|---|
| **Entitlement Resolution** | `ApplicationEntitlementServiceImpl` enforces `ACTIVE` membership, `module.isAvailable()`, `schoolEnabledApps`, `effectivePermissions`, L1 cache, and fail-closed RBAC. | Keep as-is; add Redis pub-sub invalidation only when scaling to multi-instance backend nodes. |
| **RBAC Cache Eviction** | `RbacServiceImpl.evictOrgPermissionCache(orgId)` evicts `orgFlagsCache` and `userAuthAppsCache` on role/group/member changes. | Ensure Platform feature-flag toggle endpoint also evicts `orgFlagsCache(orgId)` immediately. |
| **Permission Catalog** | Core permissions exist in `PermissionInitializer` / `ApplicationModule`. | Expand every application module to full granular `:read`, `:create`, `:update`, `:delete`, `:export`, `:manage` permissions and filter Role Builder picker by school flags. |
| **Frontend Sidebar & UI** | Collapsible workspace shell & `effectivePermissions` available from entitlements API. | Convert sidebar & submenus to metadata registry (`{ appCode, anyPermissions }`), add `<Can>` action guard, Read-Only badge, and `403` route guard. |
| **Business Modules** | Registry & gating ready (`STUDENT_MANAGEMENT`, `FEES_FINANCE`, `ATTENDANCE`, etc.). | Build each module sequentially with `@RequiresApplication` + `@PreAuthorize("@perm.has(...)")` + record-level scope where needed. |

---

## 8. Comprehensive Test Scenarios Matrix

Before any new application module (`STUDENT_MANAGEMENT`, `FEES_FINANCE`, `ATTENDANCE`, etc.) is marked production-ready, all scenarios below must be covered by automated tests and UI verification.

### 8.1 Multi-Tenant & Feature Flag Isolation Scenarios

| ID | Scenario | Setup / Actor | Expected Result |
|---|---|---|---|
| **T-01** | **Cross-Tenant Access Attempt** | User has `ACTIVE` membership + `student:read` in School A (`orgId=1`), tries to access School B (`orgId=2`) | Denied (`403` / empty entitlements); zero School B data exposed. |
| **T-02** | **Feature Flag OFF at School Level** | School B has `FEES_FINANCE` disabled; Principal/Staff in School B requests finance entitlements or hits `/api/.../finance` | `FEES_FINANCE.isAuthorized = false`, hidden in UI, API returns `403`. |
| **T-03** | **Global Platform Flag OFF** | `module.isAvailable() == false` globally even if school record contains code | Denied (`isAvailable = false`, `isAuthorized = false`). |
| **T-04** | **No `memberships.get(0)` Fallback** | User belongs to School A, sends request with missing `orgId` and missing `TenantContextHolder` | Denied (empty entitlements); never auto-selects School A blindly. |
| **T-05** | **Invalid `orgSlug` Request** | User sends `?orgSlug=non-existent-school` | Denied immediately; never falls back to another org. |
| **T-06** | **Platform Super Admin Isolation** | Platform Super Admin tries to open a school workspace or call school-scoped APIs | Super Admin only receives `PLATFORM_CONTROL`; blocked from tenant workspaces. |

### 8.2 Dynamic RBAC, Sidebar & Read-Only vs. Write Scenarios

| ID | Scenario | Setup / Actor | Expected Result |
|---|---|---|---|
| **T-07** | **Single-App User (Accountant)** | School A user has only `finance:read`, `finance:collect` | Sidebar & App Launcher show **only** `FEES_FINANCE`; all other apps hidden. |
| **T-08** | **Mixed Read + Write User (Teacher)** | School B teacher has `attendance:mark` + `academic:read` | Attendance shows **Mark Roll Call** button; Academics renders in **Read-Only** mode (no Add/Edit/Delete buttons). |
| **T-09** | **Read-Only Auditor** | User has `:read` + `:export` only | Can view tables and export; zero mutation buttons visible; all `POST/PUT/DELETE` APIs return `403`. |
| **T-10** | **Submenu Pruning** | Clerk has `finance:collect` only (not `finance:manage`) | *Collect Fee* submenu visible; *Fee Structure Setup* submenu hidden. |
| **T-11** | **Empty Parent Menu Pruning** | User has zero permissions for any submenu under Attendance | Entire *Attendance Management* parent menu is hidden from sidebar. |
| **T-12** | **Custom Role Name Independence** | Principal creates role named `CUSTOM_XYZ_99` with `student:read` | System authorizes `STUDENT_MANAGEMENT` read-only solely from `student:read`, ignoring the custom role name. |
| **T-13** | **Direct URL Navigation Bypass** | Accountant manually navigates to `/{slug}/students` in browser | Route guard blocks view and renders `403 Access Restricted` screen. |
| **T-14** | **Direct API Bypass (Curled Endpoint)** | Read-only Teacher calls `POST /api/{slug}/academics/classes` directly | Backend `@PreAuthorize` rejects with `403 Forbidden`. |
| **T-15** | **Permission Picker Filtering** | School B Principal opens Roles & Capabilities (`FEES_FINANCE` is OFF for School B) | `finance:*` permissions are **not** shown in School B's role permission picker. |

### 8.3 Concurrency, Cache & Failure Resilience Scenarios

| ID | Scenario | Setup / Actor | Expected Result |
|---|---|---|---|
| **T-16** | **Concurrent Multi-Tenant Logins** | 500 users from School A and 500 users from School B hit entitlements concurrently on cold cache | Per-`orgId` lock (`orgRefreshLocks`) ensures School A never blocks School B; each org hits DB once (singleflight). |
| **T-17** | **Mid-Session Permission Revocation** | Principal removes `attendance:mark` from Teacher's role | `RbacServiceImpl` calls `evictOrgFlagsCache(orgId)`; next API call immediately returns `403`. |
| **T-18** | **Suspended / Pending Membership** | User membership status is `SUSPENDED` or `PENDING_APPROVAL` | All tenant applications denied immediately (`isAuthorized = false`). |
| **T-19** | **RBAC DB Failure (Fail-Closed)** | `rbacService.getMemberPermissionSummary()` throws runtime exception | Entitlement service fails closed (denies access); never falls back to role names. |
| **T-20** | **DB Timeout on Warm vs. Cold Cache** | DB throws timeout when `orgFlagsCache` is warm vs. cold | Warm org flags serve Stale-While-Error for availability; cold cache miss fails closed; user permissions never serve stale cache on error. |
| **T-21** | **Anonymous / Unauthenticated Request** | Caller has `AnonymousAuthenticationToken` or no auth | Immediately rejected (`401` / empty guest response). |

---

## 9. Next Step: Readiness for Architecture Discussion

Once this requirements specification is reviewed and approved:
1. **Expand `PermissionInitializer` / Permission Catalog:** Ensure every planned application module (`STUDENT_MANAGEMENT`, `ADMISSIONS`, `ACADEMIC_MANAGEMENT`, `ATTENDANCE`, `FEES_FINANCE`, `EXAMINATIONS`, `STAFF_MANAGEMENT`) has the full `:read`, `:create`, `:update`, `:delete`, `:export`, `:manage` permission set.
2. **Filter Permission Catalog API by School Feature Flags:** Update the IAM permissions endpoint so Principals only see permissions for applications enabled on their tenant.
3. **Standardize Frontend `<Can>` & Sidebar Metadata Registry:** Refactor workspace sidebar and page templates to read strictly from `{ appCode, anyPermissions }` metadata + `effectivePermissions`.
4. **Build First Domain Application (`STUDENT_MANAGEMENT`):** Implement backend `@RequiresApplication("STUDENT_MANAGEMENT")` + granular `@PreAuthorize` endpoints and frontend Read-Only vs. Actionable UI using this exact blueprint.
