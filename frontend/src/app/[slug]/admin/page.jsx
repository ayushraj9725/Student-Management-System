'use client';

import React, { useState, useEffect, Suspense } from 'react';
import { useParams, useRouter, useSearchParams } from 'next/navigation';
import Link from 'next/link';
import GlobalSidebar from '../../../components/workspace/GlobalSidebar';
import WorkspaceTopbar from '../../../components/workspace/WorkspaceTopbar';
import IamWorkspaceView from '../../../components/iam/IamWorkspaceView';
import AuthPage from '../../../components/AuthPage';
import { platformService } from '../../../services/platformService';
import { authService } from '../../../services/authService';
import { useEntitlementSync } from '../../../hooks/useEntitlementSync';
import { setActiveTenantId, setActiveTenantSlug } from '../../../services/apiClient';
import { ShieldCheck, Lock, RotateCw } from 'lucide-react';

function SchoolAdminContent() {
  const params = useParams();
  const router = useRouter();
  const searchParams = useSearchParams();
  const slug = params?.slug;
  const activeTab = searchParams?.get('tab') || 'users';

  const [currentUser, setCurrentUser] = useState(null);
  const [isHydrated, setIsHydrated] = useState(false);
  const [organization, setOrganization] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [toastMessage, setToastMessage] = useState(null);
  const [searchQuery, setSearchQuery] = useState('');
  const [isMobile, setIsMobile] = useState(false);
  const [mobileSidebarOpen, setMobileSidebarOpen] = useState(false);

  const showToast = (text, type = 'success') => {
    setToastMessage({ text, type });
    setTimeout(() => setToastMessage(null), 4000);
  };

  useEffect(() => {
    const handleResize = () => {
      const mobile = window.innerWidth < 900;
      setIsMobile(mobile);
      if (!mobile) setMobileSidebarOpen(false);
    };
    handleResize();
    window.addEventListener('resize', handleResize);
    return () => window.removeEventListener('resize', handleResize);
  }, []);

  useEffect(() => {
    const user = authService.getCurrentUser();
    setCurrentUser(user);
    setIsHydrated(true);

    if (!user) {
      setLoading(false);
      return;
    }

    if (!slug) return;

    const isSuper = Boolean(
      user.isSuperAdmin ||
      user.role === 'PLATFORM_SUPER_ADMIN' ||
      user.username === 'superadmin'
    );

    if (!isSuper && user.organizationSlug && user.organizationSlug !== slug) {
      setLoading(false);
      return;
    }

    let isMounted = true;
    async function loadSchoolContext() {
      setLoading(true);
      setError('');
      try {
        const org = await platformService.getOrganizationBySlug(slug);
        if (isMounted) {
          setOrganization(org);
          setActiveTenantId(org.id);
          setActiveTenantSlug(org.slug);
        }
      } catch (err) {
        if (isMounted) {
          setError(err.message || `Unable to load school with slug "${slug}".`);
        }
      } finally {
        if (isMounted) setLoading(false);
      }
    }

    loadSchoolContext();
    return () => {
      isMounted = false;
    };
  }, [slug]);

  useEntitlementSync({
    enabled: Boolean(currentUser),
    orgId: organization?.id,
    orgSlug: organization?.slug,
    onUserChange: setCurrentUser
  });

  const handleLogout = async () => {
    await authService.logout();
    setCurrentUser(null);
    router.push('/');
  };

  if (!isHydrated) {
    return (
      <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', backgroundColor: '#f8fafc' }}>
        <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', gap: 12 }}>
          <RotateCw size={24} color="#4f46e5" className="spin" />
          <div style={{ fontSize: '13px', color: '#64748b', fontWeight: 500 }}>
            Verifying administrator session...
          </div>
        </div>
      </div>
    );
  }

  if (!currentUser) {
    return (
      <AuthPage
        onLoginSuccess={(auth) => {
          setCurrentUser(auth);
          showToast(`Authenticated as ${auth.fullName || auth.username}`, 'success');
        }}
      />
    );
  }

  const isPlatformOperator = Boolean(
    currentUser?.isSuperAdmin ||
    ['PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST', 'SUPPORT_ENGINEER', 'BILLING_OPERATIONS'].includes(
      (currentUser?.role || '').toUpperCase()
    )
  );

  if (isPlatformOperator) {
    return (
      <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', backgroundColor: '#f8fafc', padding: 24 }}>
        <div style={{ maxWidth: 480, textAlign: 'center', background: '#ffffff', padding: 32, borderRadius: 12, border: '1px solid #e2e8f0' }}>
          <div style={{ width: 52, height: 52, borderRadius: '50%', backgroundColor: '#fff1f2', display: 'flex', alignItems: 'center', justifyContent: 'center', margin: '0 auto 16px' }}>
            <ShieldCheck size={28} color="#e11d48" />
          </div>
          <h2 style={{ fontSize: '1.15rem', fontWeight: 700, color: '#0f172a', marginBottom: 8 }}>
            Platform Operator Isolation
          </h2>
          <p style={{ fontSize: '13px', color: '#64748b', marginBottom: 20, lineHeight: 1.5 }}>
            Platform Operators cannot enter individual school IAM workspaces. Use the Platform Control Console instead.
          </p>
          <div style={{ display: 'flex', gap: 10, justifyContent: 'center' }}>
            <Link href="/platform" style={{ padding: '8px 16px', borderRadius: 6, backgroundColor: '#172b4d', color: '#ffffff', textDecoration: 'none', fontSize: '13px', fontWeight: 600 }}>
              Go to Platform Console
            </Link>
            <button type="button" onClick={handleLogout} style={{ padding: '8px 16px', borderRadius: 6, border: '1px solid #e2e8f0', backgroundColor: '#ffffff', color: '#334155', fontSize: '13px', fontWeight: 600, cursor: 'pointer' }}>
              Sign Out
            </button>
          </div>
        </div>
      </div>
    );
  }

  const IAM_PERMISSIONS = ['rbac:manage', 'iam:read', 'iam:invite', 'iam:update', 'iam:suspend', 'staff:read', 'staff:manage'];
  const heldPermissions = new Set(
    Array.isArray(currentUser?.effectivePermissions)
      ? currentUser.effectivePermissions
      : Array.isArray(currentUser?.permissions)
      ? currentUser.permissions
      : []
  );
  const isAuthorizedAdmin = Boolean(
    currentUser?.role === 'SCHOOL_ADMIN' ||
    currentUser?.role === 'HEAD_MASTER' ||
    currentUser?.role === 'ADMIN' ||
    currentUser?.username === 'admin' ||
    IAM_PERMISSIONS.some((p) => heldPermissions.has(p))
  );

  if (!isAuthorizedAdmin) {
    return (
      <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', backgroundColor: '#f8fafc', padding: 24 }}>
        <div style={{ maxWidth: 480, textAlign: 'center', background: '#ffffff', padding: 32, borderRadius: 12, border: '1px solid #e2e8f0' }}>
          <div style={{ width: 52, height: 52, borderRadius: '50%', backgroundColor: '#fff1f2', display: 'flex', alignItems: 'center', justifyContent: 'center', margin: '0 auto 16px' }}>
            <Lock size={24} color="#e11d48" />
          </div>
          <h2 style={{ fontSize: '1.15rem', fontWeight: 700, color: '#0f172a', marginBottom: 8 }}>
            Administrator Privileges Required
          </h2>
          <p style={{ fontSize: '13px', color: '#64748b', marginBottom: 20, lineHeight: 1.5 }}>
            You are signed in as <strong>{currentUser.username}</strong> ({currentUser.role || 'Staff Member'}), but your account does not hold administrative governance rights for this school workspace.
          </p>
          <div style={{ display: 'flex', gap: 10, justifyContent: 'center' }}>
            <Link href="/workspace" style={{ padding: '8px 16px', borderRadius: 8, border: '1px solid #e2e8f0', color: '#334155', textDecoration: 'none', fontSize: '13px', fontWeight: 600 }}>
              Return to Workspace
            </Link>
            <button type="button" onClick={handleLogout} style={{ padding: '8px 16px', borderRadius: 8, backgroundColor: '#4f46e5', color: '#ffffff', border: 'none', fontSize: '13px', fontWeight: 600, cursor: 'pointer' }}>
              Sign Out
            </button>
          </div>
        </div>
      </div>
    );
  }

  const isCrossTenant = Boolean(currentUser?.organizationSlug) && currentUser.organizationSlug !== slug;
  if (isCrossTenant) {
    return (
      <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', backgroundColor: '#f8fafc', padding: 24 }}>
        <div style={{ maxWidth: 500, textAlign: 'center', background: '#ffffff', padding: 32, borderRadius: 12, border: '1px solid #e2e8f0' }}>
          <div style={{ width: 52, height: 52, borderRadius: '50%', backgroundColor: '#fff1f2', display: 'flex', alignItems: 'center', justifyContent: 'center', margin: '0 auto 16px' }}>
            <ShieldCheck size={28} color="#e11d48" />
          </div>
          <h2 style={{ fontSize: '1.2rem', fontWeight: 700, color: '#0f172a', marginBottom: 10 }}>
            Strict Tenant Isolation Guard
          </h2>
          <p style={{ fontSize: '13px', color: '#64748b', marginBottom: 20, lineHeight: 1.6 }}>
            You are authenticated for <strong>{currentUser.organizationName || currentUser.organizationSlug}</strong>, and cannot access <strong>{slug}</strong>.
          </p>
          <Link
            href={`/${currentUser.organizationSlug}/admin`}
            style={{ padding: '9px 18px', borderRadius: 8, backgroundColor: '#4f46e5', color: '#ffffff', textDecoration: 'none', fontSize: '13px', fontWeight: 600 }}
          >
            Go to My School IAM
          </Link>
        </div>
      </div>
    );
  }

  return (
    <div style={{ minHeight: '100vh', display: 'flex', backgroundColor: '#f8fafc', fontFamily: 'Inter, system-ui, -apple-system, sans-serif' }}>
      {isMobile && mobileSidebarOpen && (
        <div
          onClick={() => setMobileSidebarOpen(false)}
          style={{ position: 'fixed', inset: 0, backgroundColor: 'rgba(15, 23, 42, 0.4)', zIndex: 55 }}
        />
      )}

      <GlobalSidebar
        activeOrg={organization}
        user={currentUser}
        activeItemId={`iam-${activeTab}`}
        isMobile={isMobile}
        mobileOpen={mobileSidebarOpen}
        onCloseMobile={() => setMobileSidebarOpen(false)}
      />

      <div style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column' }}>
        <WorkspaceTopbar
          activeOrg={organization}
          user={currentUser}
          onLogout={handleLogout}
          searchQuery={searchQuery}
          onSearchChange={setSearchQuery}
          isMobile={isMobile}
          onOpenMobileSidebar={() => setMobileSidebarOpen(true)}
        />

        {toastMessage && (
          <div
            style={{
              position: 'fixed',
              top: 20,
              right: 20,
              padding: '10px 18px',
              borderRadius: '8px',
              backgroundColor: toastMessage.type === 'error' ? '#dc2626' : '#0f172a',
              color: '#ffffff',
              fontSize: '13px',
              fontWeight: 500,
              zIndex: 100
            }}
          >
            {toastMessage.text}
          </div>
        )}

        <main style={{ flex: 1, padding: isMobile ? '18px 14px' : '24px 28px', maxWidth: '1360px', width: '100%', margin: '0 auto', boxSizing: 'border-box' }}>
          {loading ? (
            <div style={{ backgroundColor: '#ffffff', border: '1px solid #e2e8f0', borderRadius: 12, padding: 32, textAlign: 'center', color: '#64748b', fontSize: '13px' }}>
              Loading IAM workspace...
            </div>
          ) : error ? (
            <div style={{ backgroundColor: '#fef2f2', border: '1px solid #fecaca', borderRadius: 12, padding: 20, color: '#b91c1c', fontSize: '13px' }}>
              {error}
            </div>
          ) : (
            <IamWorkspaceView
              organization={organization}
              activeTab={activeTab}
              globalSearch={searchQuery}
              onShowToast={showToast}
            />
          )}
        </main>
      </div>
    </div>
  );
}

export default function SchoolHeadAdminPage() {
  return (
    <Suspense fallback={<div style={{ minHeight: '100vh', backgroundColor: '#f8fafc' }} />}>
      <SchoolAdminContent />
    </Suspense>
  );
}
