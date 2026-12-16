# Permission-Based RBAC & Multi-Tenant Enforcement Architecture

**Decision:** Application APIs must authorize on **Platform-Defined Capability Permissions (`resource:action`)**, never on tenant-defined Role names, combined with **Tenant Context (`org_id`)** and **Application Entitlements**.

---

## 1. Why Role Names Cannot Be Hardcoded
- Tenant A may create a custom role `CLASS_MENTOR` with `attendance:mark`, while Tenant B uses `TEACHER` or `LAB_INSTRUCTOR` with `attendance:mark`.
- **Roles** are tenant-customizable containers; **Permissions (`resource:action`)** in the `permissions` table are the immutable platform contract enforced by backend controllers.

## 2. The 3-Gate Enforcement Model (Teacher A vs Teacher B)
Every tenant API request must pass 3 gates:
1. **Gate 1 — Cryptographic Tenant Binding (`TenantContextFilter`):** Extracts `org_id` from signed JWT, verifies `ACTIVE` `Membership`, sets `TenantContextHolder`.
2. **Gate 2 — Module Entitlement (`@RequiresApplication("...")`):** Verifies the module is enabled in `Organization.enabledApplications`.
3. **Gate 3 — Capability Permission (`@PreAuthorize("@perm.has('resource:action')")`):**
   - Resolves caller's effective permissions for `(userId, orgId)` from `Direct Roles ∪ Group-Inherited Roles`.
   - Teacher A (`attendance:mark` in Tenant A) can only mutate rows with `organization_id = Tenant A`.
   - Teacher B (`attendance:mark` in Tenant B) can only mutate rows with `organization_id = Tenant B`.

## 3. Implementation Gap to Close Before Building App Modules
- Currently `User.getAuthorities()` only loads `ROLE_<user.role>` and does not evaluate `MemberRoleMapping` / `MembershipGroupMapping` permissions.
- **Next Step:** Build `@Component("perm")` (`RbacAuthorizationService`) with short-TTL caching per `(userId, orgId)` + `@RequiresApplication` aspect so every new module (`Student`, `Attendance`, `Fees`, `Exams`) enforces all 3 gates automatically.
