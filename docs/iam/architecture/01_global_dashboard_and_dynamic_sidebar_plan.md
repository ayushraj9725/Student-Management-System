# Global Operations Dashboard & Dynamic Sidebar — Execution Plan

**Goal:** Build a production-grade, responsive **Global School Workspace** (`/workspace` or `/[slug]/dashboard`) accessible from **Operations Dashboard** in Quick Actions and shared across all school applications, with **2-layer dynamic sidebar visibility** (Tenant Feature Flags × User Role/Permissions).

---

## 1. Layout & Visual Specification (Exact Reference Fidelity)

- **Left Global Sidebar (`260px` desktop, slide-over drawer on mobile/tablet):**
  - **Top Brand:** School initials badge + School Name + `<slug>.myschoolcare.local` (no cross-tenant school dropdown).
  - **Navigation:** `Dashboard` active pill (`#eef2ff`, `#4f46e5`) + collapsible/scrollable module groups (`Student Management`, `Admission & Registration`, `Staff & Identity (IAM)`, `Attendance Management`, `Examination & Results`, `Fee Management`, `Academic Management`, `Communication`, `Library`, `Reports & Analytics`).
  - **Footer:** `Customize Sidebar` button + User avatar, Full Name, and Role (no `Preview Role Access` dropdown).
- **Top Navbar (`64px` sticky):**
  - **Left/Center:** Global search input (`Quick search student, staff, or fee ID...`) — no breadcrumb hierarchy, no `All Apps` or `Platform Control` buttons.
  - **Right:** Existing Notification Bell (`Operational Notifications` flyout) + User Profile menu.
- **Main Dashboard Content:**
  - **Welcome Card:** `<School Name> · Academic Year 2026–2027 · <Role>`, `Welcome back, <Full Name>`, plus role-scoped primary actions (`+ New Admission`, `Fee Records`).
  - **4-Column KPI Row:** `Enrolled Students`, `Active Staff`, `Admission Queue`, `Pending Fee Dues` (`1px solid #e2e8f0`, `12px` radius, responsive grid).
  - **2-Column Activity Row:** `Admission Applications Awaiting Action` (left) + `School Announcements` (right).

---

## 2. Dynamic Visibility & Maintainability Architecture

1. **Centralized Navigation Registry (`frontend/src/config/workspaceNavigation.js`):**
   - Single source of truth mapping each `ApplicationModule` code (`STUDENT_MANAGEMENT`, `ADMISSIONS`, `STAFF_MANAGEMENT`, `ATTENDANCE`, `EXAMINATIONS`, `FEES_FINANCE`, `ACADEMIC_MANAGEMENT`, `COMMUNICATION`, `LIBRARY`, `REPORTS_ANALYTICS`) to its icon, group title, sub-items, routes, and required permissions.
2. **2-Layer Filtering:**
   - **Layer 1 (Tenant Entitlement):** Filter groups by `activeOrg.enabledApplications`.
   - **Layer 2 (Role & Permissions):** School Admins (`SCHOOL_ADMIN`, `ADMIN`, `HEAD_MASTER`) see all enabled modules; other roles see only modules matching their `permissions` set.
3. **Shared `WorkspaceShell` Component:**
   - Wraps `/workspace` (Operations Dashboard) and future module pages so the sidebar, search navbar, notifications, and mobile drawer are maintained in one place.

---

## 3. Execution Steps

1. **Step 1:** Create `workspaceNavigation.js` registry with all 10 modules and sub-items.
2. **Step 2:** Build `GlobalSidebar.jsx` & `WorkspaceTopbar.jsx` (responsive desktop + mobile drawer, exact reference borders/colors).
3. **Step 3:** Build `OperationsDashboard.jsx` & route `/workspace` (wired to `Operations Dashboard` in `QuickActions.jsx`).
4. **Step 4:** Verify `npm run build` and responsive behavior across desktop, tablet, and mobile.
