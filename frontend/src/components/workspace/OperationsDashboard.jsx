'use client';

import React from 'react';
import Link from 'next/link';
import { formatLabel } from '../../utils/formatLabel';
import { UserPlus, CreditCard, Clock, CheckCircle2, ArrowRight } from 'lucide-react';

export default function OperationsDashboard({ activeOrg, user, onShowToast }) {
  const schoolName = activeOrg?.name || user?.organizationName || 'School Workspace';
  const userFullName = user?.fullName || 'Administrator';
  const roleDisplay = user?.role === 'PLATFORM_SUPER_ADMIN'
    ? 'Super Admin'
    : user?.role === 'SCHOOL_ADMIN' || user?.role === 'ADMIN'
    ? 'Principal'
    : formatLabel(user?.role || 'Staff');

  const kpiCards = [
    { label: 'Enrolled Students', value: '6', subtext: 'Active academic roster' },
    { label: 'Active Staff', value: '4 / 5', subtext: 'Teaching & administration' },
    { label: 'Admission Queue', value: '1 Pending', subtext: 'Out of 3 applications' },
    { label: 'Pending Fee Dues', value: '₹87,500', subtext: '4 accounts pending' }
  ];

  const admissionItems = [
    {
      name: 'Vivaan Chatterjee',
      meta: 'APP-2026-301 · Applying for Grade 6 · Guardian: Arindam Chatterjee',
      status: 'Pending Review'
    },
    {
      name: 'Myra Krishnan',
      meta: 'APP-2026-302 · Applying for Grade 4 · Guardian: Lakshmi Krishnan',
      status: 'Approved'
    }
  ];

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
      {/* Welcome Banner Card */}
      <section
        style={{
          backgroundColor: '#ffffff',
          border: '1px solid #e2e8f0',
          borderRadius: '12px',
          padding: '22px 26px',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          flexWrap: 'wrap',
          gap: '16px'
        }}
      >
        <div>
          <div style={{ fontSize: '12px', color: '#64748b', fontWeight: 500, marginBottom: '6px' }}>
            {schoolName} · Academic Year 2026–2027 · {roleDisplay}
          </div>
          <h1 style={{ fontSize: '1.5rem', fontWeight: 700, color: '#0f172a', margin: '0 0 6px 0', letterSpacing: '-0.02em' }}>
            Welcome back, {userFullName}
          </h1>
          <p style={{ fontSize: '13px', color: '#64748b', margin: 0 }}>
            Full school oversight across academics, admissions, staff, attendance, and finance.
          </p>
        </div>

        <div style={{ display: 'flex', alignItems: 'center', gap: '10px', flexWrap: 'wrap' }}>
          <Link
            href="/workspace?action=enroll"
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: '8px',
              backgroundColor: '#172b4d',
              color: '#ffffff',
              border: '1px solid #172b4d',
              padding: '9px 16px',
              borderRadius: '6px',
              fontSize: '13px',
              fontWeight: 600,
              textDecoration: 'none'
            }}
          >
            <UserPlus size={15} />
            <span>New Admission</span>
          </Link>

          <button
            type="button"
            onClick={() => onShowToast?.('Fee Records module selected.')}
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: '8px',
              backgroundColor: '#ffffff',
              color: '#334155',
              border: '1px solid #e2e8f0',
              padding: '9px 16px',
              borderRadius: '8px',
              fontSize: '13px',
              fontWeight: 600,
              cursor: 'pointer'
            }}
          >
            <CreditCard size={15} color="#64748b" />
            <span>Fee Records</span>
          </button>
        </div>
      </section>

      {/* 4-Column KPI Row */}
      <section
        style={{
          display: 'grid',
          gridTemplateColumns: 'repeat(auto-fit, minmax(210px, 1fr))',
          gap: '16px'
        }}
      >
        {kpiCards.map((kpi) => (
          <div
            key={kpi.label}
            style={{
              backgroundColor: '#ffffff',
              border: '1px solid #e2e8f0',
              borderRadius: '12px',
              padding: '18px 20px'
            }}
          >
            <div style={{ fontSize: '12px', color: '#64748b', fontWeight: 500, marginBottom: '8px' }}>
              {kpi.label}
            </div>
            <div style={{ fontSize: '1.5rem', fontWeight: 700, color: '#0f172a', marginBottom: '6px', letterSpacing: '-0.02em' }}>
              {kpi.value}
            </div>
            <div style={{ fontSize: '12px', color: '#94a3b8' }}>
              {kpi.subtext}
            </div>
          </div>
        ))}
      </section>

      {/* 2-Column Bottom Activity Grid */}
      <section
        style={{
          display: 'grid',
          gridTemplateColumns: 'repeat(auto-fit, minmax(320px, 1fr))',
          gap: '16px'
        }}
      >
        {/* Left: Admission Applications Awaiting Action */}
        <div
          style={{
            backgroundColor: '#ffffff',
            border: '1px solid #e2e8f0',
            borderRadius: '12px',
            padding: '20px'
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '16px' }}>
            <h2 style={{ fontSize: '15px', fontWeight: 700, color: '#0f172a', margin: 0 }}>
              Admission Applications Awaiting Action
            </h2>
            <Link
              href="/workspace?tab=admissions"
              style={{ display: 'inline-flex', alignItems: 'center', gap: '4px', fontSize: '12px', fontWeight: 600, color: '#4f46e5', textDecoration: 'none' }}
            >
              <span>Open Queue</span>
              <ArrowRight size={13} />
            </Link>
          </div>

          <div style={{ display: 'flex', flexDirection: 'column', gap: '12px' }}>
            {admissionItems.map((item) => {
              const isPending = item.status === 'Pending Review';
              return (
                <div
                  key={item.name}
                  style={{
                    padding: '14px',
                    borderRadius: '10px',
                    border: '1px solid #f1f5f9',
                    backgroundColor: '#f8fafc',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    gap: '12px',
                    flexWrap: 'wrap'
                  }}
                >
                  <div>
                    <div style={{ fontSize: '14px', fontWeight: 600, color: '#0f172a', marginBottom: '3px' }}>
                      {item.name}
                    </div>
                    <div style={{ fontSize: '12px', color: '#64748b' }}>
                      {item.meta}
                    </div>
                  </div>
                  <span
                    style={{
                      display: 'inline-flex',
                      alignItems: 'center',
                      gap: '5px',
                      padding: '4px 10px',
                      borderRadius: '9999px',
                      fontSize: '11px',
                      fontWeight: 600,
                      backgroundColor: isPending ? '#eff6ff' : '#f0fdf4',
                      color: isPending ? '#2563eb' : '#16a34a',
                      border: isPending ? '1px solid #bfdbfe' : '1px solid #bbf7d0'
                    }}
                  >
                    {isPending ? <Clock size={12} /> : <CheckCircle2 size={12} />}
                    <span>{item.status}</span>
                  </span>
                </div>
              );
            })}
          </div>
        </div>

        {/* Right: School Announcements */}
        <div
          style={{
            backgroundColor: '#ffffff',
            border: '1px solid #e2e8f0',
            borderRadius: '12px',
            padding: '20px'
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '16px' }}>
            <h2 style={{ fontSize: '15px', fontWeight: 700, color: '#0f172a', margin: 0 }}>
              School Announcements
            </h2>
            <button
              type="button"
              onClick={() => onShowToast?.('Viewing all school announcements.')}
              style={{ background: 'none', border: 'none', fontSize: '12px', fontWeight: 600, color: '#4f46e5', cursor: 'pointer' }}
            >
              View All
            </button>
          </div>

          <div
            style={{
              padding: '14px',
              borderRadius: '10px',
              border: '1px solid #f1f5f9',
              backgroundColor: '#f8fafc'
            }}
          >
            <div style={{ fontSize: '14px', fontWeight: 600, color: '#0f172a', marginBottom: '6px' }}>
              Term 2 Daily Attendance Lock Cutoff Updated to 10:15 AM
            </div>
            <p style={{ fontSize: '12px', color: '#64748b', margin: '0 0 8px 0', lineHeight: 1.5 }}>
              Class teachers must finalize morning roll call in Attendance Management before 10:15 AM so guardian absence notices dispatch cleanly.
            </p>
            <div style={{ fontSize: '11px', color: '#94a3b8' }}>
              All Teaching Staff · 2026-11-27 08:30
            </div>
          </div>
        </div>
      </section>
    </div>
  );
}
