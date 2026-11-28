import React, { useState, useEffect } from 'react';
import {
  ArrowLeft,
  Building2,
  CheckCircle2,
  AlertTriangle,
  Layers,
  Shield,
  CreditCard,
  History,
  Save,
  BookOpen,
  UserCheck,
  Calendar,
  DollarSign,
  FileSpreadsheet,
  Library,
  Bell,
  BarChart3,
  Check,
  Mail,
  Phone,
  MapPin,
  ExternalLink
} from 'lucide-react';

/**
 * Images 3, 4, 5, 6: Comprehensive School Detail View.
 * Provides 4 modular tabs:
 * 1. Profile & Contact
 * 2. Tenant Config & Feature Flags (10-application catalog entitlements)
 * 3. Subscription & Quotas
 * 4. Platform Activity History
 */
export default function SchoolDetailView({
  school,
  onBack,
  onUpdateStatus,
  onSaveApplications,
  catalog = []
}) {
  const [activeTab, setActiveTab] = useState('profile'); // profile, config, subscription, history
  const [enabledApps, setEnabledApps] = useState(school?.enabledApplications || []);
  const [isSaving, setIsSaving] = useState(false);
  const [saveSuccess, setSaveSuccess] = useState(false);

  useEffect(() => {
    if (school?.enabledApplications) {
      setEnabledApps(school.enabledApplications);
    }
  }, [school]);

  if (!school) return null;

  const isSuspended = school.status === 'SUSPENDED';

  // Master applications catalog fallback if not loaded from backend
  const allModules = [
    {
      code: 'STUDENT_MANAGEMENT',
      title: 'Student & Academic Records',
      category: 'Academics · Core Foundation',
      flag: 'ff.student_management',
      tier: 'Included in ALL',
      description: 'Central student information system, enrollment histories, guardian linkages, and lifecycle records.',
      icon: BookOpen
    },
    {
      code: 'ADMISSIONS',
      title: 'Admissions & Registration',
      category: 'Academics · Intake Lifecycle',
      flag: 'ff.admissions',
      tier: 'Included in STANDARD',
      description: 'Online registration, prospect tracking, application approvals, and document validation flows.',
      icon: UserCheck
    },
    {
      code: 'STAFF_MANAGEMENT',
      title: 'Staff Management',
      category: 'Governance · Human Resources',
      flag: 'ff.staff_management',
      tier: 'Included in ALL',
      description: 'Faculty and administrative employee directory, departmental assignments, and credentials.',
      icon: Shield
    },
    {
      code: 'ACADEMIC_MANAGEMENT',
      title: 'Academic Management',
      category: 'Academics · Curriculum',
      flag: 'ff.academic_management',
      tier: 'Included in STANDARD',
      description: 'Classrooms, course structures, section allocations, subject syllabi, and teacher timetable schedules.',
      icon: Calendar
    },
    {
      code: 'ATTENDANCE',
      title: 'Attendance Management',
      category: 'Operations · Daily Tracking',
      flag: 'ff.attendance',
      tier: 'Included in ALL',
      description: 'Daily biometric or manual roll calls for students and staff with institutional monthly reporting.',
      icon: Calendar
    },
    {
      code: 'FEES_FINANCE',
      title: 'Tuition Fee & Finance Management',
      category: 'Finance · Billing & Collections',
      flag: 'ff.fees_finance',
      tier: 'Included in ENTERPRISE',
      description: 'Fee structures, invoices, receipt generation, concessions, discount policies, and dues reconciliation.',
      icon: DollarSign
    },
    {
      code: 'EXAMINATIONS',
      title: 'Examination & Academic Reports',
      category: 'Academics · Assessments',
      flag: 'ff.examinations',
      tier: 'Included in STANDARD',
      description: 'Term exam schedules, mark entries, gradebook calculations, and customizable report cards.',
      icon: FileSpreadsheet
    },
    {
      code: 'LIBRARY',
      title: 'Library Management',
      category: 'Resources · Cataloging',
      flag: 'ff.library',
      tier: 'Included in ENTERPRISE',
      description: 'Book inventory catalog, ISBN scanning, member issuance tracking, and late return penalties.',
      icon: Library
    },
    {
      code: 'COMMUNICATION',
      title: 'Communication & Notices',
      category: 'Collaboration · Broadcasts',
      flag: 'ff.communication',
      tier: 'Included in ALL',
      description: 'Targeted broadcast circulars, institutional announcements, SMS and email notifications.',
      icon: Bell
    },
    {
      code: 'REPORTS_ANALYTICS',
      title: 'Reports & Analytics',
      category: 'Intelligence · Cross-Module',
      flag: 'ff.reports_analytics',
      tier: 'Included in ENTERPRISE',
      description: 'Audited executive analytics across attendance trends, fee realizations, and academic scores.',
      icon: BarChart3
    }
  ];

  const toggleApp = (appCode) => {
    setEnabledApps((prev) =>
      prev.includes(appCode) ? prev.filter((c) => c !== appCode) : [...prev, appCode]
    );
  };

  const applyPreset = (presetType) => {
    if (presetType === 'ALL') {
      setEnabledApps(allModules.map((m) => m.code));
    } else if (presetType === 'CORE') {
      setEnabledApps(['STUDENT_MANAGEMENT', 'STAFF_MANAGEMENT', 'ATTENDANCE', 'COMMUNICATION']);
    } else if (presetType === 'ENTERPRISE') {
      setEnabledApps(allModules.map((m) => m.code));
    }
  };

  const handleSaveFlags = async () => {
    setIsSaving(true);
    setSaveSuccess(false);
    try {
      if (onSaveApplications) {
        await onSaveApplications(school.id, enabledApps);
      }
      setSaveSuccess(true);
      setTimeout(() => setSaveSuccess(false), 3000);
    } catch (err) {
      console.error('Failed to save application flags:', err);
    } finally {
      setIsSaving(false);
    }
  };

  // Initials for avatar
  const initials = (school.name || 'SC')
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((w) => w[0].toUpperCase())
    .join('');

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 20 }}>
      {/* Back Link */}
      <div>
        <button
          type="button"
          onClick={onBack}
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: 6,
            backgroundColor: 'transparent',
            border: 'none',
            color: '#64748b',
            fontSize: '13px',
            fontWeight: 500,
            cursor: 'pointer',
            padding: 0
          }}
        >
          <ArrowLeft size={14} />
          <span>Back to Schools / Tenants</span>
        </button>
      </div>

      {/* Detail Header Card */}
      <div
        style={{
          backgroundColor: '#ffffff',
          borderRadius: 12,
          border: '1px solid #e2e8f0',
          padding: '20px 24px',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          flexWrap: 'wrap',
          gap: 16
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: 16 }}>
          <div
            style={{
              width: 52,
              height: 52,
              borderRadius: 10,
              backgroundColor: '#f8fafc',
              border: '1px solid #e2e8f0',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              fontSize: '18px',
              fontWeight: 700,
              color: '#0f172a'
            }}
          >
            {initials}
          </div>
          <div>
            <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
              <h1 style={{ fontSize: '1.35rem', fontWeight: 700, color: '#0f172a', margin: 0 }}>
                {school.name}
              </h1>
              {isSuspended ? (
                <span
                  style={{
                    backgroundColor: '#fef2f2',
                    color: '#dc2626',
                    border: '1px solid #fecaca',
                    borderRadius: 14,
                    padding: '2px 10px',
                    fontSize: '11px',
                    fontWeight: 600
                  }}
                >
                  Suspended
                </span>
              ) : (
                <span
                  style={{
                    backgroundColor: '#f0fdf4',
                    color: '#16a34a',
                    border: '1px solid #bbf7d0',
                    borderRadius: 14,
                    padding: '2px 10px',
                    fontSize: '11px',
                    fontWeight: 600
                  }}
                >
                  Active
                </span>
              )}
              <span
                style={{
                  backgroundColor: '#f0fdf4',
                  color: '#16a34a',
                  border: '1px solid #bbf7d0',
                  borderRadius: 14,
                  padding: '2px 10px',
                  fontSize: '11px',
                  fontWeight: 600
                }}
              >
                Onboarded
              </span>
            </div>
            <div style={{ display: 'flex', alignItems: 'center', gap: 8, marginTop: 6, fontSize: '12px' }}>
              <span
                style={{
                  fontFamily: 'monospace',
                  backgroundColor: '#f1f5f9',
                  color: '#475569',
                  padding: '2px 6px',
                  borderRadius: 4
                }}
              >
                tenant_{school.id}_{school.slug}
              </span>
              <span style={{ color: '#cbd5e1' }}>·</span>
              <span style={{ color: '#64748b' }}>{school.slug}.myschoolcare.local</span>
              <span style={{ color: '#cbd5e1' }}>·</span>
              <span style={{ color: '#64748b' }}>{school.affiliationBoard || 'CBSE'}</span>
            </div>
          </div>
        </div>

        {/* Right Action: Activate / Suspend (Strictly OMITTING Preview/Open workspace buttons) */}
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          {isSuspended ? (
            <button
              type="button"
              onClick={() => onUpdateStatus(school.id, 'ACTIVE')}
              style={{
                backgroundColor: '#ffffff',
                border: '1px solid #16a34a',
                color: '#16a34a',
                borderRadius: 8,
                padding: '8px 16px',
                fontSize: '13px',
                fontWeight: 600,
                cursor: 'pointer'
              }}
            >
              Activate School
            </button>
          ) : (
            <button
              type="button"
              onClick={() => onUpdateStatus(school.id, 'SUSPENDED')}
              style={{
                backgroundColor: '#ffffff',
                border: '1px solid #dc2626',
                color: '#dc2626',
                borderRadius: 8,
                padding: '8px 16px',
                fontSize: '13px',
                fontWeight: 600,
                cursor: 'pointer'
              }}
            >
              Suspend School
            </button>
          )}
        </div>
      </div>

      {/* Tab Navigation */}
      <div style={{ borderBottom: '1px solid #e2e8f0', display: 'flex', gap: 24 }}>
        {[
          { id: 'profile', label: 'Profile & Contact' },
          { id: 'config', label: 'Tenant Config & Feature Flags' },
          { id: 'subscription', label: 'Subscription & Quotas' },
          { id: 'history', label: 'Platform Activity History' }
        ].map((tab) => {
          const isActive = activeTab === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => setActiveTab(tab.id)}
              style={{
                backgroundColor: 'transparent',
                border: 'none',
                borderBottom: isActive ? '2px solid #0f172a' : '2px solid transparent',
                color: isActive ? '#0f172a' : '#64748b',
                fontWeight: isActive ? 600 : 500,
                fontSize: '13px',
                padding: '10px 4px',
                cursor: 'pointer'
              }}
            >
              {tab.label}
            </button>
          );
        })}
      </div>

      {/* Tab 1: Profile & Contact */}
      {activeTab === 'profile' && (
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(360px, 1fr))', gap: 20 }}>
          {/* Card 1: School Profile */}
          <div style={{ backgroundColor: '#ffffff', borderRadius: 12, border: '1px solid #e2e8f0', padding: '22px' }}>
            <h3 style={{ fontSize: '1rem', fontWeight: 600, color: '#0f172a', margin: '0 0 16px 0' }}>
              School Profile
            </h3>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 14, fontSize: '13px' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ color: '#64748b' }}>Institution Name</span>
                <span style={{ fontWeight: 600, color: '#0f172a' }}>{school.name}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ color: '#64748b' }}>Portal Domain</span>
                <span style={{ fontFamily: 'monospace', color: '#0284c7' }}>
                  https://{school.slug}.myschoolcare.local
                </span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ color: '#64748b' }}>Affiliation Board</span>
                <span style={{ fontWeight: 600, color: '#0f172a' }}>{school.affiliationBoard || 'CBSE'}</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ color: '#64748b' }}>Active Academic Year</span>
                <span style={{ fontWeight: 600, color: '#0f172a' }}>2026-2027</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-start' }}>
                <span style={{ color: '#64748b' }}>Campus Address</span>
                <span style={{ fontWeight: 500, color: '#0f172a', textAlign: 'right', maxWidth: 220 }}>
                  14 Residency Road, Bengaluru, KA 560025
                </span>
              </div>
            </div>
          </div>

          {/* Card 2: Primary Contact & Governance */}
          <div style={{ backgroundColor: '#ffffff', borderRadius: 12, border: '1px solid #e2e8f0', padding: '22px' }}>
            <h3 style={{ fontSize: '1rem', fontWeight: 600, color: '#0f172a', margin: '0 0 16px 0' }}>
              Primary Contact & Governance
            </h3>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 14, fontSize: '13px' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ color: '#64748b' }}>Principal / Primary Contact</span>
                <span style={{ fontWeight: 600, color: '#0f172a' }}>
                  {school.principalName || 'Fr. Thomas Mathew'}
                </span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ color: '#64748b' }}>Admin Email</span>
                <span style={{ color: '#0f172a', fontWeight: 500 }}>
                  {school.adminEmail || 'admin@school.local'}
                </span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ color: '#64748b' }}>Contact Phone</span>
                <span style={{ color: '#0f172a', fontWeight: 500 }}>+91 98210 44120</span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ color: '#64748b' }}>Provisioned Date</span>
                <span style={{ color: '#0f172a', fontWeight: 500 }}>
                  {school.createdAt ? school.createdAt.slice(0, 10) : '2026-09-12'}
                </span>
              </div>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ color: '#64748b' }}>Active Students / Staff</span>
                <span style={{ fontWeight: 600, color: '#0f172a' }}>1,420 students · 84 staff</span>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Tab 2: Tenant Config & Feature Flags */}
      {activeTab === 'config' && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 18 }}>
          {/* Config Header and Actions */}
          <div
            style={{
              backgroundColor: '#ffffff',
              borderRadius: 12,
              border: '1px solid #e2e8f0',
              padding: '18px 22px',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              flexWrap: 'wrap',
              gap: 12
            }}
          >
            <div>
              <h3 style={{ fontSize: '1rem', fontWeight: 600, color: '#0f172a', margin: 0 }}>
                Tenant Configuration & Entitled Applications
              </h3>
              <p style={{ fontSize: '0.8rem', color: '#64748b', marginTop: 4, margin: 0 }}>
                Toggle feature flags provisioned for {school.name}. Changes immediately control sidebar visibility
                inside the school workspace.
              </p>
            </div>
            <button
              type="button"
              onClick={handleSaveFlags}
              disabled={isSaving}
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: 8,
                backgroundColor: '#1d4ed8', // Enterprise Navy Blue
                color: '#ffffff',
                border: '1px solid #1d4ed8',
                borderRadius: '6px',
                padding: '9px 20px',
                fontSize: '13px',
                fontWeight: 600,
                cursor: isSaving ? 'wait' : 'pointer',
                boxShadow: '0 1px 2px rgba(29, 78, 216, 0.15)'
              }}
            >
              <Save size={15} />
              <span>{isSaving ? 'Saving...' : saveSuccess ? 'Saved Successfully!' : 'Save Feature Flags'}</span>
            </button>
          </div>

          {/* Presets Bar */}
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              flexWrap: 'wrap',
              gap: 10
            }}
          >
            <div style={{ fontSize: '13px', fontWeight: 600, color: '#334155' }}>
              Application Entitlements (Feature Flags)
              <span style={{ fontSize: '12px', color: '#64748b', fontWeight: 400, marginLeft: 8 }}>
                ({enabledApps.length} of {allModules.length} active)
              </span>
            </div>
            <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
              <button
                type="button"
                onClick={() => applyPreset('ENTERPRISE')}
                style={{
                  backgroundColor: '#f1f5f9',
                  border: '1px solid #cbd5e1',
                  borderRadius: 6,
                  padding: '4px 10px',
                  fontSize: '12px',
                  fontWeight: 600,
                  color: '#334155',
                  cursor: 'pointer'
                }}
              >
                ENTERPRISE Preset (10)
              </button>
              <button
                type="button"
                onClick={() => applyPreset('ALL')}
                style={{
                  backgroundColor: '#f1f5f9',
                  border: '1px solid #cbd5e1',
                  borderRadius: 6,
                  padding: '4px 10px',
                  fontSize: '12px',
                  fontWeight: 600,
                  color: '#334155',
                  cursor: 'pointer'
                }}
              >
                All 10
              </button>
              <button
                type="button"
                onClick={() => applyPreset('CORE')}
                style={{
                  backgroundColor: '#f1f5f9',
                  border: '1px solid #cbd5e1',
                  borderRadius: 6,
                  padding: '4px 10px',
                  fontSize: '12px',
                  fontWeight: 600,
                  color: '#334155',
                  cursor: 'pointer'
                }}
              >
                Core Only
              </button>
            </div>
          </div>

          {/* 2-Column Module Entitlement Cards */}
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(380px, 1fr))', gap: 14 }}>
            {allModules.map((module) => {
              const isEnabled = enabledApps.includes(module.code);
              const IconComp = module.icon;

              return (
                <div
                  key={module.code}
                  onClick={() => toggleApp(module.code)}
                  style={{
                    backgroundColor: '#ffffff',
                    borderRadius: 10,
                    border: isEnabled ? '1.5px solid #0284c7' : '1px solid #e2e8f0',
                    padding: '16px 18px',
                    display: 'flex',
                    flexDirection: 'column',
                    gap: 10,
                    cursor: 'pointer',
                    transition: 'border-color 0.15s ease'
                  }}
                >
                  <div style={{ display: 'flex', alignItems: 'flex-start', justifyContent: 'space-between' }}>
                    <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
                      <div
                        style={{
                          width: 34,
                          height: 34,
                          borderRadius: 8,
                          backgroundColor: isEnabled ? '#f0f9ff' : '#f8fafc',
                          border: isEnabled ? '1px solid #bae6fd' : '1px solid #e2e8f0',
                          display: 'flex',
                          alignItems: 'center',
                          justifyContent: 'center'
                        }}
                      >
                        <IconComp size={16} color={isEnabled ? '#0284c7' : '#64748b'} />
                      </div>
                      <div>
                        <div style={{ fontWeight: 600, fontSize: '13px', color: '#0f172a' }}>
                          {module.title}
                        </div>
                        <div style={{ fontSize: '11px', color: '#64748b' }}>{module.category}</div>
                      </div>
                    </div>
                    {/* Checkbox */}
                    <div
                      style={{
                        width: 20,
                        height: 20,
                        borderRadius: 4,
                        backgroundColor: isEnabled ? '#0284c7' : '#ffffff',
                        border: isEnabled ? '1px solid #0284c7' : '1.5px solid #cbd5e1',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center'
                      }}
                    >
                      {isEnabled && <Check size={13} color="#ffffff" strokeWidth={3} />}
                    </div>
                  </div>

                  <p style={{ fontSize: '12px', color: '#64748b', margin: 0, lineHeight: 1.4 }}>
                    {module.description}
                  </p>

                  <div
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'space-between',
                      fontSize: '11px',
                      paddingTop: 6,
                      borderTop: '1px solid #f1f5f9'
                    }}
                  >
                    <span style={{ fontFamily: 'monospace', color: '#475569' }}>{module.flag}</span>
                    <span style={{ color: '#64748b' }}>{module.tier}</span>
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* Tab 3: Subscription & Quotas */}
      {activeTab === 'subscription' && (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 18 }}>
          <div
            style={{
              backgroundColor: '#ffffff',
              borderRadius: 12,
              border: '1px solid #e2e8f0',
              padding: '20px 22px',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              flexWrap: 'wrap',
              gap: 12
            }}
          >
            <div>
              <h3 style={{ fontSize: '1rem', fontWeight: 600, color: '#0f172a', margin: 0 }}>
                Subscription & Quota Allocation
              </h3>
              <p style={{ fontSize: '0.85rem', color: '#64748b', marginTop: 4, margin: 0 }}>
                Current tier: <strong style={{ color: '#0f172a' }}>ENTERPRISE</strong> (Unlimited Students &
                Multi-Campus (₹14,999/mo)) · Renewal on 2027-09-12
              </p>
            </div>
            <select
              defaultValue="ENTERPRISE"
              style={{
                backgroundColor: '#f8fafc',
                border: '1px solid #cbd5e1',
                borderRadius: 8,
                padding: '7px 14px',
                fontSize: '13px',
                fontWeight: 500,
                color: '#0f172a',
                outline: 'none'
              }}
            >
              <option value="FREE">FREE — ₹0/mo</option>
              <option value="STANDARD">STANDARD — ₹4,999/mo</option>
              <option value="ENTERPRISE">ENTERPRISE — ₹14,999/mo</option>
            </select>
          </div>

          {/* 3 Metric Cards */}
          <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(260px, 1fr))', gap: 16 }}>
            <div
              style={{
                backgroundColor: '#ffffff',
                borderRadius: 10,
                border: '1px solid #e2e8f0',
                padding: '18px 20px'
              }}
            >
              <div style={{ fontSize: '12px', color: '#64748b', fontWeight: 500 }}>Students vs Quota</div>
              <div style={{ fontSize: '1.4rem', fontWeight: 700, color: '#0f172a', marginTop: 6 }}>
                1,420 / Unlimited
              </div>
            </div>
            <div
              style={{
                backgroundColor: '#ffffff',
                borderRadius: 10,
                border: '1px solid #e2e8f0',
                padding: '18px 20px'
              }}
            >
              <div style={{ fontSize: '12px', color: '#64748b', fontWeight: 500 }}>Staff vs Quota</div>
              <div style={{ fontSize: '1.4rem', fontWeight: 700, color: '#0f172a', marginTop: 6 }}>
                84 / Unlimited
              </div>
            </div>
            <div
              style={{
                backgroundColor: '#ffffff',
                borderRadius: 10,
                border: '1px solid #e2e8f0',
                padding: '18px 20px'
              }}
            >
              <div style={{ fontSize: '12px', color: '#64748b', fontWeight: 500 }}>Storage Allocated</div>
              <div style={{ fontSize: '1.4rem', fontWeight: 700, color: '#0f172a', marginTop: 6 }}>
                64.2 GB / 500 GB
              </div>
            </div>
          </div>
        </div>
      )}

      {/* Tab 4: Platform Activity History */}
      {activeTab === 'history' && (
        <div
          style={{
            backgroundColor: '#ffffff',
            borderRadius: 12,
            border: '1px solid #e2e8f0',
            padding: '22px'
          }}
        >
          <h3 style={{ fontSize: '1rem', fontWeight: 600, color: '#0f172a', margin: '0 0 16px 0' }}>
            Platform Activity History
          </h3>
          <div style={{ display: 'flex', flexDirection: 'column', gap: 14 }}>
            <div
              style={{
                padding: '12px 14px',
                backgroundColor: '#f8fafc',
                borderRadius: 8,
                border: '1px solid #f1f5f9'
              }}
            >
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ fontFamily: 'monospace', fontWeight: 600, fontSize: '12px', color: '#0284c7' }}>
                  UPDATED_FEATURE_FLAGS
                </span>
                <span style={{ fontSize: '11px', color: '#94a3b8' }}>2026-11-28 17:40</span>
              </div>
              <div style={{ fontSize: '12px', color: '#334155', marginTop: 4 }}>
                Entitled applications updated to [STUDENT_MANAGEMENT, ADMISSIONS, STAFF_MANAGEMENT, ACADEMIC_MANAGEMENT, ATTENDANCE, FEES_FINANCE, EXAMINATIONS, LIBRARY, COMMUNICATION, REPORTS_ANALYTICS].
              </div>
              <div style={{ fontSize: '11px', color: '#64748b', marginTop: 2 }}>
                Actor: ayush@myschoolcare.in
              </div>
            </div>

            <div
              style={{
                padding: '12px 14px',
                backgroundColor: '#f8fafc',
                borderRadius: 8,
                border: '1px solid #f1f5f9'
              }}
            >
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ fontFamily: 'monospace', fontWeight: 600, fontSize: '12px', color: '#dc2626' }}>
                  SUSPENDED_TENANT
                </span>
                <span style={{ fontSize: '11px', color: '#94a3b8' }}>2026-11-26 15:25</span>
              </div>
              <div style={{ fontSize: '12px', color: '#334155', marginTop: 4 }}>
                Locked portal access pending annual invoice reconciliation.
              </div>
              <div style={{ fontSize: '11px', color: '#64748b', marginTop: 2 }}>
                Actor: ayush@myschoolcare.in
              </div>
            </div>

            <div
              style={{
                padding: '12px 14px',
                backgroundColor: '#f8fafc',
                borderRadius: 8,
                border: '1px solid #f1f5f9'
              }}
            >
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ fontFamily: 'monospace', fontWeight: 600, fontSize: '12px', color: '#16a34a' }}>
                  PROVISIONED_TENANT
                </span>
                <span style={{ fontSize: '11px', color: '#94a3b8' }}>2026-09-12 10:14</span>
              </div>
              <div style={{ fontSize: '12px', color: '#334155', marginTop: 4 }}>
                Initial institutional onboarding on ENTERPRISE plan.
              </div>
              <div style={{ fontSize: '11px', color: '#64748b', marginTop: 2 }}>
                Actor: onboarding-automation@myschoolcare.in
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
