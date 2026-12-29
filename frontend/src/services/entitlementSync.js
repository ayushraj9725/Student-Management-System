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
export async function syncEntitlements({ orgId, orgSlug, signal } = {}) {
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
  if (signal?.aborted) return null;
  if (!Array.isArray(ent?.applications) || !Array.isArray(ent.effectivePermissions) ||
      ent.userId !== user.userId || (id && String(ent.tenantId) !== String(id)) ||
      (slug && ent.tenantSlug !== slug)) throw new Error('Access unavailable.');

  const current = authService.getCurrentUser();
  if (!current || current.userId !== user.userId || current.organizationId !== user.organizationId ||
      current.organizationSlug !== user.organizationSlug) throw new Error('Session changed.');

  const authorizedApplications = ent.applications.filter(a => a.isAuthorized === true).map(a => a.code);
  const permissions = ent.effectivePermissions;

  const unchanged =
    Array.isArray(current.authorizedApplications) && sameSet(current.authorizedApplications, authorizedApplications) &&
    sameSet(current.permissions, permissions) &&
    (current.effectivePermissions === undefined || sameSet(current.effectivePermissions, permissions));
  if (unchanged) return null;

  return authService.updateCurrentUser({
    authorizedApplications,
    permissions,
    effectivePermissions: permissions
  });
}
