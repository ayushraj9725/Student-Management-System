'use client';

import { useEffect, useRef } from 'react';
import { syncEntitlements } from '../services/entitlementSync';
import { authService } from '../services/authService';
import { platformService } from '../services/platformService';
import { setActiveTenantId, setActiveTenantSlug } from '../services/apiClient';
import { matchesOrganization } from '../config/workspaceNavigation';

const REFRESH_MS = 60000;

/**
 * Keeps the signed-in user's applications and permissions in step with what the school
 * administrator configures (roles, groups, departments), without needing to sign in again.
 * Refreshes on mount, when the tab regains focus/visibility, every minute while visible,
 * and when another tab updates the session.
 */
export function useEntitlementSync({ enabled, orgId, orgSlug, onUserChange, onOrganization, userId }) {
  const callbackRef = useRef(onUserChange);
  callbackRef.current = onUserChange;

  useEffect(() => {
    if (!enabled) return undefined;
    let pending;

    const refresh = async () => {
      if (document.visibilityState !== 'visible' || pending) return;
      const controller = new AbortController();
      pending = controller;
      const { signal } = controller;
      try {
        const org = onOrganization && await platformService.getOrganizationBySlug(orgSlug);
        if (signal.aborted) return;
        if (onOrganization) {
          const current = authService.getCurrentUser();
          if (!current || current.userId !== userId || org?.slug !== orgSlug || !matchesOrganization(org, current)) {
            throw new Error('Workspace unavailable.');
          }
          setActiveTenantId(org.id);
          setActiveTenantSlug(org.slug);
        }
        const updated = await syncEntitlements({ orgId: org?.id || orgId, orgSlug, signal });
        if (signal.aborted) return;
        if (onOrganization) {
          callbackRef.current(authService.getCurrentUser());
          onOrganization(org);
        } else if (updated) callbackRef.current?.(updated);
      } catch {
        if (!signal.aborted) onOrganization?.(false);
      } finally {
        if (pending === controller) pending = null;
      }
    };

    const onStorage = (e) => {
      if (e.key !== 'auth_user' && !(onOrganization && [null, 'tenant_updated', 'active_tenant_slug', 'active_tenant_id'].includes(e.key))) return;
      const latest = authService.getCurrentUser();
      if (onOrganization) {
        pending?.abort();
        pending = null;
        onOrganization(null);
        callbackRef.current?.(latest);
        if (latest && latest.userId === userId && (!latest.organizationSlug || latest.organizationSlug === orgSlug)) refresh();
      } else if (latest) callbackRef.current?.(latest);
    };

    refresh();
    const timer = setInterval(refresh, REFRESH_MS);
    window.addEventListener('focus', refresh);
    document.addEventListener('visibilitychange', refresh);
    window.addEventListener('storage', onStorage);
    return () => {
      pending?.abort();
      clearInterval(timer);
      window.removeEventListener('focus', refresh);
      document.removeEventListener('visibilitychange', refresh);
      window.removeEventListener('storage', onStorage);
    };
  }, [enabled, orgId, orgSlug, onOrganization, userId]);
}
