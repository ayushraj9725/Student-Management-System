# Communication & Notification Management — Detailed API Integration Contract

**Module Code:** `COMMUNICATION` (`com.student.management.communication`)
**Related Specs:**
- `docs/communication/requirements/01_communication_and_notification_requirements.md`
- `docs/communication/architecture/01_communication_base_architecture_and_schema.md`
- `docs/communication/technical_discussions/01_fast_delivery_chunked_fanout_and_kafka_websocket_tradeoffs.md`
**Base Prefix:** `${api.prefix:/api/v1}/{slug}/...` (proxied via Next.js `/api/*` → Backend `:8085`)

---

## 1. End-to-End Request Lifecycle & Security Pipeline

```mermaid
flowchart LR
    UI["Next.js Client<br/>(Bell / /{slug}/communication)"] --> JWT["JwtAuthenticationFilter<br/>(Verify Bearer JWT)"]
    JWT --> TENANT["TenantContextFilter<br/>(Resolve {slug}/X-Tenant-ID<br/>+ Verify ACTIVE Membership)"]
    TENANT --> APP["ApplicationEntitlementInterceptor<br/>(@RequiresApplication('COMMUNICATION')<br/>Tier 2 Controllers Only)"]
    APP --> RBAC["@PreAuthorize(@perm.has(...))<br/>(Tenant-Configured Custom RBAC)"]
    RBAC --> CTRL["Controller Layer<br/>(Inbox / Announcement / Settings)"]
    CTRL --> SVC["Service Layer (@Transactional)<br/>(Strict organizationId Scoping)"]
    SVC --> DB[("PostgreSQL<br/>comm_* tables + Outbox")]
    DB -.-> WORKER["Async Outbox Worker<br/>(UNNEST Bulk Fan-Out +<br/>Email / Future WhatsApp)"]
```

### Global API Rules (All Endpoints)
1. **Authentication:** Every endpoint requires `Authorization: Bearer <accessToken>`.
2. **Strict Tenant Binding:** `{slug}` in the URL must match the caller's verified `TenantContextHolder.requireTenantId()`. Cross-tenant IDs always fail closed with `404 Not Found` (never leaking whether a record exists in another school).
3. **Pagination Cap:** Every list endpoint accepts `page` (default `0`), `size` (default `20`, **hard max `100`**), and `sort`, returning standard Spring `Page<T>` metadata (`content`, `page`, `size`, `totalElements`, `totalPages`).
4. **Standard Error Envelope (`GlobalExceptionHandler`):**
   ```json
   {
     "timestamp": "2026-12-19T10:15:00Z",
     "status": 403,
     "error": "Forbidden",
     "message": "Missing required capability permission: communication:broadcast"
   }
   ```

---

## 2. Controller 1 — `InboxController` (Tier 1: Global Notification Bell & Personal Inbox)

- **Base Path:** `/api/v1/{slug}/notifications`
- **Entitlement Gate:** **Tier 1 (Baseline)** — Requires authenticated **ACTIVE tenant membership** (`TenantContextHolder.requireTenantId()`). Does **not** require `@RequiresApplication("COMMUNICATION")` or admin permissions (Option 2 access model).
- **Controller Purpose:** Delivers the personal In-App Notification Bell badge and inbox feed for any logged-in user inside their school workspace.
- **How It Helps Future Business Use Cases:**
  - **Today (IAM):** Immediately notifies staff when they are onboarded, assigned a new Role or `school_group`, or reactivated.
  - **Tomorrow (All School Apps):** Every future module (`Student`, `Staff`, `Academics`, `Attendance`, `Fees`, `Exams`, `Admissions`, `Library`) lands its action alerts here—giving Staff, Teachers, Students, and Parents **one unified bell** across the entire platform with zero extra frontend integration per module!

### 2.1 `GET /api/v1/{slug}/notifications/unread-count`
- **Purpose:** Ultra-lightweight endpoint for Visibility-Aware Smart Polling (runs every 50–70s with jitter ONLY while browser tab is visible).
- **Security:** Active tenant member (`callerUserId` + `activeOrgId`).
- **DB Operation:** Single count query on partial index `idx_comm_inbox_unread_partial` (`WHERE organization_id = ? AND recipient_user_id = ? AND is_read = FALSE`) — `< 2ms`.
- **Response (`200 OK`):**
  ```json
  {
    "unreadCount": 4,
    "latestNotificationId": 9842
  }
  ```

### 2.2 `GET /api/v1/{slug}/notifications`
- **Purpose:** Fetch paginated personal notification feed when the user opens the Bell dropdown or full Inbox page.
- **Query Params:**
  - `unreadOnly` (`boolean`, optional, default `false`)
  - `category` (`string`, optional: `GENERAL`, `ACADEMIC`, `STAFF`, `STUDENT_PARENT`, `IAM`, `URGENT`)
  - `page` (`int`, default `0`), `size` (`int`, default `20`, max `100`)
- **DB Operation:** `SELECT ... FROM comm_user_notifications WHERE organization_id = ? AND recipient_user_id = ? [AND is_read = FALSE] [AND category = ?] ORDER BY created_at DESC LIMIT ? OFFSET ?`
- **Response (`200 OK`):**
  ```json
  {
    "content": [
      {
        "id": 9842,
        "sourceType": "SYSTEM_EVENT",
        "sourceId": 512,
        "eventCode": "IAM_ROLE_ASSIGNED",
        "title": "New Role Assigned",
        "message": "You have been assigned the Academic Coordinator role.",
        "category": "IAM",
        "priority": "IMPORTANT",
        "actionUrl": "/delhi-public-school/dashboard",
        "isRead": false,
        "readAt": null,
        "createdAt": "2026-12-19T09:30:00Z"
      }
    ],
    "page": 0,
    "size": 20,
    "totalElements": 14,
    "totalPages": 1
  }
  ```

### 2.3 `PATCH /api/v1/{slug}/notifications/{id}/read`
- **Purpose:** Mark a single notification as read when clicked by the recipient.
- **Ownership Guard:** Queries `WHERE id = :id AND organization_id = :orgId AND recipient_user_id = :callerUserId` → returns `404 Not Found` if not owned by caller.
- **Response (`200 OK`):** `{ "id": 9842, "isRead": true, "readAt": "2026-12-19T09:35:12Z" }`

### 2.4 `PATCH /api/v1/{slug}/notifications/read-all`
- **Purpose:** Clear all unread badges for the logged-in user inside the active tenant in one bulk update.
- **DB Operation:** `UPDATE comm_user_notifications SET is_read = TRUE, read_at = NOW(), updated_at = NOW() WHERE organization_id = ? AND recipient_user_id = ? AND is_read = FALSE`
- **Response (`200 OK`):** `{ "markedCount": 4 }`


---

## 3. Controller 2 — `AnnouncementController` (Tier 2: School Announcements & Broadcast Console)

- **Base Path:** `/api/v1/{slug}/communication`
- **Entitlement Gate:** **Tier 2** — Class-level `@RequiresApplication("COMMUNICATION")`. Returns `403 Forbidden` if the tenant does not have `COMMUNICATION` enabled.
- **Controller Purpose:** Powers the Announcements & Circulars menu inside `/{slug}/communication` for composing, targeting, broadcasting, and inspecting institutional notices.
- **How It Helps Future Business Use Cases:**
  - **Today (Staff & Departments):** Principal, HODs, or any tenant-defined role with `communication:broadcast` sends school-wide or `school_group`/role circulars to teachers and staff—In-App by default, with optional Email sync for important notices.
  - **Tomorrow (Students, Parents & Academics):** As `STUDENT_MANAGEMENT` and `ACADEMIC_MANAGEMENT` ship, the **exact same `POST /announcements` endpoint** automatically supports targeting `ALL_STUDENTS`, `ALL_PARENTS`, `STUDENTS_BY_CLASS_SECTION`, and `PARENTS_BY_CLASS_SECTION` simply by registering a new `AudienceResolver` bean—zero breaking API changes!
  - **Tomorrow (WhatsApp / SMS):** Adding `"WHATSAPP"` or `"SMS"` to `channels` activates external adapters without changing this endpoint contract.

### 3.1 `POST /api/v1/{slug}/communication/announcements`
- **Purpose:** Create and asynchronously broadcast a text announcement to a tenant-scoped audience.
- **Security Guard:** `@RequiresApplication("COMMUNICATION")` + `@PreAuthorize("@perm.has('communication:broadcast')")`
- **Request DTO (`CreateAnnouncementRequest` — `@Valid`):**
  ```json
  {
    "title": "Mid-Term Staff Review Meeting",
    "message": "All Science Department faculty are requested to join Conference Room B at 3:00 PM tomorrow.",
    "category": "STAFF",
    "priority": "IMPORTANT",
    "actionUrl": "/delhi-public-school/communication",
    "audienceType": "SCHOOL_GROUPS",
    "audienceTargetIds": [12, 15],
    "syncEmail": true,
    "idempotencyKey": "ann-2026-12-19-science-review"
  }
  ```
  - *Validation:* `title` (3–200 chars, required), `message` (5–5000 chars, required, text-only in v1), `audienceType` required (`ALL_TENANT_USERS` allows empty `audienceTargetIds`; targeted types require non-empty `audienceTargetIds`), `syncEmail` (optional, default `false` → In-App only!).
- **Business Logic (`AnnouncementServiceImpl.publishAnnouncement`):**
  1. Verifies `organizationId = TenantContextHolder.requireTenantId()`.
  2. If `syncEmail == true`, checks `comm_tenant_settings.email_sync_enabled` (if disabled by tenant admin, falls back or returns `400 Bad Request` with clear message).
  3. **Single ACID Transaction:** Inserts `comm_announcements` (`status = 'PROCESSING'`) + **1** `FANOUT_ANNOUNCEMENT` row in `comm_outbox_jobs` (with `idempotencyKey` unique guard → duplicate double-click returns `409 Conflict` or idempotent response).
  4. Fires `AFTER_COMMIT` fast-path trigger → background worker runs keyset-chunked `UNNEST` bulk fan-out + optional async Email sync.
- **Response (`202 Accepted` — returns in `< 150ms`):**
  ```json
  {
    "id": 301,
    "title": "Mid-Term Staff Review Meeting",
    "category": "STAFF",
    "priority": "IMPORTANT",
    "audienceType": "SCHOOL_GROUPS",
    "channels": ["IN_APP", "EMAIL"],
    "status": "PROCESSING",
    "totalRecipients": 0,
    "publishedBy": 42,
    "publishedAt": "2026-12-19T10:00:00Z"
  }
  ```

### 3.2 `GET /api/v1/{slug}/communication/announcements`
- **Purpose:** Paginated history of published circulars/announcements for the school workspace.
- **Security Guard:** `@RequiresApplication("COMMUNICATION")` + `@PreAuthorize("@perm.hasAny('communication:read', 'communication:broadcast', 'communication:manage')")`
- **Query Params:** `category`, `priority`, `status`, `search` (matches title), `page` (`0`), `size` (`20`, max `100`).
- **Response (`200 OK`):** Paginated `Page<AnnouncementSummaryResponse>` scoped strictly to `organization_id`.

### 3.3 `GET /api/v1/{slug}/communication/announcements/{id}`
- **Purpose:** Inspect full announcement text, target audience metadata, and live delivery summary counters (In-App count + External Email Queued/Sent/Failed counts).
- **Security Guard:** `@RequiresApplication("COMMUNICATION")` + `@PreAuthorize("@perm.hasAny('communication:read', 'communication:broadcast', 'communication:manage')")`
- **Response (`200 OK`):**
  ```json
  {
    "id": 301,
    "title": "Mid-Term Staff Review Meeting",
    "message": "All Science Department faculty are requested to join Conference Room B at 3:00 PM tomorrow.",
    "category": "STAFF",
    "priority": "IMPORTANT",
    "actionUrl": "/delhi-public-school/communication",
    "audienceType": "SCHOOL_GROUPS",
    "audienceTargetIds": [12, 15],
    "channels": ["IN_APP", "EMAIL"],
    "status": "COMPLETED",
    "totalRecipients": 38,
    "deliverySummary": {
      "inAppDelivered": 38,
      "emailQueued": 0,
      "emailSent": 37,
      "emailFailed": 1
    },
    "publishedBy": 42,
    "publishedAt": "2026-12-19T10:00:00Z"
  }
  ```

### 3.4 `GET /api/v1/{slug}/communication/audience-options`
- **Purpose:** Populates the Compose Announcement audience selector dropdown with **only** valid, tenant-scoped targets currently available in this school.
- **Security Guard:** `@RequiresApplication("COMMUNICATION")` + `@PreAuthorize("@perm.hasAny('communication:broadcast', 'communication:manage')")`
- **How It Evolves Automatically:**
  - *Phase 1:* Returns `schoolGroups` (departments), `roles`, and active staff users for this `organizationId`.
  - *Future:* Once `ACADEMIC_MANAGEMENT` / `STUDENT_MANAGEMENT` are active, also exposes `classes/sections` and `ALL_STUDENTS` / `ALL_PARENTS` options—the frontend dynamically renders whatever options this API returns!
- **Response (`200 OK`):**
  ```json
  {
    "supportedTargetTypes": ["ALL_TENANT_USERS", "SCHOOL_GROUPS", "ROLES", "INDIVIDUAL_USERS"],
    "schoolGroups": [
      { "id": 12, "name": "Science Department", "memberCount": 24 },
      { "id": 15, "name": "Exam Board", "memberCount": 14 }
    ],
    "roles": [
      { "id": 5, "name": "TEACHER" },
      { "id": 9, "name": "ACADEMIC_COORDINATOR" }
    ]
  }
  ```

---

## 4. Controller 3 — `CommunicationSettingsController` (Tier 2: Tenant Governance, Templates & Audit Logs)

- **Base Path:** `/api/v1/{slug}/communication`
- **Entitlement Gate:** **Tier 2** — `@RequiresApplication("COMMUNICATION")` + `@PreAuthorize("@perm.has('communication:manage')")` on all endpoints.
- **Controller Purpose:** Gives each school self-service enterprise control over its communication identity, Event-to-Channel sync rules, message templates, and external delivery audit logs—without touching code or contacting platform support.
- **How It Helps Future Business Use Cases:**
  - When **Attendance**, **Fees**, **Examinations**, or **Library** launch, each school's Principal/Admin simply flips a toggle in `PUT /event-rules/{eventCode}` to decide whether *"Student Absent"* or *"Fee Overdue"* sends **In-App only** or **In-App + Email** (and later **+ WhatsApp**)!
  - Every school can customize wording (e.g., polite fee reminder tone) via `PUT /templates/{templateKey}/{channel}` and verify whether a parent's email actually succeeded or bounced via `GET /delivery-logs`.

### 4.1 `GET /api/v1/{slug}/communication/settings` & `PUT /api/v1/{slug}/communication/settings`
- **Purpose:** View and update tenant branding (`senderDisplayName`, `replyToEmail`) and channel switches (`emailSyncEnabled`; future `whatsappSyncEnabled`, `smsSyncEnabled`).
- **PUT Request DTO (`UpdateCommunicationSettingsRequest`):**
  ```json
  {
    "senderDisplayName": "Delhi Public School — Official Notices",
    "replyToEmail": "office@dps.edu",
    "emailSyncEnabled": true
  }
  ```
- **Response (`200 OK`):** Updated `CommunicationSettingsResponse` (until the school saves its settings, `GET` shows the defaults: sender name = school name, email sync on; the row is created by the first `PUT`).

### 4.2 `GET /api/v1/{slug}/communication/event-rules`
- **Purpose:** Lists all registered system event codes (IAM today; Student/Attendance/Fees/Exams/Library as modules ship) with the tenant's active channel sync toggles.
- **Response (`200 OK`):**
  ```json
  [
    {
      "eventCode": "IAM_ROLE_ASSIGNED",
      "moduleCode": "IAM_GOVERNANCE",
      "description": "Triggered when a staff member is assigned a new role or group",
      "inAppEnabled": true,
      "emailEnabled": true,
      "whatsappEnabled": false,
      "smsEnabled": false
    },
    {
      "eventCode": "IAM_MEMBERSHIP_STATUS_CHANGED",
      "moduleCode": "IAM_GOVERNANCE",
      "description": "Triggered when a staff account is activated or suspended",
      "inAppEnabled": true,
      "emailEnabled": true,
      "whatsappEnabled": false,
      "smsEnabled": false
    }
  ]
  ```

### 4.3 `PUT /api/v1/{slug}/communication/event-rules/{eventCode}`
- **Purpose:** Upsert a tenant's channel sync rule for a specific `eventCode`.
- **Request DTO (`UpdateEventChannelRuleRequest`):**
  ```json
  {
    "inAppEnabled": true,
    "emailEnabled": false
  }
  ```
- **Business Rule:** Validates `eventCode` against the system Event Catalog (`400 Bad Request` if unknown). Upserts into `comm_event_channel_rules` keyed by `(organization_id, event_code)`. In-app is the platform baseline, so `inAppEnabled` must be `true` (`400` otherwise); only `emailEnabled` is a real choice. When a school has no rule for an event, the catalog default applies (see the event table below).
- **Response (`200 OK`):** Updated `EventChannelRuleResponse`.

### 4.4 `GET /api/v1/{slug}/communication/templates`
- **Purpose:** Returns effective templates for the school—merging tenant overrides (`organization_id = :orgId`) over platform default templates (`organization_id IS NULL`), with an `isCustomized` boolean flag.
- **Query Params:** Optional `channel` (`IN_APP`, `EMAIL`, `WHATSAPP`, `SMS`).

### 4.5 `PUT /api/v1/{slug}/communication/templates/{templateKey}/{channel}`
- **Purpose:** Create or update a tenant-specific wording override for a template without affecting any other school.
- **Request DTO (`UpsertTemplateRequest`):**
  ```json
  {
    "subjectTemplate": "[{{schoolName}}] New Role Assigned",
    "bodyTemplate": "Hello {{recipientName}}, {{message}} ({{schoolName}})",
    "externalTemplateId": null,
    "isActive": true
  }
  ```
  - *Allowed placeholders:* only `{{schoolName}}`, `{{recipientName}}`, `{{title}}`, `{{message}}`, `{{actionUrl}}`; anything else is rejected with `400` (the message names the offending placeholders). An `EMAIL` template needs a subject. Only `IN_APP` and `EMAIL` templates can be saved for now; `templateKey` must be a catalog event code or `GENERAL_ANNOUNCEMENT`. Setting `isActive` to `false` makes the platform default apply again.
  - *Future Readiness:* `externalTemplateId` is stored now for upcoming WhatsApp Meta template names / India SMS DLT IDs.
- **Response (`200 OK`):** Saved `TemplateResponse` (`409 Conflict` handled safely on concurrent upsert race).

### 4.6 `GET /api/v1/{slug}/communication/delivery-logs`
- **Purpose:** Paginated audit log of external channel dispatches (`EMAIL`, future `WHATSAPP`/`SMS`) so School Admins can verify delivery or see why an email failed/bounced.
- **Query Params:** `channel`, `status` (`QUEUED`, `SENT`, `FAILED`, `SKIPPED`), `sourceType` (`ANNOUNCEMENT`, `SYSTEM_EVENT`), `sourceId`, `page` (`0`), `size` (`20`, max `100`).
- **Response (`200 OK`):**
  ```json
  {
    "content": [
      {
        "id": 4410,
        "sourceType": "ANNOUNCEMENT",
        "sourceId": 301,
        "eventCode": null,
        "recipientUserId": 88,
        "recipientAddress": "priya@dps.edu",
        "channel": "EMAIL",
        "status": "SENT",
        "providerName": "BREVO",
        "providerMessageId": "<msg-20261219-abc@brevo>",
        "errorMessage": null,
        "attemptCount": 1,
        "sentAt": "2026-12-19T10:00:02Z"
      }
    ],
    "page": 0,
    "size": 20,
    "totalElements": 38,
    "totalPages": 2
  }
  ```

---

## 5. Internal Cross-Module Integration API (`NotificationDispatchPort`)

External backend modules (`iam`, and later `student`, `staff`, `academic`, `attendance`, `fees`, `examinations`, `admissions`, `library`) **never** call Communication HTTP endpoints and **never** touch `comm_*` tables. They call **one internal Java interface** (`com.student.management.communication.api.NotificationDispatchPort`):

```java
public interface NotificationDispatchPort {
    void dispatch(NotificationRequest request);
}
```

### Registered System Event Codes (Phase 1 + Parallel Module Roadmap)

| Event Code | Owning Module | Trigger Business Use Case | Default External Sync |
| :--- | :--- | :--- | :--- |
| `IAM_ROLE_ASSIGNED` | `iam` (**Phase 1**) | Role or `school_group` assigned/changed | In-App + Email |
| `IAM_MEMBERSHIP_STATUS_CHANGED` | `iam` (**Phase 1**) | Staff membership approved / suspended / reactivated | In-App + Email |
| `STUDENT_ENROLLED` | `student` *(Parallel)* | New student admitted/enrolled welcome | In-App + Email |
| `STUDENT_STATUS_UPDATED` | `student` *(Parallel)* | Important student profile/lifecycle change | In-App |
| `STAFF_ONBOARDED` | `staff` *(Parallel)* | Staff HR profile & department assigned | In-App + Email |
| `STAFF_LEAVE_DECISION` | `staff` *(Parallel)* | Leave request approved / rejected | In-App + Email |
| `ACADEMIC_TIMETABLE_PUBLISHED` | `academic` *(Parallel)* | Class timetable or teacher allocation published | In-App |
| `ACADEMIC_SCHEDULE_CHANGED` | `academic` *(Parallel)* | Urgent class/schedule change | In-App + Email |
| `ATTENDANCE_ABSENT` | `attendance` *(Parallel)* | Student marked absent alert to Parent | **In-App + Email** *(+ future WhatsApp)* |
| `ATTENDANCE_LOW_WARNING` | `attendance` *(Parallel)* | Monthly attendance below threshold | In-App + Email |
| `FEE_DUE_REMINDER` | `fees` *(Parallel)* | Tuition invoice / overdue reminder to Parent | **In-App + Email** *(+ future WhatsApp)* |
| `FEE_PAYMENT_RECEIPT` | `fees` *(Parallel)* | Fee payment receipt confirmation | In-App + Email |
| `EXAM_SCHEDULE_PUBLISHED` | `examinations` *(Parallel)* | Exam timetable released | In-App |
| `EXAM_RESULTS_PUBLISHED` | `examinations` *(Parallel)* | Term report card / results published | **In-App + Email** |
| `ADMISSION_STATUS_UPDATED` | `admissions` *(Parallel)* | Applicant review status changed | In-App + Email |
| `ADMISSION_APPROVED` | `admissions` *(Parallel)* | Admission confirmed | **In-App + Email** |
| `LIBRARY_BOOK_OVERDUE` | `library` *(Parallel)* | Issued book due/overdue reminder | In-App (+ Email if overdue) |

> **Automatic Entitlement Enforcement inside `dispatch()`:** Even if a future module calls `dispatch()` for an event configured with `emailEnabled = true`, `NotificationDispatchServiceImpl` always creates the Tier-1 In-App notification and **only** dispatches external Email/WhatsApp if the tenant has `COMMUNICATION` enabled AND `comm_tenant_settings.email_sync_enabled == true`.

---

## 6. Frontend Integration & Menu Visibility Map (Next.js 15)

| UI Surface | Route / Placement | Required Entitlement / Permission | APIs Consumed |
| :--- | :--- | :--- | :--- |
| **Global Notification Bell** | Workspace Header (All Tenant Pages) | Active Tenant Membership (Tier 1) | `GET /notifications/unread-count` (smart-poll 50–70s visible tab only), `GET /notifications`, `PATCH /notifications/{id}/read`, `PATCH /notifications/read-all` |
| **Announcements Feed Tab** | `/{slug}/communication` (Default Tab) | `COMMUNICATION` enabled + `communication:read` / `broadcast` / `manage` | `GET /communication/announcements`, `GET /communication/announcements/{id}` |
| **Compose Announcement Drawer/Modal** | Button inside `/{slug}/communication` | `COMMUNICATION` enabled + `communication:broadcast` | `GET /communication/audience-options`, `POST /communication/announcements` |
| **Settings & Event Sync Tab** | `/{slug}/communication?tab=settings` | `COMMUNICATION` enabled + `communication:manage` | `GET/PUT /communication/settings`, `GET/PUT /communication/event-rules`, `GET/PUT /communication/templates` |
| **Delivery Logs Tab** | `/{slug}/communication?tab=logs` | `COMMUNICATION` enabled + `communication:manage` | `GET /communication/delivery-logs` |

---

## 7. HTTP Status Codes & Security Verification Matrix

| Scenario | Expected HTTP Status | Enforcing Layer |
| :--- | :--- | :--- |
| Missing or expired JWT | `401 Unauthorized` | `JwtAuthenticationFilter` |
| School does NOT have `COMMUNICATION` enabled (calling Tier-2 endpoints) | `403 Forbidden` | `ApplicationEntitlementInterceptor` (`@RequiresApplication`) |
| School has `COMMUNICATION`, user only has `communication:read` and calls `POST /announcements` | `403 Forbidden` | `@PreAuthorize("@perm.has('communication:broadcast')")` |
| User attempts to read/mark-read another user's or another tenant's notification/announcement ID | `404 Not Found` | Repository `organization_id` + `recipient_user_id` guard |
| Validation failure (blank title, `size > 100`, empty `audienceTargetIds` for `SCHOOL_GROUPS`) | `400 Bad Request` | Jakarta `@Valid` + `GlobalExceptionHandler` |
| Duplicate `idempotencyKey` or concurrent template/rule conflict | `409 Conflict` | DB Unique Constraint + `DataIntegrityViolationException` handler |
| Announcement accepted & queued for async chunked fan-out | `202 Accepted` | `AnnouncementController` |
