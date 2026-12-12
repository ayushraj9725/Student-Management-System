'use client';

import React from 'react';
import Link from 'next/link';
import { UserPlus, BarChart3, LayoutGrid, Sliders } from 'lucide-react';

export default function QuickActions({
  role = 'Principal',
  activeTenantSlug = 'greenwood',
  onShowToast,
  onOpenSidebarCustomizer
}) {
  return (
    <section style={{ marginBottom: '32px' }}>
      {/* Header with Title on Left and Role Scope on Right matching Reference */}
      <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '14px', flexWrap: 'wrap', gap: '8px' }}>
        <h2 style={{ fontSize: '1rem', fontWeight: 700, color: '#0f172a', margin: 0 }}>
          Quick Actions
        </h2>
        <span style={{ fontSize: '0.8rem', color: '#64748b', fontWeight: 500 }}>
          Role-scoped shortcuts for {role}
        </span>
      </div>

      {/* 4 Actions Row matching Reference */}
      <div
        style={{
          display: 'grid',
          gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))',
          gap: '12px',
        }}
      >
        {/* Action 1: Enroll Student (Solid Vibrant Purple/Indigo) */}
        <Link
          href="/students?action=enroll"
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            gap: '8px',
            backgroundColor: '#4f46e5',
            color: '#ffffff',
            padding: '11px 18px',
            borderRadius: '8px',
            fontWeight: 600,
            fontSize: '13px',
            textDecoration: 'none',
            border: 'none',
            boxShadow: '0 1px 2px rgba(79, 70, 229, 0.2)',
            transition: 'background-color 0.15s ease'
          }}
          onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#4338ca')}
          onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#4f46e5')}
          title="Enroll new student"
        >
          <UserPlus size={16} />
          <span>Enroll Student</span>
        </Link>

        {/* Action 2: View Reports (Clean White Card) */}
        <button
          type="button"
          onClick={() => onShowToast('Academic & operational telemetry reports are up to date.')}
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            gap: '8px',
            backgroundColor: '#ffffff',
            color: '#334155',
            padding: '11px 18px',
            borderRadius: '8px',
            fontWeight: 600,
            fontSize: '13px',
            border: '1px solid #e2e8f0',
            cursor: 'pointer',
            transition: 'all 0.15s ease'
          }}
          onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#f8fafc')}
          onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#ffffff')}
          title="Open School Reports"
        >
          <BarChart3 size={16} color="#64748b" />
          <span>View Reports</span>
        </button>

        {/* Action 3: Operations Dashboard */}
        <Link
          href={`/${activeTenantSlug}/admin`}
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            gap: '8px',
            backgroundColor: '#ffffff',
            color: '#334155',
            padding: '11px 18px',
            borderRadius: '8px',
            fontWeight: 600,
            fontSize: '13px',
            border: '1px solid #e2e8f0',
            textDecoration: 'none',
            transition: 'all 0.15s ease'
          }}
          onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#f8fafc')}
          onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#ffffff')}
          title="Open Operational Overview"
        >
          <LayoutGrid size={16} color="#64748b" />
          <span>Operations Dashboard</span>
        </Link>

        {/* Action 4: Manage Sidebar Modules (Soft Indigo Highlight) */}
        <button
          type="button"
          onClick={() => {
            if (onOpenSidebarCustomizer) onOpenSidebarCustomizer();
            else onShowToast('Sidebar navigation modules are configured for your institutional role.');
          }}
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            gap: '8px',
            backgroundColor: '#f5f3ff',
            color: '#4f46e5',
            padding: '11px 18px',
            borderRadius: '8px',
            fontWeight: 600,
            fontSize: '13px',
            border: '1px solid #c7d2fe',
            cursor: 'pointer',
            transition: 'all 0.15s ease'
          }}
          onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#ede9fe')}
          onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#f5f3ff')}
          title="Configure active workspace sidebar modules"
        >
          <Sliders size={16} color="#4f46e5" />
          <span>Manage Sidebar Modules</span>
        </button>
      </div>
    </section>
  );
}
