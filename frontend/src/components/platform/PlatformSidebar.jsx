import React from 'react';
import {
  LayoutDashboard,
  Building2,
  CreditCard,
  Users,
  HelpCircle,
  Sliders,
  FileText,
  LogOut
} from 'lucide-react';

/**
 * Enterprise Platform Control Sidebar.
 * - 260px fixed width, crisp 1px right border (#e2e8f0)
 * - Official My School Care branding (/logo.png)
 * - Grouped menus with Title Case labels
 * - Active state in subtle navy/sky highlight
 */
export default function PlatformSidebar({ activeView, setActiveView, onLogout, currentUser }) {
  const menuGroups = [
    {
      title: null,
      items: [
        { id: 'overview', label: 'Overview', icon: LayoutDashboard },
        { id: 'schools', label: 'Schools / Tenants', icon: Building2 }
      ]
    },
    {
      title: 'Commercial',
      items: [
        { id: 'subscriptions', label: 'Subscription & Plans', icon: CreditCard },
        { id: 'platform_users', label: 'Platform Users', icon: Users },
        { id: 'support_requests', label: 'Support & Requests', icon: HelpCircle }
      ]
    },
    {
      title: 'System',
      items: [
        { id: 'platform_config', label: 'Platform Configuration', icon: Sliders },
        { id: 'audit_logs', label: 'Audit Logs', icon: FileText }
      ]
    }
  ];

  return (
    <aside
      style={{
        width: '260px',
        minWidth: '260px',
        height: '100vh',
        position: 'sticky',
        top: 0,
        backgroundColor: '#ffffff',
        borderRight: '1px solid #e2e8f0',
        display: 'flex',
        flexDirection: 'column',
        justifyContent: 'space-between',
        fontFamily: 'Inter, system-ui, -apple-system, sans-serif',
        zIndex: 30
      }}
    >
      {/* Brand Header with Official My School Care Logo */}
      <div>
        <div
          style={{
            height: '64px',
            padding: '0 20px',
            borderBottom: '1px solid #e2e8f0',
            display: 'flex',
            alignItems: 'center',
            gap: 12,
            boxSizing: 'border-box'
          }}
        >
          <img
            src="/logo.png"
            alt="My School Care Logo"
            style={{
              width: 36,
              height: 36,
              objectFit: 'contain',
              flexShrink: 0
            }}
          />
          <div>
            <div
              style={{
                fontSize: '15px',
                fontWeight: 700,
                color: '#0f172a',
                letterSpacing: '-0.01em',
                lineHeight: 1.2
              }}
            >
              My School Care
            </div>
            <div
              style={{
                fontSize: '11px',
                color: '#64748b',
                fontWeight: 500,
                marginTop: 2
              }}
            >
              Platform Control
            </div>
          </div>
        </div>

        {/* Navigation Groups */}
        <nav style={{ padding: '16px 12px', display: 'flex', flexDirection: 'column', gap: 18 }}>
          {menuGroups.map((group, gIdx) => (
            <div key={gIdx}>
              {group.title && (
                <div
                  style={{
                    padding: '0 12px 6px',
                    fontSize: '11px',
                    fontWeight: 600,
                    color: '#94a3b8',
                    textTransform: 'none',
                    letterSpacing: '0.02em'
                  }}
                >
                  {group.title}
                </div>
              )}
              <div style={{ display: 'flex', flexDirection: 'column', gap: 2 }}>
                {group.items.map((item) => {
                  const Icon = item.icon;
                  const isActive = activeView === item.id || (activeView.startsWith('school_detail') && item.id === 'schools');
                  return (
                    <button
                      key={item.id}
                      type="button"
                      onClick={() => setActiveView(item.id)}
                      style={{
                        display: 'flex',
                        alignItems: 'center',
                        gap: 12,
                        width: '100%',
                        padding: '9px 12px',
                        borderRadius: 8,
                        border: 'none',
                        cursor: 'pointer',
                        fontSize: '13px',
                        fontWeight: isActive ? 600 : 500,
                        backgroundColor: isActive ? '#f1f5f9' : 'transparent',
                        color: isActive ? '#0f172a' : '#475569',
                        textAlign: 'left',
                        transition: 'background-color 0.15s ease, color 0.15s ease'
                      }}
                      onMouseEnter={(e) => {
                        if (!isActive) {
                          e.currentTarget.style.backgroundColor = '#f8fafc';
                          e.currentTarget.style.color = '#0f172a';
                        }
                      }}
                      onMouseLeave={(e) => {
                        if (!isActive) {
                          e.currentTarget.style.backgroundColor = 'transparent';
                          e.currentTarget.style.color = '#475569';
                        }
                      }}
                    >
                      <Icon size={16} color={isActive ? '#0f172a' : '#64748b'} />
                      <span>{item.label}</span>
                    </button>
                  );
                })}
              </div>
            </div>
          ))}
        </nav>
      </div>

      {/* User Footer Profile */}
      <div
        style={{
          padding: '16px 20px',
          borderTop: '1px solid #f1f5f9',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          backgroundColor: '#fafafa'
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: 10, minWidth: 0 }}>
          <div
            style={{
              width: 32,
              height: 32,
              borderRadius: '50%',
              backgroundColor: '#0f172a',
              color: '#ffffff',
              fontSize: '11px',
              fontWeight: 700,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              flexShrink: 0
            }}
          >
            AR
          </div>
          <div style={{ minWidth: 0, overflow: 'hidden' }}>
            <div
              style={{
                fontSize: '12px',
                fontWeight: 600,
                color: '#0f172a',
                whiteSpace: 'nowrap',
                textOverflow: 'ellipsis',
                overflow: 'hidden'
              }}
            >
              {currentUser?.fullName || 'Ayush Raj'}
            </div>
            <div style={{ fontSize: '10px', color: '#64748b', whiteSpace: 'nowrap' }}>
              Super Admin · Internal
            </div>
          </div>
        </div>

        <button
          type="button"
          onClick={onLogout}
          title="Sign out of platform console"
          style={{
            border: 'none',
            background: 'none',
            cursor: 'pointer',
            padding: 6,
            borderRadius: 6,
            color: '#94a3b8',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center'
          }}
          onMouseEnter={(e) => (e.currentTarget.style.color = '#ef4444')}
          onMouseLeave={(e) => (e.currentTarget.style.color = '#94a3b8')}
        >
          <LogOut size={16} />
        </button>
      </div>
    </aside>
  );
}
