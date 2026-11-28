import React from 'react';
import {
  Building2,
  CheckCircle2,
  Clock,
  AlertTriangle,
  ArrowRight,
  Plus,
  CreditCard,
  Layers
} from 'lucide-react';

/**
 * Image 1: Platform Overview Dashboard.
 * Renders executive KPI metrics, onboarding queue, subscription tiers summary, and activity audit feed.
 */
export default function PlatformOverviewView({
  organizations = [],
  plans = [],
  onNavigateToSchools,
  onNavigateToSubscriptions,
  onSelectSchoolDetail,
  onOpenOnboard
}) {
  const totalSchools = organizations.length;
  const activeSchools = organizations.filter((o) => o.status === 'ACTIVE').length;
  const suspendedSchools = organizations.filter((o) => o.status === 'SUSPENDED').length;
  // Pending onboarding: schools created without active students or in pending status
  const pendingSchools = organizations.filter((o) => o.status === 'PENDING' || !o.status).length;

  const kpis = [
    {
      label: 'Total Schools',
      value: totalSchools,
      subtitle: 'Provisioned tenant records',
      icon: Building2,
      iconColor: '#334155',
      iconBg: '#f1f5f9'
    },
    {
      label: 'Active Schools',
      value: activeSchools,
      subtitle: 'Operational tenant portals',
      icon: CheckCircle2,
      iconColor: '#16a34a',
      iconBg: '#dcfce7'
    },
    {
      label: 'Pending Onboarding',
      value: pendingSchools,
      subtitle: 'Setup or review required',
      icon: Clock,
      iconColor: '#d97706',
      iconBg: '#fef3c7'
    },
    {
      label: 'Suspended Schools',
      value: suspendedSchools,
      subtitle: 'Locked out of service',
      icon: AlertTriangle,
      iconColor: '#dc2626',
      iconBg: '#fee2e2'
    }
  ];

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 24 }}>
      {/* Page Title & View All Schools Link */}
      <div style={{ display: 'flex', alignItems: 'flex-start', justifyContent: 'space-between' }}>
        <div>
          <h1 style={{ fontSize: '20px', fontWeight: 700, color: '#0f172a', margin: '0 0 4px 0' }}>
            Platform Overview
          </h1>
          <p style={{ fontSize: '13px', color: '#64748b', margin: 0 }}>
            Central multi-tenant operations summary across registered schools, onboarding queues, and subscriptions.
          </p>
        </div>

        <button
          type="button"
          onClick={onNavigateToSchools}
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: 6,
            background: 'none',
            border: 'none',
            color: '#0f172a',
            fontSize: '13px',
            fontWeight: 600,
            cursor: 'pointer',
            padding: '4px 8px',
            borderRadius: 6
          }}
          onMouseEnter={(e) => (e.currentTarget.style.color = '#2563eb')}
          onMouseLeave={(e) => (e.currentTarget.style.color = '#0f172a')}
        >
          <span>View All Schools</span>
          <ArrowRight size={14} />
        </button>
      </div>

      {/* Row of 4 KPI Metric Cards */}
      <div
        style={{
          display: 'grid',
          gridTemplateColumns: 'repeat(4, minmax(0, 1fr))',
          gap: 16
        }}
      >
        {kpis.map((kpi, idx) => {
          const Icon = kpi.icon;
          return (
            <div
              key={idx}
              style={{
                backgroundColor: '#ffffff',
                border: '1px solid #e2e8f0',
                borderRadius: 12,
                padding: '20px',
                display: 'flex',
                flexDirection: 'column',
                justifyContent: 'space-between',
                minHeight: '110px',
                boxShadow: '0 1px 2px rgba(15, 23, 42, 0.03)'
              }}
            >
              <div style={{ display: 'flex', alignItems: 'flex-start', justifyContent: 'space-between' }}>
                <span style={{ fontSize: '12px', fontWeight: 500, color: '#64748b' }}>{kpi.label}</span>
                <div
                  style={{
                    width: 28,
                    height: 28,
                    borderRadius: 6,
                    backgroundColor: kpi.iconBg,
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center'
                  }}
                >
                  <Icon size={15} color={kpi.iconColor} />
                </div>
              </div>
              <div style={{ marginTop: 8 }}>
                <div style={{ fontSize: '24px', fontWeight: 700, color: '#0f172a', lineHeight: 1 }}>
                  {kpi.value}
                </div>
                <div style={{ fontSize: '11px', color: '#94a3b8', marginTop: 4 }}>
                  {kpi.subtitle}
                </div>
              </div>
            </div>
          );
        })}
      </div>

      {/* Middle Grid: Pending Onboarding & Recent Platform Activities */}
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(420px, 1fr))', gap: 20 }}>
        {/* Left Column: Schools Pending Onboarding (Image 2 design: clean compact list, no gray box, no slug tags) */}
        <div
          style={{
            backgroundColor: '#ffffff',
            border: '1px solid #e2e8f0',
            borderRadius: 12,
            padding: '20px 24px',
            boxShadow: '0 1px 2px rgba(15, 23, 42, 0.03)',
            display: 'flex',
            flexDirection: 'column'
          }}
        >
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              paddingBottom: 14,
              borderBottom: '1px solid #f1f5f9'
            }}
          >
            <div>
              <h2 style={{ fontSize: '15px', fontWeight: 600, color: '#0f172a', margin: '0 0 2px 0' }}>
                Schools Pending Onboarding
              </h2>
              <p style={{ fontSize: '12px', color: '#64748b', margin: 0 }}>
                Tenants requiring initial data setup or final activation sign-off.
              </p>
            </div>
            {onOpenOnboard && (
              <button
                type="button"
                onClick={onOpenOnboard}
                style={{
                  display: 'inline-flex',
                  alignItems: 'center',
                  gap: 4,
                  fontSize: '12px',
                  fontWeight: 600,
                  color: '#1d4ed8',
                  background: 'none',
                  border: 'none',
                  cursor: 'pointer'
                }}
              >
                <Plus size={13} />
                <span>New School</span>
              </button>
            )}
          </div>

          <div style={{ display: 'flex', flexDirection: 'column' }}>
            {[
              {
                id: 101,
                name: 'Sunrise Valley Academy',
                contact: 'Karan Malhotra · office@sunrisevalley.edu',
                status: 'Pending Setup',
                badgeStyle: {
                  border: '1px solid #fcd34d',
                  backgroundColor: '#fffbeb',
                  color: '#b45309'
                },
                iconColor: '#b45309'
              },
              {
                id: 102,
                name: 'Oakridge International',
                contact: 'Neha Kulkarni · it@oakridge.edu',
                status: 'In Review',
                badgeStyle: {
                  border: '1px solid #bfdbfe',
                  backgroundColor: '#eff6ff',
                  color: '#1d4ed8'
                },
                iconColor: '#1d4ed8'
              }
            ].map((school, idx, arr) => (
              <div
                key={school.id}
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'space-between',
                  padding: '13px 0',
                  borderBottom: idx === arr.length - 1 ? 'none' : '1px solid #f1f5f9'
                }}
              >
                <div style={{ minWidth: 0, paddingRight: 12 }}>
                  <div style={{ fontSize: '13px', fontWeight: 600, color: '#0f172a', whiteSpace: 'nowrap' }}>
                    {school.name}
                  </div>
                  <div style={{ fontSize: '12px', color: '#64748b', marginTop: 2 }}>
                    {school.contact}
                  </div>
                </div>

                <div style={{ display: 'flex', alignItems: 'center', gap: 10, flexShrink: 0 }}>
                  <span
                    style={{
                      display: 'inline-flex',
                      alignItems: 'center',
                      gap: 5,
                      fontSize: '11px',
                      fontWeight: 600,
                      padding: '3px 10px',
                      borderRadius: 16,
                      ...school.badgeStyle
                    }}
                  >
                    <Clock size={11} color={school.iconColor} />
                    <span>{school.status}</span>
                  </span>

                  <button
                    type="button"
                    onClick={() => {
                      const match = organizations.find((o) => o.name === school.name) || organizations[0];
                      if (match && onSelectSchoolDetail) onSelectSchoolDetail(match);
                    }}
                    style={{
                      padding: '4px 12px',
                      backgroundColor: '#ffffff',
                      border: '1px solid #cbd5e1',
                      borderRadius: '6px',
                      fontSize: '12px',
                      fontWeight: 500,
                      color: '#0f172a',
                      cursor: 'pointer',
                      transition: 'all 0.15s ease'
                    }}
                    onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#f8fafc')}
                    onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#ffffff')}
                  >
                    Review
                  </button>
                </div>
              </div>
            ))}
          </div>
        </div>

        {/* Right Column: Recent Platform Activities */}
        <div
          style={{
            backgroundColor: '#ffffff',
            border: '1px solid #e2e8f0',
            borderRadius: 12,
            padding: '20px 24px',
            boxShadow: '0 1px 2px rgba(15, 23, 42, 0.03)',
            display: 'flex',
            flexDirection: 'column'
          }}
        >
          <div
            style={{
              paddingBottom: 14,
              borderBottom: '1px solid #f1f5f9'
            }}
          >
            <h2 style={{ fontSize: '15px', fontWeight: 600, color: '#0f172a', margin: '0 0 2px 0' }}>
              Recent Platform Activities
            </h2>
            <p style={{ fontSize: '12px', color: '#64748b', margin: 0 }}>
              Latest administrative actions across tenant provisioning and governance.
            </p>
          </div>

          <div style={{ display: 'flex', flexDirection: 'column' }}>
            <div style={{ padding: '12px 0', borderBottom: '1px solid #f1f5f9' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ fontSize: '11px', fontWeight: 700, color: '#0284c7' }}>PROVISIONED_TENANT</span>
                <span style={{ fontSize: '10px', color: '#94a3b8' }}>2026-11-28 09:42</span>
              </div>
              <div style={{ fontSize: '12px', fontWeight: 600, color: '#0f172a', marginTop: 2 }}>
                Oakridge International (#10)
              </div>
              <div style={{ fontSize: '11px', color: '#64748b', marginTop: 1 }}>
                Created tenant on standard plan with enabled core modules.
              </div>
              <div style={{ fontSize: '10px', color: '#94a3b8', marginTop: 2 }}>
                Actor: superadmin@myschoolcare.in
              </div>
            </div>

            <div style={{ padding: '12px 0', borderBottom: '1px solid #f1f5f9' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ fontSize: '11px', fontWeight: 700, color: '#059669' }}>UPDATED_FEATURE_FLAGS</span>
                <span style={{ fontSize: '10px', color: '#94a3b8' }}>2026-11-27 18:18</span>
              </div>
              <div style={{ fontSize: '12px', fontWeight: 600, color: '#0f172a', marginTop: 2 }}>
                Delhi Public School (#7)
              </div>
              <div style={{ fontSize: '11px', color: '#64748b', marginTop: 1 }}>
                Enabled examination and results module for active term.
              </div>
            </div>

            <div style={{ padding: '12px 0' }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                <span style={{ fontSize: '11px', fontWeight: 700, color: '#db2777' }}>TENANT_QUOTA_AUDIT</span>
                <span style={{ fontSize: '10px', color: '#94a3b8' }}>2026-11-26 15:25</span>
              </div>
              <div style={{ fontSize: '12px', fontWeight: 600, color: '#0f172a', marginTop: 2 }}>
                System Capacity Validation
              </div>
              <div style={{ fontSize: '11px', color: '#64748b', marginTop: 1 }}>
                All operational tenants validated against plan maximum student limits.
              </div>
            </div>
          </div>
        </div>
      </div>

      {/* Bottom Section: Subscription Status by Tier */}
      <div
        style={{
          backgroundColor: '#ffffff',
          border: '1px solid #e2e8f0',
          borderRadius: 12,
          padding: '20px 24px',
          boxShadow: '0 1px 2px rgba(15, 23, 42, 0.03)'
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: 16 }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <CreditCard size={16} color="#0f172a" />
            <h2 style={{ fontSize: '15px', fontWeight: 600, color: '#0f172a', margin: 0 }}>
              Subscription Status by Tier
            </h2>
          </div>
          <button
            type="button"
            onClick={onNavigateToSubscriptions}
            style={{
              background: 'none',
              border: 'none',
              fontSize: '12px',
              fontWeight: 600,
              color: '#0f172a',
              cursor: 'pointer'
            }}
          >
            Manage Plans
          </button>
        </div>

        <div style={{ overflowX: 'auto' }}>
          <table style={{ width: '100%', borderCollapse: 'collapse', textAlign: 'left', fontSize: '12px' }}>
            <thead>
              <tr style={{ borderBottom: '1px solid #e2e8f0', color: '#64748b' }}>
                <th style={{ padding: '8px 12px', fontWeight: 600 }}>Plan</th>
                <th style={{ padding: '8px 12px', fontWeight: 600 }}>Pricing</th>
                <th style={{ padding: '8px 12px', fontWeight: 600 }}>Schools</th>
                <th style={{ padding: '8px 12px', fontWeight: 600 }}>Active</th>
                <th style={{ padding: '8px 12px', fontWeight: 600 }}>Default Apps</th>
              </tr>
            </thead>
            <tbody>
              {plans.map((p) => {
                const assignedSchools = organizations.filter((o) => o.planId === p.id).length;
                const activeInPlan = organizations.filter((o) => o.planId === p.id && o.status === 'ACTIVE').length;
                return (
                  <tr key={p.id} style={{ borderBottom: '1px solid #f8fafc' }}>
                    <td style={{ padding: '12px', fontWeight: 700, color: '#0f172a' }}>{p.name}</td>
                    <td style={{ padding: '12px', color: '#334155' }}>₹{p.priceMonthly?.toLocaleString('en-IN') || 0}/mo</td>
                    <td style={{ padding: '12px', fontWeight: 600, color: '#0f172a' }}>{assignedSchools}</td>
                    <td style={{ padding: '12px', color: '#16a34a', fontWeight: 600 }}>{activeInPlan}</td>
                    <td style={{ padding: '12px', color: '#64748b' }}>Core Modules Included</td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
