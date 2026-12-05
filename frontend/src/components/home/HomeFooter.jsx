'use client';

import React from 'react';
import { ShieldCheck, CheckCircle2, Server, Lock } from 'lucide-react';

export default function HomeFooter() {
  return (
    <footer
      style={{
        borderTop: '1px solid #e2e8f0',
        backgroundColor: '#ffffff',
        padding: '36px clamp(16px, 3vw, 48px) 24px',
        color: '#64748b',
        fontSize: '13px',
        marginTop: 'auto',
        fontFamily: 'Inter, system-ui, -apple-system, sans-serif'
      }}
    >
      <div style={{ maxWidth: '1440px', margin: '0 auto' }}>
        {/* Platform Capabilities & Purpose Summary */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: '12px', marginBottom: '24px' }}>
          <p style={{ margin: 0, color: '#475569', lineHeight: 1.6, maxWidth: '920px', fontSize: '13px' }}>
            <strong style={{ color: '#0f172a' }}>My School Care</strong> is an enterprise multi-tenant educational operating system.
            Providing unified Student Information (SIS), Staff & Identity Governance (IAM), daily section-wise attendance telemetry, examination grading cycles, and automated institutional fee reconciliation across CBSE, ICSE, and International boards.
          </p>

          {/* Standards & Architecture Badges */}
          <div style={{ display: 'flex', alignItems: 'center', gap: '18px', flexWrap: 'wrap', paddingTop: '4px' }}>
            <div style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', fontSize: '12px', color: '#059669', fontWeight: 500 }}>
              <CheckCircle2 size={14} />
              <span>Multi-Tenant Workspace Isolation</span>
            </div>
            <div style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', fontSize: '12px', color: '#4f46e5', fontWeight: 500 }}>
              <Lock size={14} />
              <span>Role-Based Access Control (RBAC)</span>
            </div>
            <div style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', fontSize: '12px', color: '#0284c7', fontWeight: 500 }}>
              <Server size={14} />
              <span>Real-Time Telemetry & Quota Governance</span>
            </div>
            <div style={{ display: 'inline-flex', alignItems: 'center', gap: '6px', fontSize: '12px', color: '#475569', fontWeight: 500 }}>
              <ShieldCheck size={14} />
              <span>Cryptographic Session Auditing</span>
            </div>
          </div>
        </div>

        {/* Bottom Line: Copyright & Essential Links */}
        <div
          style={{
            borderTop: '1px solid #f1f5f9',
            paddingTop: '16px',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            flexWrap: 'wrap',
            gap: '12px',
            fontSize: '12px',
            color: '#94a3b8'
          }}
        >
          <div>
            © 2026 My School Care. Enterprise Educational Operating System. All rights reserved.
          </div>

          <div style={{ display: 'flex', alignItems: 'center', gap: '16px' }}>
            <span style={{ color: '#64748b' }}>Help & Support</span>
            <span>·</span>
            <span style={{ color: '#64748b' }}>Documentation</span>
            <span>·</span>
            <span style={{ color: '#64748b' }}>Privacy Policy</span>
            <span>·</span>
            <span style={{ color: '#64748b' }}>Security Standards</span>
          </div>
        </div>
      </div>
    </footer>
  );
}
