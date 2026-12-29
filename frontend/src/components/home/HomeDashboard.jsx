'use client';

import React, { useState } from 'react';
import HomeHeader from './HomeHeader';
import QuickActions from './QuickActions';
import ApplicationCard from './ApplicationCard';
import HomeFooter from './HomeFooter';
import AuthPage from '../AuthPage';
import { authService } from '../../services/authService';
import { useWorkspaceAccess } from '../../hooks/useWorkspaceAccess';
import { getVisibleWorkspaceModules } from '../../config/workspaceNavigation';
import { formatLabel } from '../../utils/formatLabel';
import {
  Building2,
  Users,
  GraduationCap,
  Calendar,
  Award,
  CreditCard,
  MessageSquare,
  UserPlus,
  BookOpen,
  Book,
  BarChart3,
  ShieldCheck
} from 'lucide-react';

export default function HomeDashboard() {
  const params = typeof window !== 'undefined' && new URLSearchParams(window.location.search);
  const { user, setUser, isHydrated, activeOrg, isPlatformOperator, isUnavailable } =
    useWorkspaceAccess(params && (params.get('tenant') || params.get('slug')));
  const [notificationMsg, setNotificationMsg] = useState(null);

  const handleLogout = async () => {
    await authService.logout();
    setUser(null);
  };

  const showToast = (text) => {
    setNotificationMsg(text);
    setTimeout(() => setNotificationMsg(null), 3500);
  };

  if (!isHydrated) {
    return (
      <div style={{ minHeight: '100vh', display: 'flex', alignItems: 'center', justifyContent: 'center', backgroundColor: '#ffffff' }}>
        <div style={{ fontSize: '0.9rem', color: '#64748b', fontWeight: 500 }}>
          Loading My Edu Care…
        </div>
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

  if (isUnavailable) return <main role="alert">Workspace unavailable. <button onClick={handleLogout}>Sign out</button></main>;
  if (!activeOrg) return <main role="status">Loading workspace…</main>;
  const studentItems = getVisibleWorkspaceModules(activeOrg, user).find(mod => mod.code === 'STUDENT_MANAGEMENT')?.items || [];
  const isSuperAdmin = false;

  const activeTenantSlug = activeOrg?.slug || user?.organizationSlug || '';
  const orgName = activeOrg?.name || user?.organizationName || 'School Workspace';
  const userFull = user?.fullName || user?.username || 'Staff Member';
  const roleDisplay = (user?.role === 'SCHOOL_ADMIN' || user?.role === 'ADMIN')
    ? 'Principal'
    : formatLabel(user?.role || 'Staff');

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
      description: studentItems.map(item => item.label).join(' · '),
      icon: GraduationCap,
      iconColor: '#0369a1',
      iconBg: '#e0f2fe',
      route: studentItems[0]?.hrefResolver(activeTenantSlug),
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
      route: '/workspace?module=admissions',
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
      route: '/workspace?module=staff',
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
      route: '/workspace?module=academics',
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
      route: '/workspace?module=attendance',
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
      route: '/workspace?module=fees',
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
      route: '/workspace?module=examinations',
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
      route: '/workspace?module=library',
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
      route: `/${activeTenantSlug}/communication`,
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
      route: '/workspace?module=reports',
      category: 'Governance'
    }
  ];

  // Dynamically resolve user-authorized applications (Platform Flag n School Flag n User Effective Permissions)
  const effectiveAuthorizedSet = new Set(user.authorizedApplications);

  const visibleApplications = MASTER_APPLICATIONS.filter((app) => {
    // Strict fail-closed visibility: show only applications explicitly authorized for this user in this tenant
    return app.code === 'STUDENT_MANAGEMENT' ? studentItems.length > 0 : effectiveAuthorizedSet.has(app.code);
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
              {userFull} · {roleDisplay}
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
              {orgName}
            </h1>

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
          </div>
        </section>

        {/* Quick Actions Row matching Reference Image 1 */}
        {visibleApplications.length > 0 && <QuickActions activeTenantSlug={activeTenantSlug} studentItems={studentItems} />}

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
                Applications
              </h2>
              {!visibleApplications.length && <p>No applications assigned.</p>}
            </div>

            {/* Dynamic Application Counter */}
            <div style={{ fontSize: '13px', color: '#64748b', fontWeight: 500, alignSelf: 'center' }}>
              {visibleApplications.length}
            </div>
          </div>

          {/* 3-Column Responsive Grid matching Reference */}
          <div
            style={{
              display: 'grid',
              gridTemplateColumns: 'repeat(auto-fit, minmax(min(100%, 320px), 1fr))',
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
    </div>
  );
}
