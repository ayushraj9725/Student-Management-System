import React from 'react';
import Link from 'next/link';
import { RefreshCw, Plus, ChevronRight, Shield, ArrowLeft } from 'lucide-react';

/**
 * Topbar for Platform Control.
 * - Home navigation link and breadcrumb trail.
 * - Platform Super Admin indicator badge.
 * - Refresh button.
 * - Solid Navy Blue primary action button (+ Onboard School).
 */
export default function PlatformTopbar({
  breadcrumbs = [],
  onRefresh,
  onOpenOnboard,
  isRefreshing
}) {
  return (
    <header
      style={{
        height: '64px',
        backgroundColor: '#ffffff',
        borderBottom: '1px solid #e2e8f0',
        padding: '0 28px',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'space-between',
        position: 'sticky',
        top: 0,
        zIndex: 20,
        boxSizing: 'border-box'
      }}
    >
      {/* Left: Home Navigation + Breadcrumbs */}
      <div style={{ display: 'flex', alignItems: 'center', gap: 14 }}>
        <Link
          href="/"
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: 6,
            padding: '5px 10px',
            borderRadius: 6,
            backgroundColor: '#f8fafc',
            border: '1px solid #e2e8f0',
            color: '#475569',
            fontSize: '12px',
            fontWeight: 500,
            textDecoration: 'none',
            transition: 'all 0.15s ease'
          }}
          onMouseEnter={(e) => {
            e.currentTarget.style.backgroundColor = '#f1f5f9';
            e.currentTarget.style.color = '#0f172a';
          }}
          onMouseLeave={(e) => {
            e.currentTarget.style.backgroundColor = '#f8fafc';
            e.currentTarget.style.color = '#475569';
          }}
        >
          <ArrowLeft size={13} />
          <span>Home</span>
        </Link>

        <div style={{ height: 16, width: 1, backgroundColor: '#e2e8f0' }} />

        {/* Breadcrumb Trail */}
        <nav style={{ display: 'flex', alignItems: 'center', gap: 8, fontSize: '13px' }}>
          <span style={{ color: '#64748b', fontWeight: 500 }}>Platform Control</span>
          {breadcrumbs.map((crumb, idx) => (
            <React.Fragment key={idx}>
              <ChevronRight size={14} color="#94a3b8" />
              <span
                style={{
                  color: idx === breadcrumbs.length - 1 ? '#0f172a' : '#64748b',
                  fontWeight: idx === breadcrumbs.length - 1 ? 600 : 500,
                  cursor: crumb.onClick ? 'pointer' : 'default'
                }}
                onClick={crumb.onClick}
              >
                {crumb.label}
              </span>
            </React.Fragment>
          ))}
        </nav>
      </div>

      {/* Right Actions */}
      <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
        {/* Platform Super Admin Badge */}
        <div
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: 6,
            backgroundColor: '#f0f9ff',
            border: '1px solid #bae6fd',
            color: '#0284c7',
            padding: '4px 10px',
            borderRadius: 20,
            fontSize: '11px',
            fontWeight: 600
          }}
        >
          <Shield size={12} color="#0284c7" />
          <span>Platform Super Admin</span>
        </div>

        {onRefresh && (
          <button
            type="button"
            onClick={onRefresh}
            disabled={isRefreshing}
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 6,
              padding: '6px 12px',
              backgroundColor: '#ffffff',
              border: '1px solid #cbd5e1',
              borderRadius: 6,
              fontSize: '12px',
              fontWeight: 500,
              color: '#334155',
              cursor: 'pointer',
              transition: 'all 0.15s ease'
            }}
            onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#f8fafc')}
            onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#ffffff')}
          >
            <RefreshCw size={13} className={isRefreshing ? 'animate-spin' : ''} />
            <span>Refresh</span>
          </button>
        )}

        {onOpenOnboard && (
          <button
            type="button"
            onClick={onOpenOnboard}
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 6,
              padding: '8px 16px',
              backgroundColor: '#1d4ed8', // Enterprise Navy Blue
              border: '1px solid #1d4ed8',
              borderRadius: '6px', // Subtle crisp 6px radius
              fontSize: '13px',
              fontWeight: 600,
              color: '#ffffff',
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
        )}
      </div>
    </header>
  );
}
