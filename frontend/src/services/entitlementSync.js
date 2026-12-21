import { applicationService } from './applicationService';
import { authService } from './authService';

const PLATFORM_ROLES = ['PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST', 'SUPPORT_ENGINEER', 'BILLING_OPERATIONS'];

const sameSet = (a, b) => {
  const left = Array.isArray(a) ? a : [];
  const right = Array.isArray(b) ? b : [];
  return left.length === right.length && left.every((x) => right.includes(x));
};

/**
 * Re-resolves the signed-in user's authorized applications and effective permissions from the
 * server (the single source of truth for plan + school flags + role/group permissions) and
 * persists them on the session, so every screen and the sidebar see the same access.
 *
 * Resolves to the updated user when something changed, otherwise null.
 */
export async function syncEntitlements({ orgId, orgSlug } = {}) {
  const user = authService.getCurrentUser();
  if (!user) return null;
  if (user.isSuperAdmin || PLATFORM_ROLES.includes((user.role || '').toUpperCase())) return null;

  const params = {};
  const id = orgId || user.organizationId;
  const slug = orgSlug || user.organizationSlug;
  if (id) params.orgId = id;
  if (slug) params.orgSlug = slug;
  if (!params.orgId && !params.orgSlug) return null;

  const ent = await applicationService.getUserEntitlements(params);
  if (!ent || !Array.isArray(ent.applications)) return null;

  const authorizedApplications = ent.applications.filter((a) => a.isAuthorized).map((a) => a.code);
  const permissions = Array.isArray(ent.effectivePermissions) ? ent.effectivePermissions : [];

  const unchanged =
    sameSet(user.authorizedApplications, authorizedApplications) &&
    sameSet(user.permissions, permissions) &&
    (user.effectivePermissions === undefined || sameSet(user.effectivePermissions, permissions));
  if (unchanged) return null;

  return authService.updateCurrentUser({
    authorizedApplications,
    permissions,
    effectivePermissions: permissions
  });
}
