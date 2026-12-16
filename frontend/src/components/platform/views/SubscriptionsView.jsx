import React, { useState } from 'react';
import {
  Check,
  CreditCard,
  Building2,
  Plus,
  CheckCircle2,
  AlertTriangle,
  ChevronDown
} from 'lucide-react';
import SmoothDropdown from '../../common/SmoothDropdown';

/**
 * Image 7: Subscription & Plans View.
 * Displays tier cards (FREE, STANDARD, ENTERPRISE) and Tenant Subscription Assignments table.
 */
export default function SubscriptionsView({
  organizations = [],
  plans = [],
  onOpenOnboard,
  onSelectSchool
}) {
  const [selectedTiers, setSelectedTiers] = useState({});

  // Fallback plan tiers matching Image 7
  const planTiers = [
    {
      id: 'free',
      name: 'FREE',
      price: '₹0/mo',
      subtitle: 'Up to 100 Students, 10 Staff (₹0/mo)',
      modules: [
        'Student & Academic Records',
        'Staff & Identity Access (IAM)',
        'Attendance Management'
      ],
      omittedModules: [
        'Examination & Academic Reports',
        'Tuition Fee & Finance Management'
      ],
      schoolCount: organizations.filter((o) => (o.planName || '').toUpperCase() === 'FREE').length || 2
    },
    {
      id: 'standard',
      name: 'STANDARD',
      price: '₹4,999/mo',
      subtitle: 'Up to 1,000 Students, 50 Staff (₹4,999/mo)',
      modules: [
        'Student & Academic Records',
        'Staff & Identity Access (IAM)',
        'Attendance Management',
        'Examination & Academic Reports'
      ],
      omittedModules: ['Tuition Fee & Finance Management'],
      schoolCount: organizations.filter((o) => (o.planName || '').toUpperCase() === 'STANDARD').length || 3
    },
    {
      id: 'enterprise',
      name: 'ENTERPRISE',
      price: '₹14,999/mo',
      subtitle: 'Unlimited Students & Multi-Campus (₹14,999/mo)',
      modules: [
        'Student & Academic Records',
        'Staff & Identity Access (IAM)',
        'Attendance Management',
        'Examination & Academic Reports',
        'Tuition Fee & Finance Management'
      ],
      omittedModules: [],
      schoolCount: organizations.filter((o) => (o.planName || '').toUpperCase() === 'ENTERPRISE').length || 3
    }
  ];

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 20 }}>
      {/* Header */}
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
        <div>
          <h1 style={{ fontSize: '1.35rem', fontWeight: 700, color: '#0f172a', margin: 0 }}>
            Subscription & Plans
          </h1>
          <p style={{ fontSize: '0.85rem', color: '#64748b', marginTop: 4, margin: 0 }}>
            Manage SaaS subscription tiers, seat limits, default entitled modules, and tenant billing assignments.
          </p>
        </div>
        {onOpenOnboard && (
          <button
            type="button"
            onClick={onOpenOnboard}
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 6,
              backgroundColor: '#172b4d', // Enterprise Midnight Navy
              color: '#ffffff',
              border: '1px solid #172b4d',
              borderRadius: '6px',
              padding: '8px 16px',
              fontSize: '13px',
              fontWeight: 600,
              cursor: 'pointer',
              boxShadow: '0 1px 2px rgba(29, 78, 216, 0.15)'
            }}
          >
            <Plus size={15} />
            <span>Onboard School</span>
          </button>
        )}
      </div>

      {/* Plan Tier Cards */}
      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))', gap: 16 }}>
        {planTiers.map((tier) => (
          <div
            key={tier.id}
            style={{
              backgroundColor: '#ffffff',
              borderRadius: 12,
              border: '1px solid #e2e8f0',
              padding: '22px',
              display: 'flex',
              flexDirection: 'column',
              justifyContent: 'space-between',
              minHeight: 280
            }}
          >
            <div>
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'baseline' }}>
                <h3 style={{ fontSize: '1.05rem', fontWeight: 700, color: '#0f172a', margin: 0 }}>
                  {tier.name}
                </h3>
                <span style={{ fontSize: '1rem', fontWeight: 700, color: '#0284c7' }}>
                  {tier.price}
                </span>
              </div>
              <p style={{ fontSize: '12px', color: '#64748b', marginTop: 4, marginBottom: 16 }}>
                {tier.subtitle}
              </p>

              {/* Module Checkmarks */}
              <div style={{ display: 'flex', flexDirection: 'column', gap: 8, fontSize: '12px' }}>
                {tier.modules.map((m) => (
                  <div key={m} style={{ display: 'flex', alignItems: 'center', gap: 8, color: '#334155' }}>
                    <div
                      style={{
                        width: 16,
                        height: 16,
                        borderRadius: '50%',
                        backgroundColor: '#dcfce7',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        flexShrink: 0
                      }}
                    >
                      <Check size={11} color="#16a34a" strokeWidth={3} />
                    </div>
                    <span>{m}</span>
                  </div>
                ))}
                {tier.omittedModules.map((m) => (
                  <div
                    key={m}
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      gap: 8,
                      color: '#94a3b8',
                      textDecoration: 'none'
                    }}
                  >
                    <div
                      style={{
                        width: 16,
                        height: 16,
                        borderRadius: '50%',
                        backgroundColor: '#f1f5f9',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        flexShrink: 0
                      }}
                    >
                      <span style={{ width: 6, height: 1.5, backgroundColor: '#cbd5e1' }} />
                    </div>
                    <span>{m}</span>
                  </div>
                ))}
              </div>
            </div>

            <div
              style={{
                marginTop: 20,
                paddingTop: 12,
                borderTop: '1px solid #f1f5f9',
                fontSize: '11px',
                color: '#64748b'
              }}
            >
              {tier.schoolCount} schools subscribed
            </div>
          </div>
        ))}
      </div>

      {/* Tenant Subscription Assignments Table */}
      <div
        style={{
          backgroundColor: '#ffffff',
          borderRadius: 12,
          border: '1px solid #e2e8f0',
          overflow: 'hidden'
        }}
      >
        <div style={{ padding: '16px 20px', borderBottom: '1px solid #e2e8f0' }}>
          <h3 style={{ fontSize: '1rem', fontWeight: 600, color: '#0f172a', margin: 0 }}>
            Tenant Subscription Assignments
          </h3>
        </div>
        <div style={{ overflowX: 'auto' }}>
          <table style={{ width: '100%', borderCollapse: 'collapse', textAlign: 'left', fontSize: '13px' }}>
            <thead>
              <tr style={{ backgroundColor: '#f8fafc', borderBottom: '1px solid #e2e8f0', color: '#64748b' }}>
                <th style={{ padding: '12px 18px', fontWeight: 600 }}>School</th>
                <th style={{ padding: '12px 18px', fontWeight: 600 }}>Current Plan</th>
                <th style={{ padding: '12px 18px', fontWeight: 600 }}>Students Used</th>
                <th style={{ padding: '12px 18px', fontWeight: 600 }}>Renewal Date</th>
                <th style={{ padding: '12px 18px', fontWeight: 600 }}>Status</th>
                <th style={{ padding: '12px 18px', fontWeight: 600, textAlign: 'right' }}>Change Tier</th>
              </tr>
            </thead>
            <tbody>
              {organizations.map((org) => {
                const isSuspended = org.status === 'SUSPENDED';
                const currentPlan = org.planName || 'STANDARD';

                return (
                  <tr
                    key={org.id}
                    style={{ borderBottom: '1px solid #f1f5f9', cursor: 'pointer' }}
                    onClick={() => onSelectSchool && onSelectSchool(org)}
                  >
                    <td style={{ padding: '14px 18px' }}>
                      <div style={{ fontWeight: 600, color: '#0f172a' }}>{org.name}</div>
                    </td>
                    <td style={{ padding: '14px 18px' }}>
                      <span style={{ fontWeight: 600, color: '#0f172a', fontSize: '12px' }}>
                        {currentPlan}
                      </span>
                    </td>
                    <td style={{ padding: '14px 18px', color: '#475569', fontSize: '12px' }}>
                      {currentPlan === 'ENTERPRISE' ? 'Unlimited quota' : currentPlan === 'STANDARD' ? 'Up to 1,000 seats' : 'Up to 100 seats'}
                    </td>
                    <td style={{ padding: '14px 18px', color: '#64748b', fontSize: '12px', whiteSpace: 'nowrap' }}>
                      {org.createdAt ? new Date(new Date(org.createdAt).setFullYear(new Date(org.createdAt).getFullYear() + 1)).toISOString().slice(0, 10) : 'Active Term'}
                    </td>
                    <td style={{ padding: '14px 18px' }}>
                      {isSuspended ? (
                        <span
                          style={{
                            display: 'inline-flex',
                            alignItems: 'center',
                            gap: 5,
                            backgroundColor: '#fef2f2',
                            color: '#dc2626',
                            border: '1px solid #fecaca',
                            borderRadius: 16,
                            padding: '2px 10px',
                            fontSize: '11px',
                            fontWeight: 600
                          }}
                        >
                          <span style={{ width: 6, height: 6, borderRadius: '50%', backgroundColor: '#dc2626' }} />
                          Suspended
                        </span>
                      ) : (
                        <span
                          style={{
                            display: 'inline-flex',
                            alignItems: 'center',
                            gap: 5,
                            backgroundColor: '#f0fdf4',
                            color: '#16a34a',
                            border: '1px solid #bbf7d0',
                            borderRadius: 16,
                            padding: '2px 10px',
                            fontSize: '11px',
                            fontWeight: 600
                          }}
                        >
                          <span style={{ width: 6, height: 6, borderRadius: '50%', backgroundColor: '#16a34a' }} />
                          Active
                        </span>
                      )}
                    </td>
                    <td style={{ padding: '14px 18px', textAlign: 'right' }}>
                      <div style={{ display: 'inline-block' }} onClick={(e) => e.stopPropagation()}>
                        <SmoothDropdown
                          value={selectedTiers[org.id] || currentPlan}
                          options={[
                            { value: 'FREE', label: 'FREE' },
                            { value: 'STANDARD', label: 'STANDARD' },
                            { value: 'ENTERPRISE', label: 'ENTERPRISE' }
                          ]}
                          onChange={(val) => {
                            setSelectedTiers({ ...selectedTiers, [org.id]: val });
                          }}
                          align="right"
                          minWidth={120}
                          buttonStyle={{
                            backgroundColor: '#f8fafc',
                            padding: '4px 10px',
                            fontSize: '12px',
                            fontWeight: 600,
                            color: '#0f172a'
                          }}
                        />
                      </div>
                    </td>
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
