# Two-Tenant Manual Test Guide — Part 2: Communication Cases

Uses the tenants, users and roles defined in Part 1 (`02_…setup_platform_iam.md`). Tenant A = `greenfield-academy`, Tenant B = `sunrise-public-school`.

---

## 1. Notification Bell (B) — every logged-in school user, any device

The bell needs only an active membership in the school. It does **not** need the Communication application or any communication permission.

### B-01 Empty state
**Do:** Sign in as a brand-new user with no notifications and click the bell.
**Expect:** No badge. Dropdown says "You're all caught up."

### B-02 Badge and list
**Do:** Trigger two IAM events for `teacher1.a` (I-04, I-05), then sign in as that user.
**Expect:** Badge shows `2` (it shows `99+` above 99). Dropdown lists newest first with title, message, relative time ("Just now", "5m ago"). Unread rows have a blue dot and a tinted background.

### B-03 Mark one as read
**Do:** Click one notification.
**Expect:** Dot disappears at once, badge drops to `1`. Reload the page: badge still `1`. If the notification has an internal `actionUrl` (starts with `/`) you are taken there.

### B-04 Mark all as read
**Do:** Click "Mark all read".
**Expect:** All rows become read, badge disappears. The button is greyed out when nothing is unread. Reload: still zero.

### B-05 Smart polling
**Do:** Keep the page open and visible. From another browser send an announcement to this user (A-01).
**Expect:** Badge increases by itself within about 50–70 seconds, without reload. Network tab shows `GET …/notifications/unread-count` roughly once a minute.
**Do:** Switch to another browser tab for 3 minutes, send another message, switch back.
**Expect:** No polling while hidden; the badge refreshes immediately when the tab becomes visible again.

### B-06 Per-user privacy
**Do:** Send an announcement to one individual role only (A-03). Check the bell of a user outside that role.
**Expect:** That user gets nothing. Two users in the same tenant never see each other's notifications.

### B-07 Tenant isolation of the bell
**Do:** Compare Tenant A and Tenant B users after A-01 and A-02.
**Expect:** Tenant B bell stays empty; counts never mix between schools.

### B-08 Error handling
**Do:** Stop the backend, open the bell.
**Expect:** Dropdown shows the error text (no crash). Badge keeps its last value. Start the backend: next poll recovers.

### B-09 Bell works without the Communication application
**Do:** With `COMMUNICATION` off for Tenant B (P-05), assign a role to `teacher1.b` (IAM event).
**Expect:** Bell shows the in-app message; no email is sent (email needs `COMMUNICATION` on); the Communication menu stays hidden.

### B-10 Mobile / small screen
**Do:** Browser device mode (375 px wide).
**Expect:** Dropdown fits the screen width, scrolls inside, nothing is cut off; hamburger opens the sidebar.

---

## 2. Announcements (A) — `/{slug}/communication`

### A-01 Compose to everyone (Principal A)
**Do:** Communication → Announcements → **New announcement**. Title `Staff meeting`, message `Meeting at 3 PM in the hall.`, category General, priority Normal, send to "Everyone in the school", email **off** → Publish.
**Expect:** Toast "Announcement accepted. Delivery is in progress." The popup closes and the list shows the item. Open it: status goes PROCESSING → COMPLETED; recipients = number of **active** members of Tenant A; in-app delivered equals recipients; no email counters (email not selected). Every Tenant A user, including the Principal, gets a bell message. Tenant B gets nothing.

### A-02 Compose with email
**Do:** Same as A-01 but switch "Also send by email" on.
**Expect:** Detail shows email queued → sent. Real emails arrive at each Tenant A user's mailbox (sender = school display name; reply-to if set, see S-02). Delivery logs show one `EMAIL` row per recipient (D-01).

### A-03 Target a group / role
**Do:** Send to "Departments / groups" → select `Science Department` only. Then send to "Specific roles" → select `TEACHER`.
**Expect:** Recipients equal the active members of that group / role only. Users outside it get nothing (B-06). The group/role buttons show member counts and toggle highlighted when selected.

### A-04 Audience choices shown
**Do:** Open the compose popup in a school with no groups or no roles.
**Expect:** Group / role choices that have nothing to select are not offered. Types the UI cannot target yet (individual users, class/section) are not offered.

### A-05 Validation messages
**Do:** Click Publish with empty fields; title `ab`; message `abc`; group type with nothing selected.
**Expect:** Inline messages: "Title must be at least 3 characters.", "Message must be at least 5 characters.", "Select at least one recipient group." Nothing is sent. Counter under the message shows `n/5000`.

### A-06 Double-click protection
**Do:** Double-click Publish quickly.
**Expect:** Only one announcement is created (button shows "Publishing…" and is disabled; a repeat with the same key would return 409 "duplicate"). The list has exactly one new row.

### A-07 Permissions on the page (Tenant A users)
| User | Sidebar items | Can open `/communication` | "New announcement" button | Settings / Logs tabs |
| :--- | :--- | :--- | :--- | :--- |
| `teacher1.a` (no comm permission) | none | page says "Communication access required" | — | — |
| `clerk.a` (read) | Announcements | yes | hidden | hidden |
| `hod.a` (broadcast) | Announcements | yes | shown | hidden |
| Manager / Principal (manage) | Announcements, Settings & Events, Delivery Logs | yes | shown | shown |
**Expect:** exactly the table. Typing `?tab=settings` as `hod.a` falls back to Announcements.

### A-08 Read-only user cannot publish
**Do:** As `clerk.a` call `POST /api/v1/greenfield-academy/communication/announcements` (e.g. with the browser dev tools or curl and their token).
**Expect:** `403 Forbidden`.

### A-09 List filters and pages
**Do:** Create 20+ announcements (or reuse). Search by title text, filter by category and priority, use Next / Previous.
**Expect:** Filters apply after a short pause (~0.3 s) and reset to page 1; 15 per page; "Page x of y" correct; empty result shows the empty state. Another school's announcements never appear.

### A-10 Details popup
**Do:** Click an announcement.
**Expect:** Title, status badge, priority, category, full message (line breaks kept), audience, channels, published time, recipient and delivery counters. For a PROCESSING item the note "Delivery is still in progress…" shows.

### A-11 Large audience
**Do:** (Optional) bulk-create ~500 users in a school, publish to everyone.
**Expect:** Request returns immediately (accepted); status turns COMPLETED after the worker finishes; recipients equals active users.

---

## 3. Settings & Events (S) — needs `communication:manage`

### S-01 Visibility
**Do:** Compare Principal (manage) vs `hod.a`.
**Expect:** Only the manager sees "Settings & Events" and "Delivery Logs" in the sidebar and tabs. Direct API calls by `hod.a` to `/communication/settings` return `403`.

### S-02 School identity and reply-to
**Do:** Set sender name `Greenfield Notices`, reply-to `office@greenfield.test`, email on → Save. Then publish an announcement with email on.
**Expect:** Toast "Communication settings saved." In the received email, `{{schoolName}}` (used in the template subject/body) renders as `Greenfield Notices`; replying goes to `office@greenfield.test`. The mail "From" name is the platform's (`MAIL_FROM_NAME`), not the school's — note what you see, this is a known limit (Part 3, section 2). Clearing reply-to and saving makes replies go to the platform no-reply address. Invalid reply-to shows "Enter a valid email address." and Save is disabled; empty sender name is rejected.

### S-03 Email switch off
**Do:** Switch "Email delivery" off → Save → publish with "Also send by email".
**Expect:** The request is rejected with a clear message (no email sent). In-app delivery still works with email off. IAM email events (I-04) send in-app only.

### S-04 Event rules
**Do:** In "Event notifications" turn Email **off** for "Iam role assigned", then assign a role (I-04).
**Expect:** Toast "Email for “…” turned off." Bell message still arrives; **no** email. Turn it back on: email returns. The "In-app" badge is fixed (cannot be switched off). Settings of Tenant A do not change Tenant B.

### S-05 Template override
**Do:** Edit the `IAM_ROLE_ASSIGNED` EMAIL template: subject `[{{schoolName}}] Role update`, body `Hi {{recipientName}}, {{message}}`. Save, then assign a role.
**Expect:** Toast "Template saved." Row shows "Customized". New email uses the new wording. Tenant B's template is unchanged (still default).

### S-06 Template validation
**Do:** Use `{{unknown}}` in the body; clear the subject on an EMAIL template; clear the body.
**Expect:** Unknown placeholder is rejected with a message naming it; Save is disabled for empty body/subject. Allowed placeholders shown under the field: `{{schoolName}} {{recipientName}} {{title}} {{message}} {{actionUrl}}`.

### S-07 Turn custom wording off
**Do:** Edit a customized template → switch "Use this wording" off → Save.
**Expect:** Next messages use the platform default wording again.

### S-08 HTML / script in text
**Do:** Publish an announcement whose title/message contain `<script>alert(1)</script> <b>x</b>`.
**Expect:** Shown as plain text in UI, bell and email; nothing executes.

---

## 4. Delivery Logs (D) — needs `communication:manage`

### D-01 Announcement emails
**Do:** After A-02 open Delivery Logs.
**Expect:** One row per email recipient: recipient address, source `Announcement #id`, channel Email, status Sent (or Queued → Sent), attempts, sent time, provider name.

### D-02 System-event emails
**Do:** After I-04 open the logs.
**Expect:** A row with source shown as `Iam role assigned`, status Sent.

### D-03 Filters and paging
**Do:** Filter by status (Queued / Sent / Failed / Skipped) and source; page through.
**Expect:** Results match; page resets to 1 on filter change; 20 per page.

### D-04 Failure details
**Do:** Break the mail credentials and send an email announcement (F-02).
**Expect:** Rows show Queued, then after retries (≈1 min, then ≈5 min) `Failed` with a short error text in red under Details.

### D-05 Tenant separation
**Do:** Compare A's and B's logs.
**Expect:** Each school sees only its own rows and recipients.

### D-06 Small screen
**Do:** 375 px wide.
**Expect:** Table scrolls sideways inside its card; filters stack.
