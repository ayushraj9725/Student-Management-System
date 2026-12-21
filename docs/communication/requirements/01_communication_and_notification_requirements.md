# Communication & Notification Management — Business & Functional Requirements

**Module Code:** `COMMUNICATION`
**Route:** `/{slug}/communication`
**Status:** Draft — Ready for Stakeholder Verification (Pre-Design)
**Prerequisite Foundation:** Platform Tenant Management & IAM RBAC (`docs/07_real_life_staff_workflow_and_rbac_guide.md`)

---

## 1. Executive Goal & Strategic Rationale

### 1.1 Why Build Communication First
Platform multi-tenancy, tenant feature flags, and IAM (`users`, `memberships`, `school_groups`, custom `roles`, and `permissions`) are already operational. Before building school business applications (Student, Staff, Academics, Attendance, Fees, Examinations, Admissions, Library), we need a **shared Communication & Notification backbone**.

Building the base of `COMMUNICATION` now ensures:
1. **Single Reusable Delivery Engine:** Every upcoming module plugs into one notification pipeline instead of building isolated messaging logic.
2. **Parallel Rollout Readiness:** As each school application is implemented, its 1–2 core notification use cases can be wired in immediately.
3. **Interactive Enterprise SaaS Experience:** Schools and colleges can communicate reliably with Teachers, Staff, Students, and Parents inside their own isolated tenant workspace.

### 1.2 Scope Discipline
This specification intentionally **cuts non-essential enterprise complexity** (quotas, billing metering, file attachments, approval chains, digests) so we can ship a clean, reliable, extensible v1 base first and grow features incrementally.

---

## 2. Multi-Tenant Isolation & Entitlement Model (Option 2)

### 2.1 Non-Negotiable Tenant Isolation Rule
- Every notification, announcement, template, and delivery record is strictly scoped to a single tenant (`organization_id` via `TenantScopedEntity`).
- **Zero Cross-Tenant Leakage:** Audience resolution and external delivery (Email now; WhatsApp/SMS later) must verify that every recipient belongs to the originating tenant's active `memberships` (or tenant-owned student/guardian directory once added). A message from School A can **never** reach a user or email address belonging to School B.

### 2.2 Two-Tier Access Model (Option 2)

| Tier | Gate | What Is Included |
| :--- | :--- | :--- |
| **Tier 1: Core In-App Action Alerts (Baseline)** | Active Tenant Membership | Lightweight **In-App Notification Bell & Inbox** for simple system/action alerts so the next responsible user in the tenant knows what happened (e.g., IAM role/group assigned, account status updated). Core IAM security emails (OTP, activation, password reset) remain operational independently as today. |
| **Tier 2: Full `COMMUNICATION` Application** | `@RequiresApplication("COMMUNICATION")` (Tenant Feature Flag) | Unlocks the `/{slug}/communication` application menu: **Announcements & Circulars**, audience targeting (Staff/Teachers, Groups/Departments, and later Students/Parents), **External Email Sync** for important messages (and future **WhatsApp/SMS**), tenant templates/channel rules, and delivery logs. |

---

## 3. Tenant Self-Governance via IAM RBAC (Fully Configurable)

Following the **Golden Rule of RBAC** (`docs/07_real_life_staff_workflow_and_rbac_guide.md`), the platform defines **atomic system permissions**, and each tenant autonomously decides **who** operates the Communication app by creating custom roles and assigning them to staff or `school_groups`—with zero code changes.

### 3.1 System Capability Permissions (`PermissionCatalog`)

| Permission Code | Capability Granted | Typical Tenant Assignment |
| :--- | :--- | :--- |
| `communication:read` | Open `/{slug}/communication`, view school announcements, noticeboard, and own sent history (Read-Only). | Teachers, Staff, Coordinators |
| `communication:broadcast` | Compose and publish announcements/notices to targeted audiences and opt in to Email sync (and future WhatsApp/SMS sync). | Principal, Vice Principal, HODs, Academic Coordinators, Office Admin |
| `communication:manage` | Configure tenant communication settings (sender display name, reply-to, templates, event-to-channel sync rules) and view full tenant delivery logs. | School Admin, Principal, IT/Ops Admin |

> **Tenant Flexibility Example:** School A can allow only the Principal (`SCHOOL_ADMIN`) to broadcast announcements. School B can create a custom `ACADEMIC_COORDINATOR` role with `communication:broadcast` + `communication:read` for academic/student notices and an `HR_MANAGER` role for staff notices—completely self-managed through School IAM.

### 3.2 Standard Recipient Access
Any active user inside a tenant (Staff/Teachers today; Students and Parents/Guardians in future modules) can view, read, and dismiss notifications addressed to them in their personal In-App Inbox without requiring `communication:*` admin permissions.

---

## 4. What the Communication Application Contains (`/{slug}/communication`)

### 4.1 Global In-App Notification Bell & Personal Inbox
Available in the workspace header for every authenticated tenant user:
- **Unread Badge:** Shows count of unread in-app notifications.
- **Notification Feed (Paginated):** Chronological list showing title, concise message, category tag, priority indicator (`NORMAL`, `IMPORTANT`, `URGENT`), timestamp, and optional deep-link action URL (e.g., navigate directly to the relevant screen).
- **Inbox Actions:** Filter by `All` / `Unread`, mark single notification as read, and "Mark all as read".

### 4.2 Announcements & Broadcasts Console (Communication Menu)
Accessible inside `/{slug}/communication` for users with `communication:read` / `communication:broadcast`:
- **Compose Message (Text-Only in v1):**
  - Title, message body (plain/structured text), optional target link URL.
  - Category (`GENERAL`, `ACADEMIC`, `STAFF`, `STUDENT_PARENT`, `URGENT`).
  - Priority (`NORMAL`, `IMPORTANT`, `URGENT`).
- **Audience Targeting (Extensible Resolver):**
  - *Phase 1 (Ready immediately via IAM):* `ALL_TENANT_USERS`, specific `SCHOOL_GROUPS` (departments/teams), specific `ROLES`, or selected `INDIVIDUAL_USERS`.
  - *Future Plug-In Targets (no core redesign needed):* `ALL_TEACHERS`, `ALL_STUDENTS`, `ALL_PARENTS`, `STUDENTS_BY_CLASS_SECTION`, `PARENTS_BY_CLASS_SECTION`.
- **Channel Sync Toggle:**
  - `IN_APP` is always enabled.
  - Optional checkbox: **"Also sync via Email"** (and future **"Also sync via WhatsApp / SMS"**) for important messages.
- **Announcements History:** Paginated list of published notices with audience summary, channels used, and delivery status counts.


### 4.3 Templates & Event-to-Channel Settings (Tenant Admin)
Accessible inside `/{slug}/communication` for users with `communication:manage`:
- **Tenant Branding Defaults:** Sender display name (e.g., *"Delhi Public School — Notices"*) and optional `Reply-To` email address.
- **Event Sync Matrix:** A simple toggle table where each school decides which system events remain **In-App only** vs. **In-App + Email** (and future **+ WhatsApp/SMS**).
- **Reusable Message Templates:** Pre-seeded platform default templates with dynamic placeholders (`{{recipientName}}`, `{{schoolName}}`, `{{message}}`, `{{actionUrl}}`) that a school can optionally customize for its own tone.

### 4.4 Delivery Logs & Audit View (Tenant Admin)
Accessible inside `/{slug}/communication` for users with `communication:manage`:
- Paginated delivery log showing announcement/event title, channel (`IN_APP`, `EMAIL`, future `WHATSAPP`/`SMS`), target recipient count, status (`QUEUED`, `SENT`, `FAILED`), timestamp, and failure reason (strictly scoped to the tenant).

---

## 5. Channel Strategy & Opt-In External Sync Rules

### 5.1 Core Delivery Rule (In-App Default, External Sync on Demand)
1. **Default = In-App:** Every notification and announcement is always recorded and displayed in the recipient's **In-App Notification Center**.
2. **External Sync = Important / Opt-In Only:** **Email** (v1) and **WhatsApp / SMS** (future) are dispatched **only when**:
   - The sender explicitly enables external sync while composing an important announcement, **OR**
   - The triggering system event is configured by the tenant (or marked as `IMPORTANT` / `URGENT`) to sync externally.
3. **Routine messages stay In-App only**—preventing email/WhatsApp fatigue and keeping external delivery reliable and focused.

### 5.2 Extensible Channel Architecture (Future-Ready)

| Channel | Status | Delivery Approach | Future-Readiness Requirement |
| :--- | :--- | :--- | :--- |
| **In-App (`IN_APP`)** | **v1 (Now)** | Tenant-scoped DB inbox + unread badge (polling initially, upgradeable to SSE) | Instant availability; never fails due to external providers |
| **Email (`EMAIL`)** | **v1 (Now)** | Async dispatch via existing `EmailNotificationService` (Brevo HTTPS / SMTP) with tenant display name | Non-blocking async execution + delivery status tracking |
| **WhatsApp (`WHATSAPP`)** | **Planned** | Plug-in `NotificationChannelAdapter` (Meta Cloud API / Twilio / Gupshup) | Reserve optional external `provider_template_id` / metadata fields in template design |
| **SMS (`SMS`)** | **Planned** | Plug-in `NotificationChannelAdapter` (MSG91 / Twilio / AWS SNS) | Reserve optional DLT/provider template ID metadata field in template design |

---

## 6. Prioritized Business Use Cases (Lean & Focused)

### 6.1 Phase 1 — Base Communication + Existing Platform & IAM (Build Now)
These work immediately on top of your existing Platform + IAM foundation:

1. **Tenant Staff & Department Announcements (Manual Broadcast):**
   - Authorized staff (e.g., Principal, HOD, Coordinator) publish a school-wide or `school_group`/role-targeted announcement from `/{slug}/communication`.
   - Delivered **In-App** immediately; synced to **Email** when the sender marks it important / enables Email sync.
2. **IAM Lifecycle Action Alerts (Automated Event):**
   - When a staff member is onboarded, assigned/changed a **Role** or **`school_group`**, or their membership status is updated (suspended/reactivated), the system sends an **In-App** notification (and **Email** for important account/access updates).

### 6.2 Parallel Rollout — 1 to 2 Priority Use Cases per Upcoming Application
As each future application is built, only its highest-impact 1–2 notification use cases will be wired into this base communication engine:

| Upcoming Application | Prioritized Use Cases (1–2 per App) | Target Audience | Default Sync Rule |
| :--- | :--- | :--- | :--- |
| **Student Management** | 1. Student enrolled / welcome notice<br>2. Important student profile or status update | Student / Parent, Class Admin | In-App + Email (on enrollment) |
| **Staff Management** | 1. Staff onboarded & department assigned<br>2. Leave request approved / rejected | Staff Member, Reporting Head | In-App (+ Email on leave decision) |
| **Academic Management** | 1. Timetable / class-teacher allocation published<br>2. Urgent schedule or class change | Teachers, Students / Parents | In-App (+ Email if marked urgent) |
| **Attendance** | 1. Student marked absent alert<br>2. Low-attendance warning | Parent / Guardian | **In-App + Email** *(prime future WhatsApp)* |
| **Fees & Finance** | 1. Fee invoice / due-date reminder<br>2. Payment receipt confirmation | Parent / Guardian | **In-App + Email** *(prime future WhatsApp)* |
| **Examinations** | 1. Exam schedule published<br>2. Exam results / report card published | Students, Parents, Teachers | In-App + Email (on result publish) |
| **Admissions** | 1. Application status updated<br>2. Admission approved confirmation | Applicant / Parent, Admission Staff | **In-App + Email** |
| **Library** | 1. Book due / overdue reminder | Student / Staff Borrower | In-App (+ Email if overdue) |

---

## 7. Modular Monolith Integration Contract (Pre-Design Requirement)

To preserve strict module boundaries (`docs/10_modular_monolith_architecture_and_visibility_guide.md`):
- **Zero Cross-Module DB Coupling:** Other modules (`iam`, `student`, `attendance`, `fees`, etc.) must **never** query or write `communication` tables directly.
- **Single Public Contract:** Future modules trigger notifications by calling one clean public interface (or publishing a Spring Domain Event) containing:
  - `organizationId` (mandatory tenant context)
  - `eventCode` (e.g., `IAM_ROLE_ASSIGNED`, `ATTENDANCE_ABSENT`)
  - `audienceSpec` (who inside the tenant should receive it)
  - `title`, `message`, `category`, `priority`, optional `actionUrl`
  - `syncExternalChannels` flag / channel override list
- **Failure Isolation:** A failure in Email (or future WhatsApp) delivery must **never** roll back the originating business transaction (e.g., marking attendance or updating a role) and must **never** block In-App notification creation.

---

## 8. Explicitly Out of Scope for v1 (Deferred for Future Growth)

To keep the base lean and shippable, the following are intentionally excluded from v1:
1. **File Attachments & Media Uploads:** Text/structured messages and optional links only in v1; PDF/image attachments will be added once object storage (S3/CDN) is introduced.
2. **Channel Quota & Billing Metering:** No per-tenant monthly credit/quota counters in v1.
3. **Live WhatsApp & SMS Provider Integrations:** Only the channel adapter contract and template metadata fields are prepared now; live providers will plug in later.
4. **Multi-Level Approval Workflows (Maker-Checker), Quiet Hours & Scheduled Email Digests:** Deferred to Phase 2+.
5. **Two-Way Direct Chat:** This module covers one-way institutional announcements and operational notifications, not real-time chat threads.

---

## 9. Mandatory Engineering Guardrails

Aligned with `docs/communication/gap_and_bug_resolution/01_baseline_guardrails.md`:
1. **Strict Tenant Scoping:** Every entity extends `TenantScopedEntity` with indexed `organization_id`; forbid unscoped `findAll()` or `findById(id)`.
2. **Defense-in-Depth Security:** Enforce `@RequiresApplication("COMMUNICATION")` and `@PreAuthorize` capability checks (`communication:read`, `communication:broadcast`, `communication:manage`) on all Communication console endpoints; enforce active tenant membership on personal inbox endpoints.
3. **Pagination & Concurrency:** All list/inbox/log endpoints require `Pageable` (max size 100); use DB unique constraints + `409 Conflict` for duplicate template/config keys.
4. **Asynchronous External Dispatch:** All Email (and future external channel) deliveries execute asynchronously off the HTTP request thread.

---

## 10. Stakeholder Verification Checklist

Before moving to **Base Architecture & Database Schema Design**, please confirm:
- [ ] **Option 2 Access Model:** Core In-App action alerts as baseline + Full Communication app (`/{slug}/communication`) & External Sync gated by `@RequiresApplication("COMMUNICATION")`.
- [ ] **RBAC Permissions:** `communication:read`, `communication:broadcast`, and `communication:manage` cover how tenants delegate communication responsibilities.
- [ ] **Opt-In External Sync:** In-App by default; Email (and future WhatsApp) only when selected or configured for important messages.
- [ ] **Text-Only v1:** No file attachments in v1.
- [ ] **Prioritized Use Cases:** Phase 1 (Staff/Group Announcements + IAM events) and 1–2 high-impact use cases per future application match your roadmap.
