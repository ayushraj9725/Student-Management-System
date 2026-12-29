import {
  Users,
  UserPlus,
  ShieldCheck,
  Calendar,
  Award,
  CreditCard,
  BookOpen,
  MessageSquare,
  Book,
  BarChart3
} from 'lucide-react';
import { PROFILE_PERMISSIONS } from './studentSections';

export function studentUrl(slug, view = '', status = '', className = '') {
  const params = new URLSearchParams({ module: 'students', tenant: slug });
  if (view) params.set('view', view);
  if (status) params.set('status', status);
  if (className) params.set('class', className);
  return `/workspace?${params}`;
}

export function matchesOrganization(org, user) {
  return Boolean(org?.slug && org.id && (user?.organizationSlug || user?.organizationId) &&
    (!user.organizationSlug || user.organizationSlug === org.slug) &&
    (!user.organizationId || String(user.organizationId) === String(org.id)));
}

export function canAddStudent(org, user) {
  return org.status === 'ACTIVE' && (user.effectivePermissions ?? user.permissions ?? []).includes('student:create');
}

/**
 * Master Workspace Navigation Registry.
 * Single source of truth for all 10 tenant application modules, their sub-items,
 * routes, and required RBAC permissions.
 */
export const WORKSPACE_MODULES = [
  {
    code: 'STUDENT_MANAGEMENT',
    title: 'Student Management',
    icon: Users,
    requiredPermissions: [...PROFILE_PERMISSIONS, 'student:create', 'student:delete', 'student:export', 'student:manage', 'student:reveal', 'student:health:counselling'],
    items: [
      { id: 'student-overview', label: 'Overview', hrefResolver: slug => studentUrl(slug, 'overview'), requiredPermissions: ['student:read', 'student:update'] },
      { id: 'all-students', label: 'Students', hrefResolver: slug => studentUrl(slug) },
      { id: 'completion', label: 'Completion report', hrefResolver: slug => studentUrl(slug, 'completion'), requiredPermissions: PROFILE_PERMISSIONS },
      { id: 'custom-fields', label: 'Student settings', hrefResolver: slug => studentUrl(slug, 'custom-fields'), requiredPermissions: ['student:manage'] }
    ]
  },
  {
    code: 'ADMISSIONS',
    title: 'Admission & Registration',
    icon: UserPlus,
    requiredPermissions: ['admission:read', 'admission:create', 'admission:update', 'admission:approve', 'admission:manage'],
    items: [
      { id: 'admission-apps', label: 'Admission Applications', href: '/workspace?module=admissions', requiredPermissions: ['admission:read', 'admission:manage'] },
      { id: 'new-admission', label: 'New Admission', href: '/workspace?module=admissions&action=enroll', requiredPermissions: ['admission:create', 'admission:manage'] },
      { id: 'registration', label: 'Registration', href: '/workspace?module=admissions&tab=registration', requiredPermissions: ['admission:update', 'admission:approve', 'admission:manage'] }
    ]
  },
  {
    code: 'IAM_GOVERNANCE',
    title: 'Staff & Identity (IAM)',
    icon: ShieldCheck,
    requiredPermissions: ['rbac:manage'],
    items: [
      { id: 'iam-users', label: 'Users & Staff', hrefResolver: (slug) => `/${slug}/admin?tab=users`, requiredPermissions: ['rbac:manage'] },
      { id: 'iam-groups', label: 'Departments & Groups', hrefResolver: (slug) => `/${slug}/admin?tab=groups`, requiredPermissions: ['rbac:manage'] },
      { id: 'iam-roles', label: 'Roles & Capabilities', hrefResolver: (slug) => `/${slug}/admin?tab=roles`, requiredPermissions: ['rbac:manage'] },
      { id: 'iam-user-groups', label: 'User-Group Mapping', hrefResolver: (slug) => `/${slug}/admin?tab=user-groups`, requiredPermissions: ['rbac:manage'] },
      { id: 'iam-role-groups', label: 'Role-Group Mapping', hrefResolver: (slug) => `/${slug}/admin?tab=role-groups`, requiredPermissions: ['rbac:manage'] }
    ]
  },
  {
    code: 'ATTENDANCE',
    title: 'Attendance Management',
    icon: Calendar,
    requiredPermissions: ['attendance:read', 'attendance:mark', 'attendance:update', 'attendance:export', 'attendance:manage', 'ATTENDANCE_MODULE'],
    items: [
      { id: 'student-attendance', label: 'Student Attendance', href: '/workspace?module=attendance&tab=students', requiredPermissions: ['attendance:read', 'attendance:mark', 'attendance:manage', 'ATTENDANCE_MODULE'] },
      { id: 'staff-attendance', label: 'Staff Attendance', href: '/workspace?module=attendance&tab=staff', requiredPermissions: ['attendance:read', 'attendance:mark', 'attendance:manage', 'ATTENDANCE_MODULE'] },
      { id: 'attendance-reports', label: 'Attendance Reports', href: '/workspace?module=attendance&tab=reports', requiredPermissions: ['attendance:read', 'attendance:export', 'attendance:manage', 'ATTENDANCE_MODULE'] }
    ]
  },
  {
    code: 'EXAMINATIONS',
    title: 'Examination & Results',
    icon: Award,
    requiredPermissions: ['exam:read', 'exam:create', 'exam:marks_entry', 'exam:publish', 'exam:manage', 'grade:enter'],
    items: [
      { id: 'exam-schedule', label: 'Exam Schedule', href: '/workspace?module=examinations&tab=schedule', requiredPermissions: ['exam:read', 'exam:create', 'exam:manage'] },
      { id: 'marks-entry', label: 'Marks Entry', href: '/workspace?module=examinations&tab=marks', requiredPermissions: ['exam:marks_entry', 'grade:enter', 'exam:manage'] },
      { id: 'report-cards', label: 'Report Cards', href: '/workspace?module=examinations&tab=reports', requiredPermissions: ['exam:read', 'exam:publish', 'exam:manage'] }
    ]
  },
  {
    code: 'FEES_FINANCE',
    title: 'Fee Management',
    icon: CreditCard,
    requiredPermissions: ['finance:read', 'finance:collect', 'finance:update', 'finance:void', 'finance:export', 'finance:manage', 'fee:read'],
    items: [
      { id: 'fee-records', label: 'Fee Records', href: '/workspace?module=fees&tab=records', requiredPermissions: ['finance:read', 'finance:collect', 'fee:read'] },
      { id: 'fee-structure', label: 'Fee Structure', href: '/workspace?module=fees&tab=structure', requiredPermissions: ['finance:manage'] },
      { id: 'payment-status', label: 'Payment Status', href: '/workspace?module=fees&tab=payments', requiredPermissions: ['finance:read', 'finance:collect', 'finance:export'] }
    ]
  },
  {
    code: 'ACADEMIC_MANAGEMENT',
    title: 'Academic Management',
    icon: BookOpen,
    requiredPermissions: ['academic:read', 'academic:create', 'academic:update', 'academic:manage', 'course:read', 'course:manage'],
    items: [
      { id: 'classes', label: 'Classes', href: '/workspace?module=academics&tab=classes', requiredPermissions: ['academic:read', 'course:read', 'academic:manage', 'course:manage'] },
      { id: 'sections', label: 'Sections', href: '/workspace?module=academics&tab=sections', requiredPermissions: ['academic:read', 'academic:create', 'academic:update', 'academic:manage'] },
      { id: 'academic-year', label: 'Academic Year', href: '/workspace?module=academics&tab=year', requiredPermissions: ['academic:read', 'academic:manage'] }
    ]
  },
  {
    code: 'COMMUNICATION',
    title: 'Communication',
    icon: MessageSquare,
    requiredPermissions: ['communication:read', 'communication:broadcast', 'communication:manage', 'notice:create'],
    items: [
      { id: 'comm-announcements', label: 'Announcements', hrefResolver: (slug) => `/${slug}/communication?tab=announcements`, requiredPermissions: ['communication:read', 'communication:broadcast', 'communication:manage'] },
      { id: 'comm-settings', label: 'Settings & Events', hrefResolver: (slug) => `/${slug}/communication?tab=settings`, requiredPermissions: ['communication:manage'] },
      { id: 'comm-logs', label: 'Delivery Logs', hrefResolver: (slug) => `/${slug}/communication?tab=logs`, requiredPermissions: ['communication:manage'] }
    ]
  },
  {
    code: 'LIBRARY',
    title: 'Library Management',
    icon: Book,
    requiredPermissions: ['library:read', 'library:create', 'library:update', 'library:manage'],
    items: [
      { id: 'book-catalog', label: 'Book Catalog', href: '/workspace?module=library&tab=catalog', requiredPermissions: ['library:read', 'library:manage'] },
      { id: 'circulation', label: 'Issue & Return', href: '/workspace?module=library&tab=circulation', requiredPermissions: ['library:update', 'library:manage'] }
    ]
  },
  {
    code: 'REPORTS_ANALYTICS',
    title: 'Reports & Analytics',
    icon: BarChart3,
    requiredPermissions: ['report:read', 'report:export', 'analytics:view'],
    items: [
      { id: 'exec-reports', label: 'Executive Reports', href: '/workspace?module=reports&tab=overview', requiredPermissions: ['report:read', 'report:export', 'analytics:view'] }
    ]
  }
];

/**
 * 3-Layer Fail-Closed Visibility Filter:
 * 1. Tenant Feature Flag (activeOrg.enabledApplications)
 * 2. Effective RBAC Permissions (user.permissions / user.effectivePermissions)
 * 3. Submenu-level pruning (hides parent modules with 0 visible sub-items)
 */
export function getVisibleWorkspaceModules(activeOrg, user) {
  if (!user) return [];

  const rawEnabled = activeOrg?.enabledApplications;
  const enabledCodes = new Set(
    Array.isArray(rawEnabled)
      ? rawEnabled
      : rawEnabled instanceof Set
      ? Array.from(rawEnabled)
      : []
  );

  const rawPerms = Array.isArray(user?.effectivePermissions)
    ? user.effectivePermissions
    : Array.isArray(user?.permissions)
    ? user.permissions
    : [];
  const userPerms = new Set(rawPerms);

  if (userPerms.size === 0) {
    return [];
  }

  // Server-resolved access (plan + school flags + this user's role/group permissions). This is
  // the same list the launchpad uses, so every application a user can open also has its menu.
  const authorizedCodes = Array.isArray(user?.authorizedApplications)
    ? new Set(user.authorizedApplications)
    : null;
  return WORKSPACE_MODULES.reduce((acc, mod) => {
    if (mod.code === 'STUDENT_MANAGEMENT' && (!matchesOrganization(activeOrg, user) ||
        !authorizedCodes || !enabledCodes.has(mod.code))) return acc;
    // Layer 1: Server-resolved authorization when available (it already combines the school's
    // entitled applications with this user's permissions), else the school's entitled applications.
    // Every application, including IAM, is gated the same way.
    if (authorizedCodes) {
      if (!authorizedCodes.has(mod.code)) return acc;
    } else if (!enabledCodes.has(mod.code)) {
      return acc;
    }

    // Layer 2: Parent-level permission match (only needed when the server did not already decide)
    if (!authorizedCodes && !mod.requiredPermissions.some((p) => userPerms.has(p))) return acc;

    // Layer 3: Filter child submenu items by granular permissions and prune empty parents
    const visibleItems = (mod.items || []).filter((item) => {
      const itemPerms = Array.isArray(item.requiredPermissions) && item.requiredPermissions.length > 0
        ? item.requiredPermissions
        : mod.requiredPermissions;
      return itemPerms.some((p) => userPerms.has(p));
    });

    if (visibleItems.length === 0) return acc;

    acc.push({
      ...mod,
      items: visibleItems
    });
    return acc;
  }, []);
}
