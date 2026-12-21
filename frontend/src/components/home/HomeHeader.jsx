'use client';

import React, { useState, useRef, useEffect } from 'react';
import Link from 'next/link';
import { LogOut, User, Building2 } from 'lucide-react';
import NotificationBell from '../communication/NotificationBell';
import { formatLabel } from '../../utils/formatLabel';

export default function HomeHeader({
  user,
  onLogout,
  activeOrg,
  currentRole = 'Principal',
  isSuperAdmin = false
}) {
  const [isUserMenuOpen, setIsUserMenuOpen] = useState(false);
  const userMenuRef = useRef(null);

  // Close user menu on outside click
  useEffect(() => {
    function handleClickOutside(event) {
      if (userMenuRef.current && !userMenuRef.current.contains(event.target)) {
        setIsUserMenuOpen(false);
      }
    }
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  const notificationSlug = activeOrg?.slug || user?.organizationSlug || null;
  const roleDisplay = user?.role === 'PLATFORM_SUPER_ADMIN'
    ? 'Super Admin'
    : user?.role === 'SCHOOL_ADMIN'
    ? 'Principal'
    : currentRole || 'Principal';

  return (
    <header
      style={{
        position: 'sticky',
        top: 0,
        zIndex: 40,
        width: '100%',
        backgroundColor: '#ffffff',
        borderBottom: '1px solid #e2e8f0',
        boxShadow: '0 1px 2px rgba(15, 23, 42, 0.02)'
      }}
    >
      <div
        style={{
          width: '100%',
          maxWidth: '1440px',
          margin: '0 auto',
          padding: '12px clamp(16px, 3vw, 48px)',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: '16px'
        }}
      >
        {/* Left: Brand Logo & Title */}
        <Link
          href="/"
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: '10px',
            textDecoration: 'none',
            color: 'inherit'
          }}
        >
          <img
            src="/logo.png"
            alt="My School Care Logo"
            style={{
              width: '32px',
              height: '32px',
              objectFit: 'contain'
            }}
          />
          <span style={{ fontSize: '1.2rem', fontWeight: 800, color: '#0f172a', letterSpacing: '-0.02em' }}>
            My School Care
          </span>
        </Link>

        {/* Right: School-Scoped Controls (Active Tenant, Role, Notification Bell, and User Profile) */}
        <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
          {/* Active School / Tenant Identity Badge */}
          {activeOrg && (
            <div
              style={{
                padding: '6px 14px',
                fontSize: '13px',
                fontWeight: 600,
                color: '#0f172a',
                borderRadius: '8px',
                border: '1px solid #e2e8f0',
                backgroundColor: '#f8fafc',
                display: 'inline-flex',
                alignItems: 'center',
                gap: '8px',
                userSelect: 'none'
              }}
              title={`Active School Workspace: ${activeOrg.name || activeOrg.slug}`}
            >
              <Building2 size={15} color="#4f46e5" />
              <span>
                {activeOrg.name || activeOrg.slug}
                {activeOrg.planName ? ` (${formatLabel(activeOrg.planName)})` : ''}
              </span>
            </div>
          )}

          {/* Role Pill Display matching Reference: Role: Principal */}
          <div
            style={{
              padding: '6px 14px',
              fontSize: '13px',
              fontWeight: 500,
              color: '#334155',
              borderRadius: '8px',
              border: '1px solid #e2e8f0',
              backgroundColor: '#ffffff',
              display: 'inline-flex',
              alignItems: 'center',
              gap: '6px',
              userSelect: 'none'
            }}
          >
            <span>Role: {roleDisplay}</span>
          </div>

          {notificationSlug && !isSuperAdmin && <NotificationBell slug={notificationSlug} />}

          {/* User Profile / Logout Menu */}
          <div style={{ position: 'relative' }} ref={userMenuRef}>
            <button
              type="button"
              onClick={() => setIsUserMenuOpen((prev) => !prev)}
              style={{
                width: '38px',
                height: '38px',
                borderRadius: '8px',
                border: '1px solid #e2e8f0',
                backgroundColor: '#ffffff',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                cursor: 'pointer',
                color: '#334155',
                transition: 'background-color 0.15s ease'
              }}
              onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#f8fafc')}
              onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#ffffff')}
              title={user?.fullName || 'User Profile'}
            >
              <User size={18} />
            </button>

            {isUserMenuOpen && (
              <div
                style={{
                  position: 'absolute',
                  right: 0,
                  top: 'calc(100% + 8px)',
                  width: '200px',
                  backgroundColor: '#ffffff',
                  border: '1px solid #e2e8f0',
                  borderRadius: '10px',
                  padding: '8px',
                  boxShadow: '0 10px 15px -3px rgba(15, 23, 42, 0.08)',
                  zIndex: 60
                }}
              >
                <div style={{ padding: '8px 10px', borderBottom: '1px solid #f1f5f9' }}>
                  <div style={{ fontSize: '13px', fontWeight: 600, color: '#0f172a' }}>
                    {user?.fullName || user?.username || 'School Staff'}
                  </div>
                  <div style={{ fontSize: '11px', color: '#64748b' }}>
                    {user?.email || 'Logged In'}
                  </div>
                </div>

                {isSuperAdmin && (
                  <Link
                    href="/platform"
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      gap: '8px',
                      padding: '8px 10px',
                      fontSize: '12px',
                      fontWeight: 500,
                      color: '#0f172a',
                      textDecoration: 'none',
                      borderRadius: '6px'
                    }}
                    onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#f8fafc')}
                    onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = 'transparent')}
                  >
                    <span>Platform Console</span>
                  </Link>
                )}

                <button
                  type="button"
                  onClick={() => {
                    setIsUserMenuOpen(false);
                    if (onLogout) onLogout();
                  }}
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    gap: '8px',
                    width: '100%',
                    padding: '8px 10px',
                    fontSize: '12px',
                    fontWeight: 500,
                    color: '#dc2626',
                    background: 'none',
                    border: 'none',
                    cursor: 'pointer',
                    borderRadius: '6px',
                    textAlign: 'left'
                  }}
                  onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#fef2f2')}
                  onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = 'transparent')}
                >
                  <LogOut size={14} />
                  <span>Sign Out</span>
                </button>
              </div>
            )}
          </div>
        </div>
      </div>
    </header>
  );
}
