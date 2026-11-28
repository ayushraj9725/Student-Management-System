import React, { useState, useMemo } from 'react';
import {
  Search,
  CheckCircle2,
  Ban,
  Plus,
  MoreHorizontal
} from 'lucide-react';

/**
 * Tenant metadata for matching the exact visual pattern of Image reference
 */
const TENANT_METADATA = {
  'st-xavier-high-school': {
    principal: 'Fr. Thomas Mathew',
    board: 'CBSE',
    apps: 5,
    createdAt: '2026-09-12'
  },
  'himaliyan-public-school': {
    principal: 'Dr. Meera Rawat',
    board: 'CBSE',
    apps: 3,
    createdAt: '2026-09-18'
  },
  'st-kp-gopal-singh-school': {
    principal: 'Rajeshwar Singh',
    board: 'ICSE',
    apps: 3,
    createdAt: '2026-10-02'
  },
  'skm-public-school': {
    principal: 'Ananya Verma',
    board: 'CBSE',
    apps: 5,
    createdAt: '2026-10-14'
  },
  'delhi-public-school': {
    principal: 'Vikramaditya Nair',
    email: 'principal@dps.edu',
    board: 'CBSE',
    apps: 4,
    createdAt: '2026-10-21'
  },
  'greenwood': {
    principal: 'Sunita Deshmukh',
    email: 'admin@greenwood.edu',
    board: 'ICSE / IB',
    apps: 5,
    createdAt: '2026-11-01'
  }
};

/**
 * Schools / Tenants Directory View.
 * Matches exact layout and visual presentation of reference Image (media_1795886880847_dc7b6984.jpg).
 */
export default function SchoolsDirectoryView({
  organizations = [],
  plans = [],
  onSelectSchool,
  onOpenOnboard
}) {
  const [searchQuery, setSearchQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL'); // ALL, ACTIVE, SUSPENDED
  const [planFilter, setPlanFilter] = useState('ALL');
  const [onboardingFilter, setOnboardingFilter] = useState('ALL');
  const [stateFilter, setStateFilter] = useState('LIVE');

  const counts = useMemo(() => {
    return {
      all: organizations.length,
      active: organizations.filter((o) => o.status === 'ACTIVE').length,
      suspended: organizations.filter((o) => o.status === 'SUSPENDED').length
    };
  }, [organizations]);

  const filteredOrgs = useMemo(() => {
    return organizations.filter((org) => {
      // Status filter
      if (statusFilter === 'ACTIVE' && org.status !== 'ACTIVE') return false;
      if (statusFilter === 'SUSPENDED' && org.status !== 'SUSPENDED') return false;

      // Plan filter
      if (planFilter !== 'ALL' && org.planName !== planFilter) return false;

      // Search query
      if (searchQuery.trim()) {
        const query = searchQuery.toLowerCase();
        const meta = TENANT_METADATA[org.slug] || {};
        const principal = (org.principalName || meta.principal || '').toLowerCase();
        const matchesName = (org.name || '').toLowerCase().includes(query);
        const matchesSlug = (org.slug || '').toLowerCase().includes(query);
        const matchesEmail = (org.contactEmail || '').toLowerCase().includes(query);
        const matchesPrincipal = principal.includes(query);
        if (!matchesName && !matchesSlug && !matchesEmail && !matchesPrincipal) return false;
      }

      return true;
    });
  }, [organizations, statusFilter, planFilter, searchQuery]);

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 18 }}>
      {/* View Header */}
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
        <div>
          <h1 style={{ fontSize: '1.35rem', fontWeight: 700, color: '#0f172a', margin: 0 }}>
            Schools / Tenants
          </h1>
          <p style={{ fontSize: '0.85rem', color: '#64748b', marginTop: 4, margin: 0 }}>
            Manage provisioned school tenants, onboarding progress, subscription plans, and portal access.
          </p>
        </div>
        <button
          type="button"
          onClick={onOpenOnboard}
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: 6,
            backgroundColor: '#1d4ed8', // Enterprise Navy Blue
            color: '#ffffff',
            border: '1px solid #1d4ed8',
            borderRadius: '6px',
            padding: '8px 16px',
            fontSize: '13px',
            fontWeight: 600,
            cursor: 'pointer',
            boxShadow: '0 1px 2px rgba(29, 78, 216, 0.15)',
            transition: 'background-color 0.15s ease'
          }}
          onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#1e40af')}
          onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#1d4ed8')}
        >
          <Plus size={15} />
          <span>Onboard School</span>
        </button>
      </div>

      {/* Filter and Search Bar */}
      <div
        style={{
          backgroundColor: '#ffffff',
          borderRadius: 10,
          border: '1px solid #e2e8f0',
          padding: '12px 16px',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          flexWrap: 'wrap',
          gap: 12
        }}
      >
        {/* Left: Search & Status Pills */}
        <div style={{ display: 'flex', alignItems: 'center', gap: 12, flexWrap: 'wrap', flex: 1 }}>
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: 8,
              backgroundColor: '#ffffff',
              border: '1px solid #cbd5e1',
              borderRadius: 6,
              padding: '6px 12px',
              minWidth: 240
            }}
          >
            <Search size={14} color="#94a3b8" />
            <input
              type="text"
              placeholder="Search school name, slug, or principal..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              style={{
                border: 'none',
                background: 'transparent',
                outline: 'none',
                fontSize: '13px',
                color: '#0f172a',
                width: '100%'
              }}
            />
          </div>

          {/* Status Pills */}
          <div style={{ display: 'flex', alignItems: 'center', gap: 4 }}>
            <button
              type="button"
              onClick={() => setStatusFilter('ALL')}
              style={{
                backgroundColor: statusFilter === 'ALL' ? '#0f172a' : 'transparent',
                color: statusFilter === 'ALL' ? '#ffffff' : '#64748b',
                border: 'none',
                borderRadius: '6px',
                padding: '5px 12px',
                fontSize: '12px',
                fontWeight: 600,
                cursor: 'pointer'
              }}
            >
              All {counts.all}
            </button>
            <button
              type="button"
              onClick={() => setStatusFilter('ACTIVE')}
              style={{
                backgroundColor: statusFilter === 'ACTIVE' ? '#0f172a' : 'transparent',
                color: statusFilter === 'ACTIVE' ? '#ffffff' : '#64748b',
                border: 'none',
                borderRadius: '6px',
                padding: '5px 12px',
                fontSize: '12px',
                fontWeight: 600,
                cursor: 'pointer'
              }}
            >
              Active {counts.active}
            </button>
            <button
              type="button"
              onClick={() => setStatusFilter('SUSPENDED')}
              style={{
                backgroundColor: statusFilter === 'SUSPENDED' ? '#0f172a' : 'transparent',
                color: statusFilter === 'SUSPENDED' ? '#ffffff' : '#64748b',
                border: 'none',
                borderRadius: '6px',
                padding: '5px 12px',
                fontSize: '12px',
                fontWeight: 600,
                cursor: 'pointer'
              }}
            >
              Suspended {counts.suspended}
            </button>
          </div>
        </div>

        {/* Right: Dropdowns */}
        <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'wrap' }}>
          <select
            value={planFilter}
            onChange={(e) => setPlanFilter(e.target.value)}
            style={{
              backgroundColor: '#ffffff',
              border: '1px solid #cbd5e1',
              borderRadius: 6,
              padding: '6px 10px',
              fontSize: '12px',
              color: '#334155',
              cursor: 'pointer',
              outline: 'none'
            }}
          >
            <option value="ALL">All Plans</option>
            {plans.map((p) => (
              <option key={p.id} value={p.name}>
                {p.name}
              </option>
            ))}
          </select>

          <select
            value={onboardingFilter}
            onChange={(e) => setOnboardingFilter(e.target.value)}
            style={{
              backgroundColor: '#ffffff',
              border: '1px solid #cbd5e1',
              borderRadius: 6,
              padding: '6px 10px',
              fontSize: '12px',
              color: '#334155',
              cursor: 'pointer',
              outline: 'none'
            }}
          >
            <option value="ALL">All Onboarding</option>
            <option value="ONBOARDED">Onboarded</option>
            <option value="PENDING">Pending Setup</option>
          </select>

          <select
            value={stateFilter}
            onChange={(e) => setStateFilter(e.target.value)}
            style={{
              backgroundColor: '#ffffff',
              border: '1px solid #cbd5e1',
              borderRadius: 6,
              padding: '6px 10px',
              fontSize: '12px',
              color: '#334155',
              cursor: 'pointer',
              outline: 'none'
            }}
          >
            <option value="LIVE">State: Live</option>
            <option value="STAGING">State: Staging</option>
          </select>
        </div>
      </div>

      {/* Directory Table */}
      <div
        style={{
          backgroundColor: '#ffffff',
          borderRadius: 10,
          border: '1px solid #e2e8f0',
          overflow: 'hidden',
          boxShadow: '0 1px 2px rgba(15, 23, 42, 0.03)'
        }}
      >
        <div style={{ overflowX: 'auto', width: '100%' }}>
          <table style={{ width: '100%', minWidth: '920px', borderCollapse: 'collapse', textAlign: 'left', fontSize: '13px' }}>
            <thead>
              <tr style={{ backgroundColor: '#ffffff', borderBottom: '1px solid #e2e8f0', color: '#0f172a' }}>
                <th style={{ padding: '12px 16px', fontWeight: 600, fontSize: '12px' }}>School Name</th>
                <th style={{ padding: '12px 16px', fontWeight: 600, fontSize: '12px' }}>Identifier / Slug</th>
                <th style={{ padding: '12px 16px', fontWeight: 600, fontSize: '12px' }}>Principal / Contact</th>
                <th style={{ padding: '12px 16px', fontWeight: 600, fontSize: '12px' }}>Plan</th>
                <th style={{ padding: '12px 16px', fontWeight: 600, fontSize: '12px' }}>Tenant Status</th>
                <th style={{ padding: '12px 16px', fontWeight: 600, fontSize: '12px' }}>Onboarding</th>
                <th style={{ padding: '12px 16px', fontWeight: 600, fontSize: '12px', whiteSpace: 'nowrap' }}>Created</th>
                <th style={{ padding: '12px 16px', fontWeight: 600, fontSize: '12px', textAlign: 'right', whiteSpace: 'nowrap' }}>Actions</th>
              </tr>
            </thead>
            <tbody>
              {filteredOrgs.length === 0 ? (
                <tr>
                  <td colSpan={8} style={{ padding: '36px', textAlign: 'center', color: '#94a3b8' }}>
                    No schools matching your search criteria.
                  </td>
                </tr>
              ) : (
                filteredOrgs.map((org) => {
                  const meta = TENANT_METADATA[org.slug] || {};
                  const isSuspended = org.status === 'SUSPENDED';
                  const appCount = (org.enabledApplications || []).length || meta.apps || 4;
                  const board = org.affiliationBoard || meta.board || 'CBSE';
                  const principal = org.principalName || meta.principal || 'Primary Administrator';
                  const email = org.contactEmail || meta.email || `${org.slug}@myschoolcare.in`;
                  const createdDate = meta.createdAt || (org.createdAt ? org.createdAt.slice(0, 10) : '2026-10-28');

                  return (
                    <tr
                      key={org.id}
                      style={{ borderBottom: '1px solid #f1f5f9', cursor: 'pointer', transition: 'background-color 0.15s ease' }}
                      onClick={() => onSelectSchool(org)}
                      onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#fafafa')}
                      onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = 'transparent')}
                    >
                      {/* School Name */}
                      <td style={{ padding: '14px 16px', whiteSpace: 'nowrap' }}>
                        <div style={{ fontWeight: 600, color: '#0f172a', fontSize: '13px' }}>
                          {org.name}
                        </div>
                        <div style={{ fontSize: '11px', color: '#94a3b8', marginTop: 2 }}>
                          #{org.id} · {board} · {appCount} apps
                        </div>
                      </td>

                      {/* Identifier / Slug */}
                      <td style={{ padding: '14px 16px', whiteSpace: 'nowrap' }}>
                        <span
                          style={{
                            fontFamily: 'monospace',
                            fontSize: '11px',
                            backgroundColor: '#f8fafc',
                            border: '1px solid #e2e8f0',
                            color: '#475569',
                            padding: '3px 8px',
                            borderRadius: 4,
                            whiteSpace: 'nowrap',
                            display: 'inline-block'
                          }}
                        >
                          {org.slug}
                        </span>
                      </td>

                      {/* Principal / Contact */}
                      <td style={{ padding: '14px 16px', whiteSpace: 'nowrap' }}>
                        <div style={{ fontWeight: 600, color: '#0f172a', fontSize: '13px' }}>
                          {principal}
                        </div>
                        <div style={{ fontSize: '11px', color: '#64748b', marginTop: 2 }}>
                          {email}
                        </div>
                      </td>

                      {/* Plan */}
                      <td style={{ padding: '14px 16px', whiteSpace: 'nowrap' }}>
                        <span style={{ fontWeight: 700, color: '#0f172a', fontSize: '11px', letterSpacing: '0.02em' }}>
                          {org.planName || 'STANDARD'}
                        </span>
                      </td>

                      {/* Tenant Status */}
                      <td style={{ padding: '14px 16px', whiteSpace: 'nowrap' }}>
                        {isSuspended ? (
                          <span
                            style={{
                              display: 'inline-flex',
                              alignItems: 'center',
                              gap: 5,
                              backgroundColor: '#fef2f2',
                              color: '#ef4444',
                              border: '1px solid #fecaca',
                              borderRadius: 16,
                              padding: '2px 10px',
                              fontSize: '11px',
                              fontWeight: 600
                            }}
                          >
                            <Ban size={11} color="#ef4444" />
                            <span>Suspended</span>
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
                            <CheckCircle2 size={11} color="#16a34a" />
                            <span>Active</span>
                          </span>
                        )}
                      </td>

                      {/* Onboarding */}
                      <td style={{ padding: '14px 16px', whiteSpace: 'nowrap' }}>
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
                          <CheckCircle2 size={11} color="#16a34a" />
                          <span>Onboarded</span>
                        </span>
                      </td>

                      {/* Created */}
                      <td style={{ padding: '14px 16px', color: '#64748b', fontSize: '12px', whiteSpace: 'nowrap' }}>
                        {createdDate}
                      </td>

                      {/* Actions */}
                      <td style={{ padding: '14px 16px', textAlign: 'right', whiteSpace: 'nowrap' }}>
                        <div style={{ display: 'inline-flex', alignItems: 'center', justifyContent: 'flex-end', gap: 6 }}>
                          <button
                            type="button"
                            onClick={(e) => {
                              e.stopPropagation();
                              onSelectSchool(org);
                            }}
                            style={{
                              backgroundColor: '#ffffff',
                              border: '1px solid #cbd5e1',
                              borderRadius: 6,
                              padding: '4px 12px',
                              fontSize: '12px',
                              fontWeight: 500,
                              color: '#334155',
                              cursor: 'pointer',
                              transition: 'all 0.15s ease'
                            }}
                            onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#f8fafc')}
                            onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#ffffff')}
                          >
                            Details
                          </button>
                          <button
                            type="button"
                            onClick={(e) => {
                              e.stopPropagation();
                              onSelectSchool(org);
                            }}
                            style={{
                              backgroundColor: '#ffffff',
                              border: '1px solid #cbd5e1',
                              borderRadius: 6,
                              padding: '4px 8px',
                              color: '#64748b',
                              cursor: 'pointer',
                              display: 'flex',
                              alignItems: 'center',
                              justifyContent: 'center',
                              transition: 'all 0.15s ease'
                            }}
                            onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#f8fafc')}
                            onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#ffffff')}
                          >
                            <MoreHorizontal size={14} />
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })
              )}
            </tbody>
          </table>
        </div>

        {/* Table Footer with Pagination */}
        <div
          style={{
            padding: '12px 18px',
            borderTop: '1px solid #f1f5f9',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            fontSize: '12px',
            color: '#64748b'
          }}
        >
          <div>
            Showing page <strong style={{ color: '#0f172a' }}>1</strong> of <strong style={{ color: '#0f172a' }}>2</strong> ({organizations.length} institutions)
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
            <button
              type="button"
              style={{
                backgroundColor: '#ffffff',
                border: '1px solid #e2e8f0',
                borderRadius: 6,
                padding: '4px 12px',
                fontSize: '12px',
                color: '#94a3b8',
                cursor: 'pointer'
              }}
            >
              &lt; Previous
            </button>
            <button
              type="button"
              style={{
                backgroundColor: '#ffffff',
                border: '1px solid #cbd5e1',
                borderRadius: 6,
                padding: '4px 12px',
                fontSize: '12px',
                color: '#0f172a',
                fontWeight: 500,
                cursor: 'pointer'
              }}
            >
              Next &gt;
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
