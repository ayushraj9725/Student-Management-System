'use client';

import React from 'react';
import Link from 'next/link';
import { ArrowRight } from 'lucide-react';
import { canAddStudent, getVisibleWorkspaceModules } from '../../config/workspaceNavigation';
import StudentOverview, { AddStudentLink } from '../students/StudentOverview';
import styles from '../students/StudentDirectory.module.css';

export default function OperationsDashboard({ activeOrg, user }) {
  const modules = getVisibleWorkspaceModules(activeOrg, user);
  const items = modules.find(mod => mod.code === 'STUDENT_MANAGEMENT')?.items || [];
  const hasOverview = items.some(item => item.id === 'student-overview');
  const canCreate = items.length > 0 && canAddStudent(activeOrg, user);
  const shortcuts = modules.flatMap(mod => mod.items).filter(item => item.hrefResolver &&
    (!hasOverview || !['student-overview', 'all-students', 'completion'].includes(item.id)));

  return (
    <div className={styles.dashboard}>
      <h1>Dashboard</h1>
      {hasOverview && <StudentOverview key={`${activeOrg.slug}:${user.userId}`} slug={activeOrg.slug} isCompact canCreate={canCreate} />}
      {shortcuts.length > 0 && <section>
        <h2>Shortcuts</h2>
        <div className={styles.shortcuts}>
          {!hasOverview && canCreate && <AddStudentLink slug={activeOrg.slug} />}
          {shortcuts.map(item => <Link key={item.id} href={item.hrefResolver(activeOrg.slug)}>
            {item.label}<ArrowRight size={15} aria-hidden />
          </Link>)}
        </div>
      </section>}
      {!hasOverview && !shortcuts.length && <Link href="/">View applications</Link>}
    </div>
  );
}
