'use client';

import React, { useState } from 'react';
import Link from 'next/link';
import {
  Bell,
  ArrowLeft,
  ChevronDown,
  Building2,
  Check,
  User,
  LogOut,
  ShieldAlert
} from 'lucide-react';
import SmoothDropdown from '../common/SmoothDropdown';

export default function HomeHeader({
  user,
  onLogout,
  onShowToast,
  organizations = [],
  activeOrg,
  onSelectOrg,
  currentRole = 'Principal',
  onSelectRole,
  isSuperAdmin = false
}) {
  const [isProfileOpen, setIsProfileOpen] = useState(false);

  const tenantOptions = organizations.length > 0
    ? organizations.map((org) => ({
        value: org.slug,
        label: `${org.name} (${(org.planName || 'ENTERPRISE').toUpperCase()})`
      }))
    : [
        { value: 'greenwood', label: 'Greenwood High (ENTERPRISE)' },
        { value: 'delhi-public-school', label: 'Delhi Public School (STANDARD)' },
        { value: 'st-xavier-high-school', label: 'St. Xavier High School (ENTERPRISE)' }
      ];

  const roleOptions = [
    { value: 'Principal', label: 'Role: Principal' },
    { value: 'School Admin', label: 'Role: School Admin' },
    { value: 'Teacher', label: 'Role: Teacher' },
    { value: 'Registrar', label: 'Role: Registrar' },
    { value: 'Super Admin', label: 'Role: Super Admin' }
  ];

  const activeTenantValue = activeOrg?.slug || (tenantOptions[0]?.value ?? 'greenwood');

  return (
    <header
      style={{
        position: 'sticky',
        top: 0,
        zIndex: 40,
        width: '100%',
        backgroundColor: '#ffffff',
        borderBottom: '1px solid #e2e8f0',
        boxShadow: '0 1px 2px rgba(15, 23, 42, 0.03)'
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
        {/* Left: Brand Logo & Title (Preserving official logo) */}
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

        {/* Right: Tenant Switcher, Role, Notification Bell & Platform Control */}
        <div style={{ display: 'flex', alignItems: 'center', gap: '10px', flexWrap: 'wrap' }}>
          {/* Tenant Selector Dropdown */}
          <SmoothDropdown
            value={activeTenantValue}
            options={tenantOptions}
            onChange={(val) => {
              const selected = organizations.find((o) => o.slug === val);
              if (onSelectOrg) onSelectOrg(selected || { slug: val, name: val });
            }}
            minWidth={220}
            buttonStyle={{
              padding: '6px 14px',
              fontSize: '13px',
              fontWeight: 500,
              color: '#0f172a',
              borderRadius: '8px',
              border: '1px solid #e2e8f0',
              backgroundColor: '#ffffff'
            }}
          />

          {/* Role Selector Dropdown */}
          <SmoothDropdown
            value={currentRole}
            options={roleOptions}
            onChange={(val) => {
              if (onSelectRole) onSelectRole(val);
            }}
            minWidth={140}
            buttonStyle={{
              padding: '6px 14px',
              fontSize: '13px',
              fontWeight: 500,
              color: '#334155',
              borderRadius: '8px',
              border: '1px solid #e2e8f0',
              backgroundColor: '#ffffff'
            }}
          />

          {/* Notification Bell with Badge 5 matching Reference */}
          <button
            type="button"
            onClick={() => onShowToast('System alerts: 5 administrative notifications pending review')}
            style={{
              position: 'relative',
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
            title="5 Notifications"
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

          {/* Return to Platform Control Button matching Reference */}
          <Link
            href="/platform"
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: '6px',
              backgroundColor: '#ffffff',
              border: '1px solid #e2e8f0',
              borderRadius: '8px',
              padding: '7px 14px',
              fontSize: '13px',
              fontWeight: 600,
              color: '#0f172a',
              textDecoration: 'none',
              transition: 'all 0.15s ease'
            }}
            onMouseEnter={(e) => (e.currentTarget.style.backgroundColor = '#f8fafc')}
            onMouseLeave={(e) => (e.currentTarget.style.backgroundColor = '#ffffff')}
            title="Navigate to Platform Control Plane"
          >
            <ArrowLeft size={14} />
            <span>Platform Control</span>
          </Link>
        </div>
      </div>
    </header>
  );
}
