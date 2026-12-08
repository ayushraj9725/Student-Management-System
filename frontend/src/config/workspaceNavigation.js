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
    requiredPermissions: ['student:read', 'student:create', 'STUDENT_CRUD'],
    items: [
      { id: 'all-students', label: 'All Students', href: '/workspace?module=students' },
      { id: 'student-profile', label: 'Student Profile', href: '/workspace?module=students&view=profile' },
      { id: 'student-records', label: 'Student Records', href: '/workspace?module=students&view=records' }
    ]
  },
  {
    code: 'ADMISSIONS',
    title: 'Admission & Registration',
    icon: UserPlus,
    requiredPermissions: ['admission:read', 'admission:manage'],
    items: [
      { id: 'admission-apps', label: 'Admission Applications', href: '/workspace?module=admissions' },
      { id: 'new-admission', label: 'New Admission', href: '/workspace?module=admissions&action=enroll' },
      { id: 'registration', label: 'Registration', href: '/workspace?module=admissions&tab=registration' }
    ]
  },
  {
    code: 'IAM_GOVERNANCE',
    alternateCodes: ['STAFF_MANAGEMENT'],
    title: 'Staff & Identity (IAM)',
    icon: ShieldCheck,
    requiredPermissions: ['rbac:manage', 'staff:read', 'staff:manage'],
    items: [
      { id: 'iam-users', label: 'Users & Staff', hrefResolver: (slug) => `/${slug}/admin?tab=users` },
      { id: 'iam-groups', label: 'Departments & Groups', hrefResolver: (slug) => `/${slug}/admin?tab=groups` },
      { id: 'iam-roles', label: 'Roles & Capabilities', hrefResolver: (slug) => `/${slug}/admin?tab=roles` },
      { id: 'iam-user-groups', label: 'User-Group Mapping', hrefResolver: (slug) => `/${slug}/admin?tab=user-groups` },
      { id: 'iam-role-groups', label: 'Role-Group Mapping', hrefResolver: (slug) => `/${slug}/admin?tab=role-groups` }
    ]
  },
  {
    code: 'ATTENDANCE',
    title: 'Attendance Management',
    icon: Calendar,
    requiredPermissions: ['attendance:mark', 'ATTENDANCE_MODULE'],
    items: [
      { id: 'student-attendance', label: 'Student Attendance', href: '/workspace?module=attendance&tab=students' },
      { id: 'staff-attendance', label: 'Staff Attendance', href: '/workspace?module=attendance&tab=staff' },
      { id: 'attendance-reports', label: 'Attendance Reports', href: '/workspace?module=attendance&tab=reports' }
    ]
  },
  {
    code: 'EXAMINATIONS',
    title: 'Examination & Results',
    icon: Award,
    requiredPermissions: ['grade:enter', 'exam:manage'],
    items: [
      { id: 'exam-schedule', label: 'Exam Schedule', href: '/workspace?module=examinations&tab=schedule' },
      { id: 'marks-entry', label: 'Marks Entry', href: '/workspace?module=examinations&tab=marks' },
      { id: 'report-cards', label: 'Report Cards', href: '/workspace?module=examinations&tab=reports' }
    ]
  },
  {
    code: 'FEES_FINANCE',
    title: 'Fee Management',
    icon: CreditCard,
    requiredPermissions: ['finance:read', 'finance:manage', 'fee:read'],
    items: [
      { id: 'fee-records', label: 'Fee Records', href: '/workspace?module=fees&tab=records' },
      { id: 'fee-structure', label: 'Fee Structure', href: '/workspace?module=fees&tab=structure' },
      { id: 'payment-status', label: 'Payment Status', href: '/workspace?module=fees&tab=payments' }
    ]
  },
  {
    code: 'ACADEMIC_MANAGEMENT',
    title: 'Academic Management',
    icon: BookOpen,
    requiredPermissions: ['academic:read', 'academic:manage'],
    items: [
      { id: 'classes', label: 'Classes', href: '/workspace?module=academics&tab=classes' },
      { id: 'sections', label: 'Sections', href: '/workspace?module=academics&tab=sections' },
      { id: 'academic-year', label: 'Academic Year', href: '/workspace?module=academics&tab=year' }
    ]
  },
  {
    code: 'COMMUNICATION',
    title: 'Communication',
    icon: MessageSquare,
    requiredPermissions: ['communication:broadcast', 'notice:create'],
    items: [
      { id: 'messages', label: 'Messages', href: '/workspace?module=communication&tab=messages' }
    ]
  },
  {
    code: 'LIBRARY',
    title: 'Library Management',
    icon: Book,
    requiredPermissions: ['library:read', 'library:manage'],
    items: [
      { id: 'book-catalog', label: 'Book Catalog', href: '/workspace?module=library&tab=catalog' },
      { id: 'circulation', label: 'Issue & Return', href: '/workspace?module=library&tab=circulation' }
    ]
  },
  {
    code: 'REPORTS_ANALYTICS',
    title: 'Reports & Analytics',
    icon: BarChart3,
    requiredPermissions: ['report:read', 'analytics:view'],
    items: [
      { id: 'exec-reports', label: 'Executive Reports', href: '/workspace?module=reports&tab=overview' }
    ]
  }
];

/**
 * 2-Layer Visibility Filter:
 * 1. Tenant Feature Flag (activeOrg.enabledApplications)
 * 2. User Role / Permissions (School Admins see all enabled modules; staff see permitted ones)
 */
export function getVisibleWorkspaceModules(activeOrg, user) {
  const rawEnabled = activeOrg?.enabledApplications;
  const enabledCodes = new Set(
    Array.isArray(rawEnabled)
      ? rawEnabled
      : rawEnabled instanceof Set
      ? Array.from(rawEnabled)
      : []
  );

  const role = (user?.role || '').toUpperCase();
  const isAdminOrSuper =
    Boolean(user?.isSuperAdmin) ||
    role === 'PLATFORM_SUPER_ADMIN' ||
    role === 'SCHOOL_ADMIN' ||
    role === 'ADMIN' ||
    role === 'HEAD_MASTER';

  const userPerms = new Set(Array.isArray(user?.permissions) ? user.permissions : []);

  return WORKSPACE_MODULES.filter((mod) => {
    // Layer 1: Tenant Feature Flag
    if (enabledCodes.size > 0) {
      const hasPrimary = enabledCodes.has(mod.code);
      const hasAlt = Array.isArray(mod.alternateCodes) && mod.alternateCodes.some((c) => enabledCodes.has(c));
      if (!hasPrimary && !hasAlt) return false;
    }

    // Layer 2: Role / Permission check
    if (isAdminOrSuper) return true;
    if (userPerms.size === 0) return true; // fallback if permissions array not populated
    return mod.requiredPermissions.some((p) => userPerms.has(p));
  });
}
