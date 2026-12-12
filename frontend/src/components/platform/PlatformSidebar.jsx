import React, { useState } from 'react';
import {
  LayoutDashboard,
  Building2,
  CreditCard,
  Users,
  HelpCircle,
  Sliders,
  FileText,
  LogOut,
  ChevronLeft,
  ChevronRight,
  X,
  ArrowLeftRight
} from 'lucide-react';

/**
 * Enterprise Platform Control Sidebar.
 * - Dynamic flexible width: 260px expanded, 72px collapsed with > / < toggle
 * - Crisp 1px right border (#e2e8f0)
 * - Official My School Care branding (/logo.png)
 * - Full responsive mobile drawer support with backdrop overlay
 * - Grouped menus with Title Case labels, and icons-only in collapsed state
 */
export default function PlatformSidebar({
  activeView,
  setActiveView,
  onLogout,
  currentUser,
  isCollapsed: controlledCollapsed,
  onToggleCollapse,
  isMobile = false,
  mobileOpen = false,
  onCloseMobile
}) {
  const [internalCollapsed, setInternalCollapsed] = useState(false);
  const isCollapsed = isMobile ? false : (controlledCollapsed !== undefined ? controlledCollapsed : internalCollapsed);
  const toggleCollapse = onToggleCollapse || (() => setInternalCollapsed((prev) => !prev));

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

  const sidebarWidth = isCollapsed ? '72px' : '260px';

  const asideStyle = isMobile
    ? {
        position: 'fixed',
        top: 0,
        left: 0,
        bottom: 0,
        width: '260px',
        minWidth: '260px',
        maxWidth: '260px',
        height: '100vh',
        backgroundColor: '#ffffff',
        borderRight: '1px solid #e2e8f0',
        display: 'flex',
        flexDirection: 'column',
        justifyContent: 'space-between',
        fontFamily: 'Inter, system-ui, -apple-system, sans-serif',
        zIndex: 50,
        transform: mobileOpen ? 'translateX(0)' : 'translateX(-100%)',
        transition: 'transform 0.25s cubic-bezier(0.4, 0, 0.2, 1)',
        boxShadow: mobileOpen ? '4px 0 24px rgba(15, 23, 42, 0.2)' : 'none',
        overflow: 'hidden'
      }
    : {
        width: sidebarWidth,
        minWidth: sidebarWidth,
        maxWidth: sidebarWidth,
        height: '100vh',
        position: 'sticky',
        top: 0,
        backgroundColor: '#ffffff',
        borderRight: '1px solid #e2e8f0',
        display: 'flex',
        flexDirection: 'column',
        justifyContent: 'space-between',
        fontFamily: 'Inter, system-ui, -apple-system, sans-serif',
        zIndex: 30,
        transition:
          'width 0.22s cubic-bezier(0.4, 0, 0.2, 1), min-width 0.22s cubic-bezier(0.4, 0, 0.2, 1), max-width 0.22s cubic-bezier(0.4, 0, 0.2, 1)',
        overflow: 'hidden'
      };

  return (
    <aside style={asideStyle}>
      {/* Brand Header with Official My School Care Logo & Collapse/Expand/Close Toggle */}
      <div>
        <div
          style={{
            height: '64px',
            padding: isCollapsed ? '0 10px' : '0 16px',
            borderBottom: '1px solid #e2e8f0',
            display: 'flex',
            alignItems: 'center',
            justifyContent: isCollapsed ? 'center' : 'space-between',
            boxSizing: 'border-box',
            gap: isCollapsed ? 4 : 8
          }}
        >
          {isMobile ? (
            <>
              <div style={{ display: 'flex', alignItems: 'center', gap: 10, minWidth: 0 }}>
                <img
                  src="/logo.png"
                  alt="My School Care Logo"
                  style={{
                    width: 32,
                    height: 32,
                    objectFit: 'contain',
                    flexShrink: 0
                  }}
                />
                <div style={{ minWidth: 0, overflow: 'hidden' }}>
                  <div
                    style={{
                      fontSize: '15px',
                      fontWeight: 700,
                      color: '#0f172a',
                      lineHeight: 1.2,
                      whiteSpace: 'nowrap'
                    }}
                  >
                    My School Care
                  </div>
                  <div style={{ fontSize: '11px', color: '#64748b', fontWeight: 500, marginTop: 2 }}>
                    Platform Control
                  </div>
                </div>
              </div>
              <button
                type="button"
                onClick={onCloseMobile}
                title="Close sidebar"
                style={{
                  backgroundColor: '#f8fafc',
                  border: '1px solid #cbd5e1',
                  borderRadius: 6,
                  padding: '5px',
                  color: '#475569',
                  cursor: 'pointer',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center'
                }}
              >
                <X size={16} />
              </button>
            </>
          ) : isCollapsed ? (
            <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
              <img
                src="/logo.png"
                alt="My School Care Logo"
                title="My School Care · Platform Control"
                style={{
                  width: 32,
                  height: 32,
                  objectFit: 'contain',
                  flexShrink: 0,
                  cursor: 'pointer'
                }}
                onClick={toggleCollapse}
              />
              <button
                type="button"
                onClick={toggleCollapse}
                title="Expand sidebar"
                style={{
                  backgroundColor: '#f8fafc',
                  border: '1px solid #cbd5e1',
                  borderRadius: 6,
                  padding: '4px',
                  color: '#475569',
                  cursor: 'pointer',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  transition: 'all 0.15s ease'
                }}
                onMouseEnter={(e) => {
                  e.currentTarget.style.backgroundColor = '#1d4ed8';
                  e.currentTarget.style.color = '#ffffff';
                  e.currentTarget.style.borderColor = '#1d4ed8';
                }}
                onMouseLeave={(e) => {
                  e.currentTarget.style.backgroundColor = '#f8fafc';
                  e.currentTarget.style.color = '#475569';
                  e.currentTarget.style.borderColor = '#cbd5e1';
                }}
              >
                <ChevronRight size={14} />
              </button>
            </div>
          ) : (
            <>
              <div style={{ display: 'flex', alignItems: 'center', gap: 10, minWidth: 0 }}>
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
                <div style={{ minWidth: 0, overflow: 'hidden' }}>
                  <div
                    style={{
                      fontSize: '15px',
                      fontWeight: 700,
                      color: '#0f172a',
                      letterSpacing: '-0.01em',
                      lineHeight: 1.2,
                      whiteSpace: 'nowrap',
                      overflow: 'hidden',
                      textOverflow: 'ellipsis'
                    }}
                  >
                    My School Care
                  </div>
                  <div
                    style={{
                      fontSize: '11px',
                      color: '#64748b',
                      fontWeight: 500,
                      marginTop: 2,
                      whiteSpace: 'nowrap'
                    }}
                  >
                    Platform Control
                  </div>
                </div>
              </div>

              {/* Collapse Button `<` */}
              <button
                type="button"
                onClick={toggleCollapse}
                title="Collapse sidebar"
                style={{
                  backgroundColor: '#f8fafc',
                  border: '1px solid #cbd5e1',
                  borderRadius: 6,
                  padding: '5px',
                  color: '#475569',
                  cursor: 'pointer',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  flexShrink: 0,
                  transition: 'all 0.15s ease'
                }}
                onMouseEnter={(e) => {
                  e.currentTarget.style.backgroundColor = '#1d4ed8';
                  e.currentTarget.style.color = '#ffffff';
                  e.currentTarget.style.borderColor = '#1d4ed8';
                }}
                onMouseLeave={(e) => {
                  e.currentTarget.style.backgroundColor = '#f8fafc';
                  e.currentTarget.style.color = '#475569';
                  e.currentTarget.style.borderColor = '#cbd5e1';
                }}
              >
                <ChevronLeft size={15} />
              </button>
            </>
          )}
        </div>

        {/* Quick Link: Preview School Workspace matching Reference Image */}
        <div style={{ padding: isCollapsed ? '12px 8px 4px' : '12px 12px 4px' }}>
          <a
            href={typeof window !== 'undefined' && window.location.port === '4001' ? `http://${window.location.hostname}:4000/` : '/'}
            target="_blank"
            rel="noreferrer"
            title="Preview School Workspace"
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: isCollapsed ? 'center' : 'space-between',
              gap: 8,
              width: '100%',
              padding: isCollapsed ? '9px 0' : '8px 12px',
              backgroundColor: '#f8fafc',
              border: '1px solid #e2e8f0',
              borderRadius: 8,
              fontSize: '12px',
              fontWeight: 600,
              color: '#334155',
              textDecoration: 'none',
              boxSizing: 'border-box',
              transition: 'all 0.15s ease'
            }}
            onMouseEnter={(e) => {
              e.currentTarget.style.backgroundColor = '#f1f5f9';
              e.currentTarget.style.borderColor = '#cbd5e1';
              e.currentTarget.style.color = '#0f172a';
            }}
            onMouseLeave={(e) => {
              e.currentTarget.style.backgroundColor = '#f8fafc';
              e.currentTarget.style.borderColor = '#e2e8f0';
              e.currentTarget.style.color = '#334155';
            }}
          >
            {!isCollapsed && <span>Preview School Workspace</span>}
            <ArrowLeftRight size={13} color="#64748b" />
          </a>
        </div>

        {/* Navigation Groups */}
        <nav style={{ padding: isCollapsed ? '16px 8px' : '16px 12px', display: 'flex', flexDirection: 'column', gap: 14 }}>
          {menuGroups.map((group, gIdx) => (
            <div key={gIdx}>
              {group.title && (
                isCollapsed ? (
                  <div
                    style={{
                      height: 1,
                      backgroundColor: '#f1f5f9',
                      margin: '8px 4px'
                    }}
                  />
                ) : (
                  <div
                    style={{
                      padding: '0 12px 6px',
                      fontSize: '11px',
                      fontWeight: 600,
                      color: '#94a3b8',
                      textTransform: 'none',
                      letterSpacing: '0.02em',
                      whiteSpace: 'nowrap'
                    }}
                  >
                    {group.title}
                  </div>
                )
              )}
              <div style={{ display: 'flex', flexDirection: 'column', gap: 3 }}>
                {group.items.map((item) => {
                  const Icon = item.icon;
                  const isActive = activeView === item.id || (activeView.startsWith('school_detail') && item.id === 'schools');
                  return (
                    <button
                      key={item.id}
                      type="button"
                      onClick={() => {
                        setActiveView(item.id);
                        if (isMobile && onCloseMobile) onCloseMobile();
                      }}
                      title={item.label}
                      style={{
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: isCollapsed ? 'center' : 'flex-start',
                        gap: isCollapsed ? 0 : 12,
                        width: '100%',
                        padding: isCollapsed ? '10px 0' : '9px 12px',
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
                      <Icon size={isCollapsed ? 18 : 16} color={isActive ? '#0f172a' : '#64748b'} />
                      {!isCollapsed && <span style={{ whiteSpace: 'nowrap' }}>{item.label}</span>}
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
          padding: isCollapsed ? '14px 8px' : '16px 16px',
          borderTop: '1px solid #f1f5f9',
          display: 'flex',
          flexDirection: isCollapsed ? 'column' : 'row',
          alignItems: 'center',
          justifyContent: isCollapsed ? 'center' : 'space-between',
          gap: isCollapsed ? 10 : 0,
          backgroundColor: '#fafafa'
        }}
      >
        <div
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: 10,
            minWidth: 0,
            justifyContent: isCollapsed ? 'center' : 'flex-start'
          }}
        >
          <div
            title={currentUser?.fullName || 'Ayush Raj'}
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
            {(currentUser?.fullName || 'Ayush Raj')
              .split(' ')
              .map((n) => n[0])
              .join('')
              .toUpperCase()
              .slice(0, 2) || 'AR'}
          </div>
          {!isCollapsed && (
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
                {currentUser?.role === 'ONBOARDING_SPECIALIST' ? 'Onboarding Specialist' :
                 currentUser?.role === 'SUPPORT_ENGINEER' ? 'Support Engineer' :
                 currentUser?.role === 'BILLING_OPERATIONS' ? 'Billing Operations' :
                 'Super Admin'} · Internal
              </div>
            </div>
          )}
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
