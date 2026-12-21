# Communication Module — Test Plan & 5-Point Failure Audit

Backend suite on H2 (in-memory). PostgreSQL-only SQL was additionally checked on in-memory PGlite.

## 1. The 5 testing dimensions

| Dimension | Where it is covered |
| :--- | :--- |
| Unit | `InboxServiceTest`, `NotificationDispatchServiceTest`, `ExternalDeliveryPolicyTest`, `TemplateRendererServiceTest`, `EmailChannelAdapterTest`, `IamAudienceResolverTest`, `IamNotificationTest`, `RequestDiagnosticsTest` |
| Integration / database | `CommunicationRepositoryTest`, `AudienceDirectoryTest`, `OutboxEngineTest`, `OutboxMaintenanceTest`, `InboxTransactionTest`, `CommunicationTemplateSyncTest` |
| Security / filters | `InboxControllerTest`, `AnnouncementControllerTest`, `CommunicationSettingsControllerTest` (401, 403, permission and entitlement gates) |
| Multi-school isolation | `CommunicationModuleIntegrationTest` (another school's IDs, headers, audience IDs, settings) |
| Persona / business flow | `CommunicationModuleIntegrationTest`, `IamNotificationFlowTest` (principal broadcast, staff bell, suspended school and staff, mail outage and recovery) |

## 2. Failure audit

### 2.1 Concurrency and races
| Risk | Result |
| :--- | :--- |
| Two tabs publish the same announcement | **Found in this audit and fixed:** when both requests ran at the same moment, the second could save its own announcement and then reuse the first one's delivery job, leaving an announcement stuck on PROCESSING forever. The second request is now rolled back with 409. One announcement and one job remain. Tested (timing dependent; it failed once before the fix). |
| Two backend instances claim jobs | Row locks with skip-locked; no job claimed twice. Tested. |
| Two reads of one notification at once | One read time kept; bulk and single reads stay consistent. Tested. |
| Long broadcast looks like a crash | **Found in this audit and fixed:** every chunk checkpoint now refreshes the job lock time. Tested. |

### 2.2 Network failures and retries
| Risk | Result |
| :--- | :--- |
| Client retries after a dropped response | Same key returns the first announcement; repeated "mark read" returns the first read time. Tested. |
| Mail provider down | In-app delivery completes; email rows show FAILED with a stable code; retries after 1 and 5 minutes; then dead letter. Only failed people are retried. Tested. |
| Provider not configured | Rows are SKIPPED, never reported as sent. Tested. |

### 2.3 Partial writes
| Risk | Result |
| :--- | :--- |
| IAM change rolls back | No job exists, nobody is notified. Tested. |
| Notification step fails | The IAM change still commits; error logged once. Tested. |
| Crash in the middle of a broadcast | Resumes after the last saved chunk; no duplicate bell or email rows. Tested. |
| Rollback after "mark read" | No success log, no change. Tested. |

### 2.4 Cross-school attacks
| Attack | Result |
| :--- | :--- |
| Read another school's announcement, logs, settings by ID or by changing the URL slug | 404. Tested. |
| Fake `X-Tenant-ID` / `X-Tenant-Slug` header | The school comes from the signed token; nothing from the other school is returned or changed. Tested. |
| Target another school's user or group ID in an announcement | Reaches nobody there. Tested. |
| One school's settings, rules or wording | No effect on another school. Tested. |

### 2.5 Capacity
| Risk | Result |
| :--- | :--- |
| Database connection held during email sending | No: read, send, then write in separate short transactions. By design and visible in the handler. |
| One huge school starves the others | Each batch takes at most 20 jobs per school out of 50. Tested. |
| Bell polling load | One indexed count query per call; measured as 1 statement. |
| Email flood to the provider | At most 10 sends at once. Tested with 80 parallel sends. |
| Login OTP delayed by a broadcast | Communication runs on its own thread pool. By design. |

## 3. Gaps closed after the first audit
| Gap | What was done |
| :--- | :--- |
| Reply-to address saved but not used | A school's reply-to is now sent with its emails (Brevo and SMTP); blank means the platform no-reply. Checked on the real Brevo request body. |
| No cleanup of delivery logs | Nightly sweep deletes finished delivery logs older than 180 days (queued ones are never deleted). Retention index added (`V5`). |
| New staff got nothing | New staff get an in-app welcome (no extra email, because IAM already sends the invitation). Role and group assignment at creation already notified them. |

## 4. Open items (not hidden)
1. **Not tested on a real PostgreSQL server, a live Brevo/SMTP send, or several backend instances at once.** No PostgreSQL server, Docker or mail credentials exist on this machine. The PostgreSQL-only SQL and `V3`, `V4`, `V5` were run on in-memory PGlite. Before going live: start the app once on a real PostgreSQL (Flyway runs `V3` to `V5`), and send one test announcement with email on.
2. **Retention is a decision for you.** Delivery logs (they contain email addresses) are kept 180 days and read notifications 180 days; both are one-line settings in `OutboxPolicy`. Announcements are the school's circular history and are kept forever.
3. Delivery logs show recipient email addresses; only `communication:manage` can see them.
4. A staff member added to or removed from a group while a broadcast is running may or may not be included.
5. **A rejected staff member cannot be notified through the bell**: they cannot open the workspace, and audiences only include active members. If a rejection message is wanted, it has to be a direct email sent by IAM (needs your decision).
