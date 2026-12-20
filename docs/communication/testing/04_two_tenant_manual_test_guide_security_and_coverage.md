# Two-Tenant Manual Test Guide — Part 3: Security, Failures, Coverage & Sign-off

Uses the setup from Part 1 (`02_…`) and the cases of Part 2 (`03_…`).

---

## 1. Cross-Tenant Security Cases (X)

Get tokens by signing in (dev tools → Application → Local Storage → `auth_token`) or via `POST /api/v1/auth/login`. Call the API with `Authorization: Bearer <token>` (curl, Postman or the browser console).

### X-01 Page guard
**Do:** Signed in as Tenant A staff, open `/sunrise-public-school/communication` and `/sunrise-public-school/admin`.
**Expect:** "Strict Tenant Isolation Guard" with a link back to your own school. No Tenant B data is requested or shown.

### X-02 API with the other school's slug
**Do:** With a Tenant A token call `GET /api/v1/sunrise-public-school/notifications/unread-count`, `…/communication/announcements`, `…/communication/delivery-logs`.
**Expect:** Refused (`403` or `404`), never Tenant B data.

### X-03 Foreign announcement id
**Do:** Note an announcement id from Tenant B (e.g. 12). As Tenant A call `GET /api/v1/greenfield-academy/communication/announcements/12`.
**Expect:** `404 Not Found` (same answer as for an id that does not exist — no hint that it exists elsewhere).

### X-04 Foreign / other user's notification id
**Do:** As `teacher1.a` call `PATCH /api/v1/greenfield-academy/notifications/{id}/read` using (a) a notification id that belongs to `teacher2.a`, (b) one from Tenant B.
**Expect:** `404 Not Found` for both; the owner's notification stays unread.

### X-05 Header tampering
**Do:** Tenant A token, but send `X-Tenant-ID` / `X-Tenant-Slug` of Tenant B.
**Expect:** Refused or served only for Tenant A; Tenant B data never returned.

### X-06 No / expired token
**Do:** Call any endpoint without `Authorization`, and with a garbage token.
**Expect:** `401 Unauthorized`. In the UI an expired session returns you to the login screen.

### X-07 Missing permission (API level)
**Do:** `clerk.a` (read only) → `POST /communication/announcements`; `hod.a` (broadcast) → `GET /communication/settings`, `PUT /communication/event-rules/…`, `GET /communication/delivery-logs`; `teacher1.a` → `GET /communication/announcements`.
**Expect:** all `403 Forbidden` with a message naming the missing permission.

### X-08 Application switched off (API level)
**Do:** With `COMMUNICATION` off for Tenant B (P-05), principal B calls `GET /sunrise-public-school/communication/announcements`.
**Expect:** `403 Forbidden`. `GET /sunrise-public-school/notifications` still `200`.

### X-09 Audience cannot cross schools
**Do:** As Principal A call `POST /announcements` with `audienceType: SCHOOL_GROUPS` and `audienceTargetIds` = the id of Tenant B's `Primary Wing`.
**Expect:** No Tenant B user gets anything (target is not in Tenant A; request fails or reaches nobody). Check Tenant B bells and `comm_user_notifications`.

### X-10 Role-based visibility is live
**Do:** Remove `communication:broadcast` from `hod.a`'s role in IAM; `hod.a` reloads.
**Expect:** "New announcement" button disappears; the API now returns `403`.

---

## 2. Failure & Resilience Cases (F)

### F-01 Mail provider down — IAM unaffected
**Do:** Break mail credentials; assign a role (I-10).
**Expect:** IAM action succeeds; bell message appears; email row ends `Failed` after retries; backend log shows `operation=iam_notify` or outbox errors, not a user-facing error.

### F-02 Retries then give up
**Do:** With broken mail, publish an announcement with email on.
**Expect:** Delivery rows `Queued`; retried after ≈1 min and ≈5 min; then `Failed` with error text. In-app delivery is unaffected and detail counters show `emailFailed`. Announcement status can become `PARTIAL_FAILURE`.

### F-03 Backend restart during delivery
**Do:** Publish to a large audience and restart the backend a few seconds later.
**Expect:** On restart the job is picked up again (stale locks recover after about 5 minutes) and finishes; no duplicate bell messages for any user (check the count per user).

### F-04 Duplicate submit
**Do:** Send the same `idempotencyKey` twice through the API.
**Expect:** Second call returns `409 Conflict`; one announcement only.

### F-05 Bad input over the API
**Do:** Title of 2 characters, message of 4, `size=500` on a list, `actionUrl` = `https://evil.test`, unknown event code in `PUT /event-rules/NOPE`, `inAppEnabled=false`.
**Expect:** `400 Bad Request` with a readable message each time; `size` is capped at 100.

### F-06 Network drop in the UI
**Do:** Turn the network off in dev tools and use the Announcements list, compose popup and Settings.
**Expect:** Red message with **Retry** (lists) or the error shown inside the popup; the screen never goes blank; data entered in the popup is kept after a failed publish.

### F-07 Cleanup jobs (optional, DB)
**Do:** Set old dates directly in DB for a read notification / sent delivery log (older than 180 days) and wait for the nightly cleanup (or restart).
**Expect:** Those rows are deleted; unread notifications and `Queued` logs are never deleted; announcements are never deleted.

---

## 3. What Is Implemented (test scope) and What Is Not

### Implemented — covered by the cases above
| Area | Implemented |
| :--- | :--- |
| Platform | Onboard school, per-school application switch (`COMMUNICATION`), operator isolation |
| IAM → bell | Role assigned, group assigned, account approved, account reactivated, new staff welcome |
| IAM → email | Same events except welcome (IAM sends its own invite/credential email); per-school on/off per event |
| Bell | Unread badge, list of the latest 20, mark one / all read, smart polling (50–70 s, visible tab), tenant- and user-private |
| Announcements | Compose, audience (everyone / groups / roles; teachers/students/parents types exist in API but have no data yet), category, priority, optional email, history list with search/filter/paging, detail with delivery counters, double-submit protection |
| Settings | Sender name, reply-to, email switch, per-event email rules, template overrides (in-app and email) with placeholder validation |
| Delivery logs | Email results per recipient, filters, paging, error text |
| Security | Tenant isolation (slug, ids, headers), permission levels read / broadcast / manage, application gate, XSS-safe rendering, no email addresses in server logs |
| Reliability | Outbox with retries (1 min, 5 min, then failed), crash recovery, IAM never blocked by notification failures, 180-day cleanup of read notifications and delivery logs |

### Not implemented / known limits (do not log these as bugs)
1. No notification when staff is **rejected** or **suspended** (they cannot open a workspace; would need a direct IAM email — your decision).
2. WhatsApp and SMS channels, and student/parent audiences, are not active (no student/parent data yet).
3. Picking individual users, or class/section audiences, is not offered in the compose screen.
4. Bell shows the latest 20 only; there is no full inbox page, no per-category filter in the UI (API supports it).
5. Announcements cannot be edited, deleted, scheduled or given attachments; text only.
6. Mail "From" name is the platform's; only reply-to and `{{schoolName}}` use the school's settings.
7. Updates are by polling (up to about a minute late), not live push.
8. Announcements are kept forever; read notifications and delivery logs are deleted after 180 days.
9. Not yet verified: real multi-server run, Flyway upgrade on a populated PostgreSQL, and the new screens in a real browser on real phones — this guide is the first such run, so report any visual problems too.

---

## 4. Sign-off Sheet

Fill one column per tenant run. Result: P = pass, F = fail (note ticket / screenshot), N/A.

| Group | Cases | Tenant A | Tenant B | Notes |
| :--- | :--- | :--- | :--- | :--- |
| Platform | P-01 … P-06 | | | |
| IAM | I-01 … I-10 | | | |
| Bell | B-01 … B-10 | | | |
| Announcements | A-01 … A-11 | | | |
| Settings | S-01 … S-08 | | | |
| Delivery logs | D-01 … D-06 | | | |
| Security | X-01 … X-10 | | | |
| Failures | F-01 … F-07 | | | |

Exit rule: all P/I/B/A/S/D/X cases pass in **both** tenants, F-01 to F-05 pass, and every item in section 3 "Not implemented" is acknowledged. Any failed X case blocks release.

Tester: ____________  Date: ____________  Build / commit: ____________
