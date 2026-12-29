export const STUDENT_SECTIONS = [
  { value: 'PERSONAL', label: 'Personal', path: 'personal' },
  { value: 'ADDRESS', label: 'Address', path: 'address' },
  { value: 'PARENTS', label: 'Parents & guardians', path: 'parents' },
  { value: 'PREVIOUS_INSTITUTION', label: 'Previous institution', path: 'previous-institution' },
  { value: 'DOCUMENTS', label: 'Documents', path: 'documents' },
  { value: 'HEALTH', label: 'Health', path: 'health' },
  { value: 'CUSTOM', label: 'Additional details', path: 'custom' }
];

const GENERAL = ['student:read', 'student:update'];

function sectionPermissions({ path }) {
  const code = path === 'previous-institution' ? 'previous' : path;
  return [`student:${code}:read`, `student:${code}:update`];
}

export const PROFILE_PERMISSIONS = [...GENERAL, ...STUDENT_SECTIONS.flatMap(sectionPermissions)];

export function readableSections(permissions) {
  const hasGeneralAccess = GENERAL.some(code => permissions.includes(code));
  return STUDENT_SECTIONS.filter(section =>
    (section.value !== 'HEALTH' && hasGeneralAccess) ||
    sectionPermissions(section).some(code => permissions.includes(code))
  ).map(section => ({
    ...section,
    canEdit: (section.value !== 'HEALTH' && permissions.includes('student:update')) ||
      permissions.includes(sectionPermissions(section)[1])
  }));
}
