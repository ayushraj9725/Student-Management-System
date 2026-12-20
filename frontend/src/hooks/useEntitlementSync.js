'use client';

import { useEffect, useRef } from 'react';
import { syncEntitlements } from '../services/entitlementSync';
import { authService } from '../services/authService';

const REFRESH_MS = 60000;

/**
 * Keeps the signed-in user's applications and permissions in step with what the school
 * administrator configures (roles, groups, departments), without needing to sign in again.
 * Refreshes on mount, when the tab regains focus/visibility, every minute while visible,
 * and when another tab updates the session.
 */
export function useEntitlementSync({ enabled, orgId, orgSlug, onUserChange }) {
  const callbackRef = useRef(onUserChange);
  callbackRef.current = onUserChange;

  useEffect(() => {
    if (!enabled) return undefined;
    let alive = true;

    const refresh = async () => {
      if (document.visibilityState !== 'visible') return;
      try {
        const updated = await syncEntitlements({ orgId, orgSlug });
        if (alive && updated) callbackRef.current?.(updated);
      } catch {
        // Keep the last known access; the next refresh retries.
      }
    };

    const onStorage = (e) => {
      if (e.key !== 'auth_user') return;
      const latest = authService.getCurrentUser();
      if (alive && latest) callbackRef.current?.(latest);
    };

    refresh();
    const timer = setInterval(refresh, REFRESH_MS);
    window.addEventListener('focus', refresh);
    document.addEventListener('visibilitychange', refresh);
    window.addEventListener('storage', onStorage);
    return () => {
      alive = false;
      clearInterval(timer);
      window.removeEventListener('focus', refresh);
      document.removeEventListener('visibilitychange', refresh);
      window.removeEventListener('storage', onStorage);
    };
  }, [enabled, orgId, orgSlug]);
}
