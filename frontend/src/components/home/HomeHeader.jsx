'use client';

import React, { useState, useRef, useEffect } from 'react';
import Link from 'next/link';
import {
  Bell,
  LogOut,
  ChevronDown,
  User,
  X,
  Building2
} from 'lucide-react';

export default function HomeHeader({
  user,
  onLogout,
  onShowToast,
  activeOrg,
  currentRole = 'Principal',
  isSuperAdmin = false
}) {
  const [isNotificationsOpen, setIsNotificationsOpen] = useState(false);
  const [isUserMenuOpen, setIsUserMenuOpen] = useState(false);
  const notificationRef = useRef(null);
  const userMenuRef = useRef(null);

  // Close notifications on outside click
  useEffect(() => {
    function handleClickOutside(event) {
      if (notificationRef.current && !notificationRef.current.contains(event.target)) {
        setIsNotificationsOpen(false);
      }
      if (userMenuRef.current && !userMenuRef.current.contains(event.target)) {
        setIsUserMenuOpen(false);
      }
    }
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  const affiliation = activeOrg?.affiliationBoard || 'ICSE / IB';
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
                {activeOrg.planName ? ` (${activeOrg.planName})` : ''}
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

          {/* Notification Bell with Badge 5 & Exact Flyout Window from Reference */}
          <div style={{ position: 'relative' }} ref={notificationRef}>
            <button
              type="button"
              onClick={() => setIsNotificationsOpen((prev) => !prev)}
              style={{
                position: 'relative',
                width: '38px',
                height: '38px',
                borderRadius: '8px',
                border: '1px solid #e2e8f0',
                backgroundColor: isNotificationsOpen ? '#f8fafc' : '#ffffff',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                cursor: 'pointer',
                color: '#334155',
                transition: 'background-color 0.15s ease'
              }}
              onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#f8fafc')}
              onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = isNotificationsOpen ? '#f8fafc' : '#ffffff')}
              title="Operational Notifications"
              aria-expanded={isNotificationsOpen}
            >
              <Bell size={18} />
              <span
                style={{
                  position: 'absolute',
                  top: -4,
                  right: -4,
                  backgroundColor: '#4f46e5',
                  color: '#ffffff',
                  fontSize: '10px',
                  fontWeight: 700,
                  padding: '2px 6px',
                  borderRadius: '9999px',
                  lineHeight: 1
                }}
              >
                5
              </span>
            </button>

            {/* Notification Flyout Window matching Image 2 Reference */}
            {isNotificationsOpen && (
              <div
                style={{
                  position: 'absolute',
                  right: 0,
                  top: 'calc(100% + 8px)',
                  width: '360px',
                  maxWidth: 'calc(100vw - 32px)',
                  backgroundColor: '#ffffff',
                  border: '1px solid #e2e8f0',
                  borderRadius: '12px',
                  padding: '16px',
                  boxShadow: '0 10px 25px -5px rgba(15, 23, 42, 0.1), 0 8px 10px -6px rgba(15, 23, 42, 0.04)',
                  zIndex: 60,
                  boxSizing: 'border-box'
                }}
              >
                {/* Header */}
                <div
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    marginBottom: '14px'
                  }}
                >
                  <strong style={{ fontSize: '14px', fontWeight: 700, color: '#0f172a' }}>
                    Operational Notifications
                  </strong>
                  <button
                    type="button"
                    onClick={() => setIsNotificationsOpen(false)}
                    style={{
                      background: 'none',
                      border: 'none',
                      color: '#64748b',
                      fontSize: '12px',
                      fontWeight: 500,
                      cursor: 'pointer',
                      padding: '2px 4px'
                    }}
                  >
                    Close
                  </button>
                </div>

                {/* Notifications List matching Reference Image 2 */}
                <div style={{ display: 'flex', flexDirection: 'column', gap: '8px' }}>
                  {/* Notification Item 1 */}
                  <div
                    style={{
                      backgroundColor: '#f8fafc',
                      border: '1px solid #f1f5f9',
                      borderRadius: '8px',
                      padding: '10px 14px',
                      cursor: 'pointer',
                      transition: 'background-color 0.15s ease'
                    }}
                    onClick={() => {
                      setIsNotificationsOpen(false);
                      if (onShowToast) onShowToast('Navigating to Admission Applications queue...');
                    }}
                    onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#f1f5f9')}
                    onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#f8fafc')}
                  >
                    <div style={{ fontSize: '13px', fontWeight: 700, color: '#0f172a', marginBottom: '2px' }}>
                      1 Admission Application(s) Pending Review
                    </div>
                    <div style={{ fontSize: '12px', color: '#64748b' }}>
                      Click to open Admission Applications queue.
                    </div>
                  </div>

                  {/* Notification Item 2 */}
                  <div
                    style={{
                      backgroundColor: '#f8fafc',
                      border: '1px solid #f1f5f9',
                      borderRadius: '8px',
                      padding: '10px 14px',
                      cursor: 'pointer',
                      transition: 'background-color 0.15s ease'
                    }}
                    onClick={() => {
                      setIsNotificationsOpen(false);
                      if (onShowToast) onShowToast('Reviewing pending tuition balances in Fee Management...');
                    }}
                    onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#f1f5f9')}
                    onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#f8fafc')}
                  >
                    <div style={{ fontSize: '13px', fontWeight: 700, color: '#0f172a', marginBottom: '2px' }}>
                      4 Pending / Overdue Fee Ledger(s)
                    </div>
                    <div style={{ fontSize: '12px', color: '#64748b' }}>
                      Review pending tuition balances in Fee Management.
                    </div>
                  </div>

                  {/* Notification Item 3 */}
                  <div
                    style={{
                      backgroundColor: '#f8fafc',
                      border: '1px solid #f1f5f9',
                      borderRadius: '8px',
                      padding: '10px 14px'
                    }}
                  >
                    <div style={{ fontSize: '13px', fontWeight: 700, color: '#0f172a', marginBottom: '2px' }}>
                      Morning Roll Call Cutoff: 10:15 AM
                    </div>
                    <div style={{ fontSize: '12px', color: '#64748b' }}>
                      Academic Year 2026–2027 · {affiliation}
                    </div>
                  </div>
                </div>
              </div>
            )}
          </div>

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
