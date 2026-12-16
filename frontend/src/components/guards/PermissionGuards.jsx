'use client';

import React from 'react';
import Link from 'next/link';
import { ShieldAlert, Eye, ArrowLeft } from 'lucide-react';

/**
 * Checks whether the user holds a specific capability permission.
 */
export function hasPermission(effectivePermissions, permission) {
  if (!permission) return true;
  if (!Array.isArray(effectivePermissions) || effectivePermissions.length === 0) return false;
  return effectivePermissions.includes(permission);
}

/**
 * Checks whether the user holds at least one of the listed capability permissions.
 */
export function hasAnyPermission(effectivePermissions, anyPermissions) {
  if (!Array.isArray(anyPermissions) || anyPermissions.length === 0) return true;
  if (!Array.isArray(effectivePermissions) || effectivePermissions.length === 0) return false;
  const permSet = new Set(effectivePermissions);
  return anyPermissions.some((p) => permSet.has(p));
}

/**
 * Returns true when the user has read permission for a module but zero write/mutate permissions.
 */
export function isReadOnlyForModule(effectivePermissions, readPermissions = [], writePermissions = []) {
  const canRead = hasAnyPermission(effectivePermissions, readPermissions);
  const canWrite = writePermissions.length > 0 && hasAnyPermission(effectivePermissions, writePermissions);
  return canRead && !canWrite;
}

/**
 * Action-level UI guard. Renders children only when the user holds the required permission(s).
 */
export function Can({
  permission,
  anyPermissions,
  effectivePermissions = [],
  fallback = null,
  children,
}) {
  const allowedSingle = permission ? hasPermission(effectivePermissions, permission) : true;
  const allowedAny = anyPermissions ? hasAnyPermission(effectivePermissions, anyPermissions) : true;

  if (!allowedSingle || !allowedAny) {
    return fallback;
  }
  return <>{children}</>;
}

/**
 * Subtle header badge indicating the user has View-Only Access on the current screen.
 */
export function ReadOnlyBadge({ label = 'View-Only Access' }) {
  return (
    <span
      className="inline-flex items-center gap-1.5 px-2.5 py-1 text-xs font-medium rounded-full border"
      style={{
        backgroundColor: '#f8fafc',
        borderColor: '#cbd5e1',
        color: '#475569',
      }}
    >
      <Eye className="w-3.5 h-3.5" />
      {label}
    </span>
  );
}

/**
 * Page/Route-level guard enforcing both Tenant Application Entitlement and User RBAC Permission.
 * Renders a clean 403 Access Restricted state if direct URL navigation is attempted without access.
 */
export function RouteGuard({
  appCode,
  authorizedApps = [],
  effectivePermissions = [],
  anyPermissions = [],
  backHref = '/workspace',
  children,
}) {
  const isAppAuthorized = !appCode || (Array.isArray(authorizedApps) && authorizedApps.includes(appCode));
  const isPermitted = hasAnyPermission(effectivePermissions, anyPermissions);

  if (isAppAuthorized && isPermitted) {
    return <>{children}</>;
  }

  return (
    <div className="min-h-[60vh] flex items-center justify-center p-6" style={{ backgroundColor: '#f8fafc' }}>
      <div
        className="max-w-md w-full bg-white p-8 text-center border"
        style={{
          borderColor: '#e2e8f0',
          borderRadius: '10px',
          boxShadow: '0 4px 20px -2px rgba(15, 23, 42, 0.05)',
        }}
      >
        <div
          className="w-12 h-12 rounded-full mx-auto mb-4 flex items-center justify-center"
          style={{ backgroundColor: '#fce7f3', color: '#be185d' }}
        >
          <ShieldAlert className="w-6 h-6" />
        </div>
        <h2 className="text-lg font-semibold mb-2" style={{ color: '#0f172a' }}>
          Access Restricted (403)
        </h2>
        <p className="text-sm mb-6" style={{ color: '#64748b' }}>
          Your current institutional role or school subscription does not grant permission to access this workspace module.
        </p>
        <Link
          href={backHref}
          className="inline-flex items-center justify-center gap-2 px-4 py-2 text-sm font-medium text-white transition-colors"
          style={{
            backgroundColor: '#172b4d',
            borderRadius: '6px',
          }}
        >
          <ArrowLeft className="w-4 h-4" />
          Back to Workspace
        </Link>
      </div>
    </div>
  );
}
