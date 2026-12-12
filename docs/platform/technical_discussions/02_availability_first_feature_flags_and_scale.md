# Availability-First Feature Flags & DB Protection at 1 Lakh+ DAU

**Reference:** [Unleash — 11 Feature Flag Best Practices](https://docs.getunleash.io/guides/feature-flag-best-practices) (especially **#3 Prioritize availability over consistency** & **#8 Scale horizontally by decoupling reads and writes**).  
**Status:** Architecture & Pre-Execution Design Document (Ready for Review).

---

## 1. Why Our Current DB-Direct Approach Breaks at 1 Lakh+ (100k+) DAU

Right now, when a user logs in or hits any `@RequiresApplication` endpoint:
1. `ApplicationEntitlementInterceptor` calls `entitlementService.getAuthorizedApplicationCodes(userId, orgId)`.
2. That calls `getUserEntitlements(userId, orgId)` in `ApplicationEntitlementServiceImpl`, which runs **6–8 synchronous DB queries** (`users`, `organizations`, `memberships`, `rbacService.getMemberPermissionSummary` → `member_role_mapping`, `membership_group_mapping`, `group_role_mapping`, `roles`, `role_permissions`, `permissions`) **on every single protected API request**.
3. **Failure Modes at 1 Lakh+ DAU:**
   - **Connection Pool Exhaustion:** At 500–2,000 req/sec peak, 6–8 queries/req = **3,000–16,000 queries/sec** just for flag checks, starving actual business queries.
   - **Cascading Outage on DB Blips:** A brief PostgreSQL lock, failover, or network blip causes `DataAccessException` → `500 Internal Server Error` across every school.
   - **Thundering Herd / Cache Stampede:** If 500 teachers from one school log in at 8:00 AM simultaneously and a naive cache expires, all 500 threads hit PostgreSQL at the exact same millisecond.

---

## 2. Deep Audit Against All 11 Unleash Best Practices

| # | Unleash Best Practice | Current State in My School Care | Gap & Exact Solution to Protect DB |
|---|---|---|---|
| **1** | **Enable runtime control** | `PlatformAdminController` (`PUT /organizations/{id}/applications`) + `SchoolDetailView.jsx` toggle flags live. | **Keep as-is.** Zero redeploy needed to toggle school modules. |
| **2** | **Make flags short-lived** | `enabledApplications` are permanent tenant **entitlements** (plan/subscription), not temporary rollout flags. | **Rule:** Separate permanent **Entitlements** (`ApplicationModule`) from temporary **Release Toggles** (which must be deleted after rollout). |
| **3** | **Prioritize availability over consistency** *(Critical)* | Every read hits PostgreSQL synchronously; DB error crashes the request. | **Fix:** Add **L1 In-Memory Cache** (`orgId -> Set<String> enabledApplications`, 60s soft TTL) + **Stale-While-Error Fallback**: if DB refresh fails/times out, serve the **last known cached flags** instead of throwing `500`. |
| **4** | **Ensure unique flag names** | `ApplicationModule.java` defines canonical codes (`EXAMINATIONS`, `FEES_FINANCE`, etc.), **but** `checkModuleEntitlement` (lines 221–224) checks `"EXAMINATION"` / `"FINANCE"`. | **Fix:** Align `checkModuleEntitlement` to exact `ApplicationModule` codes (`"EXAMINATIONS"`, `"FEES_FINANCE"`). |
| **5** | **Choose open by default** | Cold-start DB failure locks out login/home. | **Fix:** If DB is unreachable on cold-start before cache warm-up, fall back safely to baseline (`STUDENT_MANAGEMENT`, `IAM_GOVERNANCE`, `ATTENDANCE`) for read/UI discovery while `@perm.has(...)` still guards all mutations. |
| **6** | **Protect PII by evaluating server-side** | Evaluated server-side in `ApplicationEntitlementServiceImpl` + `PublicOrganizationResponse` strips `contactEmail`/`activationOtp`. | **Keep as-is.** Never trust client-side flags for API security. |
| **7** | **Evaluate flags close to the entry point** | Evaluated once at login (`AuthServiceImpl`) and at API gateway (`ApplicationEntitlementInterceptor`). | **Keep as-is.** Never scatter flag DB queries inside service loops. |
| **8** | **Scale horizontally by decoupling reads & writes** *(Critical)* | Reads and writes both hit the same PostgreSQL `organizations` / `organization_enabled_applications` tables. | **Fix:** Decouple **Writes** (`PlatformServiceImpl.updateOrganizationApplications` → DB + cache eviction) from **Reads** (100% served from local RAM = **0 DB queries/req**). Add **single-flight locking** per `orgId` to prevent cache stampedes. Multi-pod sync via Redis Pub/Sub or 60s background refresh later. |
| **9** | **Limit feature flag payload size** | `enabledApplications` is a small `Set<String>` (~150 bytes/org). | **Keep lightweight:** Store only `Set<String>` codes in RAM (`10,000 schools ≈ 1.5 MB` RAM). |
| **10** | **Implement strict access controls (RBAC)** | `PUT /platform/organizations/{id}/applications` guarded by `@PreAuthorize("hasAnyRole('PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST')")`. | **Keep as-is.** Tier-1 control plane strictly protected and audited (`updatedBy`). |
| **11** | **Establish lifecycle & cleanup workflow** | `ApplicationModule.java` + `docs/<module>/` track modules. | **Rule:** Deprecate/remove unused flags in `ApplicationModule` + `docs/<module>/` when retiring features. |

---

## 3. Target Availability-First Flow (Zero DB Queries on Hot Path)

```mermaid
flowchart TD
    A["API Request -> ApplicationEntitlementInterceptor"] --> B["Read L1 RAM Cache (orgId -> enabledApplications)"]
    B -->|"Fresh Hit (< 60s)"| C["0 DB Queries -> Check Module & Cached @perm"]
    B -->|"Soft-Expired (> 60s)"| D{"Try Single-Flight DB Refresh"}
    D -->|"DB Healthy"| E["Update L1 RAM Cache + Return Fresh Flags"]
    D -->|"DB Timeout / Error"| F["Stale-While-Error: Serve Last Known Cached Flags (100% Available)"]
    B -->|"Cold Miss + DB Down"| G["Safe Baseline Fallback (STUDENT_MANAGEMENT, IAM_GOVERNANCE, ATTENDANCE)"]
    C --> H{"Authorized?"}
    E --> H
    F --> H
    G --> H
    H -->|"Yes"| I["Proceed to Controller"]
    H -->|"No"| J["403 Forbidden"]
```

---

## 4. Exact Pre-Execution Implementation Plan (When Approved)
1. **`ApplicationEntitlementServiceImpl.java`:**
   - Add `ConcurrentHashMap<Long, CachedOrgFlags>` (60s soft TTL, **no hard eviction on error** so stale-while-error works).
   - Add per-`orgId` single-flight refresh lock so concurrent requests don't stampede PostgreSQL.
   - Reuse `RbacAuthorizationService` / cached permissions instead of re-querying `users` + `memberships` + `rbacService` on every interceptor check.
   - Fix `"EXAMINATION"` → `"EXAMINATIONS"` and `"FINANCE"` → `"FEES_FINANCE"` in `checkModuleEntitlement`.
   - Expose `evictOrgFlagsCache(Long orgId)`.
2. **`PlatformServiceImpl.java`:**
   - Call `evictOrgFlagsCache(id)` inside `updateOrganizationApplications` so admin toggles take effect immediately.
3. **Tests (`ApplicationEntitlementServiceTest.java`):**
   - Verify cache hit (`0` repeated DB calls), immediate eviction on update, and **stale-while-error fallback** when `organizationRepository` throws `DataAccessException`!

---

## 5. Real-World Failure Example: 8:00 AM School Roll-Call Rush

Suppose **500 schools** are live (1 Lakh+ DAU). At **8:00 AM**, **2,000 teachers** open the Attendance module and mark roll call (`POST /api/v1/attendance/mark`) within the same 10 seconds.

### What Happens Today (Without L1 RAM Cache — 6 to 8 DB Queries Per Request)
For **each single API call**, `ApplicationEntitlementInterceptor` → `getAuthorizedApplicationCodes()` → `getUserEntitlements()` hits PostgreSQL synchronously:
1. `SELECT * FROM users WHERE id = ?`
2. `SELECT * FROM organizations WHERE id = ?` (+ `organization_enabled_applications` join)
3. `SELECT * FROM memberships WHERE user_id = ? AND organization_id = ?`
4. `SELECT * FROM member_role_mapping WHERE membership_id = ?`
5. `SELECT * FROM membership_group_mapping WHERE membership_id = ?`
6. `SELECT * FROM group_role_mapping WHERE group_id IN (...)`
7. `SELECT * FROM roles WHERE id IN (...)`
8. `SELECT * FROM role_permissions WHERE role_id IN (...)` + `SELECT * FROM permissions WHERE id IN (...)`

**Result at 2,000 concurrent requests:**
- `2,000 requests × 8 queries = 16,000 DB queries` hit PostgreSQL **before a single attendance row is even saved**.
- HikariCP's default connection pool (`10–30` connections) fills up instantly.
- New requests wait in queue → hit `30s` connection timeout → **every school gets `500 Internal Server Error`**, even though PostgreSQL only needed to write a tiny attendance row.

```mermaid
sequenceDiagram
    participant T as 2,000 Teachers (8:00 AM)
    participant I as ApplicationEntitlementInterceptor
    participant DB as PostgreSQL (Hikari Pool = 20)

    Note over T,DB: BEFORE: Every Request Hits DB Synchronously
    T->>I: POST /attendance/mark
    I->>DB: Query 1..8 (users, orgs, memberships, roles, perms)
    Note over DB: 16,000 queries flood 20 connections!
    DB-->>I: Connection Timeout (30s) / Pool Exhausted
    I-->>T: 500 Internal Server Error (System Down)
```

---

## 6. How Our L1 RAM Cache Solves It (What Lives in RAM & How It Reads)

Instead of asking PostgreSQL on every request, each backend instance keeps **two tiny, immutable snapshots in local JVM RAM (`ConcurrentHashMap`)**:

1. **Tenant Feature Flag Snapshot (`orgFlagsCache`):**
   - **Key:** `orgId` (`Long`, e.g., `8L`)
   - **Value in RAM (~150 bytes per school):**
     - `enabledApplications`: `Set<String>` (e.g., `["STUDENT_MANAGEMENT", "ATTENDANCE", "FEES_FINANCE"]`)
     - `fetchedAtMs`: `long` (timestamp of last DB sync)
   - **Memory Cost:** Even for **10,000 schools**, `10,000 × 150 bytes ≈ 1.5 MB` of RAM.
2. **User Effective Permission Snapshot (`RbacAuthorizationService`):**
   - **Key:** `"userId:orgId"` (e.g., `"412:8"`)
   - **Value in RAM (~200 bytes per active user):**
     - `permissions`: `Set<String>` (e.g., `["attendance:mark", "student:read"]`)
     - `expiresAtMs`: `long` (30s TTL)

### Step-by-Step Read Path (0 DB Queries on Hot Path)
1. **Request arrives** (`POST /api/v1/attendance/mark`).
2. `ApplicationEntitlementInterceptor` reads `orgId` & `userId` from `TenantContextHolder` (already verified from JWT).
3. **Read 1 (RAM):** `orgFlagsCache.get(orgId)` → finds `enabledApplications` in **< 0.01 ms** (**0 DB queries**). Checks `"ATTENDANCE"` is enabled.
4. **Read 2 (RAM):** `@PreAuthorize("@perm.has('attendance:mark')")` → reads `"412:8"` from RAM in **< 0.01 ms** (**0 DB queries**).
5. **Controller executes** the actual `attendance` business logic directly—PostgreSQL only receives the 1 real `INSERT`!
6. **When `60s` TTL expires:** Only **1 thread** (via single-flight lock per `orgId`) refreshes from PostgreSQL while other threads keep reading RAM. If PostgreSQL throws an error during refresh, **Stale-While-Error** keeps serving the last known `enabledApplications` so users see **zero downtime**.

```mermaid
sequenceDiagram
    participant T as 2,000 Teachers (8:00 AM)
    participant I as Interceptor + @perm
    participant RAM as L1 Local RAM Cache
    participant DB as PostgreSQL

    Note over T,DB: AFTER: Reads Decoupled to Local RAM
    T->>I: POST /attendance/mark
    I->>RAM: Read orgFlagsCache[orgId] + permCache[userId:orgId]
    RAM-->>I: Instant Hit (< 0.01ms, 0 DB queries)
    I->>DB: Only 1 Business Query (INSERT attendance)
    DB-->>T: 201 Created (Fast & Always Available)
```

---

## 7. Caching Options, Trade-Offs & Recommended Strategy

### Option Comparison

| Option | Read Latency | DB Load | Multi-Pod Consistency | Failure Behavior (SPOF?) | Best Fit |
|---|---|---|---|---|---|
| **A. L1 Local RAM (`ConcurrentHashMap` / Caffeine)** | `< 0.01 ms` (0 network hops) | **0** on hit; 1 query per 60s per active org | Eventual (up to 60s across pods) | **No SPOF** — Stale-While-Error keeps serving if DB blips | **Now (Single/Small Cluster)** |
| **B. Redis-Only (L2 Only)** | `1–3 ms` (network hop) | **0** on hit | Immediate | **SPOF** — Redis outage blocks or falls back to DB | Not recommended alone |
| **C. L1 Local RAM + L2 Redis Pub/Sub** | `< 0.01 ms` (reads stay in L1) | **0** on hit | Near-instant (`< 10ms` invalidation) | **No SPOF** — Redis down = falls back to 60s L1 TTL | **Multi-Pod Production Scale** |

### Why We Choose **L1 Cache-Aside + Single-Flight + Stale-While-Error** Now (Upgradeable to Option C)
1. **Unleash Alignment:** Unleash SDKs evaluate flags from **local process RAM** (Option A/C), never over a synchronous network/DB call (Option B).
2. **Zero Extra Infrastructure Today:** No Redis server required to get **100% DB protection** right now, and `evictOrgFlagsCache(orgId)` is a clean hook where Redis Pub/Sub can be plugged in later without changing callers.
3. **Strategy Details:**
   - **Cache-Aside (Read):** Check `orgFlagsCache` → if fresh (`< 60s`), return immediately.
   - **Single-Flight Refresh:** Only 1 thread per `orgId` queries PostgreSQL on soft expiry; others wait briefly or read stale.
   - **Stale-While-Error:** If PostgreSQL throws an exception during refresh, keep and return the last known `enabledApplications`.
   - **Explicit Eviction on Write:** `PlatformServiceImpl.updateOrganizationApplications` evicts `orgId` immediately on save.

