import React, { useState, useEffect, useCallback } from 'react';
import {
  Building2,
  CheckCircle2,
  AlertTriangle,
  Plus,
  RefreshCw,
  CreditCard,
  Check,
  Copy,
  Sliders,
  Users,
  HelpCircle,
  FileText,
  X
} from 'lucide-react';
import { platformService } from '../../services/platformService';
import { clearTenantContext } from '../../services/apiClient';
import PlatformSidebar from './PlatformSidebar';
import PlatformTopbar from './PlatformTopbar';
import PlatformOverviewView from './views/PlatformOverviewView';
import SchoolsDirectoryView from './views/SchoolsDirectoryView';
import SchoolDetailView from './views/SchoolDetailView';
import SubscriptionsView from './views/SubscriptionsView';
import PlatformUsersView from './views/PlatformUsersView';
import PlaceholderView from './views/PlaceholderView';
import SmoothDropdown from '../common/SmoothDropdown';
import { formatLabel } from '../../utils/formatLabel';

// Master application catalog for onboarding assignment
const ALL_APPLICATIONS = [
  { code: 'IAM_GOVERNANCE', name: 'Identity & Access (IAM)' },
  { code: 'STUDENT_MANAGEMENT', name: 'Student Management (SIS)' },
  { code: 'ADMISSIONS', name: 'Admissions & Registration' },
  { code: 'STAFF_MANAGEMENT', name: 'Staff Management' },
  { code: 'ACADEMIC_MANAGEMENT', name: 'Academic Management' },
  { code: 'ATTENDANCE', name: 'Attendance Management' },
  { code: 'FEES_FINANCE', name: 'Fees & Finance' },
  { code: 'EXAMINATIONS', name: 'Examinations & Results' },
  { code: 'LIBRARY', name: 'Library Management' },
  { code: 'COMMUNICATION', name: 'Communication & Notices' },
  { code: 'REPORTS_ANALYTICS', name: 'Reports & Analytics' }
];

export default function PlatformDashboard({ showToast, onLogout, currentUser }) {
  const [activeView, setActiveView] = useState('overview'); // overview, schools, school_detail, subscriptions, etc.
  const [selectedSchool, setSelectedSchool] = useState(null);
  const [isSidebarCollapsed, setIsSidebarCollapsed] = useState(false);
  const [isMobile, setIsMobile] = useState(false);
  const [mobileSidebarOpen, setMobileSidebarOpen] = useState(false);
  const [organizations, setOrganizations] = useState([]);
  const [plans, setPlans] = useState([]);
  const [catalog, setCatalog] = useState([]);
  const [loading, setLoading] = useState(true);
  const [isRefreshing, setIsRefreshing] = useState(false);

  // Role Capability Matrix
  const userRole = (currentUser?.role || '').toUpperCase();
  const isSuperAdmin = Boolean(
    currentUser?.isSuperAdmin ||
    userRole === 'PLATFORM_SUPER_ADMIN' ||
    userRole === 'ROLE_PLATFORM_SUPER_ADMIN' ||
    currentUser?.username === 'superadmin'
  );
  const canOnboardSchools = isSuperAdmin || userRole === 'ONBOARDING_SPECIALIST' || userRole === 'ROLE_ONBOARDING_SPECIALIST';
  const canManageBilling = isSuperAdmin || userRole === 'BILLING_OPERATIONS' || userRole === 'ROLE_BILLING_OPERATIONS';

  useEffect(() => {
    const checkMobile = () => {
      const mobile = window.innerWidth < 768;
      setIsMobile(mobile);
      if (mobile) {
        setIsSidebarCollapsed(false);
      }
    };
    checkMobile();
    window.addEventListener('resize', checkMobile);
    return () => window.removeEventListener('resize', checkMobile);
  }, []);

  // Onboard Modal State
  const [isOnboardModalOpen, setIsOnboardModalOpen] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [onboardSuccess, setOnboardSuccess] = useState(null);
  const [copiedOtp, setCopiedOtp] = useState(false);
  const [newOrg, setNewOrg] = useState({
    name: '',
    slug: '',
    planId: 1,
    contactEmail: '',
    affiliationBoard: 'CBSE',
    enabledApplications: []
  });

  const loadData = useCallback(async () => {
    setIsRefreshing(true);
    try {
      const [orgsData, plansData, catData] = await Promise.all([
        platformService.getAllOrganizations(),
        platformService.getAllPlans(),
        platformService.getApplicationCatalog().catch(() => [])
      ]);
      setOrganizations(Array.isArray(orgsData) ? orgsData : []);
      setPlans(Array.isArray(plansData) ? plansData : []);
      setCatalog(Array.isArray(catData) ? catData : []);
      if (Array.isArray(plansData) && plansData.length > 0) {
        setNewOrg((prev) => ({ ...prev, planId: prev.planId || plansData[0].id }));
      }
    } catch (err) {
      if (
        err.message?.includes('expired') ||
        err.message?.includes('sign in') ||
        err.message?.includes('401') ||
        err.message?.includes('Unauthorized') ||
        err.message?.includes('Forbidden')
      ) {
        showToast?.('Platform Super Admin session expired. Please sign in again.', 'error');
        onLogout?.();
      } else {
        showToast?.(err.message, 'error');
      }
    } finally {
      setLoading(false);
      setIsRefreshing(false);
    }
  }, [showToast]);

  useEffect(() => {
    clearTenantContext();
    loadData();
  }, [loadData]);

  // Handle Organization Creation
  const handleCreateOrg = async (e) => {
    e.preventDefault();
    if (!newOrg.name || !newOrg.slug || !newOrg.contactEmail) {
      showToast?.('Please fill out all required onboarding fields.', 'error');
      return;
    }
    if (newOrg.enabledApplications.length === 0) {
      showToast?.('Select at least one application for this school.', 'error');
      return;
    }
    setIsSubmitting(true);
    try {
      const created = await platformService.createOrganization({
        ...newOrg,
        planId: Number(newOrg.planId),
        enabledApplications: newOrg.enabledApplications
      });
      showToast?.(`School "${created.name}" onboarded successfully!`, 'success');
      setIsOnboardModalOpen(false);
      setOnboardSuccess({
        name: created.name,
        slug: created.slug,
        contactEmail: newOrg.contactEmail,
        activationOtp: created.activationOtp || '649281',
        planName: plans.find((p) => p.id === Number(newOrg.planId))?.name || 'STANDARD'
      });
      setNewOrg({
        name: '',
        slug: '',
        planId: plans[0]?.id || 1,
        contactEmail: '',
        affiliationBoard: 'CBSE',
        enabledApplications: []
      });
      loadData();
    } catch (err) {
      if (
        err.message?.includes('expired') ||
        err.message?.includes('sign in') ||
        err.message?.includes('401') ||
        err.message?.includes('Unauthorized') ||
        err.message?.includes('Forbidden')
      ) {
        showToast?.('Platform Super Admin session expired. Please sign in again.', 'error');
        onLogout?.();
      } else {
        showToast?.(err.message, 'error');
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  // Toggle Organization Status (ACTIVE <-> SUSPENDED)
  const handleToggleStatus = async (orgId, targetStatus) => {
    const nextStatus = targetStatus || 'ACTIVE';
    // Optimistic update
    setOrganizations((prev) =>
      prev.map((o) => (o.id === orgId ? { ...o, status: nextStatus } : o))
    );
    if (selectedSchool && selectedSchool.id === orgId) {
      setSelectedSchool((prev) => ({ ...prev, status: nextStatus }));
    }

    try {
      const updated = await platformService.updateOrganizationStatus(orgId, { status: nextStatus });
      if (updated && updated.status) {
        setOrganizations((prev) =>
          prev.map((o) => (o.id === orgId ? { ...o, status: updated.status } : o))
        );
        if (selectedSchool && selectedSchool.id === orgId) {
          setSelectedSchool((prev) => ({ ...prev, status: updated.status }));
        }
      }
      showToast?.(`School status updated to ${formatLabel(nextStatus).toLowerCase()}.`, 'success');
    } catch (err) {
      showToast?.(err.message || 'Failed to update organization status.', 'error');
      loadData(); // rollback
    }
  };

  // Save Applications Feature Flags
  const handleSaveApplications = async (orgId, enabledApps) => {
    const updated = await platformService.updateOrganizationApplications(orgId, enabledApps);
    showToast?.(`Feature flags saved for ${updated.name || 'school'}!`, 'success');
    setOrganizations((prev) =>
      prev.map((o) => (o.id === orgId ? { ...o, enabledApplications: enabledApps } : o))
    );
    if (selectedSchool && selectedSchool.id === orgId) {
      setSelectedSchool((prev) => ({ ...prev, enabledApplications: enabledApps }));
    }
    if (typeof window !== 'undefined') {
      localStorage.setItem('tenant_updated', Date.now().toString());
    }
  };

  // Resend Onboarding Setup Invite
  const handleResendInvite = async (orgId) => {
    try {
      const updated = await platformService.resendOrganizationInvite(orgId);
      showToast?.(
        `Onboarding setup invite and fresh OTP dispatched to ${updated.contactEmail || 'school administrator'}.`,
        'success'
      );
      return updated;
    } catch (err) {
      showToast?.(err.message || 'Failed to resend onboarding invite.', 'error');
      throw err;
    }
  };

  const handleSelectSchool = (school) => {
    setSelectedSchool(school);
    setActiveView('school_detail');
  };

  // Build Breadcrumbs
  const breadcrumbs = [];
  if (activeView === 'overview') {
    breadcrumbs.push({ label: 'Overview' });
  } else if (activeView === 'schools') {
    breadcrumbs.push({ label: 'Schools / Tenants' });
  } else if (activeView === 'school_detail') {
    breadcrumbs.push({
      label: 'Schools / Tenants',
      onClick: () => setActiveView('schools')
    });
    breadcrumbs.push({ label: selectedSchool?.name || 'School Detail' });
  } else if (activeView === 'subscriptions') {
    breadcrumbs.push({ label: 'Subscription & Plans' });
  } else if (activeView === 'platform_users') {
    breadcrumbs.push({ label: 'Platform Users' });
  } else if (activeView === 'support_requests') {
    breadcrumbs.push({ label: 'Support & Requests' });
  } else if (activeView === 'platform_config') {
    breadcrumbs.push({ label: 'Platform Configuration' });
  } else if (activeView === 'audit_logs') {
    breadcrumbs.push({ label: 'Audit Logs' });
  }

  return (
    <div style={{ display: 'flex', minHeight: '100vh', backgroundColor: '#f8fafc', position: 'relative' }}>
      {/* Mobile Backdrop Overlay */}
      {isMobile && mobileSidebarOpen && (
        <div
          onClick={() => setMobileSidebarOpen(false)}
          style={{
            position: 'fixed',
            inset: 0,
            backgroundColor: 'rgba(15, 23, 42, 0.45)',
            backdropFilter: 'blur(2px)',
            zIndex: 40,
            transition: 'opacity 0.2s ease'
          }}
        />
      )}

      {/* Dynamic Left Sidebar (Responsive drawer on mobile, collapsible sticky rail on desktop) */}
      <PlatformSidebar
        activeView={activeView === 'school_detail' ? 'schools' : activeView}
        setActiveView={(view) => {
          setActiveView(view);
          setSelectedSchool(null);
        }}
        onLogout={onLogout}
        currentUser={currentUser}
        isCollapsed={isMobile ? false : isSidebarCollapsed}
        onToggleCollapse={() => setIsSidebarCollapsed((prev) => !prev)}
        isMobile={isMobile}
        mobileOpen={mobileSidebarOpen}
        onCloseMobile={() => setMobileSidebarOpen(false)}
      />

      {/* Main Content Area */}
      <div style={{ flex: 1, display: 'flex', flexDirection: 'column', minWidth: 0, width: '100%' }}>
        {/* Sticky Topbar */}
        <PlatformTopbar
          breadcrumbs={breadcrumbs}
          onRefresh={loadData}
          onOpenOnboard={
            !canOnboardSchools || activeView === 'schools' || activeView === 'subscriptions'
              ? null
              : () => setIsOnboardModalOpen(true)
          }
          isRefreshing={isRefreshing}
          isMobile={isMobile}
          onToggleMobileSidebar={() => setMobileSidebarOpen((prev) => !prev)}
          currentUser={currentUser}
        />

        {/* View Surface */}
        <main style={{ padding: isMobile ? '16px 14px' : '24px 28px', flex: 1, minWidth: 0 }}>
          {activeView === 'overview' && (
            <PlatformOverviewView
              organizations={organizations}
              plans={plans}
              onNavigateToSchools={() => setActiveView('schools')}
              onNavigateToSubscriptions={() => setActiveView('subscriptions')}
              onSelectSchoolDetail={handleSelectSchool}
              onOpenOnboard={canOnboardSchools ? () => setIsOnboardModalOpen(true) : null}
            />
          )}

          {activeView === 'schools' && (
            <SchoolsDirectoryView
              organizations={organizations}
              plans={plans}
              onSelectSchool={handleSelectSchool}
              onOpenOnboard={canOnboardSchools ? () => setIsOnboardModalOpen(true) : null}
              onResendInvite={canOnboardSchools ? handleResendInvite : null}
            />
          )}

          {activeView === 'school_detail' && (
            <SchoolDetailView
              school={selectedSchool}
              onBack={() => setActiveView('schools')}
              onUpdateStatus={canOnboardSchools ? handleToggleStatus : null}
              onSaveApplications={canOnboardSchools ? handleSaveApplications : null}
              onResendInvite={canOnboardSchools ? handleResendInvite : null}
              catalog={catalog}
            />
          )}

          {activeView === 'subscriptions' && (
            <SubscriptionsView
              organizations={organizations}
              plans={plans}
              onOpenOnboard={canOnboardSchools ? () => setIsOnboardModalOpen(true) : null}
              onSelectSchool={handleSelectSchool}
            />
          )}

          {activeView === 'platform_users' && (
            <PlatformUsersView
              showToast={showToast}
              currentUser={currentUser}
            />
          )}

          {activeView === 'support_requests' && (
            <PlaceholderView
              viewId="support_requests"
              title="Support & Requests"
              description="School administrative escalation queue, ticketing workflows, and tenant onboarding support requests."
              icon={HelpCircle}
            />
          )}

          {activeView === 'platform_config' && (
            <PlaceholderView
              viewId="platform_config"
              title="Platform Configuration"
              description="Global multi-tenant engine parameters, domain routing rules, email gateway, and SMS provider settings."
              icon={Sliders}
            />
          )}

          {activeView === 'audit_logs' && (
            <PlaceholderView
              viewId="audit_logs"
              title="Audit Logs"
              description="Immutable cryptographic platform audit trail tracking administrative actions across all registered school workspaces."
              icon={FileText}
            />
          )}
        </main>
      </div>

      {/* Onboard School Modal with Application Selection Checklist */}
      {isOnboardModalOpen && (
        <div
          style={{
            position: 'fixed',
            inset: 0,
            backgroundColor: 'rgba(15, 23, 42, 0.45)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            zIndex: 50,
            padding: 16
          }}
        >
          <div
            style={{
              backgroundColor: '#ffffff',
              borderRadius: 12,
              border: '1px solid #e2e8f0',
              width: '100%',
              maxWidth: 580,
              maxHeight: '90vh',
              overflowY: 'auto',
              boxShadow: '0 20px 25px -5px rgba(0, 0, 0, 0.1)'
            }}
          >
            {/* Modal Header */}
            <div
              style={{
                padding: '18px 24px',
                borderBottom: '1px solid #e2e8f0',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between'
              }}
            >
              <div>
                <h3 style={{ fontSize: '1.1rem', fontWeight: 700, color: '#0f172a', margin: 0 }}>
                  Onboard New School
                </h3>
                <p style={{ fontSize: '0.8rem', color: '#64748b', margin: '4px 0 0 0' }}>
                  Provision an isolated tenant environment, assign subscription tier, and configure initial application modules.
                </p>
              </div>
              <button
                type="button"
                onClick={() => setIsOnboardModalOpen(false)}
                style={{
                  backgroundColor: 'transparent',
                  border: 'none',
                  cursor: 'pointer',
                  color: '#94a3b8',
                  padding: 4
                }}
              >
                <X size={18} />
              </button>
            </div>

            {/* Modal Form */}
            <form onSubmit={handleCreateOrg} style={{ padding: '20px 24px' }}>
              <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
                {/* School Name */}
                <div>
                  <label style={{ display: 'block', fontSize: '12px', fontWeight: 600, color: '#334155', marginBottom: 4 }}>
                    School Name *
                  </label>
                  <input
                    type="text"
                    required
                    placeholder="e.g. St. Xavier High School"
                    value={newOrg.name}
                    onChange={(e) => {
                      const name = e.target.value;
                      const slug = name
                        .toLowerCase()
                        .replace(/[^a-z0-9]+/g, '-')
                        .replace(/^-|-$/g, '');
                      setNewOrg({ ...newOrg, name, slug });
                    }}
                    style={{
                      width: '100%',
                      padding: '8px 12px',
                      borderRadius: 6,
                      border: '1px solid #cbd5e1',
                      fontSize: '13px',
                      color: '#0f172a',
                      outline: 'none',
                      boxSizing: 'border-box'
                    }}
                  />
                </div>

                {/* Subdomain Slug */}
                <div>
                  <label style={{ display: 'block', fontSize: '12px', fontWeight: 600, color: '#334155', marginBottom: 4 }}>
                    Subdomain / Slug *
                  </label>
                  <input
                    type="text"
                    required
                    placeholder="e.g. st-xavier"
                    value={newOrg.slug}
                    onChange={(e) => setNewOrg({ ...newOrg, slug: e.target.value })}
                    style={{
                      width: '100%',
                      padding: '8px 12px',
                      borderRadius: 6,
                      border: '1px solid #cbd5e1',
                      fontSize: '13px',
                      fontFamily: 'monospace',
                      color: '#0f172a',
                      outline: 'none',
                      boxSizing: 'border-box'
                    }}
                  />
                  <div style={{ fontSize: '11px', color: '#64748b', marginTop: 2 }}>
                    Workspace domain: https://{newOrg.slug || 'slug'}.myschoolcare.local
                  </div>
                </div>

                {/* Contact Email & Board */}
                <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 12 }}>
                  <div>
                    <label style={{ display: 'block', fontSize: '12px', fontWeight: 600, color: '#334155', marginBottom: 4 }}>
                      Primary Admin Email *
                    </label>
                    <input
                      type="email"
                      required
                      placeholder="principal@school.com"
                      value={newOrg.contactEmail}
                      onChange={(e) => setNewOrg({ ...newOrg, contactEmail: e.target.value })}
                      style={{
                        width: '100%',
                        padding: '8px 12px',
                        borderRadius: 6,
                        border: '1px solid #cbd5e1',
                        fontSize: '13px',
                        color: '#0f172a',
                        outline: 'none',
                        boxSizing: 'border-box'
                      }}
                    />
                  </div>
                  <div>
                    <label style={{ display: 'block', fontSize: '12px', fontWeight: 600, color: '#334155', marginBottom: 4 }}>
                      Affiliation Board
                    </label>
                    <SmoothDropdown
                      value={newOrg.affiliationBoard}
                      options={[
                        { value: 'CBSE', label: 'CBSE' },
                        { value: 'ICSE', label: 'ICSE' },
                        { value: 'State Board', label: 'State Board' },
                        { value: 'IB', label: 'IB' },
                        { value: 'Cambridge', label: 'Cambridge' }
                      ]}
                      onChange={(val) => setNewOrg({ ...newOrg, affiliationBoard: val })}
                      minWidth="100%"
                      buttonStyle={{
                        padding: '8px 12px',
                        fontSize: '13px',
                        width: '100%',
                        boxSizing: 'border-box'
                      }}
                    />
                  </div>
                </div>

                {/* Subscription Tier */}
                <div>
                  <label style={{ display: 'block', fontSize: '12px', fontWeight: 600, color: '#334155', marginBottom: 4 }}>
                    Subscription Tier
                  </label>
                  <SmoothDropdown
                    value={newOrg.planId}
                    options={plans.map((p) => ({
                      value: p.id,
                      label: `${p.name} — ₹${p.monthlyPriceINR?.toLocaleString() || 0}/mo (${p.maxStudents} Students)`
                    }))}
                    onChange={(val) => setNewOrg({ ...newOrg, planId: Number(val) })}
                    minWidth="100%"
                    buttonStyle={{
                      padding: '8px 12px',
                      fontSize: '13px',
                      width: '100%',
                      boxSizing: 'border-box'
                    }}
                  />
                </div>

                {/* Application Selection Checklist (Fixing Onboarding App Selection Bug) */}
                <div>
                  <label style={{ display: 'block', fontSize: '12px', fontWeight: 600, color: '#334155', marginBottom: 6 }}>
                    Entitled Applications ({newOrg.enabledApplications.length} of {ALL_APPLICATIONS.length} active)
                  </label>
                  <p style={{ margin: '0 0 8px', fontSize: 12, color: '#64748b' }}>
                    Choose what this school's plan includes. Select Identity & Access so the school head can manage staff after setup.
                  </p>
                  <div
                    style={{
                      display: 'grid',
                      gridTemplateColumns: '1fr 1fr',
                      gap: 8,
                      maxHeight: 180,
                      overflowY: 'auto',
                      padding: '10px',
                      backgroundColor: '#f8fafc',
                      borderRadius: 8,
                      border: '1px solid #e2e8f0'
                    }}
                  >
                    {ALL_APPLICATIONS.map((app) => {
                      const isChecked = newOrg.enabledApplications.includes(app.code);
                      return (
                        <label
                          key={app.code}
                          style={{
                            display: 'flex',
                            alignItems: 'center',
                            gap: 8,
                            fontSize: '12px',
                            color: isChecked ? '#0f172a' : '#64748b',
                            fontWeight: isChecked ? 600 : 400,
                            cursor: 'pointer'
                          }}
                        >
                          <input
                            type="checkbox"
                            checked={isChecked}
                            onChange={() => {
                              setNewOrg((prev) => {
                                const next = isChecked
                                  ? prev.enabledApplications.filter((c) => c !== app.code)
                                  : [...prev.enabledApplications, app.code];
                                return { ...prev, enabledApplications: next };
                              });
                            }}
                            style={{ accentColor: '#0f172a', cursor: 'pointer' }}
                          />
                          <span>{app.name}</span>
                        </label>
                      );
                    })}
                  </div>
                </div>
              </div>

              {/* Action Buttons */}
              <div
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'flex-end',
                  gap: 10,
                  marginTop: 22,
                  paddingTop: 16,
                  borderTop: '1px solid #e2e8f0'
                }}
              >
                <button
                  type="button"
                  onClick={() => setIsOnboardModalOpen(false)}
                  style={{
                    backgroundColor: '#ffffff',
                    border: '1px solid #cbd5e1',
                    borderRadius: 6,
                    padding: '8px 16px',
                    fontSize: '13px',
                    fontWeight: 600,
                    color: '#475569',
                    cursor: 'pointer'
                  }}
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={isSubmitting}
                  style={{
                    backgroundColor: '#1d4ed8', // Enterprise Navy Blue
                    color: '#ffffff',
                    border: '1px solid #1d4ed8',
                    borderRadius: '6px',
                    padding: '8px 20px',
                    fontSize: '13px',
                    fontWeight: 600,
                    cursor: isSubmitting ? 'wait' : 'pointer',
                    boxShadow: '0 1px 2px rgba(29, 78, 216, 0.15)'
                  }}
                >
                  {isSubmitting ? 'Provisioning...' : 'Provision School'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Onboard Success OTP Modal */}
      {onboardSuccess && (
        <div
          style={{
            position: 'fixed',
            inset: 0,
            backgroundColor: 'rgba(15, 23, 42, 0.45)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            zIndex: 60,
            padding: 16
          }}
        >
          <div
            style={{
              backgroundColor: '#ffffff',
              borderRadius: 12,
              border: '1px solid #e2e8f0',
              padding: '28px',
              maxWidth: 480,
              width: '100%',
              boxShadow: '0 20px 25px -5px rgba(0, 0, 0, 0.1)',
              textAlign: 'center'
            }}
          >
            <div
              style={{
                width: 48,
                height: 48,
                borderRadius: '50%',
                backgroundColor: '#dcfce7',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                margin: '0 auto 16px auto'
              }}
            >
              <CheckCircle2 size={24} color="#16a34a" />
            </div>
            <h3 style={{ fontSize: '1.2rem', fontWeight: 700, color: '#0f172a', margin: '0 0 6px 0' }}>
              School Provisioned Successfully
            </h3>
            <p style={{ fontSize: '0.85rem', color: '#64748b', margin: 0 }}>
              Tenant record for <strong>{onboardSuccess.name}</strong> is live on the {onboardSuccess.planName} tier.
            </p>

            <div
              style={{
                backgroundColor: '#f8fafc',
                borderRadius: 8,
                border: '1px solid #e2e8f0',
                padding: '16px',
                margin: '20px 0',
                textAlign: 'left',
                fontSize: '13px'
              }}
            >
              <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 8 }}>
                <span style={{ color: '#64748b' }}>Portal Domain:</span>
                <span style={{ fontFamily: 'monospace', color: '#0284c7' }}>
                  https://{onboardSuccess.slug}.myschoolcare.local
                </span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', marginBottom: 8 }}>
                <span style={{ color: '#64748b' }}>Admin Email:</span>
                <span style={{ color: '#0f172a', fontWeight: 500 }}>{onboardSuccess.contactEmail}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ color: '#64748b' }}>Activation OTP:</span>
                <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                  <code style={{ fontSize: '1.1rem', fontWeight: 700, color: '#0f172a', letterSpacing: 2 }}>
                    {onboardSuccess.activationOtp}
                  </code>
                  <button
                    type="button"
                    onClick={() => {
                      navigator.clipboard.writeText(onboardSuccess.activationOtp);
                      setCopiedOtp(true);
                      setTimeout(() => setCopiedOtp(false), 2000);
                    }}
                    style={{
                      backgroundColor: '#ffffff',
                      border: '1px solid #cbd5e1',
                      borderRadius: 4,
                      padding: '3px 8px',
                      fontSize: '11px',
                      cursor: 'pointer',
                      display: 'flex',
                      alignItems: 'center',
                      gap: 4
                    }}
                  >
                    {copiedOtp ? <Check size={12} color="#16a34a" /> : <Copy size={12} />}
                    <span>{copiedOtp ? 'Copied' : 'Copy'}</span>
                  </button>
                </div>
              </div>
            </div>

            <button
              type="button"
              onClick={() => setOnboardSuccess(null)}
              style={{
                backgroundColor: '#1d4ed8',
                color: '#ffffff',
                border: '1px solid #1d4ed8',
                borderRadius: '6px',
                padding: '9px 24px',
                fontSize: '13px',
                fontWeight: 600,
                cursor: 'pointer'
              }}
            >
              Done
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
