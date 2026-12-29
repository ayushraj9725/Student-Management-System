'use client';

import { useEffect, useState } from 'react';
import { authService } from '../services/authService';
import { getActiveTenantSlug } from '../services/apiClient';
import { matchesOrganization } from '../config/workspaceNavigation';
import { useEntitlementSync } from './useEntitlementSync';

export function useWorkspaceAccess(tenant) {
  const [user, setUser] = useState();
  const [activeOrg, setActiveOrg] = useState(null);
  useEffect(() => { setUser(authService.getCurrentUser()); }, []);

  const isPlatformOperator = Boolean(user?.isSuperAdmin ||
    ['PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST', 'SUPPORT_ENGINEER', 'BILLING_OPERATIONS'].includes(user?.role?.toUpperCase()));
  const slug = user?.organizationSlug || tenant || getActiveTenantSlug();
  const isWrongSchool = !slug || (tenant && slug !== tenant) || !(user?.organizationId || user?.organizationSlug);
  useEffect(() => { setActiveOrg(null); }, [slug, user?.userId, user?.organizationId, isWrongSchool]);
  useEntitlementSync({
    enabled: Boolean(user && !isPlatformOperator && !isWrongSchool),
    orgSlug: slug,
    orgId: user?.organizationId,
    userId: user?.userId,
    onUserChange: setUser,
    onOrganization: setActiveOrg
  });

  return {
    user, setUser, isHydrated: user !== undefined, isPlatformOperator,
    activeOrg: !isWrongSchool && activeOrg?.slug === slug && matchesOrganization(activeOrg, user) ? activeOrg : null,
    isUnavailable: Boolean(isWrongSchool || activeOrg === false)
  };
}
