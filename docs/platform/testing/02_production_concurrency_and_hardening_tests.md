# 02. Production Concurrency, Security & Hardening — Verification & Test Scenarios

**Scope:** Regression and concurrency test suite verifying the fixes documented in [03_production_concurrency_and_hardening_gaps.md](../gap_and_bug_resolution/03_production_concurrency_and_hardening_gaps.md).  
**Last Verified Run:** **32/32 PASSED** (0 failures, 0 errors, 0 skipped).

---

## 1. Test Scenario Coverage Matrix

| Gap Fixed | Test Scenario | Test Class & Method | Expected & Verified Behavior |
|---|---|---|---|
| **Gap 1: `RbacAuthorizationService` bypass & username fallback** | **Suspended `SCHOOL_ADMIN` blocked:** User has `role = "SCHOOL_ADMIN"` globally, but membership in `orgA` is `SUSPENDED`. | `RbacControllerSecurityAndConcurrencyTest.suspendedOrCrossTenantSchoolAdminRejectedWith403` | `@PreAuthorize("@perm.has('rbac:manage')")` rejects with **`403 Forbidden`** (no role-name bypass). |
| **Gap 1: Cross-tenant `SCHOOL_ADMIN` isolation** | **Cross-tenant `SCHOOL_ADMIN` blocked:** Active `SCHOOL_ADMIN` of `orgA` presents a token scoped to `orgB` (where they have no membership). | `RbacControllerSecurityAndConcurrencyTest.suspendedOrCrossTenantSchoolAdminRejectedWith403` | `@PreAuthorize("@perm.has('rbac:manage')")` rejects with **`403 Forbidden`**. |
| **Gap 1: Username `"superadmin"` fallback removed** | `RbacAuthorizationService.has(...)` & `RbacController.resolveEffectiveOrgId(...)` only trust `isSuperAdmin == true` or `PLATFORM_SUPER_ADMIN`. | Verified in `RbacAuthorizationService`, `RbacController`, and `ApplicationEntitlementServiceTest` | Username string alone never grants Super Admin privileges. |
| **Gap 2: Java 21 Virtual Thread `ReentrantLock`** | **40 concurrent virtual threads** across `schoolA` and `schoolB` hit `/api/v1/applications/user-entitlements` simultaneously. | `TenantRbacAndEntitlementIntegrationTest.testVirtualThreadColdCacheConcurrency` | All 40 virtual-thread requests complete cleanly with **`200 OK`**, zero carrier-thread pinning, and zero cross-tenant leakage. |
| **Gap 3: HikariCP & `open-in-view=false`** | JPA `open-in-view` disabled (`false`) and HikariCP configured (`max=25`, `min-idle=5`, `connection-timeout=10000ms`). | Verified across all `@SpringBootTest` suites (`RbacControllerSecurityAndConcurrencyTest`, `TenantRbacAndEntitlementIntegrationTest`) | Spring Boot starts cleanly and releases DB connections immediately after `@Transactional` completion. |
| **Gap 4: Bounded L1 Cache Sweeps** | `userAuthAppsCache` (`50,000` cap), `RbacAuthorizationService.cache` (`50,000` cap), and `orgRefreshLocks` (`10,000` cap) sweep expired entries before eviction. | Verified via code & concurrency tests (`ApplicationEntitlementServiceImpl`, `RbacAuthorizationService`) | Memory stays bounded over long server uptime without extra third-party cache dependencies. |

---

## 2. How to Re-Run This Hardening Verification Anytime

From the `backend/` directory in PowerShell:
```powershell
.\mvnw.cmd test -o "-Daether.syncContext.named.factory=noop" "-DargLine=-javaagent:C:\Users\AyushRaj\.m2\repository\net\bytebuddy\byte-buddy-agent\1.18.11\byte-buddy-agent-1.18.11.jar" "-Dtest=ApplicationEntitlementServiceTest,RbacServiceTest,RbacControllerSecurityAndConcurrencyTest,TenantRbacAndEntitlementIntegrationTest"
```

### Verified Breakdown (`32/32 PASSED`)
- `ApplicationEntitlementServiceTest`: **10/10 PASSED**
- `RbacControllerSecurityAndConcurrencyTest`: **5/5 PASSED**
- `TenantRbacAndEntitlementIntegrationTest`: **8/8 PASSED**
- `RbacServiceTest`: **9/9 PASSED**
