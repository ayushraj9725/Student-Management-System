# 03. Production Concurrency, Security & Single-Server Hardening Gaps

**Scope:** `RbacAuthorizationService.java`, `RbacController.java`, `ApplicationEntitlementServiceImpl.java`, `application.properties`, and future multi-instance caching.  
**Status:** **Gaps 1–4 FIXED** (`32/32 PASSED` — see [02_production_concurrency_and_hardening_tests.md](../testing/02_production_concurrency_and_hardening_tests.md)); **Gap 5 DEFERRED** (Multi-instance Redis Pub/Sub only needed when scaling beyond 1 backend server).  
**Related Docs:**  
- [02_application_entitlement_security_gaps.md](./02_application_entitlement_security_gaps.md)  
- [01_enterprise_tenant_rbac_dynamic_ui_and_guard_requirements.md](../requirements/01_enterprise_tenant_rbac_dynamic_ui_and_guard_requirements.md)  
- [01_multi_tenant_application_rbac_architecture.md](../architecture/01_multi_tenant_application_rbac_architecture.md)
--
---

## Executive Summary

While the core entitlement resolution (`ApplicationEntitlementServiceImpl`) and RBAC service (`RbacServiceImpl`) are fail-closed and unit/integration tested (`30/30 PASSED`), a production-readiness audit of the security evaluator, virtual-thread locking, HikariCP database pool, and JVM caching uncovered **5 real-world production gaps** that can cause:
- Cross-tenant or suspended-admin authorization bypasses at `@PreAuthorize("@perm.has(...)")`
- Java 21 Virtual Thread carrier pinning during morning login bursts
- Database connection pool exhaustion under concurrent school traffic
- Gradual JVM memory growth over weeks of uptime
- Stale permission enforcement if scaled to multiple backend instances

Each gap below includes the exact code location, a step-by-step real-world failure scenario, the engineering fix approach, and verification criteria.

---

## Gap 1: `RbacAuthorizationService.has(...)` Bypasses Tenant Membership & Uses Username Fallback

**Status:** **FIXED** (`RbacControllerSecurityAndConcurrencyTest.suspendedOrCrossTenantSchoolAdminRejectedWith403` PASSED)  
**Affected Files:**
- `backend/src/main/java/com/student/management/iam/security/service/RbacAuthorizationService.java` (lines 57–71)
- `backend/src/main/java/com/student/management/iam/controller/RbacController.java` (line 41)

### Current Behavior in Code
```java
isSuperAdmin = Boolean.TRUE.equals(user.getIsSuperAdmin())
        || "PLATFORM_SUPER_ADMIN".equalsIgnoreCase(role)
        || "superadmin".equalsIgnoreCase(user.getUsername());
...
if ("SCHOOL_ADMIN".equalsIgnoreCase(role)
        || "ADMIN".equalsIgnoreCase(role)
        || "HEAD_MASTER".equalsIgnoreCase(role)) {
    return true;
}
```
Notice two critical issues:
1. **Unverified Global Role Bypass:** `has(...)` returns `true` for any user whose `user.getRole()` equals `"SCHOOL_ADMIN"`, `"ADMIN"`, or `"HEAD_MASTER"` **before** resolving `TenantContextHolder.getContext().organizationId()` and **before** checking `MembershipStatus.ACTIVE`.
2. **Username-Based Super Admin Check:** Both `RbacAuthorizationService` (line 59) and `RbacController` (line 41) still treat `"superadmin".equalsIgnoreCase(user.getUsername())` as a Platform Super Admin, even though `ApplicationEntitlementServiceImpl` already removed that username fallback.

### Real-World Production Failure Scenario
1. **Cross-Tenant Admin Spoofing on Future Modules:** Suppose Rajesh is `SCHOOL_ADMIN` of **School A** (`orgId = 1`). Suppose a newly created controller endpoint (for example, in `StudentController` or `FeeController`) relies on `@PreAuthorize("@perm.has('student:read')")` and trusts a path/query `orgId` without calling `membershipRepository.findByUserIdAndOrganizationId(...)` again. If Rajesh sends a request targeting **School B** (`orgId = 2`), `@perm.has('student:read')` sees `user.getRole() == "SCHOOL_ADMIN"` and immediately returns `true`—bypassing tenant membership isolation completely.
2. **Suspended Principal Still Operating:** Suppose **School A** suspends Rajesh's membership (`MembershipStatus.SUSPENDED`) due to staff turnover, while his global `users.role` column still says `"SCHOOL_ADMIN"`. If his JWT hasn't expired yet, `@perm.has(...)` still returns `true` for every `@PreAuthorize` endpoint until the token expires.
3. **Username Collision Risk:** If a user account with username `"superadmin"` exists without `isSuperAdmin = true` or `PLATFORM_SUPER_ADMIN`, `RbacAuthorizationService` grants full bypass privileges solely from the username string.

### Fix Approach
1. Remove `"superadmin".equalsIgnoreCase(user.getUsername())` from both `RbacAuthorizationService.java` and `RbacController.java`. Only `Boolean.TRUE.equals(user.getIsSuperAdmin()) || "PLATFORM_SUPER_ADMIN".equalsIgnoreCase(role)` may identify a Platform Super Admin.
2. Remove the early `if ("SCHOOL_ADMIN" ...)` bypass in `RbacAuthorizationService.has(...)`.
3. Require `orgId` from `TenantContextHolder.getContext()` and evaluate `getEffectivePermissionsCached(userId, orgId)` (which verifies `MembershipStatus.ACTIVE` and loads the user's actual RBAC role permissions in that `orgId`).
4. Ensure `SCHOOL_ADMIN` roles seeded during tenant onboarding hold their permissions explicitly in `role_permissions` so `effectivePermissions.contains(permissionCode)` succeeds legitimately while honoring `SUSPENDED` status and tenant boundaries.

### Verification Criteria
- A `SCHOOL_ADMIN` of School A calling an `@PreAuthorize("@perm.has(...)")` endpoint with School B's `X-Tenant-ID` receives `403 Forbidden`.
- A `SUSPENDED` `SCHOOL_ADMIN` of School A receives `403 Forbidden` immediately after cache eviction.
- A user named `"superadmin"` with `isSuperAdmin = false` and `role = "STAFF"` has zero Super Admin privileges.

---

## Gap 2: `synchronized (lock)` Causes Java 21 Virtual Thread Pinning Under Cold-Cache Bursts

**Status:** **FIXED** (`TenantRbacAndEntitlementIntegrationTest.testVirtualThreadColdCacheConcurrency` PASSED with 40 virtual threads)  
**Affected Files:**
- `backend/src/main/java/com/student/management/applications/service/impl/ApplicationEntitlementServiceImpl.java` (lines 272–303)
- `backend/src/main/resources/application.properties` (line 80: `spring.threads.virtual.enabled=true`)

### Current Behavior in Code
```java
Object lock = orgRefreshLocks.computeIfAbsent(targetOrgId, k -> new Object());
synchronized (lock) {
    ...
    Organization org = organizationRepository.findById(targetOrgId).orElse(null);
    ...
}
```
The application runs on **Java 21** with **Virtual Threads enabled** (`spring.threads.virtual.enabled=true`). In Java 21 (prior to JEP 491 in Java 24), performing blocking I/O (such as a JDBC/PostgreSQL network call over TLS to Neon) inside a `synchronized` block **pins the virtual thread to its underlying OS carrier thread**.

### Real-World Production Failure Scenario
1. **8:30 AM School Morning Rush / Server Restart:** Suppose the backend server restarts at 8:29 AM right before 30 schools start morning attendance.
2. All `orgFlagsCache` entries are cold. Within 2 seconds, 600 teachers across 30 schools open the app.
3. Because `organizationRepository.findById(targetOrgId)` executes inside `synchronized (lock)` over a remote TLS PostgreSQL connection (~20–60 ms latency, or 200+ ms during a Neon pooler cold wake-up), those virtual threads **pin all available OS carrier threads** (typically equal to CPU core count, e.g., 4 or 8 carrier threads).
4. **Cascading Effect:** Even requests for **other** schools or unrelated endpoints (like `/api/v1/auth/login` or static health checks) stall waiting for a free carrier thread, causing sudden latency spikes (`p99` jumping from 30 ms to 3,000+ ms).

### Fix Approach
1. Replace `ConcurrentHashMap<Long, Object> orgRefreshLocks` and `synchronized (lock)` with `ConcurrentHashMap<Long, ReentrantLock> orgRefreshLocks`.
2. Acquire the lock with `lock.lock()` inside a `try { ... } finally { lock.unlock(); }` block.
3. Unlike `synchronized`, `java.util.concurrent.locks.ReentrantLock` parks virtual threads cleanly without pinning OS carrier threads during JDBC I/O.

### Verification Criteria
- Code inspection confirms zero `synchronized` blocks wrapping repository/DB calls in `ApplicationEntitlementServiceImpl`.
- High-concurrency JUnit test (`100+` virtual threads across multiple `orgId`s) completes without deadlock or carrier-starvation timeouts.

---

## Gap 3: Default HikariCP Pool Size (10) & `open-in-view` Default Risk Under Concurrent DB Writes

**Status:** **FIXED** (`application.properties` configured with `open-in-view=false` and HikariCP `max=25`, `min-idle=5`, `connection-timeout=10000ms`)  
**Affected Files:**
- `backend/src/main/resources/application.properties` (lines 22–32)

### Current Behavior in Code
`application.properties` configures `spring.datasource.url` (Neon `-pooler` PostgreSQL with `sslmode=require`), but does **not** configure:
- `spring.datasource.hikari.maximum-pool-size` (defaults to **10** connections)
- `spring.datasource.hikari.minimum-idle`
- `spring.datasource.hikari.connection-timeout` (defaults to 30,000 ms)
- `spring.jpa.open-in-view` (Spring Boot defaults to **`true`**, which logs a warning and holds a Hibernate session/connection open through the entire HTTP controller serialization phase!)

### Real-World Production Failure Scenario
1. **Concurrent Attendance + Fee Collection Peak:** Suppose 150 teachers submit morning attendance (`POST`) while 40 accountants generate fee receipts and 50 users log in simultaneously.
2. With `open-in-view=true`, even read-heavy endpoints hold onto a Hikari connection longer than the service transaction itself.
3. With only **10** total HikariCP connections available, 10 slow queries (or 10 connections waiting on Neon network RTT) block the 11th through 200th requests in the Hikari wait queue.
4. Requests queue up and eventually fail with `SQLTransientConnectionException: HikariPool-1 - Connection is not available, request timed out after 30000ms`.

### Fix Approach
1. Explicitly set `spring.jpa.open-in-view=false` so DB connections are released **immediately** when `@Transactional` service methods finish—never held during JSON serialization or controller post-processing.
2. Tune HikariCP in `application.properties` (overridable via environment variables for cloud deployments):
   - `spring.datasource.hikari.maximum-pool-size=${DB_POOL_MAX_SIZE:25}`
   - `spring.datasource.hikari.minimum-idle=${DB_POOL_MIN_IDLE:5}`
   - `spring.datasource.hikari.connection-timeout=10000` (fail fast in 10s rather than hanging threads for 30s)
   - `spring.datasource.hikari.idle-timeout=300000`
   - `spring.datasource.hikari.max-lifetime=1200000` (aligned with Neon PostgreSQL connection recycling)
3. Ensure `application-h2.properties` remains unaffected for fast in-memory tests.

### Verification Criteria
- Startup logs show `spring.jpa.open-in-view` warning is gone and HikariPool initializes with configured pool bounds.
- Existing 30/30 tests continue to pass on H2.

---

## Gap 4: Unbounded In-Memory `ConcurrentHashMap` Caches Can Grow Over Long Uptime

**Status:** **FIXED** (Pure-Java bounded capacity + expired-entry sweep added to `RbacAuthorizationService.cache`, `userAuthAppsCache`, and `orgRefreshLocks`)  
**Affected Files:**
- `backend/src/main/java/com/student/management/applications/service/impl/ApplicationEntitlementServiceImpl.java` (lines 56–58: `orgFlagsCache`, `orgRefreshLocks`, `userAuthAppsCache`)
- `backend/src/main/java/com/student/management/iam/security/service/RbacAuthorizationService.java` (line 33: `cache`)

### Current Behavior in Code
Both `ApplicationEntitlementServiceImpl` and `RbacAuthorizationService` store cached entries in raw `ConcurrentHashMap` instances and check TTL **lazily on read**. Expired keys for users who logged in once and left are **never removed** unless `evictOrgFlagsCache(orgId)` is called or that exact user logs in again.

### Real-World Production Failure Scenario
1. **30,000+ Daily Active Users Over Months:** Over 30–60 days on a long-running production container (without restarts), 30,000 users × multiple sessions/tokens create tens of thousands of `userId:orgId` entries in both `userAuthAppsCache` and `RbacAuthorizationService.cache`.
2. Users who only log in once a week (or graduated/transferred users) leave expired `CachedUserAuthApps` and `CachedPermissions` objects sitting in JVM heap memory indefinitely.
3. Additionally, if thousands of trial/demo organizations are onboarded and churned, `orgRefreshLocks` retains one `Object`/`ReentrantLock` per historical `orgId` forever.

### Fix Approach
1. **Phase A (Immediate Lightweight Guard):** Add periodic or bounded size guards (or **Caffeine** cache `com.github.ben-manes.caffeine:caffeine` via Spring Boot `CacheManager` / direct `Caffeine.newBuilder()`) with:
   - `userAuthAppsCache`: `maximumSize(50_000)`, `expireAfterWrite(30, TimeUnit.SECONDS)`
   - `RbacAuthorizationService.cache`: `maximumSize(50_000)`, `expireAfterWrite(30, TimeUnit.SECONDS)`
   - `orgFlagsCache`: `maximumSize(10_000)` (keeping `record` + Stale-While-Error logic intact, or `expireAfterAccess(24, TimeUnit.HOURS)` so truly dead orgs drop while active/warm orgs remain eligible for Stale-While-Error).
2. **Note on Rule 3.2 (No Unapproved Dependencies):** Adding Caffeine requires adding `com.github.ben-manes.caffeine:caffeine` to `pom.xml` (or using a bounded `LinkedHashMap`/scheduled cleanup). Per Rule 1, confirm dependency choice before modifying `pom.xml`.

### Verification Criteria
- Cache size remains strictly bounded (`<= maximumSize`) even under synthetic load tests with `100,000` distinct `userId:orgId` keys.

---

## Gap 5: Single-JVM L1 Cache Invalidations Do Not Propagate Across 2+ Backend Instances

**Status:** **OPEN (Future Horizontal-Scaling Gap — Safe on 1 Server Today)**  
**Affected Files:**
- `backend/src/main/java/com/student/management/applications/service/impl/ApplicationEntitlementServiceImpl.java`
- `backend/src/main/java/com/student/management/iam/security/service/RbacAuthorizationService.java`
- `backend/src/main/java/com/student/management/iam/service/impl/RbacServiceImpl.java`

### Current Behavior in Code
On a **single backend instance**, `RbacServiceImpl.evictOrgPermissionCache(orgId)` and `PlatformServiceImpl` call `evictOrgFlagsCache(orgId)` and `rbacAuthorizationService.evictOrg(orgId)`, immediately clearing in-memory RAM caches on that JVM.

### Real-World Production Failure Scenario (When Scaling Beyond 1 Server)
1. **Horizontal Scale-Out:** Once the platform grows beyond ~3,000–5,000 concurrent users and runs **Instance A** and **Instance B** behind a load balancer (AWS ALB / Nginx / Render):
2. School Principal hits **Instance A** to revoke `attendance:mark` from a Teacher's role (`PUT /api/v1/iam/roles/{id}`).
3. **Instance A** evicts its local RAM caches immediately.
4. 2 seconds later, the Teacher's next request is routed by the load balancer to **Instance B**. **Instance B** still has the old permissions in its local RAM cache for up to **30 seconds** (`USER_AUTH_TTL_MS` / `CACHE_TTL_MS`) or **60 seconds** (`ORG_FLAGS_TTL_MS`) for feature flag toggles.

### Fix Approach (When Moving to Multi-Instance Deployment)
1. Introduce **Redis Pub/Sub Cache Invalidation** (keep fast L1 RAM cache on each server for sub-millisecond reads, and publish an `OrgCacheEvictEvent(orgId)` message to a Redis topic whenever roles, memberships, or org feature flags change).
2. Both Instance A and Instance B subscribe to the topic and call `evictOrgFlagsCache(orgId)` + `rbacAuthorizationService.evictOrg(orgId)` locally within milliseconds.
3. **Single-Server Status Today:** Not needed while running 1 backend instance; only required before enabling auto-scaling / multiple backend replicas.

### Verification Criteria
- Two running backend instances connected to the same DB + Redis pub/sub both reflect a role revocation within `< 100 ms`.

---

## Prioritized Remediation Order

| Priority | Gap | Target Scope | Status |
|---|---|---|---|
| **P0** | **Gap 1:** `RbacAuthorizationService.has(...)` tenant & `ACTIVE` membership enforcement + remove `"superadmin"` username fallback | Single-server & Multi-tenant security | **FIXED** |
| **P0** | **Gap 2:** Replace `synchronized (lock)` with `ReentrantLock` in `ApplicationEntitlementServiceImpl` | Virtual Thread safety under concurrency | **FIXED** |
| **P1** | **Gap 3:** `spring.jpa.open-in-view=false` + HikariCP pool tuning in `application.properties` | DB throughput & connection stability | **FIXED** |
| **P2** | **Gap 4:** Bounded cache eviction (`50,000` user entries / `10,000` org locks) | Long-running JVM memory safety | **FIXED** |
| **P3** | **Gap 5:** Redis Pub/Sub cross-instance cache eviction | Multi-server horizontal scaling only | **DEFERRED (Safe on 1 server)** |
