# IAM Workspace UI Migration & UX Layout Plan

**Goal:** Replace the legacy `/[slug]/admin` (`IamDashboard.jsx`) header/layout with the unified **Global Workspace Shell** (`GlobalSidebar` + `WorkspaceTopbar`) while keeping all existing `rbacService` APIs and strict tenant isolation intact.

---

## 1. Sidebar Submenu Structure (`Identity & Access (IAM)`)

In `workspaceNavigation.js`, `IAM_GOVERNANCE` will expose 5 dedicated sub-pages:
1. **Users & Staff** (`tab=users`) — Staff directory, instant/email-invite provisioning, status governance (`ACTIVE` / `SUSPENDED` / `Approve` / `Reject`).
2. **Departments & Groups** (`tab=groups`) — Create and manage school teams/departments.
3. **Roles & Capabilities** (`tab=roles`) — View system template roles, create custom org roles, and manage capability permissions.
4. **User-Group Mapping** (`tab=user-groups`) — Assign staff members into one or more departments/groups.
5. **Role-Group Mapping** (`tab=role-groups`) — Assign roles to departments/groups + inspect effective member capabilities.

---

## 2. UX Layout Standard (Shared Across All Tenants)

- **Shell:** `GlobalSidebar` (`260px` / `72px` collapsible) + `WorkspaceTopbar` (`64px` with global search, notifications, profile card).
- **Content Area:**
  - **Header Card:** Title, concise description, and primary action button (`+ Add Staff`, `+ Create Group`, `+ Create Role`, etc.) in `#4f46e5`.
  - **KPI Strip (on Users & Staff):** 4-column clean metric cards (`Total Staff`, `Active`, `Pending Approvals`, `Departments`) with `1px solid #e2e8f0`.
  - **Data Surface:** Clean `#ffffff` table/card container with search/filter bar, status pills, and inline action buttons.
- **API & Isolation:** Uses existing `rbacService` endpoints with zero backend changes; `TenantContextFilter` enforces JWT `org_id` so every school sees only its own staff, groups, and custom roles.
