import React, { useState, useMemo } from 'react';
import {
  Search,
  Building2,
  CheckCircle2,
  AlertTriangle,
  Clock,
  Plus,
  ChevronRight,
  MoreVertical,
  SlidersHorizontal
} from 'lucide-react';

/**
 * Image 2: Schools / Tenants Directory View.
 * Displays filterable, searchable directory of provisioned schools.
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
        const matchesName = (org.name || '').toLowerCase().includes(query);
        const matchesSlug = (org.slug || '').toLowerCase().includes(query);
        const matchesEmail = (org.contactEmail || '').toLowerCase().includes(query);
        if (!matchesName && !matchesSlug && !matchesEmail) return false;
      }

      return true;
    });
  }, [organizations, statusFilter, planFilter, searchQuery]);

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 20 }}>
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
            borderRadius: '6px', // crisp subtle radius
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
      </div>

      {/* Filter and Search Bar */}
      <div
        style={{
          backgroundColor: '#ffffff',
          borderRadius: 12,
          border: '1px solid #e2e8f0',
          padding: '14px 18px',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          flexWrap: 'wrap',
          gap: 12
        }}
      >
        {/* Left: Search & Status Pills */}
        <div style={{ display: 'flex', alignItems: 'center', gap: 14, flexWrap: 'wrap', flex: 1 }}>
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: 8,
              backgroundColor: '#f8fafc',
              border: '1px solid #cbd5e1',
              borderRadius: 8,
              padding: '6px 12px',
              minWidth: 260
            }}
          >
            <Search size={15} color="#94a3b8" />
            <input
              type="text"
              placeholder="Search school name, slug, or contact email..."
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
          <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
            <button
              type="button"
              onClick={() => setStatusFilter('ALL')}
              style={{
                backgroundColor: statusFilter === 'ALL' ? '#1d4ed8' : '#f1f5f9',
                color: statusFilter === 'ALL' ? '#ffffff' : '#475569',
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
                backgroundColor: statusFilter === 'ACTIVE' ? '#1d4ed8' : '#f1f5f9',
                color: statusFilter === 'ACTIVE' ? '#ffffff' : '#475569',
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
                backgroundColor: statusFilter === 'SUSPENDED' ? '#1d4ed8' : '#f1f5f9',
                color: statusFilter === 'SUSPENDED' ? '#ffffff' : '#475569',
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
        <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
          <select
            value={planFilter}
            onChange={(e) => setPlanFilter(e.target.value)}
            style={{
              backgroundColor: '#f8fafc',
              border: '1px solid #cbd5e1',
              borderRadius: 8,
              padding: '6px 12px',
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
        </div>
      </div>

      {/* Directory Table */}
      <div
        style={{
          backgroundColor: '#ffffff',
          borderRadius: 12,
          border: '1px solid #e2e8f0',
          overflow: 'hidden',
          boxShadow: '0 1px 2px rgba(15, 23, 42, 0.03)'
        }}
      >
        <div style={{ overflowX: 'auto', width: '100%' }}>
          <table style={{ width: '100%', minWidth: '780px', borderCollapse: 'collapse', textAlign: 'left', fontSize: '13px' }}>
            <thead>
              <tr style={{ backgroundColor: '#f8fafc', borderBottom: '1px solid #e2e8f0', color: '#64748b' }}>
                <th style={{ padding: '12px 14px', fontWeight: 600, width: '25%', whiteSpace: 'nowrap' }}>School Name</th>
                <th style={{ padding: '12px 14px', fontWeight: 600, width: '16%', whiteSpace: 'nowrap' }}>Identifier / Slug</th>
                <th style={{ padding: '12px 14px', fontWeight: 600, width: '22%', whiteSpace: 'nowrap' }}>Contact Email</th>
                <th style={{ padding: '12px 14px', fontWeight: 600, width: '11%', whiteSpace: 'nowrap' }}>Plan</th>
                <th style={{ padding: '12px 14px', fontWeight: 600, width: '12%', whiteSpace: 'nowrap' }}>Tenant Status</th>
                <th style={{ padding: '12px 14px', fontWeight: 600, width: '10%', whiteSpace: 'nowrap' }}>Created</th>
                <th style={{ padding: '12px 16px', fontWeight: 600, textAlign: 'right', width: '80px', whiteSpace: 'nowrap' }}>Actions</th>
              </tr>
            </thead>
            <tbody>
              {filteredOrgs.length === 0 ? (
                <tr>
                  <td colSpan={7} style={{ padding: '36px', textAlign: 'center', color: '#94a3b8' }}>
                    No schools matching your search criteria.
                  </td>
                </tr>
              ) : (
                filteredOrgs.map((org) => {
                  const isSuspended = org.status === 'SUSPENDED';
                  const appCount = (org.enabledApplications || []).length;

                  return (
                    <tr
                      key={org.id}
                      style={{ borderBottom: '1px solid #f1f5f9', cursor: 'pointer' }}
                      onClick={() => onSelectSchool(org)}
                    >
                      <td style={{ padding: '12px 14px', whiteSpace: 'nowrap' }}>
                        <div style={{ fontWeight: 600, color: '#0f172a', whiteSpace: 'nowrap' }}>
                          {org.name}
                        </div>
                        <div style={{ fontSize: '11px', color: '#64748b', marginTop: 2, whiteSpace: 'nowrap' }}>
                          #{org.id} · {appCount > 0 ? `${appCount} apps provisioned` : 'Core apps'}
                        </div>
                      </td>
                      <td style={{ padding: '12px 14px', whiteSpace: 'nowrap' }}>
                        <span
                          style={{
                            fontFamily: 'monospace',
                            fontSize: '11px',
                            backgroundColor: '#f1f5f9',
                            color: '#334155',
                            padding: '3px 8px',
                            borderRadius: 4,
                            whiteSpace: 'nowrap',
                            display: 'inline-block'
                          }}
                        >
                          {org.slug}
                        </span>
                      </td>
                      <td style={{ padding: '12px 14px', whiteSpace: 'nowrap' }}>
                        <div style={{ color: '#0f172a', fontWeight: 500, fontSize: '12px', whiteSpace: 'nowrap' }}>
                          {org.contactEmail || `${org.slug}@myschoolcare.in`}
                        </div>
                      </td>
                      <td style={{ padding: '12px 14px', whiteSpace: 'nowrap' }}>
                        <span style={{ fontWeight: 600, color: '#0f172a', fontSize: '12px', whiteSpace: 'nowrap' }}>
                          {org.planName || 'STANDARD'}
                        </span>
                      </td>
                      <td style={{ padding: '12px 14px', whiteSpace: 'nowrap' }}>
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
                              fontWeight: 600,
                              whiteSpace: 'nowrap'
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
                              fontWeight: 600,
                              whiteSpace: 'nowrap'
                            }}
                          >
                            <span style={{ width: 6, height: 6, borderRadius: '50%', backgroundColor: '#16a34a' }} />
                            Active
                          </span>
                        )}
                      </td>
                      <td style={{ padding: '12px 14px', color: '#64748b', fontSize: '12px', whiteSpace: 'nowrap' }}>
                        {org.createdAt ? org.createdAt.slice(0, 10) : '2026-11-28'}
                      </td>
                      <td style={{ padding: '12px 16px', textAlign: 'right', whiteSpace: 'nowrap' }}>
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
                              fontWeight: 600,
                              color: '#334155',
                              cursor: 'pointer',
                              whiteSpace: 'nowrap'
                            }}
                          >
                            Details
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
      </div>
    </div>
  );
}
