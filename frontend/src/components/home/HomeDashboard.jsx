'use client';

import React, { useState, useEffect } from 'react';
import HomeHeader from './HomeHeader';
import QuickActions from './QuickActions';
import ApplicationCard from './ApplicationCard';
import HomeFooter from './HomeFooter';
import AuthPage from '../AuthPage';
import { authService } from '../../services/authService';
import { platformService } from '../../services/platformService';
import { applicationService } from '../../services/applicationService';
import { getActiveTenantSlug, setActiveTenantId, setActiveTenantSlug, clearTenantContext } from '../../services/apiClient';
import {
  Building2,
  Users,
  GraduationCap,
  Calendar,
  Award,
  CreditCard,
  MessageSquare,
  Sliders,
  X,
  UserPlus,
  BookOpen,
  Book,
  BarChart3,
  ShieldCheck
} from 'lucide-react';

export default function HomeDashboard() {
  const [user, setUser] = useState(null);
  const [isHydrated, setIsHydrated] = useState(false);
  const [activeOrg, setActiveOrg] = useState(null);
  const [authorizedAppCodes, setAuthorizedAppCodes] = useState(null);
  const [notificationMsg, setNotificationMsg] = useState(null);
  const [isSidebarModalOpen, setIsSidebarModalOpen] = useState(false);

  // Pre-configured sidebar customizer options
  const [sidebarModules, setSidebarModules] = useState([
    { id: 'iam', name: 'Identity & Access (IAM)', enabled: true },
    { id: 'students', name: 'Staff & Student Records', enabled: true },
    { id: 'attendance', name: 'Attendance Management', enabled: true },
    { id: 'exams', name: 'Examinations & Results', enabled: true },
    { id: 'finance', name: 'Tuition Fee & Finance', enabled: true },
    { id: 'notices', name: 'Notices & Communication', enabled: true }
  ]);

  const loadData = async (currentUser) => {
    const isPlatformUser = Boolean(
      currentUser?.isSuperAdmin ||
      ['PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST', 'SUPPORT_ENGINEER', 'BILLING_OPERATIONS'].includes(
        (currentUser?.role || '').toUpperCase()
      )
    );
    if (isPlatformUser) {
      return;
    }

    try {
      // 1. Resolve requested tenant slug from URL search params (?tenant=xyz-school or ?slug=xyz-school)
      let requestedSlug = null;
      if (typeof window !== 'undefined') {
        const urlParams = new URLSearchParams(window.location.search);
        requestedSlug = urlParams.get('tenant') || urlParams.get('slug');
      }

      // 2. Resolve tenant strictly for the authenticated school user (never fall back to orgs[0])
      const userTenantSlug = requestedSlug || currentUser?.organizationSlug || getActiveTenantSlug();
      if (userTenantSlug) {
        const org = await platformService.getOrganizationBySlug(userTenantSlug);
        if (org) {
          setActiveOrg(org);
          setActiveTenantId(org.id);
          setActiveTenantSlug(org.slug);
          try {
            const ent = await applicationService.getUserEntitlements({ orgId: org.id, orgSlug: org.slug });
            if (ent && Array.isArray(ent.applications)) {
              const authCodes = ent.applications
                .filter((a) => Boolean(a.isAuthorized))
                .map((a) => a.code);
              setAuthorizedAppCodes(authCodes);
            } else {
              setAuthorizedAppCodes([]);
            }
          } catch (_) {
            setAuthorizedAppCodes(Array.isArray(currentUser?.authorizedApplications) ? currentUser.authorizedApplications : []);
          }
        }
      }
    } catch (err) {
      console.debug('Failed to fetch organization context:', err?.message);
    }
  };

  useEffect(() => {
    const currentUser = authService.getCurrentUser();
    setUser(currentUser);
    setIsHydrated(true);

    if (currentUser) {
      loadData(currentUser);
    }

    // Auto-refresh when tab gains focus or tenant feature flags updated in another tab/window
    const handleFocus = () => {
      const u = authService.getCurrentUser();
      if (u) loadData(u);
    };

    const handleStorage = (e) => {
      if (e.key === 'tenant_updated' || e.key === 'active_tenant_slug') {
        const u = authService.getCurrentUser();
        if (u) loadData(u);
      }
    };

    window.addEventListener('focus', handleFocus);
    window.addEventListener('storage', handleStorage);
    return () => {
      window.removeEventListener('focus', handleFocus);
      window.removeEventListener('storage', handleStorage);
    };
  }, []);

  const handleLogout = async () => {
    await authService.logout();
    setUser(null);
  };

  const showToast = (text) => {
    setNotificationMsg(text);
    setTimeout(() => setNotificationMsg(null), 3500);
  };

  const getGreeting = () => {
    const hour = new Date().getHours();
    if (hour < 12) return 'Good morning';
    if (hour < 17) return 'Good afternoon';
    return 'Good evening';
  };

  if (!isHydrated) {
    return (
      <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', backgroundColor: '#ffffff' }}>
        <div style={{ fontSize: '0.9rem', color: '#64748b', fontWeight: 500 }}>
          Loading My School Care workspace...
        </div>
      </div>
    );
  }

  if (!user) {
    return (
      <AuthPage
        onLoginSuccess={(auth) => {
          setUser(auth);
          loadData(auth);
        }}
      />
    );
  }

  const isPlatformOperator = Boolean(
    user?.isSuperAdmin ||
    ['PLATFORM_SUPER_ADMIN', 'ONBOARDING_SPECIALIST', 'SUPPORT_ENGINEER', 'BILLING_OPERATIONS'].includes(
      (user?.role || '').toUpperCase()
    )
  );

  if (isPlatformOperator) {
    return (
      <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', backgroundColor: '#f8fafc', padding: 24, fontFamily: 'Inter, system-ui, sans-serif' }}>
        <div style={{ maxWidth: 460, textAlign: 'center', background: '#ffffff', padding: 32, borderRadius: 12, border: '1px solid #e2e8f0' }}>
          <h2 style={{ fontSize: '1.15rem', fontWeight: 700, color: '#0f172a', margin: '0 0 8px 0' }}>
            Platform Operator Isolation
          </h2>
          <p style={{ fontSize: '13px', color: '#64748b', margin: '0 0 20px 0', lineHeight: 1.5 }}>
            Platform Operators can only access the Platform Control Console and cannot enter school tenant workspaces.
          </p>
          <div style={{ display: 'flex', gap: 10, justifyContent: 'center' }}>
            <a
              href="/platform"
              style={{ backgroundColor: '#172b4d', color: '#ffffff', borderRadius: 6, padding: '9px 18px', fontSize: '13px', fontWeight: 600, textDecoration: 'none' }}
            >
              Go to Platform Console
            </a>
            <button
              type="button"
              onClick={handleLogout}
              style={{ backgroundColor: '#ffffff', color: '#334155', border: '1px solid #cbd5e1', borderRadius: 6, padding: '9px 18px', fontSize: '13px', fontWeight: 600, cursor: 'pointer' }}
            >
              Sign Out
            </button>
          </div>
        </div>
      </div>
    );
  }

  const isSuperAdmin = false;

  const activeTenantSlug = activeOrg?.slug || user?.organizationSlug || '';
  const orgName = activeOrg?.name || user?.organizationName || 'School Workspace';
  const affiliation = activeOrg?.affiliationBoard || 'ICSE / IB';
  const userFull = user?.fullName || user?.username || 'Staff Member';
  const roleDisplay = (user?.role === 'SCHOOL_ADMIN' || user?.role === 'ADMIN')
    ? 'Principal'
    : user?.role || 'Staff';

  // Master Platform Application Catalog (11 modular business capabilities)
  const MASTER_APPLICATIONS = [
    {
      id: 'app-iam',
      code: 'IAM_GOVERNANCE',
      title: 'Identity & Access (IAM)',
      description: 'Manage institutional roles, permissions, staff directories and departmental access visibility.',
      icon: ShieldCheck,
      iconColor: '#16a34a', // Emerald green
      iconBg: '#dcfce7',
      route: `/${activeTenantSlug}/admin`,
      category: 'Governance'
    },
    {
      id: 'app-students',
      code: 'STUDENT_MANAGEMENT',
      title: 'Student Management',
      description: 'Enrolled student profiles, admission intake queues, class directories and enrollment records.',
      icon: GraduationCap,
      iconColor: '#6d28d9', // Deep Purple
      iconBg: '#ede9fe',
      route: '/workspace',
      category: 'Academics'
    },
    {
      id: 'app-admissions',
      code: 'ADMISSIONS',
      title: 'Admissions & Registration',
      description: 'Online registration, prospect tracking, application approvals, and document validation flows.',
      icon: UserPlus,
      iconColor: '#0284c7', // Sky Blue
      iconBg: '#e0f2fe',
      route: `/${activeTenantSlug}/admin`,
      category: 'Academics'
    },
    {
      id: 'app-staff',
      code: 'STAFF_MANAGEMENT',
      title: 'Staff Management',
      description: 'Faculty and employee directory, departmental assignments, and institutional credentials.',
      icon: Users,
      iconColor: '#059669', // Emerald
      iconBg: '#d1fae5',
      route: `/${activeTenantSlug}/admin`,
      category: 'Governance'
    },
    {
      id: 'app-academics',
      code: 'ACADEMIC_MANAGEMENT',
      title: 'Academic Management',
      description: 'Classrooms, course structures, section allocations, subject syllabi, and teacher timetables.',
      icon: BookOpen,
      iconColor: '#2563eb', // Royal Blue
      iconBg: '#dbeafe',
      route: `/${activeTenantSlug}/admin`,
      category: 'Academics'
    },
    {
      id: 'app-attendance',
      code: 'ATTENDANCE',
      title: 'Attendance Management',
      description: 'Daily student roll call by section, staff attendance logs, and monthly compliance reports.',
      icon: Calendar,
      iconColor: '#9333ea', // Fuchsia / Purple
      iconBg: '#fae8ff',
      route: `/${activeTenantSlug}/admin`,
      category: 'Operations'
    },
    {
      id: 'app-finance',
      code: 'FEES_FINANCE',
      title: 'Tuition Fee & Finance',
      description: 'Fee installment schedules, online payment collections, concession records and billing statements.',
      icon: CreditCard,
      iconColor: '#0284c7', // Sky Blue
      iconBg: '#e0f2fe',
      route: `/${activeTenantSlug}/admin`,
      category: 'Finance'
    },
    {
      id: 'app-examination',
      code: 'EXAMINATIONS',
      title: 'Examinations & Results',
      description: 'Term examination scheduling, grade entry books, marks moderation and digital report cards.',
      icon: Award,
      iconColor: '#ea580c', // Orange
      iconBg: '#ffedd5',
      route: `/${activeTenantSlug}/admin`,
      category: 'Academics'
    },
    {
      id: 'app-library',
      code: 'LIBRARY',
      title: 'Library Management',
      description: 'Book inventory catalog, ISBN scanning, member issuance tracking, and late return penalties.',
      icon: Book,
      iconColor: '#d97706', // Amber
      iconBg: '#fef3c7',
      route: `/${activeTenantSlug}/admin`,
      category: 'Operations'
    },
    {
      id: 'app-communication',
      code: 'COMMUNICATION',
      title: 'Notices & Communication',
      description: 'Broadcast circulars, parent notifications, emergency school alerts and event announcements.',
      icon: MessageSquare,
      iconColor: '#4f46e5', // Indigo
      iconBg: '#e0e7ff',
      route: `/${activeTenantSlug}/admin`,
      category: 'Operations'
    },
    {
      id: 'app-reports',
      code: 'REPORTS_ANALYTICS',
      title: 'Reports & Analytics',
      description: 'Audited executive analytics across attendance trends, fee realizations, and academic scores.',
      icon: BarChart3,
      iconColor: '#db2777', // Rose Pink
      iconBg: '#fce7f3',
      route: `/${activeTenantSlug}/admin`,
      category: 'Governance'
    }
  ];

  // Dynamically resolve user-authorized applications (Platform Flag n School Flag n User Effective Permissions)
  const effectiveAuthorizedSet = new Set(
    Array.isArray(authorizedAppCodes)
      ? authorizedAppCodes
      : Array.isArray(user?.authorizedApplications)
      ? user.authorizedApplications
      : []
  );

  const visibleApplications = MASTER_APPLICATIONS.filter((app) => {
    // Strict fail-closed visibility: show only applications explicitly authorized for this user in this tenant
    return effectiveAuthorizedSet.has(app.code);
  });

  return (
    <div style={{ minHeight: '100vh', backgroundColor: '#ffffff', color: '#0f172a', display: 'flex', flexDirection: 'column', width: '100%', fontFamily: 'Inter, system-ui, -apple-system, sans-serif' }}>
      {/* Toast Notification */}
      {notificationMsg && (
        <div
          style={{
            position: 'fixed',
            top: 24,
            right: 24,
            padding: '12px 20px',
            borderRadius: '8px',
            backgroundColor: '#0f172a',
            color: '#ffffff',
            fontWeight: 500,
            fontSize: '13px',
            boxShadow: '0 10px 15px -3px rgba(0, 0, 0, 0.1)',
            zIndex: 1000
          }}
        >
          {notificationMsg}
        </div>
      )}

      {/* Top Header matching Reference: School-Scoped Navbar without competitor dropdown */}
      <HomeHeader
        user={user}
        onLogout={handleLogout}
        onShowToast={showToast}
        activeOrg={activeOrg}
        currentRole={roleDisplay}
        isSuperAdmin={isSuperAdmin}
      />

      {/* Main Content Area */}
      <main
        style={{
          width: '100%',
          maxWidth: '1440px',
          margin: '0 auto',
          padding: '32px clamp(16px, 3vw, 48px)',
          flex: 1
        }}
      >
        {/* Banner Hero Card matching Reference Image 1 */}
        <section
          style={{
            marginBottom: '32px',
            backgroundColor: '#ffffff',
            border: '1px solid #e2e8f0',
            borderRadius: '14px',
            padding: '24px 28px',
            boxShadow: '0 1px 3px rgba(15, 23, 42, 0.02)',
            display: 'flex',
            alignItems: 'flex-start',
            justifyContent: 'space-between',
            flexWrap: 'wrap',
            gap: '16px'
          }}
        >
          <div>
            {/* Top Metadata Line in Purple/Indigo matching Reference */}
            <div
              style={{
                fontSize: '12px',
                fontWeight: 600,
                color: '#4f46e5',
                marginBottom: '6px',
                letterSpacing: '0.01em'
              }}
            >
              2026–2027 · {affiliation} · Signed in as {userFull} ({roleDisplay})
            </div>

            {/* Main Greeting Heading */}
            <h1
              style={{
                fontSize: 'clamp(1.5rem, 2.3vw, 1.85rem)',
                fontWeight: 800,
                color: '#0f172a',
                margin: '0 0 8px 0',
                letterSpacing: '-0.025em'
              }}
            >
              {getGreeting()}, {orgName}
            </h1>

            {/* Subtitle */}
            <p style={{ fontSize: '14px', color: '#64748b', margin: 0, lineHeight: 1.5, maxWidth: '780px' }}>
              Welcome to My School Care. Your connected school management workspace — launch an application below or open your configured sidebar workspace.
            </p>
          </div>

          {/* Right Controls inside Hero Banner */}
          <div style={{ display: 'flex', alignItems: 'center', gap: '10px', flexWrap: 'wrap' }}>
            {/* Workspace Badge */}
            <div
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: '8px',
                backgroundColor: '#ffffff',
                border: '1px solid #e2e8f0',
                borderRadius: '8px',
                padding: '7px 14px',
                fontSize: '13px',
                color: '#64748b'
              }}
            >
              <Building2 size={15} color="#4f46e5" />
              <span>
                Workspace: <strong style={{ color: '#0f172a', fontWeight: 600 }}>{activeTenantSlug}</strong>
              </span>
            </div>

            {/* Customize Sidebar Button */}
            <button
              type="button"
              onClick={() => setIsSidebarModalOpen(true)}
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: '8px',
                backgroundColor: '#f5f3ff',
                border: '1px solid #e0e7ff',
                borderRadius: '8px',
                padding: '7px 16px',
                fontSize: '13px',
                fontWeight: 600,
                color: '#4f46e5',
                cursor: 'pointer',
                transition: 'all 0.15s ease'
              }}
              onMouseEnter={(e) => {
                e.currentTarget.style.backgroundColor = '#ede9fe';
                e.currentTarget.style.borderColor = '#c7d2fe';
              }}
              onMouseLeave={(e) => {
                e.currentTarget.style.backgroundColor = '#f5f3ff';
                e.currentTarget.style.borderColor = '#e0e7ff';
              }}
            >
              <Sliders size={15} color="#4f46e5" />
              <span>Customize Sidebar</span>
            </button>
          </div>
        </section>

        {/* Quick Actions Row matching Reference Image 1 */}
        <QuickActions
          role={roleDisplay}
          activeTenantSlug={activeTenantSlug}
          onShowToast={showToast}
          onOpenSidebarCustomizer={() => setIsSidebarModalOpen(true)}
        />

        {/* Your Applications Section matching Reference Image 1 */}
        <section style={{ marginBottom: '48px' }}>
          {/* Header Row with Exact Reference Text */}
          <div
            style={{
              display: 'flex',
              alignItems: 'flex-start',
              justifyContent: 'space-between',
              marginBottom: '20px',
              flexWrap: 'wrap',
              gap: '12px'
            }}
          >
            <div>
              <h2 style={{ fontSize: '1.15rem', fontWeight: 700, color: '#0f172a', margin: '0 0 6px 0' }}>
                Your Applications
              </h2>
              <p style={{ fontSize: '13px', color: '#64748b', margin: 0 }}>
                Choose an application to open inside your school workspace. Access reflects your tenant plan, role permissions, and sidebar settings.
              </p>
            </div>

            {/* Dynamic Application Counter */}
            <div style={{ fontSize: '13px', color: '#64748b', fontWeight: 500, alignSelf: 'center' }}>
              {visibleApplications.length} of {MASTER_APPLICATIONS.length} applications accessible
            </div>
          </div>

          {/* 3-Column Responsive Grid matching Reference */}
          <div
            style={{
              display: 'grid',
              gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))',
              gap: '18px'
            }}
          >
            {visibleApplications.map((app) => (
              <ApplicationCard key={app.id} application={app} />
            ))}
          </div>
        </section>
      </main>

      {/* Footer */}
      <HomeFooter />

      {/* Interactive Customize Sidebar Modal */}
      {isSidebarModalOpen && (
        <div
          style={{
            position: 'fixed',
            inset: 0,
            backgroundColor: 'rgba(15, 23, 42, 0.45)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            zIndex: 100,
            padding: 16
          }}
        >
          <div
            style={{
              backgroundColor: '#ffffff',
              borderRadius: '12px',
              border: '1px solid #e2e8f0',
              width: '100%',
              maxWidth: 480,
              boxShadow: '0 20px 25px -5px rgba(0, 0, 0, 0.1)',
              overflow: 'hidden'
            }}
          >
            <div
              style={{
                padding: '16px 20px',
                borderBottom: '1px solid #e2e8f0',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between'
              }}
            >
              <div>
                <h3 style={{ fontSize: '15px', fontWeight: 700, color: '#0f172a', margin: 0 }}>
                  Customize Workspace Sidebar
                </h3>
                <p style={{ fontSize: '12px', color: '#64748b', margin: '2px 0 0 0' }}>
                  Enable or toggle navigation modules for {orgName}
                </p>
              </div>
              <button
                type="button"
                onClick={() => setIsSidebarModalOpen(false)}
                style={{
                  background: 'none',
                  border: 'none',
                  color: '#94a3b8',
                  cursor: 'pointer',
                  padding: 4
                }}
              >
                <X size={18} />
              </button>
            </div>

            <div style={{ padding: '16px 20px', display: 'flex', flexDirection: 'column', gap: 10 }}>
              {sidebarModules.map((mod) => (
                <label
                  key={mod.id}
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    padding: '10px 14px',
                    borderRadius: '8px',
                    backgroundColor: mod.enabled ? '#f5f3ff' : '#f8fafc',
                    border: mod.enabled ? '1px solid #c7d2fe' : '1px solid #e2e8f0',
                    cursor: 'pointer',
                    transition: 'all 0.15s ease'
                  }}
                >
                  <span style={{ fontSize: '13px', fontWeight: 500, color: mod.enabled ? '#4338ca' : '#64748b' }}>
                    {mod.name}
                  </span>
                  <input
                    type="checkbox"
                    checked={mod.enabled}
                    onChange={() => {
                      setSidebarModules(
                        sidebarModules.map((m) =>
                          m.id === mod.id ? { ...m, enabled: !m.enabled } : m
                        )
                      );
                    }}
                    style={{ accentColor: '#4f46e5', width: 16, height: 16 }}
                  />
                </label>
              ))}
            </div>

            <div
              style={{
                padding: '12px 20px',
                borderTop: '1px solid #e2e8f0',
                backgroundColor: '#f8fafc',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'flex-end',
                gap: 10
              }}
            >
              <button
                type="button"
                onClick={() => setIsSidebarModalOpen(false)}
                style={{
                  padding: '7px 14px',
                  borderRadius: '6px',
                  border: '1px solid #cbd5e1',
                  backgroundColor: '#ffffff',
                  fontSize: '12px',
                  fontWeight: 600,
                  color: '#475569',
                  cursor: 'pointer'
                }}
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  setIsSidebarModalOpen(false);
                  showToast('Sidebar modules configuration saved successfully');
                }}
                style={{
                  padding: '7px 16px',
                  borderRadius: '6px',
                  border: 'none',
                  backgroundColor: '#4f46e5',
                  fontSize: '12px',
                  fontWeight: 600,
                  color: '#ffffff',
                  cursor: 'pointer'
                }}
              >
                Save Preferences
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
