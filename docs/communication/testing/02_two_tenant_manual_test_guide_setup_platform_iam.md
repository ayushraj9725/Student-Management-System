# Two-Tenant Manual Test Guide — Part 1: Setup, Platform & IAM

Manual end-to-end test of Communication + Notification together with Platform and IAM, on a local dev machine, using **two schools (tenants)** side by side.

| Part | File | Covers |
| :--- | :--- | :--- |
| 1 | this file | Environment, test data, Platform cases (P), IAM cases (I) |
| 2 | `03_two_tenant_manual_test_guide_communication.md` | Bell (B), Announcements (A), Settings (S), Delivery logs (D) |
| 3 | `04_two_tenant_manual_test_guide_security_and_coverage.md` | Cross-tenant security (X), failure cases (F), what is implemented / not implemented, sign-off sheet |

How to read a case: **Do** = what you click or call, **Expect** = what you must see. Mark each case Pass / Fail in the sign-off sheet (Part 3). A case passes only if every Expect line is true.

---

## 1. Environment

| Item | Value |
| :--- | :--- |
| Backend | `backend`, profile `dev`, port `8085` (`PORT` env can override). Flyway must apply V1 → V5 on start. |
| Frontend | `frontend`, `npm run dev`, `http://localhost:3000` (API is auto-pointed to `http://localhost:8085/api/v1` on localhost) |
| Database | PostgreSQL (dev profile). Do **not** use the `h2` profile for this test: the outbox worker is switched off there. |
| Email | Set `MAIL_PROVIDER` (`smtp` or `brevo`) with credentials in `backend/.env`. Without it, email cases show `FAILED` in delivery logs, which is itself a valid test (F-02). |
| Browsers | Use **two different browser profiles** (or one normal + one private window) so Tenant A and Tenant B sessions never share `localStorage`. |
| Mailboxes | Use real inboxes you can read for the staff e-mail addresses below. |

Seeded platform login: `superadmin` / `SuperAdmin@2026` (platform console `/platform`). Seeded school `delhi-public-school` with user `admin` / `admin123` can be used as Tenant A if you prefer not to onboard it again.

### Useful checks while testing
- Backend log lines: `operation=iam_notify`, `operation=outbox_*` (failures show `outcome=failed`).
- DB (read-only, replace ids): `select id,status,attempts,last_error from comm_outbox_jobs order by id desc limit 20;`, `select * from comm_user_notifications order by id desc limit 20;`, `select channel,status,recipient_address,error_message from comm_delivery_logs order by id desc limit 20;`

---

## 2. Test Data

Two schools, deliberately different so isolation mistakes are visible.

| | Tenant A | Tenant B |
| :--- | :--- | :--- |
| Name / slug | Greenfield Academy / `greenfield-academy` | Sunrise Public School / `sunrise-public-school` |
| Applications | `COMMUNICATION` **on** (+ any others) | Phase 1: `COMMUNICATION` **on**. Phase 2 (case P-05): switched **off** |
| Principal | `principal.a@<your-domain>` | `principal.b@<your-domain>` |
| Teacher 1 | `teacher1.a` (Science group) | `teacher1.b` |
| Teacher 2 | `teacher2.a` (no group) | `teacher2.b` |
| Clerk (read only) | `clerk.a` — role with only `communication:read` | — |
| Broadcaster | `hod.a` — role with only `communication:broadcast` | — |
| Groups | `Science Department`, `Exam Board` | `Primary Wing` |

Roles to create in IAM for the permission cases (Tenant A): `COMM_READER` = `communication:read`; `COMM_BROADCASTER` = `communication:broadcast` (+ `communication:read`); `COMM_MANAGER` = `communication:manage`. Plain `TEACHER` has **no** communication permission.

> Rule for every case: after acting in Tenant A, open Tenant B (other browser) and confirm nothing leaked, and vice versa.

---

## 3. Platform Cases (Platform console, `/platform`, login `superadmin`)

### P-01 Onboard Tenant A
**Do:** Platform console → create school: name `Greenfield Academy`, slug `greenfield-academy`, plan, contact email, head name + head email (`principal.a@…`), applications include `COMMUNICATION`.
**Expect:** School appears as ACTIVE. Invitation email with 6-digit code and setup link reaches `principal.a@…`. Applications list shows `COMMUNICATION`.

### P-02 Onboard Tenant B
**Do:** Same as P-01 for `sunrise-public-school` / `principal.b@…`.
**Expect:** Second school appears; slugs are unique (re-creating the same slug is rejected with a clear message).

### P-03 Principal activation (both tenants)
**Do:** Open each setup link in its own browser profile → enter the code manually → set a password → land on `/{slug}/admin`.
**Expect:** Principal A lands on `/greenfield-academy/admin`, Principal B on `/sunrise-public-school/admin`. Code is never pre-filled.

### P-04 Platform operator cannot enter a school workspace
**Do:** Logged in as `superadmin`, open `http://localhost:3000/greenfield-academy/communication` and `/greenfield-academy/admin`.
**Expect:** "Platform Operator Isolation" card with a link to the Platform Console. No school data shown.

### P-05 Feature flag: switch Communication off for Tenant B
**Do:** Platform console → Tenant B → disable `COMMUNICATION` (keep others).
**Expect (reload Tenant B as principal):**
1. Communication group disappears from the sidebar.
2. Opening `/sunrise-public-school/communication` shows "Communication is not enabled".
3. Bell still works (see B-09) — in-app notifications are baseline and do not need the flag.
4. Tenant A is unchanged.
Switch it back on afterwards for the remaining cases unless a case says otherwise.

### P-06 Feature flag: enable again
**Do:** Re-enable `COMMUNICATION` for Tenant B, reload.
**Expect:** Communication menu and page return for users who hold communication permissions.

---

## 4. IAM Cases (as Principal of each tenant, `/{slug}/admin`)

Each IAM action below should also create a bell notification for the affected staff member. Confirm that in the staff member's own session (use a third browser window or sign out/in).

### I-01 Create staff — instant mode (Tenant A)
**Do:** Users & Staff → add `teacher1.a`, mode `INSTANT`, set a password.
**Expect:** User listed ACTIVE. `teacher1.a` can sign in. Bell for `teacher1.a` shows a **"Welcome"** message ("Your account in Greenfield Academy is ready."). No email from Communication for the welcome (any invitation email comes from IAM itself).

### I-02 Create staff — e-mail invite mode (Tenant A)
**Do:** Add `teacher2.a`, mode `EMAIL_INVITE`.
**Expect:** Invite email with 6-digit setup code arrives. After setup, `teacher2.a` signs in and sees the Welcome bell message.

### I-03 Create staff in Tenant B
**Do:** Add `teacher1.b`, `teacher2.b` (instant).
**Expect:** Listed only in Tenant B. Not visible in Tenant A's user list.

### I-04 Role assigned → notification + email
**Do (Tenant A):** Assign role `TEACHER` (or any role) to `teacher1.a`.
**Expect:** `teacher1.a` bell shows **"New role assigned"** — "You have been given the role '…'." (category IAM). Within about one minute an email with the same wording arrives (event `IAM_ROLE_ASSIGNED`, email on by default). Delivery log row `SYSTEM_EVENT / EMAIL / SENT` appears for the Manager (case D-02).

### I-05 Group assigned → notification
**Do (Tenant A):** Add `teacher1.a` to group `Science Department`.
**Expect:** Bell: **"Added to a group"** — "You have been added to the group 'Science Department'."

### I-06 Pending staff approval
**Do (Tenant A):** Have a staff account in PENDING state (self-registration or invite not yet approved) → Principal approves, optionally assigning role and group.
**Expect:** Staff bell: **"Account approved"**; email arrives; if role/group were chosen in the same step, the role/group notifications arrive too.

### I-07 Reject staff
**Do:** Reject a pending staff member.
**Expect:** Staff status REJECTED, cannot open the workspace. **No** bell or email is sent (not implemented by design: a rejected user has no workspace).

### I-08 Suspend then reactivate
**Do:** Suspend `teacher2.a`, then reactivate.
**Expect:** While suspended the user cannot use the workspace or bell (API returns access error). On reactivation: bell **"Account reactivated"** + email. Suspend itself sends no notification.

### I-09 Custom communication roles (Tenant A)
**Do:** Create roles `COMM_READER`, `COMM_BROADCASTER`, `COMM_MANAGER` with the permissions from section 2 and assign: `clerk.a` → reader, `hod.a` → broadcaster, a manager user (or the principal) → manager. Each user signs in again (or reloads) so permissions refresh.
**Expect:** Sidebar for each user matches Part 2 case A-07 / S-01. Role-assignment notifications arrive for each user.

### I-10 IAM notification never blocks IAM
**Do:** Stop the mail provider (wrong `MAIL_USERNAME`) and assign a role.
**Expect:** Role assignment succeeds in the UI regardless. Only the email shows `FAILED` in delivery logs after retries. (Also F-01.)
