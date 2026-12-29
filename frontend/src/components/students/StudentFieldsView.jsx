'use client';

import { canAddStudent, getVisibleWorkspaceModules } from '../../config/workspaceNavigation';
import { readableSections } from '../../config/studentSections';
import StudentSettings from './StudentSettings';
import StudentProfileFields from './StudentProfileFields';
import StudentOverview from './StudentOverview';
import StudentFilters, { StudentStandards } from './StudentFilters';
import AddStudentForm from './AddStudentForm';
import styles from './StudentFields.module.css';

export default function StudentFieldsView({ activeOrg, user, item, tenant, isAdding, statusFilter, classFilter }) {
  if (!activeOrg) return <p role="status">Waiting for school details. Reload if unavailable.</p>;
  const { slug, status } = activeOrg;
  const students = getVisibleWorkspaceModules(activeOrg, user).find(module => module.code === 'STUDENT_MANAGEMENT');
  const permissions = user.effectivePermissions ?? user.permissions ?? [];
  const sections = readableSections(permissions);
  const canCreate = canAddStudent(activeOrg, user);
  if ((tenant && tenant !== slug) || (user.organizationSlug && user.organizationSlug !== slug) ||
      !students?.items.some(entry => entry.id === item) || (isAdding && !canCreate)) {
    return <p role="alert">You cannot open this page for the current school.</p>;
  }

  const scope = JSON.stringify([slug, user.userId, [...permissions].sort(), status]);
  const access = { slug, admin: permissions.includes('rbac:manage'), counselling: permissions.includes('student:health:counselling'),
    reveal: permissions.includes('student:reveal') && status === 'ACTIVE', update: permissions.includes('student:update') && status === 'ACTIVE',
    deactivate: permissions.includes('student:delete') && status === 'ACTIVE' };
  if (item === 'custom-fields') return <div className={styles.panel} key={scope}>
    <StudentSettings slug={slug} isReadOnly={status !== 'ACTIVE'} />
  </div>;
  const isReport = item === 'completion';
  const isOverview = item === 'student-overview';
  const canExport = sections.length > 0 && permissions.includes('student:export');
  return <StudentStandards key={scope} slug={slug}>{classes => isAdding
    ? <AddStudentForm slug={slug} access={access} classes={classes.filter(entry => entry.active)} sections={sections} canExport={canExport} />
    : <StudentFilters key={JSON.stringify([item, statusFilter, classFilter])} classes={classes} slug={slug}
        isReport={isReport} isOverview={isOverview} sections={sections} statusFilter={statusFilter} classFilter={classFilter}>
        {(filters, toolbar) => isOverview
          ? <StudentOverview slug={slug} filters={filters} toolbar={toolbar} canCreate={canCreate} />
          : <StudentProfileFields key={JSON.stringify(filters)} slug={slug} access={access} classes={classes} sections={sections} isReport={isReport}
              filters={filters} toolbar={toolbar} isReadOnly={status !== 'ACTIVE'} canExport={canExport} canCreate={canCreate} />}
      </StudentFilters>}
  </StudentStandards>;
}
