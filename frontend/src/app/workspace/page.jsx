'use client';

import React, { Suspense, useState, useEffect } from 'react';
import { useRouter, useSearchParams } from 'next/navigation';
import GlobalSidebar from '../../components/workspace/GlobalSidebar';
import WorkspaceTopbar from '../../components/workspace/WorkspaceTopbar';
import OperationsDashboard from '../../components/workspace/OperationsDashboard';
import StudentFieldsView from '../../components/students/StudentFieldsView';
import AuthPage from '../../components/AuthPage';
import { authService } from '../../services/authService';
import { useWorkspaceAccess } from '../../hooks/useWorkspaceAccess';

export default function WorkspacePage() {
  return <Suspense fallback={null}><Workspace /></Suspense>;
}

function Workspace() {
  const router = useRouter();
  const params = useSearchParams();
  const tenant = params.get('tenant') || params.get('slug');
  const view = params.get('view');
  const studentItem = params.get('module') !== 'students' ? null
    : view === 'overview' ? 'student-overview' : ['completion', 'custom-fields'].includes(view) ? view : 'all-students';
  const { user, setUser, isHydrated, isPlatformOperator, activeOrg, isUnavailable } = useWorkspaceAccess(tenant);
  const [isMobile, setIsMobile] = useState(false);
  const [mobileSidebarOpen, setMobileSidebarOpen] = useState(false);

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
      <AuthPage onLoginSuccess={setUser} />
    );
  }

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

  if (isUnavailable) {
    return <main role="alert">Workspace unavailable. <a href="/">Return home</a></main>;
  }
  if (!activeOrg) return <main role="status">Loading workspace…</main>;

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
          isMobile={isMobile}
          onOpenMobileSidebar={() => setMobileSidebarOpen(true)}
        />

        <main style={{ flex: 1, padding: isMobile ? '18px 14px' : '24px 28px', maxWidth: '1360px', width: '100%', margin: '0 auto', boxSizing: 'border-box' }}>
          {studentItem ? (
            <StudentFieldsView activeOrg={activeOrg} user={user} item={studentItem} tenant={tenant}
              isAdding={view === 'add'} statusFilter={params.get('status')} classFilter={params.get('class')} />
          ) : (
            <OperationsDashboard activeOrg={activeOrg} user={user} />
          )}
        </main>
      </div>
    </div>
  );
}
