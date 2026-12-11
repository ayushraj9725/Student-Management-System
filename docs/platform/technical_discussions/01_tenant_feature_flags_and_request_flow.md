# Platform Feature Flag System & Per-Tenant Request Lifecycle

This document explains step-by-step how **My School Care** handles **per-tenant application feature flags** (`enabledApplications`) and how **every incoming HTTP request** for any school tenant is validated end-to-end.

---

## 1. End-to-End Request Flow for Any Tenant

```mermaid
flowchart TD
    A["1. Client HTTP Request + Bearer JWT"] --> B["2. TenantContextFilter (@Order 1)"]
    B -->|"Verify JWT signature & read org_id"| C{"Active Membership?"}
    C -->|"Missing / REJECTED"| D["403 Forbidden (Revoked/Rejected)"]
    C -->|"SUSPENDED + Write Method"| E["403 Read-Only Mode"]
    C -->|"ACTIVE"| F["Set TenantContextHolder (userId, orgId, role)"]
    F --> G["3. JwtAuthenticationFilter"]
    G -->|"Populate SecurityContextHolder"| H["4. ApplicationEntitlementInterceptor (@RequiresApplication)"]
    H -->|"Check authorizedApplications for (userId, orgId)"| I{"Module Enabled for School & User?"}
    I -->|"No (Feature Flag OFF or No Access)"| J["403 Forbidden (Module Disabled)"]
    I -->|"Yes"| K["5. Controller @PreAuthorize (@perm.has resource:action)"]
    K -->|"Check Direct U Group Roles (30s Cache)"| L{"Has Permission?"}
    L -->|"No"| M["403 Forbidden (Access Denied)"]
    L -->|"Yes"| N["6. Tenant-Scoped Service & Repository (WHERE organization_id = orgId)"]
    N --> O["200 / 201 Tenant-Isolated Response"]
```

---

## 2. How the Platform Feature Flag System Works (Step-by-Step)

### Step 1: Master Application Catalog (`ApplicationModule.java`)
- The platform defines the canonical list of modular capabilities in `ApplicationModule`:
  - `STUDENT_MANAGEMENT`, `ADMISSIONS`, `STAFF_MANAGEMENT`, `ACADEMIC_MANAGEMENT`, `ATTENDANCE`, `FEES_FINANCE`, `EXAMINATIONS`, `LIBRARY`, `COMMUNICATION`, `REPORTS_ANALYTICS`, `IAM_GOVERNANCE` (plus `PLATFORM_CONTROL` exclusively for platform operators).
- Each module defines its `code`, `route`, `category`, and `requiredPermissions`.

### Step 2: Per-Tenant Storage (`Organization.java`)
- Every school (`Organization`) stores its entitled module codes in the `organization_enabled_applications` collection table (`Set<String> enabledApplications`).
- Changing flags for School A never touches School B's rows.

### Step 3: Platform Control Toggle (`PlatformAdminController` → `PlatformServiceImpl`)
- In Platform Control (`SchoolDetailView.jsx` → **Tenant Config & Feature Flags**), a `PLATFORM_SUPER_ADMIN` or `ONBOARDING_SPECIALIST` selects/deselects modules (or presets like `Core Only`, `ENTERPRISE Preset`, `All 10`).
- Saving calls `PUT /api/v1/platform/organizations/{id}/applications` → `PlatformServiceImpl.updateOrganizationApplications(id, request)`, persisting the updated `Set<String>` for that school.

### Step 4: Login & Entitlement Resolution (`ApplicationEntitlementServiceImpl`)
When any school user logs in (or calls the entitlements API), `ApplicationEntitlementServiceImpl.getUserEntitlements(userId, orgId)` evaluates **3 tiers**:
1. **Tier 1 (Platform vs Tenant):** `PLATFORM_CONTROL` is always hidden from school users.
2. **Tier 2 (Tenant Feature Flag Gate):** Checks `org.getEnabledApplicationCodes().contains(module.getCode())`. If the flag is **OFF** for that school, `isAuthorized = false` for **everyone** in that school (even the Principal/Admin).
3. **Tier 3 (User Role / RBAC Gate):** If the school flag is **ON**:
   - `SCHOOL_ADMIN` / `ADMIN` / `HEAD_MASTER` (or `rbac:manage`) gets `isAuthorized = true`.
   - Other `STAFF` users are authorized only if their `Direct Roles ∪ Group-Inherited Roles` satisfy `module.getRequiredPermissions()`.

### Step 5: Frontend UI Enforcement (2 Places)
1. **School Application Launchpad (`HomeDashboard.jsx`):** Filters the master application cards strictly against `activeOrg.enabledApplications`, updating the card grid and `X of 11 applications accessible` counter dynamically.
2. **Global Workspace Sidebar (`workspaceNavigation.js` → `GlobalSidebar.jsx`):** `getVisibleWorkspaceModules(activeOrg, user)` applies **Layer 1 (Tenant Feature Flags)** × **Layer 2 (User Role/Permissions)** so disabled applications never appear in the sidebar.

### Step 6: Backend API Enforcement (`ApplicationEntitlementInterceptor`)
- UI hiding alone is never enough—if someone sends a direct `curl`/Postman request to a disabled module, `ApplicationEntitlementInterceptor` (registered on `/api/**` via `WebMvcConfig`) reads `@RequiresApplication("...")` on the controller/method, checks `entitlementService.getAuthorizedApplicationCodes(userId, orgId)`, and blocks unauthorized calls with **`403 Forbidden`**.

---

## 3. Summary: How Feature Flags + RBAC + Tenant Isolation Work Together
- **Tenant Isolation (`org_id`):** *"Which school's data can I touch?"* → Enforced by `TenantContextFilter` + `TenantScopedEntity`.
- **Feature Flags (`enabledApplications`):** *"Which modules did this school buy/enable?"* → Enforced by `ApplicationEntitlementServiceImpl` + `@RequiresApplication`.
- **RBAC Permissions (`@perm.has(...)`):** *"Which actions inside an enabled module can this staff user perform?"* → Enforced by `RbacAuthorizationService`.
