'use client';

import React, { useState, useRef, useEffect } from 'react';
import Link from 'next/link';
import { Bell, Search, User, LogOut, Menu, Home } from 'lucide-react';

export default function WorkspaceTopbar({
  activeOrg,
  user,
  onLogout,
  searchQuery = '',
  onSearchChange,
  isMobile = false,
  onOpenMobileSidebar
}) {
  const [isNotificationsOpen, setIsNotificationsOpen] = useState(false);
  const [isUserMenuOpen, setIsUserMenuOpen] = useState(false);
  const notificationRef = useRef(null);
  const userMenuRef = useRef(null);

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

  return (
    <header
      style={{
        height: '64px',
        position: 'sticky',
        top: 0,
        zIndex: 40,
        backgroundColor: '#ffffff',
        borderBottom: '1px solid #e2e8f0',
        padding: isMobile ? '0 14px' : '0 28px',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'space-between',
        gap: '16px',
        boxSizing: 'border-box'
      }}
    >
      {/* Left: Mobile Drawer Trigger + Global Search Input */}
      <div style={{ display: 'flex', alignItems: 'center', gap: '12px', flex: 1, maxWidth: '480px' }}>
        {isMobile && (
          <button
            type="button"
            onClick={onOpenMobileSidebar}
            aria-label="Open navigation menu"
            style={{
              width: '38px',
              height: '38px',
              borderRadius: '8px',
              border: '1px solid #e2e8f0',
              backgroundColor: '#ffffff',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              color: '#334155',
              cursor: 'pointer',
              flexShrink: 0
            }}
          >
            <Menu size={18} />
          </button>
        )}

        <div style={{ position: 'relative', flex: 1 }}>
          <Search
            size={15}
            color="#94a3b8"
            style={{ position: 'absolute', left: '12px', top: '50%', transform: 'translateY(-50%)', pointerEvents: 'none' }}
          />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => onSearchChange?.(e.target.value)}
            placeholder="Quick search student, staff, or fee ID..."
            style={{
              width: '100%',
              height: '38px',
              padding: '0 14px 0 36px',
              borderRadius: '8px',
              border: '1px solid #e2e8f0',
              backgroundColor: '#ffffff',
              fontSize: '13px',
              color: '#0f172a',
              outline: 'none',
              boxSizing: 'border-box'
            }}
          />
        </div>
      </div>

      {/* Right: Notification Bell & Account Profile */}
      <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
        {/* Notification Bell with Badge 5 & Operational Notifications Flyout */}
        <div style={{ position: 'relative' }} ref={notificationRef}>
          <button
            type="button"
            onClick={() => setIsNotificationsOpen((prev) => !prev)}
            title="Operational Notifications"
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
              color: '#334155'
            }}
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

          {isNotificationsOpen && (
            <div
              style={{
                position: 'absolute',
                right: 0,
                top: 'calc(100% + 8px)',
                width: '340px',
                maxWidth: 'calc(100vw - 32px)',
                backgroundColor: '#ffffff',
                border: '1px solid #e2e8f0',
                borderRadius: '12px',
                padding: '16px',
                boxShadow: '0 10px 25px -5px rgba(15, 23, 42, 0.1)',
                zIndex: 60
              }}
            >
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '12px' }}>
                <span style={{ fontSize: '14px', fontWeight: 700, color: '#0f172a' }}>Operational Notifications</span>
                <button
                  type="button"
                  onClick={() => setIsNotificationsOpen(false)}
                  style={{ background: 'none', border: 'none', fontSize: '12px', color: '#64748b', cursor: 'pointer' }}
                >
                  Close
                </button>
              </div>

              <div style={{ display: 'flex', flexDirection: 'column', gap: '10px' }}>
                <div style={{ padding: '10px 12px', borderRadius: '8px', backgroundColor: '#f8fafc', border: '1px solid #f1f5f9' }}>
                  <div style={{ fontSize: '13px', fontWeight: 600, color: '#0f172a' }}>1 Admission Application(s) Pending Review</div>
                  <div style={{ fontSize: '12px', color: '#64748b', marginTop: '2px' }}>Click to open Admission Applications queue.</div>
                </div>
                <div style={{ padding: '10px 12px', borderRadius: '8px', backgroundColor: '#f8fafc', border: '1px solid #f1f5f9' }}>
                  <div style={{ fontSize: '13px', fontWeight: 600, color: '#0f172a' }}>4 Pending / Overdue Fee Ledger(s)</div>
                  <div style={{ fontSize: '12px', color: '#64748b', marginTop: '2px' }}>Review pending tuition balances in Fee Management.</div>
                </div>
                <div style={{ padding: '10px 12px', borderRadius: '8px', backgroundColor: '#f8fafc', border: '1px solid #f1f5f9' }}>
                  <div style={{ fontSize: '13px', fontWeight: 600, color: '#0f172a' }}>Morning Roll Call Cutoff: 10:15 AM</div>
                  <div style={{ fontSize: '12px', color: '#64748b', marginTop: '2px' }}>Academic Year 2026–2027 · {affiliation}</div>
                </div>
              </div>
            </div>
          )}
        </div>

        {/* Account Profile Dropdown */}
        <div style={{ position: 'relative' }} ref={userMenuRef}>
          <button
            type="button"
            onClick={() => setIsUserMenuOpen((prev) => !prev)}
            title={user?.fullName || 'Account'}
            style={{
              width: '38px',
              height: '38px',
              borderRadius: '8px',
              border: '1px solid #e2e8f0',
              backgroundColor: isUserMenuOpen ? '#f8fafc' : '#ffffff',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              cursor: 'pointer',
              color: '#334155'
            }}
          >
            <User size={18} />
          </button>

          {isUserMenuOpen && (
            <div
              style={{
                position: 'absolute',
                right: 0,
                top: 'calc(100% + 8px)',
                width: '240px',
                backgroundColor: '#ffffff',
                border: '1px solid #e2e8f0',
                borderRadius: '10px',
                padding: '8px',
                boxShadow: '0 10px 25px -5px rgba(15, 23, 42, 0.1)',
                zIndex: 60
              }}
            >
              {/* Signed-in User Summary */}
              <div style={{ padding: '8px 10px 10px', borderBottom: '1px solid #f1f5f9', marginBottom: '6px' }}>
                <div style={{ fontSize: '13px', fontWeight: 600, color: '#0f172a', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                  {user?.fullName || user?.username || 'Administrator'}
                </div>
                <div style={{ fontSize: '11px', color: '#64748b', marginTop: '2px', whiteSpace: 'nowrap', overflow: 'hidden', textOverflow: 'ellipsis' }}>
                  {user?.email || user?.username}
                </div>
                <div style={{ marginTop: '6px' }}>
                  <span style={{ display: 'inline-block', fontSize: '11px', fontWeight: 600, color: '#4f46e5', backgroundColor: '#eef2ff', padding: '2px 8px', borderRadius: '9999px' }}>
                    Role: {user?.role === 'SCHOOL_ADMIN' || user?.role === 'ADMIN' ? 'Principal' : (user?.role || 'Staff')}
                  </span>
                </div>
              </div>

              <Link
                href="/"
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: '8px',
                  padding: '8px 10px',
                  borderRadius: '6px',
                  fontSize: '13px',
                  color: '#334155',
                  textDecoration: 'none'
                }}
              >
                <Home size={14} color="#64748b" />
                <span>Application Launchpad</span>
              </Link>
              <button
                type="button"
                onClick={onLogout}
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: '8px',
                  width: '100%',
                  padding: '8px 10px',
                  borderRadius: '6px',
                  fontSize: '13px',
                  color: '#dc2626',
                  background: 'none',
                  border: 'none',
                  cursor: 'pointer',
                  textAlign: 'left'
                }}
              >
                <LogOut size={14} />
                <span>Sign Out</span>
              </button>
            </div>
          )}
        </div>
      </div>
    </header>
  );
}
