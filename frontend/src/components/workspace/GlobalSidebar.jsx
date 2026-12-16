'use client';

import React, { useState } from 'react';
import Link from 'next/link';
import { LayoutGrid, Sliders, X, ChevronLeft, ChevronRight, ChevronDown } from 'lucide-react';
import { getVisibleWorkspaceModules } from '../../config/workspaceNavigation';

export default function GlobalSidebar({
  activeOrg,
  user,
  activeItemId = 'dashboard',
  onSelectItem,
  onOpenCustomizeSidebar,
  isMobile = false,
  mobileOpen = false,
  onCloseMobile
}) {
  const schoolName = activeOrg?.name || user?.organizationName || 'School Workspace';
  const schoolSlug = activeOrg?.slug || user?.organizationSlug || 'school';
  const initials = schoolName
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((w) => w[0].toUpperCase())
    .join('') || 'SC';

  const userFullName = user?.fullName || 'Administrator';
  const userInitials = userFullName
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((w) => w[0].toUpperCase())
    .join('') || 'AD';

  const roleDisplay = user?.role === 'PLATFORM_SUPER_ADMIN'
    ? 'Super Admin'
    : user?.role === 'SCHOOL_ADMIN' || user?.role === 'ADMIN'
    ? 'Principal'
    : user?.role || 'Staff';

  const [isCollapsed, setIsCollapsed] = useState(false);
  const [closedGroups, setClosedGroups] = useState({});
  const effectiveCollapsed = isMobile ? false : isCollapsed;
  const sidebarWidth = effectiveCollapsed ? '72px' : '260px';

  const toggleGroup = (code) => {
    setClosedGroups((prev) => ({ ...prev, [code]: !prev[code] }));
  };

  const visibleModules = getVisibleWorkspaceModules(activeOrg, user);

  const asideStyle = isMobile
    ? {
        position: 'fixed',
        top: 0,
        left: 0,
        bottom: 0,
        width: '260px',
        backgroundColor: '#ffffff',
        borderRight: '1px solid #e2e8f0',
        display: 'flex',
        flexDirection: 'column',
        justifyContent: 'space-between',
        zIndex: 60,
        transform: mobileOpen ? 'translateX(0)' : 'translateX(-100%)',
        transition: 'transform 0.25s cubic-bezier(0.4, 0, 0.2, 1)',
        boxShadow: mobileOpen ? '4px 0 24px rgba(15, 23, 42, 0.16)' : 'none',
        fontFamily: 'Inter, system-ui, -apple-system, sans-serif'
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
        zIndex: 30,
        transition: 'width 0.2s ease, min-width 0.2s ease, max-width 0.2s ease',
        fontFamily: 'Inter, system-ui, -apple-system, sans-serif'
      };

  return (
    <aside style={asideStyle}>
      {/* Top School Brand Header — exact 64px height to align flush with WorkspaceTopbar */}
      <div style={{ display: 'flex', flexDirection: 'column', minHeight: 0, flex: 1 }}>
        <div
          style={{
            height: '64px',
            boxSizing: 'border-box',
            padding: effectiveCollapsed ? '0 10px' : '0 14px',
            borderBottom: '1px solid #e2e8f0',
            display: 'flex',
            alignItems: 'center',
            justifyContent: effectiveCollapsed ? 'center' : 'space-between',
            gap: '8px'
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: '10px', minWidth: 0 }}>
            <div
              onClick={() => !isMobile && setIsCollapsed((p) => !p)}
              title={schoolName}
              style={{
                width: '34px',
                height: '34px',
                borderRadius: '8px',
                backgroundColor: '#4f46e5',
                color: '#ffffff',
                fontWeight: 700,
                fontSize: '13px',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                flexShrink: 0,
                cursor: isMobile ? 'default' : 'pointer'
              }}
            >
              {initials}
            </div>
            {!effectiveCollapsed && (
              <div style={{ minWidth: 0 }}>
                <div
                  style={{
                    fontSize: '14px',
                    fontWeight: 700,
                    color: '#0f172a',
                    whiteSpace: 'nowrap',
                    overflow: 'hidden',
                    textOverflow: 'ellipsis'
                  }}
                >
                  {schoolName}
                </div>
                <div
                  style={{
                    fontSize: '11px',
                    color: '#64748b',
                    whiteSpace: 'nowrap',
                    overflow: 'hidden',
                    textOverflow: 'ellipsis'
                  }}
                >
                  {schoolSlug}.myschoolcare.local
                </div>
              </div>
            )}
          </div>

          {isMobile ? (
            <button
              type="button"
              onClick={onCloseMobile}
              aria-label="Close sidebar"
              style={{
                background: '#f8fafc',
                border: '1px solid #e2e8f0',
                borderRadius: '6px',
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
          ) : (
            <button
              type="button"
              onClick={() => setIsCollapsed((p) => !p)}
              title={effectiveCollapsed ? 'Expand sidebar' : 'Collapse sidebar'}
              style={{
                background: '#f8fafc',
                border: '1px solid #e2e8f0',
                borderRadius: '6px',
                padding: '4px',
                color: '#64748b',
                cursor: 'pointer',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                flexShrink: 0
              }}
            >
              {effectiveCollapsed ? <ChevronRight size={14} /> : <ChevronLeft size={14} />}
            </button>
          )}
        </div>

        {/* Scrollable Navigation */}
        <nav style={{ flex: 1, overflowY: 'auto', padding: effectiveCollapsed ? '14px 8px' : '14px 12px', display: 'flex', flexDirection: 'column', gap: effectiveCollapsed ? '8px' : '12px' }}>
          {/* Primary Dashboard Item */}
          <div>
            <Link
              href="/workspace"
              title="Dashboard"
              onClick={() => {
                onSelectItem?.('dashboard');
                if (isMobile) onCloseMobile?.();
              }}
              style={{
                display: 'flex',
                alignItems: 'center',
                justifyContent: effectiveCollapsed ? 'center' : 'flex-start',
                gap: effectiveCollapsed ? 0 : '10px',
                padding: effectiveCollapsed ? '10px 0' : '9px 12px',
                borderRadius: '8px',
                fontSize: '13px',
                fontWeight: activeItemId === 'dashboard' ? 600 : 500,
                backgroundColor: activeItemId === 'dashboard' ? '#eef2ff' : 'transparent',
                color: activeItemId === 'dashboard' ? '#4f46e5' : '#334155',
                textDecoration: 'none',
                transition: 'background-color 0.15s ease'
              }}
            >
              <LayoutGrid size={17} color={activeItemId === 'dashboard' ? '#4f46e5' : '#64748b'} />
              {!effectiveCollapsed && <span>Dashboard</span>}
            </Link>
          </div>

          {/* Dynamic Role & Feature-Flag Scoped Module Groups */}
          {visibleModules.map((mod) => {
            const Icon = mod.icon;
            const isGroupOpen = !closedGroups[mod.code];

            if (effectiveCollapsed) {
              return (
                <button
                  key={mod.code}
                  type="button"
                  title={mod.title}
                  onClick={() => {
                    setIsCollapsed(false);
                    setClosedGroups((prev) => ({ ...prev, [mod.code]: false }));
                  }}
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    width: '100%',
                    padding: '10px 0',
                    borderRadius: '8px',
                    border: 'none',
                    backgroundColor: 'transparent',
                    color: '#64748b',
                    cursor: 'pointer'
                  }}
                >
                  <Icon size={17} />
                </button>
              );
            }

            return (
              <div key={mod.code} style={{ display: 'flex', flexDirection: 'column', gap: '4px' }}>
                <button
                  type="button"
                  onClick={() => toggleGroup(mod.code)}
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    width: '100%',
                    padding: '5px 12px',
                    borderRadius: '6px',
                    border: 'none',
                    backgroundColor: 'transparent',
                    fontSize: '12px',
                    fontWeight: 600,
                    color: '#94a3b8',
                    cursor: 'pointer',
                    textAlign: 'left'
                  }}
                >
                  <span style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                    <Icon size={14} color="#94a3b8" />
                    <span>{mod.title}</span>
                  </span>
                  {isGroupOpen ? <ChevronDown size={13} color="#94a3b8" /> : <ChevronRight size={13} color="#94a3b8" />}
                </button>

                {isGroupOpen && (
                  <div style={{ display: 'flex', flexDirection: 'column', gap: '2px' }}>
                    {mod.items.map((item) => {
                      const href = item.hrefResolver ? item.hrefResolver(schoolSlug) : item.href;
                      const isActive = activeItemId === item.id;
                      return (
                        <Link
                          key={item.id}
                          href={href}
                          onClick={() => {
                            onSelectItem?.(item.id);
                            if (isMobile) onCloseMobile?.();
                          }}
                          style={{
                            display: 'block',
                            padding: '7px 12px 7px 34px',
                            borderRadius: '8px',
                            fontSize: '13px',
                            fontWeight: isActive ? 600 : 500,
                            backgroundColor: isActive ? '#eef2ff' : 'transparent',
                            color: isActive ? '#4f46e5' : '#334155',
                            textDecoration: 'none',
                            transition: 'background-color 0.15s ease, color 0.15s ease'
                          }}
                        >
                          {item.label}
                        </Link>
                      );
                    })}
                  </div>
                )}
              </div>
            );
          })}
        </nav>
      </div>

      {/* Bottom Footer: Customize Sidebar only (User Profile lives in Topbar) */}
      <div style={{ borderTop: '1px solid #e2e8f0', padding: '12px', backgroundColor: '#ffffff' }}>
        <button
          type="button"
          onClick={onOpenCustomizeSidebar}
          title="Customize Sidebar"
          style={{
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            gap: '8px',
            width: '100%',
            padding: '8px 12px',
            borderRadius: '8px',
            border: '1px solid #e2e8f0',
            backgroundColor: '#ffffff',
            color: '#334155',
            fontSize: '13px',
            fontWeight: 500,
            cursor: 'pointer'
          }}
        >
          <Sliders size={14} color="#64748b" />
          {!effectiveCollapsed && <span>Customize Sidebar</span>}
        </button>
      </div>
    </aside>
  );
}
