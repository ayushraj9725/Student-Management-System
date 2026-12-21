'use client';

import React from 'react';
import Link from 'next/link';
import { Megaphone, Settings, MailCheck, Lock } from 'lucide-react';
import AnnouncementsTab from './AnnouncementsTab';
import SettingsTab from './SettingsTab';
import DeliveryLogsTab from './DeliveryLogsTab';
import { card } from './communicationUi';

export function getCommunicationAccess(organization, user) {
  const perms = new Set(
    Array.isArray(user?.effectivePermissions) ? user.effectivePermissions : Array.isArray(user?.permissions) ? user.permissions : []
  );
  const enabled = Array.isArray(organization?.enabledApplications) ? organization.enabledApplications : [];
  const moduleEnabled = enabled.length === 0 || enabled.includes('COMMUNICATION');
  const canManage = perms.has('communication:manage');
  const canBroadcast = canManage || perms.has('communication:broadcast');
  const canRead = canBroadcast || perms.has('communication:read');
  return { moduleEnabled, canRead, canBroadcast, canManage };
}

export default function CommunicationWorkspaceView({ organization, user, activeTab, onShowToast }) {
  const slug = organization?.slug;
  const access = getCommunicationAccess(organization, user);

  if (!access.moduleEnabled || !access.canRead) {
    return (
      <div style={{ ...card, padding: 32, textAlign: 'center', maxWidth: 520, margin: '40px auto' }}>
        <Lock size={26} color="#e11d48" />
        <h2 style={{ fontSize: '1.05rem', margin: '12px 0 6px', color: '#0f172a' }}>
          {access.moduleEnabled ? 'Communication access required' : 'Communication is not enabled'}
        </h2>
        <p style={{ fontSize: 13, color: '#64748b', margin: 0, lineHeight: 1.5 }}>
          {access.moduleEnabled
            ? 'Your role does not include communication permissions. Ask your school administrator to grant access.'
            : 'The Communication application is not part of this school’s plan. Contact your school administrator.'}
        </p>
      </div>
    );
  }

  const tabs = [
    { id: 'announcements', label: 'Announcements', icon: Megaphone, visible: true },
    { id: 'settings', label: 'Settings & events', icon: Settings, visible: access.canManage },
    { id: 'logs', label: 'Delivery logs', icon: MailCheck, visible: access.canManage }
  ].filter((t) => t.visible);
  const current = tabs.find((t) => t.id === activeTab) || tabs[0];

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: 18 }}>
      <div>
        <h1 style={{ margin: 0, fontSize: '1.3rem', fontWeight: 700, color: '#0f172a' }}>Communication</h1>
        <p style={{ margin: '4px 0 0', fontSize: 13, color: '#64748b' }}>
          Announcements, notification rules and delivery tracking for {organization?.name || 'your school'}.
        </p>
      </div>

      <div role="tablist" style={{ display: 'flex', gap: 4, borderBottom: '1px solid #e2e8f0', overflowX: 'auto' }}>
        {tabs.map((t) => {
          const Icon = t.icon;
          const active = t.id === current.id;
          return (
            <Link
              key={t.id}
              role="tab"
              aria-selected={active}
              href={`/${slug}/communication?tab=${t.id}`}
              style={{ display: 'flex', alignItems: 'center', gap: 7, padding: '10px 14px', fontSize: 13, fontWeight: 600, whiteSpace: 'nowrap', textDecoration: 'none', color: active ? '#4f46e5' : '#64748b', borderBottom: `2px solid ${active ? '#4f46e5' : 'transparent'}`, marginBottom: -1 }}
            >
              <Icon size={15} /> {t.label}
            </Link>
          );
        })}
      </div>

      {current.id === 'announcements' && <AnnouncementsTab slug={slug} canBroadcast={access.canBroadcast} onToast={onShowToast} />}
      {current.id === 'settings' && <SettingsTab slug={slug} onToast={onShowToast} />}
      {current.id === 'logs' && <DeliveryLogsTab slug={slug} />}
    </div>
  );
}
