'use client';

import { getVisibleWorkspaceModules } from '../../config/workspaceNavigation';
import { readableSections } from '../../config/studentSections';
import CustomFieldSettings from './CustomFieldSettings';
import StudentProfileFields from './StudentProfileFields';
import styles from './StudentFields.module.css';

export default function StudentFieldsView({ activeOrg, user, item, tenant }) {
  if (!activeOrg) return <p role="status">Waiting for school details. Reload if unavailable.</p>;
  const { slug, status } = activeOrg;
  const students = getVisibleWorkspaceModules(activeOrg, user).find(module => module.code === 'STUDENT_MANAGEMENT');
  const permissions = user.effectivePermissions ?? user.permissions ?? [];
  const sections = readableSections(permissions);
  if ((tenant && tenant !== slug) || (user.organizationSlug && user.organizationSlug !== slug) ||
      !students?.items.some(entry => entry.id === item) || (item !== 'custom-fields' && !sections.length)) {
    return <p role="alert">You cannot open this page for the current school.</p>;
  }

  return (
    <div className={styles.panel} key={`${slug}:${item}:${[...permissions].sort().join(',')}:${status}`}>
      {item === 'custom-fields'
        ? <CustomFieldSettings slug={slug} isReadOnly={status !== 'ACTIVE'} />
        : <StudentProfileFields slug={slug} sections={sections} isList={item === 'all-students'}
            canExport={permissions.includes('student:export')} />}
    </div>
  );
}
