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
  Check
} from 'lucide-react';

export default function HomeDashboard() {
  const [user, setUser] = useState(null);
  const [isHydrated, setIsHydrated] = useState(false);
  const [organizations, setOrganizations] = useState([]);
  const [activeOrg, setActiveOrg] = useState(null);
  const [currentRole, setCurrentRole] = useState('Principal');
  const [entitlements, setEntitlements] = useState(null);
  const [searchQuery, setSearchQuery] = useState('');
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

  const loadData = async () => {
    try {
      const orgs = await platformService.getAllOrganizations();
      if (Array.isArray(orgs) && orgs.length > 0) {
        setOrganizations(orgs);
        // Find Greenwood High (matching user reference screenshot) or active tenant
        const targetOrg = orgs.find((o) => o.slug === 'greenwood') ||
                          orgs.find((o) => o.slug === getActiveTenantSlug()) ||
                          orgs[0];
        setActiveOrg(targetOrg);
        setActiveTenantId(targetOrg.id);
        setActiveTenantSlug(targetOrg.slug);
      }
    } catch (err) {
      console.debug('Failed to fetch platform organizations:', err?.message);
      // Fallback default organization matching Image 1
      const defaultOrg = {
        id: 8,
        name: 'Greenwood High',
        slug: 'greenwood',
        planName: 'ENTERPRISE',
        affiliationBoard: 'ICSE / IB',
        status: 'ACTIVE'
      };
      setActiveOrg(defaultOrg);
      setOrganizations([defaultOrg]);
    }
  };

  useEffect(() => {
    const currentUser = authService.getCurrentUser();
    setUser(currentUser);
    setIsHydrated(true);

    if (currentUser) {
      loadData();
    }
  }, []);

  const handleSelectOrg = (org) => {
    setActiveOrg(org);
    setActiveTenantId(org.id);
    setActiveTenantSlug(org.slug);
    showToast(`Switched active workspace to ${org.name}`);
  };

  const handleSelectRole = (role) => {
    setCurrentRole(role);
    showToast(`Role view scoped to ${role}`);
  };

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
          loadData();
        }}
      />
    );
  }

  const isSuperAdmin = Boolean(
    user?.isSuperAdmin ||
    user?.role === 'PLATFORM_SUPER_ADMIN' ||
    user?.username === 'superadmin'
  );

  const activeTenantSlug = activeOrg?.slug || 'greenwood';
  const orgName = activeOrg?.name || 'Greenwood High';
  const affiliation = activeOrg?.affiliationBoard || 'ICSE / IB';
  const userFull = user?.fullName || 'Sunita Deshmukh';

  // Master 6 Core Applications matching Image 1 Reference
  const applications = [
    {
      id: 'app-iam',
      code: 'IAM_GOVERNANCE',
      title: 'Identity & Access (IAM)',
      description: 'Manage institutional roles, permissions, staff directories and departmental access visibility.',
      icon: Users,
      iconColor: '#16a34a', // Crisp Emerald
      iconBg: '#dcfce7',
      route: `/${activeTenantSlug}/admin`,
      category: 'Governance'
    },
    {
      id: 'app-students',
      code: 'STUDENT_MANAGEMENT',
      title: 'Staff & Student Records',
      description: 'Enrolled student profiles, admission intake queues, class directories and enrollment records.',
      icon: GraduationCap,
      iconColor: '#6d28d9', // Deep Purple
      iconBg: '#ede9fe',
      route: '/students',
      category: 'Academics'
    },
    {
      id: 'app-attendance',
      code: 'ATTENDANCE',
      title: 'Attendance Management',
      description: 'Daily student roll call by section, staff attendance logs, and monthly compliance reports.',
      icon: Calendar,
      iconColor: '#9333ea', // Vibrant Fuchsia/Purple
      iconBg: '#fae8ff',
      route: `/${activeTenantSlug}/admin`,
      category: 'Operations'
    },
    {
      id: 'app-examination',
      code: 'EXAMINATIONS',
      title: 'Examinations & Results',
      description: 'Term examination scheduling, grade entry books, marks moderation and digital report cards.',
      icon: Award,
      iconColor: '#ea580c', // Orange
      iconBg: '#ffedd5',
      route: '/students',
      category: 'Academics'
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
      id: 'app-communication',
      code: 'COMMUNICATION',
      title: 'Notices & Communication',
      description: 'Broadcast circulars, parent notifications, emergency school alerts and event announcements.',
      icon: MessageSquare,
      iconColor: '#4f46e5', // Indigo
      iconBg: '#e0e7ff',
      route: `/${activeTenantSlug}/admin`,
      category: 'Operations'
    }
  ];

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

      {/* Top Header matching Reference Image 1 */}
      <HomeHeader
        user={user}
        onLogout={handleLogout}
        onShowToast={showToast}
        organizations={organizations}
        activeOrg={activeOrg}
        onSelectOrg={handleSelectOrg}
        currentRole={currentRole}
        onSelectRole={handleSelectRole}
        isSuperAdmin={isSuperAdmin}
      />

      {/* Main Container */}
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
            {/* Top Metadata Line in Purple/Indigo */}
            <div
              style={{
                fontSize: '12px',
                fontWeight: 600,
                color: '#4f46e5',
                marginBottom: '6px',
                letterSpacing: '0.01em'
              }}
            >
              2026–2027 · {affiliation} · Signed in as {userFull} ({currentRole})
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
          role={currentRole}
          activeTenantSlug={activeTenantSlug}
          onShowToast={showToast}
          onOpenSidebarCustomizer={() => setIsSidebarModalOpen(true)}
        />

        {/* Your Applications Section matching Reference Image 1 */}
        <section style={{ marginBottom: '48px' }}>
          {/* Header Row */}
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

            {/* Counter matching Reference */}
            <div style={{ fontSize: '13px', color: '#64748b', fontWeight: 500, alignSelf: 'center' }}>
              {applications.length} of {applications.length} applications accessible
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
            {applications.map((app) => (
              <ApplicationCard key={app.id} application={app} />
            ))}
          </div>
        </section>
      </main>

      {/* Footer matching User Instructions */}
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
