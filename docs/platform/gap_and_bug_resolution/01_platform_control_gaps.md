# 01. Platform Control — Gaps & Concise Fixes

**Scope:** `PlatformAdminController`, `PlatformOperatorController`, `PlatformServiceImpl`, `PlatformOperatorServiceImpl`, `DataInitializer`.  
**Status:** All 3 gaps **FIXED**.

---

### Gap 1: Public `/platform/organizations/slug/{slug}` Exposes Internal Fields — **FIXED**
- **Fix Applied:** Created `PublicOrganizationResponse` (`id`, `name`, `slug`, `planName`, `status`, `enabledApplications`) and updated `PlatformAdminController.getOrganizationBySlug` to return it, stripping `contactEmail`, `activationOtp`, `createdBy`, `updatedBy`, and `planId`.

### Gap 2: Concurrent Organization Onboarding Race Condition — **FIXED**
- **Fix Applied:** `GlobalExceptionHandler` now maps `DataIntegrityViolationException` to `409 Conflict` instead of `500`.

### Gap 3: `DataInitializer` Seeds Default Credentials on Every Startup — **FIXED**
- **Fix Applied:** Restricted `DataInitializer` with `@Profile({"dev", "h2", "local"})` so production environments never auto-seed hardcoded credentials.
