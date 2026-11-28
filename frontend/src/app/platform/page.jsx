'use client';

import React, { useState, useEffect } from 'react';
import { useRouter } from 'next/navigation';
import PlatformDashboard from '../../components/platform/PlatformDashboard';
import PlatformAuthGateway from '../../components/platform/PlatformAuthGateway';
import { authService } from '../../services/authService';
import { ShieldAlert } from 'lucide-react';
import Link from 'next/link';

export default function PlatformAdminPage() {
  const router = useRouter();
  const [currentUser, setCurrentUser] = useState(null);
  const [isHydrated, setIsHydrated] = useState(false);
  const [message, setMessage] = useState(null);

  useEffect(() => {
    const user = authService.getCurrentUser();
    setCurrentUser(user);
    setIsHydrated(true);
  }, []);

  const showToast = (text, type = 'success') => {
    setMessage({ text, type });
    setTimeout(() => setMessage(null), 4000);
  };

  const handleLogout = async () => {
    await authService.logout();
    setCurrentUser(null);
    if (typeof window !== 'undefined' && window.location.port !== '4001') {
      router.push('/');
    }
  };

  if (!isHydrated) {
    return (
      <div
        style={{
          minHeight: '100vh',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          backgroundColor: '#f8fafc',
          fontFamily: 'Inter, system-ui, sans-serif'
        }}
      >
        <div style={{ fontSize: '0.9rem', color: '#64748b', fontWeight: 500 }}>
          Loading Platform Control Panel...
        </div>
      </div>
    );
  }

  if (!currentUser) {
    return (
      <PlatformAuthGateway
        onLoginSuccess={(auth) => {
          setCurrentUser(auth);
          showToast(`Authenticated as ${auth.fullName || auth.username}`, 'success');
        }}
      />
    );
  }

  const isSuperAdmin = Boolean(
    currentUser?.isSuperAdmin ||
    currentUser?.role === 'PLATFORM_SUPER_ADMIN' ||
    currentUser?.username === 'superadmin'
  );

  if (!isSuperAdmin) {
    return (
      <div
        style={{
          minHeight: '100vh',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          backgroundColor: '#f8fafc',
          padding: 24,
          fontFamily: 'Inter, system-ui, sans-serif'
        }}
      >
        <div
          style={{
            maxWidth: 480,
            textAlign: 'center',
            background: '#ffffff',
            padding: 32,
            borderRadius: 16,
            border: '1px solid #e2e8f0',
            boxShadow: '0 4px 6px -1px rgba(0,0,0,0.05)'
          }}
        >
          <ShieldAlert size={42} color="#dc2626" style={{ margin: '0 auto 16px' }} />
          <h2 style={{ fontSize: '1.2rem', fontWeight: 700, color: '#0f172a', marginBottom: 8 }}>
            Restricted Platform Scope
          </h2>
          <p style={{ fontSize: '0.85rem', color: '#64748b', marginBottom: 20 }}>
            Platform Control Panel is restricted to Platform Super Administrators. Your active account ({currentUser.username}) does not hold platform governance rights.
          </p>
          <div style={{ display: 'flex', gap: 10, justifyContent: 'center' }}>
            <Link
              href="/"
              style={{
                padding: '8px 16px',
                borderRadius: 8,
                backgroundColor: '#f1f5f9',
                color: '#334155',
                textDecoration: 'none',
                fontWeight: 600,
                fontSize: '13px'
              }}
            >
              Return to Home
            </Link>
            <button
              type="button"
              onClick={handleLogout}
              style={{
                padding: '8px 16px',
                borderRadius: 8,
                backgroundColor: '#0f172a',
                color: '#ffffff',
                border: 'none',
                fontWeight: 600,
                fontSize: '13px',
                cursor: 'pointer'
              }}
            >
              Sign In as Superadmin
            </button>
          </div>
        </div>
      </div>
    );
  }

  // Edge-to-edge full-viewport application layout (NO legacy double-header or 1280px squeeze)
  return (
    <>
      {message && (
        <div
          style={{
            position: 'fixed',
            top: 20,
            right: 20,
            padding: '10px 18px',
            borderRadius: 8,
            backgroundColor: message.type === 'error' ? '#ef4444' : '#0f172a',
            color: '#ffffff',
            fontWeight: 600,
            fontSize: '13px',
            boxShadow: '0 10px 15px -3px rgba(0, 0, 0, 0.1)',
            zIndex: 1000
          }}
        >
          {message.text}
        </div>
      )}
      <PlatformDashboard
        currentUser={currentUser}
        onLogout={handleLogout}
        showToast={showToast}
      />
    </>
  );
}
