'use client';

import React from 'react';
import Link from 'next/link';
import { ArrowRight } from 'lucide-react';

export default function ApplicationCard({ application }) {
  const Icon = application.icon;
  const isOperable = Boolean(application.route);

  return (
    <div
      style={{
        backgroundColor: '#ffffff',
        border: '1px solid #e2e8f0',
        borderRadius: '12px',
        padding: '24px',
        display: 'flex',
        flexDirection: 'column',
        justifyContent: 'space-between',
        minHeight: '210px',
        boxShadow: '0 1px 3px rgba(15, 23, 42, 0.02)',
        transition: 'all 0.18s ease-in-out'
      }}
      className="application-card-hover"
    >
      <div>
        {/* Top Row: Icon Container on Left & Category on Right matching Reference */}
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '16px' }}>
          <div
            style={{
              width: '42px',
              height: '42px',
              borderRadius: '10px',
              backgroundColor: application.iconBg || `${application.iconColor}15`,
              color: application.iconColor,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              flexShrink: 0
            }}
          >
            <Icon size={20} strokeWidth={2.2} />
          </div>

          <span
            style={{
              fontSize: '12px',
              fontWeight: 500,
              color: '#64748b',
              letterSpacing: '0.01em'
            }}
          >
            {application.category}
          </span>
        </div>

        {/* Title */}
        <h3 style={{ fontSize: '1rem', fontWeight: 700, color: '#0f172a', marginBottom: '8px', lineHeight: 1.3 }}>
          {application.title}
        </h3>

        {/* Description */}
        <p style={{ fontSize: '13px', color: '#64748b', lineHeight: 1.5, margin: 0 }}>
          {application.description}
        </p>
      </div>

      {/* Bottom Button matching Reference: Full-width soft purple pill with ArrowRight */}
      <div style={{ marginTop: '22px' }}>
        {isOperable ? (
          <Link
            href={application.route}
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              width: '100%',
              backgroundColor: '#f5f3ff',
              border: '1px solid #e0e7ff',
              borderRadius: '8px',
              padding: '9px 16px',
              fontSize: '13px',
              fontWeight: 600,
              color: '#4f46e5',
              textDecoration: 'none',
              boxSizing: 'border-box',
              transition: 'all 0.15s ease'
            }}
            onMouseEnter={(e) => {
              e.currentTarget.style.backgroundColor = '#ede9fe';
              e.currentTarget.style.borderColor = '#c7d2fe';
            }}
            onMouseLeave={(e) => {
              e.currentTarget.style.backgroundColor = '#f5f3ff';
              e.currentTarget.style.borderColor = '#e0e7ff';
            }}
          >
            <span>Open application</span>
            <ArrowRight size={15} />
          </Link>
        ) : (
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              width: '100%',
              backgroundColor: '#f8fafc',
              border: '1px solid #e2e8f0',
              borderRadius: '8px',
              padding: '9px 16px',
              fontSize: '13px',
              fontWeight: 500,
              color: '#94a3b8',
              boxSizing: 'border-box'
            }}
          >
            <span>Preview module</span>
            <ArrowRight size={15} color="#cbd5e1" />
          </div>
        )}
      </div>
    </div>
  );
}
