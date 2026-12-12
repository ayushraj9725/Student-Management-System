# 01. Authentication & User Uniqueness — Gaps & Concise Fixes

**Scope:** `User`, `UserRepository`, `AuthServiceImpl`, `JwtTokenProvider`, `JwtAuthenticationFilter`, `TenantContextFilter`.  
**Status:** All 4 gaps **FIXED**.

---

### Gap 1: Global `username` Collisions Across Schools at 20k–30k Users — **FIXED**
- **Fix Applied:** Updated `RbacServiceImpl.provisionStaffUser` so when `username` is omitted/blank, it auto-generates a collision-safe unique internal `username` (`base_<orgId>_<random4>`) if `base` already exists, while keeping `email` as the unique primary identifier.

### Gap 2: `AuthServiceImpl.resolveUserOrganization` Always Picks `memberships.get(0)` — **FIXED**
- **Fix Applied:** Updated `AuthServiceImpl.resolveUserOrganization(user, targetOrgSlug)` to honor `LoginRequest.targetOrgSlug` (selecting that org if the user has an `ACTIVE` membership there) and otherwise prefer `ACTIVE` memberships over `PENDING`/`SUSPENDED`.

### Gap 3: 3 DB Queries Per HTTP Request in Security Filters — **FIXED**
- **Fix Applied:** Added a 30-second TTL `ConcurrentHashMap<Long, CachedOrg>` cache in `TenantContextFilter.getOrganizationCached(orgId)` to eliminate per-request `organizations` table lookups.

### Gap 4: Phone Number / 2FA OTP Readiness — **FIXED**
- **Fix Applied:** Added `phoneNumber` and `phoneVerified` fields to `User.java`, plus `SmsOtpGateway` interface and `LogSmsOtpGateway` dev implementation ready for live India SMS provider integration.
