'use client';

import React, { Suspense, useState, useEffect } from 'react';
import { useRouter, useSearchParams } from 'next/navigation';
import GlobalSidebar from '../../components/workspace/GlobalSidebar';
import WorkspaceTopbar from '../../components/workspace/WorkspaceTopbar';
import OperationsDashboard from '../../components/workspace/OperationsDashboard';
import StudentFieldsView from '../../components/students/StudentFieldsView';
import AuthPage from '../../components/AuthPage';
import { authService } from '../../services/authService';
import { useEntitlementSync } from '../../hooks/useEntitlementSync';
import { platformService } from '../../services/platformService';
import { getActiveTenantSlug, setActiveTenantId, setActiveTenantSlug } from '../../services/apiClient';

export default function WorkspacePage() {
  return <Suspense fallback={null}><Workspace /></Suspense>;
}

function Workspace() {
  const router = useRouter();
  const params = useSearchParams();
  const view = params.get('module') === 'students' ? params.get('view') : null;
  const studentItem = view === 'profile' ? 'student-profile' : view === 'custom-fields' ? view
    : params.get('module') === 'students' && !view ? 'all-students' : null;
  const [user, setUser] = useState(null);
  const [isHydrated, setIsHydrated] = useState(false);
  const [activeOrg, setActiveOrg] = useState(null);
  const [searchQuery, setSearchQuery] = useState('');
  const [toastMsg, setToastMsg] = useState(null);
  const [isMobile, setIsMobile] = useState(false);
  const [mobileSidebarOpen, setMobileSidebarOpen] = useState(false);

  const showToast = (msg) => {
    setToastMsg(msg);
    setTimeout(() => setToastMsg(null), 3500);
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

  const loadOrgContext = async (currentUser) => {
    try {
      let requestedSlug = null;
      if (typeof window !== 'undefined') {
        const params = new URLSearchParams(window.location.search);
        requestedSlug = params.get('tenant') || params.get('slug');
      }
      const slug = requestedSlug || currentUser?.organizationSlug || getActiveTenantSlug();
      if (slug) {
        const org = await platformService.getOrganizationBySlug(slug);
        if (org) {
          setActiveOrg(org);
          setActiveTenantId(org.id);
          setActiveTenantSlug(org.slug);
          return;
        }
      }
    } catch (_) {
      // fallback to user's embedded org metadata
    }
  };

  useEffect(() => {
    const currentUser = authService.getCurrentUser();
    setUser(currentUser);
    setIsHydrated(true);
    if (currentUser) {
      loadOrgContext(currentUser);
    }
  }, []);

  useEntitlementSync({
    enabled: Boolean(user),
    orgId: activeOrg?.id,
    orgSlug: activeOrg?.slug,
    onUserChange: setUser
  });

  const handleLogout = async () => {
    await authService.logout();
    setUser(null);
    router.push('/');
  };

  if (!isHydrated) {
    return (
      <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', backgroundColor: '#f8fafc', color: '#64748b', fontSize: '14px' }}>
        Loading School Workspace...
      </div>
    );
  }

  if (!user) {
    return (
      <AuthPage
        onLoginSuccess={(auth) => {
          setUser(auth);
          loadOrgContext(auth);
        }}
      />
    );
  }

  const isPlatformOperator = Boolean(
    user?.isSuperAdmin ||
    ['PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST', 'SUPPORT_ENGINEER', 'BILLING_OPERATIONS'].includes((user?.role || '').toUpperCase())
  );

  if (isPlatformOperator) {
    return (
      <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', backgroundColor: '#f8fafc', padding: 24, fontFamily: 'Inter, system-ui, sans-serif' }}>
        <div style={{ maxWidth: 460, textAlign: 'center', background: '#ffffff', padding: 32, borderRadius: 12, border: '1px solid #e2e8f0' }}>
          <h2 style={{ fontSize: '1.15rem', fontWeight: 700, color: '#0f172a', margin: '0 0 8px 0' }}>
            Platform Operator Isolation
          </h2>
          <p style={{ fontSize: '13px', color: '#64748b', margin: '0 0 20px 0', lineHeight: 1.5 }}>
            Platform operators can only access the Platform Control Plane and cannot enter individual school tenant workspaces.
          </p>
          <button
            type="button"
            onClick={handleLogout}
            style={{ backgroundColor: '#0f172a', color: '#ffffff', border: 'none', borderRadius: 8, padding: '9px 18px', fontSize: '13px', fontWeight: 600, cursor: 'pointer' }}
          >
            Sign Out
          </button>
        </div>
      </div>
    );
  }

  return (
    <div style={{ minHeight: '100vh', display: 'flex', backgroundColor: '#f8fafc', fontFamily: 'Inter, system-ui, -apple-system, sans-serif' }}>
      {/* Mobile Backdrop */}
      {isMobile && mobileSidebarOpen && (
        <div
          onClick={() => setMobileSidebarOpen(false)}
          style={{ position: 'fixed', inset: 0, backgroundColor: 'rgba(15, 23, 42, 0.4)', zIndex: 55 }}
        />
      )}

      {/* Left Global Sidebar */}
      <GlobalSidebar
        activeOrg={activeOrg}
        user={user}
        activeItemId={studentItem || 'dashboard'}
        isMobile={isMobile}
        mobileOpen={mobileSidebarOpen}
        onCloseMobile={() => setMobileSidebarOpen(false)}
      />

      {/* Right Main Area */}
      <div style={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column' }}>
        <WorkspaceTopbar
          activeOrg={activeOrg}
          user={user}
          onLogout={handleLogout}
          searchQuery={searchQuery}
          onSearchChange={setSearchQuery}
          isMobile={isMobile}
          onOpenMobileSidebar={() => setMobileSidebarOpen(true)}
        />

        {toastMsg && (
          <div
            style={{
              position: 'fixed',
              top: 20,
              right: 20,
              padding: '10px 18px',
              borderRadius: '8px',
              backgroundColor: '#0f172a',
              color: '#ffffff',
              fontSize: '13px',
              fontWeight: 500,
              zIndex: 100
            }}
          >
            {toastMsg}
          </div>
        )}

        <main style={{ flex: 1, padding: isMobile ? '18px 14px' : '24px 28px', maxWidth: '1360px', width: '100%', margin: '0 auto', boxSizing: 'border-box' }}>
          {studentItem ? (
            <StudentFieldsView activeOrg={activeOrg} user={user} item={studentItem} tenant={params.get('tenant')} />
          ) : (
            <OperationsDashboard activeOrg={activeOrg} user={user} onShowToast={showToast} />
          )}
        </main>
      </div>
    </div>
  );
}
