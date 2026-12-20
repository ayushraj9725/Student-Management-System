export const CATEGORIES = ['GENERAL', 'ACADEMIC', 'STAFF', 'STUDENT_PARENT', 'IAM', 'URGENT'];
export const PRIORITIES = ['NORMAL', 'IMPORTANT', 'URGENT'];

export const CATEGORY_LABELS = {
  GENERAL: 'General',
  ACADEMIC: 'Academic',
  STAFF: 'Staff',
  STUDENT_PARENT: 'Students & Parents',
  IAM: 'Accounts & Access',
  URGENT: 'Urgent'
};

export const AUDIENCE_LABELS = {
  ALL_TENANT_USERS: 'Everyone in the school',
  SCHOOL_GROUPS: 'Departments / groups',
  ROLES: 'Specific roles',
  INDIVIDUAL_USERS: 'Individual users',
  ALL_TEACHERS: 'All teachers',
  ALL_STUDENTS: 'All students',
  ALL_PARENTS: 'All parents',
  STUDENTS_BY_CLASS_SECTION: 'Students by class & section',
  PARENTS_BY_CLASS_SECTION: 'Parents by class & section'
};

export const PRIORITY_TONES = {
  NORMAL: { bg: '#f1f5f9', fg: '#475569' },
  IMPORTANT: { bg: '#fef3c7', fg: '#b45309' },
  URGENT: { bg: '#ffe4e6', fg: '#be123c' }
};

export const STATUS_TONES = {
  PROCESSING: { bg: '#e0f2fe', fg: '#0369a1' },
  COMPLETED: { bg: '#dcfce7', fg: '#15803d' },
  PARTIAL_FAILURE: { bg: '#fef3c7', fg: '#b45309' },
  FAILED: { bg: '#ffe4e6', fg: '#be123c' },
  QUEUED: { bg: '#e0f2fe', fg: '#0369a1' },
  SENT: { bg: '#dcfce7', fg: '#15803d' },
  SKIPPED: { bg: '#f1f5f9', fg: '#475569' }
};

export const label = (value) =>
  CATEGORY_LABELS[value] ||
  String(value || '')
    .toLowerCase()
    .replace(/_/g, ' ')
    .replace(/^\w/, (c) => c.toUpperCase());

export function formatDateTime(value) {
  if (!value) return '—';
  const d = new Date(value);
  if (Number.isNaN(d.getTime())) return '—';
  return d.toLocaleString(undefined, { day: 'numeric', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' });
}

export function timeAgo(value) {
  if (!value) return '';
  const diff = Date.now() - new Date(value).getTime();
  if (Number.isNaN(diff)) return '';
  const mins = Math.floor(diff / 60000);
  if (mins < 1) return 'Just now';
  if (mins < 60) return `${mins}m ago`;
  const hrs = Math.floor(mins / 60);
  if (hrs < 24) return `${hrs}h ago`;
  const days = Math.floor(hrs / 24);
  return days < 7 ? `${days}d ago` : formatDateTime(value);
}

export const card = {
  backgroundColor: '#ffffff',
  border: '1px solid #e2e8f0',
  borderRadius: 12,
  boxSizing: 'border-box'
};

export const inputStyle = {
  width: '100%',
  height: 38,
  padding: '0 12px',
  borderRadius: 8,
  border: '1px solid #cbd5e1',
  backgroundColor: '#ffffff',
  fontSize: 13,
  color: '#0f172a',
  outline: 'none',
  boxSizing: 'border-box',
  fontFamily: 'inherit'
};

export const dropdownButtonStyle = {
  height: 38,
  padding: '0 12px',
  fontSize: 13,
  borderRadius: 8,
  color: '#0f172a'
};

export const primaryBtn = (disabled = false) => ({
  height: 38,
  padding: '0 16px',
  borderRadius: 8,
  border: 'none',
  backgroundColor: disabled ? '#a5b4fc' : '#4f46e5',
  color: '#ffffff',
  fontSize: 13,
  fontWeight: 600,
  cursor: disabled ? 'not-allowed' : 'pointer',
  display: 'inline-flex',
  alignItems: 'center',
  justifyContent: 'center',
  gap: 6,
  whiteSpace: 'nowrap'
});

export const ghostBtn = {
  height: 38,
  padding: '0 14px',
  borderRadius: 8,
  border: '1px solid #e2e8f0',
  backgroundColor: '#ffffff',
  color: '#334155',
  fontSize: 13,
  fontWeight: 600,
  cursor: 'pointer',
  display: 'inline-flex',
  alignItems: 'center',
  justifyContent: 'center',
  gap: 6,
  whiteSpace: 'nowrap'
};
