'use client';

import React, { useState, useEffect, Suspense } from 'react';
import { useParams, useRouter, useSearchParams } from 'next/navigation';
import Link from 'next/link';
import GlobalSidebar from '../../../components/workspace/GlobalSidebar';
import WorkspaceTopbar from '../../../components/workspace/WorkspaceTopbar';
import CommunicationWorkspaceView from '../../../components/communication/CommunicationWorkspaceView';
import AuthPage from '../../../components/AuthPage';
import { platformService } from '../../../services/platformService';
import { authService } from '../../../services/authService';
import { applicationService } from '../../../services/applicationService';
import { setActiveTenantId, setActiveTenantSlug } from '../../../services/apiClient';
import { ShieldCheck, RotateCw } from 'lucide-react';

const PLATFORM_ROLES = ['PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST', 'SUPPORT_ENGINEER', 'BILLING_OPERATIONS'];
const shell = { minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', backgroundColor: '#f8fafc', padding: 24 };
const panel = { maxWidth: 480, textAlign: 'center', background: '#ffffff', padding: 32, borderRadius: 12, border: '1px solid #e2e8f0' };
const linkBtn = { padding: '9px 18px', borderRadius: 8, backgroundColor: '#4f46e5', color: '#ffffff', textDecoration: 'none', fontSize: '13px', fontWeight: 600 };

function GuardCard({ title, children, action }) {
  return (
    <div style={shell}>
      <div style={panel}>
        <div style={{ width: 52, height: 52, borderRadius: '50%', backgroundColor: '#fff1f2', display: 'flex', alignItems: 'center', justifyContent: 'center', margin: '0 auto 16px' }}>
          <ShieldCheck size={28} color="#e11d48" />
        </div>
        <h2 style={{ fontSize: '1.15rem', fontWeight: 700, color: '#0f172a', marginBottom: 8 }}>{title}</h2>
        <p style={{ fontSize: '13px', color: '#64748b', marginBottom: 20, lineHeight: 1.5 }}>{children}</p>
        {action}
      </div>
    </div>
  );
}

function CommunicationPageContent() {
  const params = useParams();
  const router = useRouter();
  const searchParams = useSearchParams();
  const slug = params?.slug;
  const activeTab = searchParams?.get('tab') || 'announcements';

  const [currentUser, setCurrentUser] = useState(null);
  const [isHydrated, setIsHydrated] = useState(false);
  const [organization, setOrganization] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [toast, setToast] = useState(null);
  const [searchQuery, setSearchQuery] = useState('');
  const [isMobile, setIsMobile] = useState(false);
  const [mobileSidebarOpen, setMobileSidebarOpen] = useState(false);

  const showToast = (text, type = 'success') => {
    setToast({ text, type });
    setTimeout(() => setToast(null), 4000);
  };

  useEffect(() => {
    const onResize = () => {
      const mobile = window.innerWidth < 900;
      setIsMobile(mobile);
      if (!mobile) setMobileSidebarOpen(false);
    };
    onResize();
    window.addEventListener('resize', onResize);
    return () => window.removeEventListener('resize', onResize);
  }, []);

  useEffect(() => {
    const user = authService.getCurrentUser();
    setCurrentUser(user);
    setIsHydrated(true);
    if (!user) {
      setLoading(false);
      return undefined;
    }
    if (!slug) return undefined;
    if (user.organizationSlug && user.organizationSlug !== slug) {
      setLoading(false);
      return undefined;
    }

    let alive = true;
    (async () => {
      setLoading(true);
      setError('');
      try {
        const org = await platformService.getOrganizationBySlug(slug);
        if (!alive) return;
        setOrganization(org);
        setActiveTenantId(org.id);
        setActiveTenantSlug(org.slug);
        try {
          const ent = await applicationService.getUserEntitlements({ orgId: org.id });
          if (alive && ent && Array.isArray(ent.effectivePermissions)) {
            const updated = authService.updateCurrentUser({
              permissions: ent.effectivePermissions,
              authorizedApplications: (ent.applications || []).filter((a) => a.isAuthorized).map((a) => a.code)
            });
            if (updated) setCurrentUser(updated);
          }
        } catch {
          // Fall back to the permissions already stored on the session.
        }
      } catch (err) {
        if (alive) setError(err.message || `Unable to load school with slug "${slug}".`);
      } finally {
        if (alive) setLoading(false);
      }
    })();
    return () => { alive = false; };
  }, [slug]);

  const handleLogout = async () => {
    await authService.logout();
    setCurrentUser(null);
    router.push('/');
  };

  if (!isHydrated) {
    return (
      <div style={shell}>
        <RotateCw size={24} color="#4f46e5" className="spin" />
      </div>
    );
  }

  if (!currentUser) {
    return <AuthPage onLoginSuccess={(auth) => { setCurrentUser(auth); showToast(`Authenticated as ${auth.fullName || auth.username}`); }} />;
  }

  const isPlatformOperator = Boolean(currentUser.isSuperAdmin || PLATFORM_ROLES.includes((currentUser.role || '').toUpperCase()));
  if (isPlatformOperator) {
    return (
      <GuardCard title="Platform Operator Isolation" action={<Link href="/platform" style={linkBtn}>Go to Platform Console</Link>}>
        Platform Operators cannot enter individual school workspaces. Use the Platform Control Console instead.
      </GuardCard>
    );
  }

  if (currentUser.organizationSlug && currentUser.organizationSlug !== slug) {
    return (
      <GuardCard title="Strict Tenant Isolation Guard" action={<Link href={`/${currentUser.organizationSlug}/communication`} style={linkBtn}>Go to My School</Link>}>
        You are authenticated for <strong>{currentUser.organizationName || currentUser.organizationSlug}</strong> and cannot access <strong>{slug}</strong>.
      </GuardCard>
    );
  }

  return (
    <div style={{ minHeight: '100vh', display: 'flex', backgroundColor: '#f8fafc', fontFamily: 'Inter, system-ui, -apple-system, sans-serif' }}>
      {isMobile && mobileSidebarOpen && (
        <div onClick={() => setMobileSidebarOpen(false)} style={{ position: 'fixed', inset: 0, backgroundColor: 'rgba(15, 23, 42, 0.4)', zIndex: 55 }} />
      )}

      <GlobalSidebar
        activeOrg={organization}
        user={currentUser}
        activeItemId={`comm-${activeTab}`}
        onOpenCustomizeSidebar={() => showToast('Sidebar module visibility is managed by your school plan and role.')}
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

        {toast && (
          <div role="status" style={{ position: 'fixed', top: 20, right: 20, left: isMobile ? 20 : 'auto', padding: '10px 18px', borderRadius: 8, backgroundColor: toast.type === 'error' ? '#dc2626' : '#0f172a', color: '#ffffff', fontSize: 13, fontWeight: 500, zIndex: 100 }}>
            {toast.text}
          </div>
        )}

        <main style={{ flex: 1, padding: isMobile ? '18px 14px' : '24px 28px', maxWidth: 1360, width: '100%', margin: '0 auto', boxSizing: 'border-box' }}>
          {loading ? (
            <div style={{ backgroundColor: '#ffffff', border: '1px solid #e2e8f0', borderRadius: 12, padding: 32, textAlign: 'center', color: '#64748b', fontSize: 13 }}>
              Loading communication workspace...
            </div>
          ) : error ? (
            <div style={{ backgroundColor: '#fef2f2', border: '1px solid #fecaca', borderRadius: 12, padding: 20, color: '#b91c1c', fontSize: 13 }}>{error}</div>
          ) : (
            <CommunicationWorkspaceView organization={organization} user={currentUser} activeTab={activeTab} onShowToast={showToast} />
          )}
        </main>
      </div>
    </div>
  );
}

export default function CommunicationPage() {
  return (
    <Suspense fallback={<div style={{ minHeight: '100vh', backgroundColor: '#f8fafc' }} />}>
      <CommunicationPageContent />
    </Suspense>
  );
}
