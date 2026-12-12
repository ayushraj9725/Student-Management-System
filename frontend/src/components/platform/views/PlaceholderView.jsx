import React from 'react';
import { Sliders, Users, HelpCircle, FileText, Wrench } from 'lucide-react';

/**
 * Placeholder view for upcoming platform governance sections:
 * - Platform Users
 * - Support & Requests
 * - Platform Configuration
 * - Audit Logs
 */
export default function PlaceholderView({ viewId, title, description, icon: Icon = Wrench }) {
  return (
    <div
      style={{
        backgroundColor: '#ffffff',
        borderRadius: 12,
        border: '1px solid #e2e8f0',
        padding: '60px 24px',
        textAlign: 'center',
        display: 'flex',
        flexDirection: 'column',
        alignItems: 'center',
        justifyContent: 'center',
        minHeight: '400px'
      }}
    >
      <div
        style={{
          width: 56,
          height: 56,
          borderRadius: 12,
          backgroundColor: '#f8fafc',
          border: '1px solid #e2e8f0',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          marginBottom: 16
        }}
      >
        <Icon size={26} color="#0f172a" />
      </div>
      <h2 style={{ fontSize: '1.2rem', fontWeight: 700, color: '#0f172a', margin: '0 0 8px 0' }}>
        {title}
      </h2>
      <p style={{ fontSize: '0.85rem', color: '#64748b', maxWidth: 440, margin: 0, lineHeight: 1.5 }}>
        {description || 'This platform module is currently scheduled in the multi-tenant governance roadmap.'}
      </p>
    </div>
  );
}
