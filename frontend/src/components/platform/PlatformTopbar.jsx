import React from 'react';
import Link from 'next/link';
import { RefreshCw, Plus, ChevronRight, Shield, ArrowLeft, Menu } from 'lucide-react';

/**
 * Topbar for Platform Control.
 * - Home navigation link and breadcrumb trail.
 * - Platform Super Admin indicator badge.
 * - Refresh button.
 * - Solid Navy Blue primary action button (+ Onboard School).
 * - Full responsive mobile support with drawer toggle.
 */
export default function PlatformTopbar({
  breadcrumbs = [],
  onRefresh,
  onOpenOnboard,
  isRefreshing,
  isMobile = false,
  onToggleMobileSidebar,
  currentUser
}) {
  return (
    <header
      style={{
        height: '64px',
        backgroundColor: '#ffffff',
        borderBottom: '1px solid #e2e8f0',
        padding: isMobile ? '0 14px' : '0 28px',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'space-between',
        position: 'sticky',
        top: 0,
        zIndex: 20,
        boxSizing: 'border-box'
      }}
    >
      {/* Left: Mobile Menu Toggle + Home Navigation + Breadcrumbs */}
      <div style={{ display: 'flex', alignItems: 'center', gap: isMobile ? 8 : 14, minWidth: 0 }}>
        {isMobile && (
          <button
            type="button"
            onClick={onToggleMobileSidebar}
            title="Open platform menu"
            style={{
              backgroundColor: '#f8fafc',
              border: '1px solid #cbd5e1',
              borderRadius: 6,
              padding: '6px',
              color: '#0f172a',
              cursor: 'pointer',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              flexShrink: 0
            }}
          >
            <Menu size={18} />
          </button>
        )}

        <Link
          href="/"
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: 5,
            padding: '5px 8px',
            borderRadius: 6,
            backgroundColor: '#f8fafc',
            border: '1px solid #e2e8f0',
            color: '#475569',
            fontSize: '12px',
            fontWeight: 500,
            textDecoration: 'none',
            flexShrink: 0,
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

        {!isMobile && (
          <>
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
                      cursor: crumb.onClick ? 'pointer' : 'default',
                      whiteSpace: 'nowrap'
                    }}
                    onClick={crumb.onClick}
                  >
                    {crumb.label}
                  </span>
                </React.Fragment>
              ))}
            </nav>
          </>
        )}
      </div>

      {/* Right Actions */}
      <div style={{ display: 'flex', alignItems: 'center', gap: isMobile ? 8 : 12, flexShrink: 0 }}>
        {/* Platform Super Admin Badge (hidden on ultra-small screens to preserve button space) */}
        {!isMobile && (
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
              fontWeight: 600,
              whiteSpace: 'nowrap'
            }}
          >
            <Shield size={12} color="#0284c7" />
            <span>
              {currentUser?.role === 'ONBOARDING_SPECIALIST' ? 'Onboarding Specialist' :
               currentUser?.role === 'SUPPORT_ENGINEER' ? 'Support Engineer' :
               currentUser?.role === 'BILLING_OPERATIONS' ? 'Billing Operations' :
               'Platform Super Admin'}
            </span>
          </div>
        )}

        {onRefresh && (
          <button
            type="button"
            onClick={onRefresh}
            disabled={isRefreshing}
            title="Refresh platform data"
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 6,
              padding: isMobile ? '6px' : '6px 12px',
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
            {!isMobile && <span>Refresh</span>}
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
              padding: isMobile ? '7px 10px' : '8px 16px',
              backgroundColor: '#172b4d', // Enterprise Midnight Navy
              border: '1px solid #172b4d',
              borderRadius: '6px', // Subtle crisp 6px radius
              fontSize: isMobile ? '12px' : '13px',
              fontWeight: 600,
              color: '#ffffff',
              cursor: 'pointer',
              boxShadow: '0 1px 2px rgba(23, 43, 77, 0.15)',
              transition: 'background-color 0.15s ease',
              whiteSpace: 'nowrap'
            }}
            onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#112038')}
            onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#172b4d')}
          >
            <Plus size={14} />
            <span>{isMobile ? 'Onboard' : 'Onboard School'}</span>
          </button>
        )}
      </div>
    </header>
  );
}
