import React from 'react';
import { RefreshCw, Plus, ChevronRight } from 'lucide-react';

/**
 * Topbar for Platform Control.
 * - Clean breadcrumb trail with subtle slate styling.
 * - Solid Navy Blue primary action buttons (#0f172a / #1e293b).
 * - Refresh state indicator.
 */
export default function PlatformTopbar({ breadcrumbs = [], onRefresh, onOpenOnboard, isRefreshing }) {
  return (
    <header
      style={{
        height: '60px',
        backgroundColor: '#ffffff',
        borderBottom: '1px solid #e2e8f0',
        padding: '0 28px',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'space-between',
        position: 'sticky',
        top: 0,
        zIndex: 20
      }}
    >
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

      {/* Right Actions */}
      <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
        {onRefresh && (
          <button
            type="button"
            onClick={onRefresh}
            disabled={isRefreshing}
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: 6,
              padding: '7px 12px',
              backgroundColor: '#ffffff',
              border: '1px solid #cbd5e1',
              borderRadius: 8,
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
              padding: '7px 14px',
              backgroundColor: '#0f172a', // Strict Navy Blue per user requirement
              border: '1px solid #0f172a',
              borderRadius: 8,
              fontSize: '12px',
              fontWeight: 600,
              color: '#ffffff',
              cursor: 'pointer',
              boxShadow: '0 1px 3px rgba(15, 23, 42, 0.15)',
              transition: 'background-color 0.15s ease'
            }}
            onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#1e293b')}
            onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#0f172a')}
          >
            <Plus size={14} />
            <span>Onboard School</span>
          </button>
        )}
      </div>
    </header>
  );
}
