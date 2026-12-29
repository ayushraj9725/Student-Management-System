'use client';

import React from 'react';
import Link from 'next/link';
import { LayoutGrid, Users, ClipboardList } from 'lucide-react';
import styles from '../students/StudentDirectory.module.css';

export default function QuickActions({ activeTenantSlug, studentItems }) {
  const actions = studentItems.filter(item => ['all-students', 'completion'].includes(item.id));
  return (
    <section className={styles.shortcuts} aria-label="Shortcuts">
      <Link href={`/workspace?tenant=${encodeURIComponent(activeTenantSlug)}`}><LayoutGrid size={16} />Dashboard</Link>
      {actions.map(item => <Link key={item.id} href={item.hrefResolver(activeTenantSlug)}>
        {item.id === 'completion' ? <ClipboardList size={16} /> : <Users size={16} />}{item.label}
      </Link>)}
    </section>
  );
}
