# MySchool Care — Superseded pitch draft

> For reference only. Use the [current project plan and team guides](./project_plan/README.md) for presentations, training and product decisions. The examples and release claims below are from the original draft.

> **Audience:** Founders, new engineering/product team members, sales & marketing teams, and prospective School/College leaders.  
> **Purpose:** Plain-spoken guide explaining what MySchool Care is, why we are building it for Tier-2 and Tier-3 institutions, how a school or college operates it independently, and how to pitch or onboard new institutions without over-promising.

---

## 1. The Problem We Are Solving (Ground Reality in Tier-2 & Tier-3 Towns)

Spend a morning in a typical school with 600–2,000 students or a degree college in a Tier-2 or Tier-3 city (such as Meerut, Indore, Kanpur, Siliguri, or Coimbatore), and you will see the exact same operational pattern:

1. **Everything lives in three disconnected places:**
   - Admission registers and fee books on paper shelves.
   - Student lists and exam marks in someone's personal Excel sheet.
   - Notices, fee reminders, and timetable changes pushed into 15 different WhatsApp groups.
2. **Zero staff-level access control:**
   - Either the principal keeps all passwords and ends up doing clerical work themselves, or the computer operator gets full admin access to fee ledgers, student phone numbers, and marksheets.
   - When an accountant or clerk leaves, nobody knows who still has copies of spreadsheets or parent contact lists.
3. **Existing "School ERP" software fails them for two opposite reasons:**
   - **Too heavy and forced-bundle:** Big ERPs charge for 25 modules upfront. A 500-student school that only wants student records, attendance, and notices cannot afford or train staff on a massive accounting + transport + hostel suite on Day 1.
   - **Too rigid:** Most local software gives fixed roles ("Admin", "Teacher") that do not match real Indian school desks (for instance, a Senior Coordinator who handles Admissions + Attendance, or a Cashier who can collect fees but must never edit past fee receipts or delete student profiles).
4. **No dedicated IT team:**
   - Tier-2/3 schools do not have a system administrator, server engineer, or full-time software coordinator. If a system needs manual setup per school or confusing menus, the staff quietly goes back to registers within three weeks.

**Our core premise:** Give every school and college its own isolated cloud workspace that works out of the box in 15 minutes, lets them turn on only the modules they actually need today, and gives the Principal complete control over who sees and does what — with zero IT staff needed.

---

## 2. What MySchool Care Actually Is

In one sentence:
**MySchool Care is a multi-tenant, modular campus operating system where schools and colleges get an isolated workspace, pick only the applications they need, and define exact staff permissions for every desk.**

Think of it like a smartphone for an institution rather than a rigid all-or-nothing accounting package:
- Our platform team provisions the school or college workspace once (`School` or `College` mode).
- Only the **approved modules** appear on their dashboard (for example, `Student Management`, `Communication`, and `Identity & Access`).
- Inside that workspace, the **Principal / Head** operates independently — adding staff, creating custom departments or roles, deciding who can view masked parent phone numbers, and running daily student operations without waiting on our team.

---

## 3. Vision, Goal & Expansion Roadmap

### Our Goal (Next 12 Months)
Make MySchool Care the default, easy-to-adopt workspace for independent schools and colleges across Tier-2 and Tier-3 India — where an institution can go from **zero digital setup to daily student records and announcements in one afternoon**, starting small and expanding module by module as staff confidence grows.

### Long-Term Vision (3 Years)
- **Single-institution to Trust/Society scale:** Manage one school today, or let an educational trust oversee 10 sister schools and colleges under one roof with clean per-campus isolation.
- **Pay-as-you-grow modular SaaS:** Stop forcing small schools to buy Enterprise suites on Day 1. Let a 300-student school start on core modules and turn on Fees, Admissions, Library, and Exams as they grow.
- **Compliance & audit readiness by default:** Built-in change history (who changed a student's name/DOB and why), sensitive field masking (`student:reveal`), and strict role boundaries so schools stop worrying about internal data tampering.

### Expansion Phases

| Phase | Target Capability | Who Benefits | Commercial Tier Fit |
| :--- | :--- | :--- | :--- |
| **Phase 1 — Foundation & Daily Core** *(Current Focus)* | Platform Control Plane, School Onboarding & OTP Setup, IAM & Dynamic Roles, Student Directory (Standards/Courses, Enrollment, Search, Duplicate Check, Status History, Policy-Gated Profile Sections), Notices & Inbox Communication | Principals, Front Office Clerks, Class Teachers | `FREE` / `STANDARD` |
| **Phase 2 — Full Academic & Revenue Operations** | Admissions Pipeline & Merit/Approval Desk, Daily Attendance (Roll-call & Biometric import), Examinations & Report Cards, Tuition Fees & Concession Ledger, Staff HR Directory | Accountants, Admission Desk, Exam Cell | `STANDARD` / `ENTERPRISE` |
| **Phase 3 — Ecosystem & College Expansion** | Library Circulation, Cross-Module Executive Analytics, Parent & Student Mobile/Web Self-Service, WhatsApp/SMS Gateway Hooks, College Semester/Credit Rules, Dedicated Private Cloud / AWS RDS Isolation for Large Trusts | Colleges, Multi-Campus Trusts (5,000+ Students) | `ENTERPRISE` / Custom |

---

## 4. How Schools & Colleges Operate Independently (End-to-End Flow)

A major strength of MySchool Care is **clear separation between Platform Operations and School/College Operations**. Our team never interferes in a school's daily work, and a school never shares data with another school.

```mermaid
flowchart LR
    P["1. Platform Team (/platform)\nCreates School or College\nAssigns Plan + Enabled Apps"] --> O["2. Email Invite + 6-Digit OTP\nStatus: Pending Setup"]
    O --> S["3. Principal (/setup-password)\nVerifies OTP & Sets Password\nStatus becomes Active"]
    S --> I["4. Principal Sets Up Staff (/slug/admin)\nCreates Roles (Clerk, Accountant, Faculty)\nAssigns Exact Permissions"]
    I --> W["5. Daily Workspace (/workspace)\nStaff See Only Their Allowed Apps & Data"]
```

### Real Walkthrough: Two Different Institutions on the Same Platform

#### Example A: St. Xavier High School (School Mode — 1,200 Students)
1. **Onboarding (5 mins):** Platform operator onboards *St. Xavier High School*, picks `institution_type = SCHOOL` (automatically seeds Nursery–Class 12 standards), selects `STANDARD` plan (up to 1,000–5,000 students), and enables 4 apps: `STUDENT_MANAGEMENT`, `COMMUNICATION`, `ATTENDANCE`, `IAM_GOVERNANCE`.
2. **Activation (2 mins):** The Principal receives an email setup link and 6-digit OTP, creates a password at `/setup-password`, and logs in. Nobody else sees their school data.
3. **Independent Staff Setup (10 mins):** Inside `Identity & Access (IAM)`, the Principal creates three real-world roles:
   - **Front Desk Clerk:** Can add/search students and update basic records, **cannot** delete students or reveal masked sensitive records.
   - **Class Teacher:** Can read assigned students and send class notices, **cannot** edit student identity fields or view other staff settings.
   - **Vice Principal:** Can view everything, override duplicate checks with a logged reason, and broadcast school-wide announcements.
4. **Daily Operation:** When the Front Desk Clerk logs in, their dashboard only shows the Student Directory and Notice Board — no clutter, no unused Finance or Library buttons to confuse them.

#### Example B: Apex Degree & Polytechnic College (College Mode — 2,500 Students)
1. **Different Structure, Same Engine:** Platform picks `institution_type = COLLEGE` (automatically maps College programs/courses instead of Nursery–Class 12).
2. **Departmental Groups:** The College Director groups staff into **Admissions Cell**, **Exam Department**, and **Accounts Office** using IAM School Groups.
3. **Zero Risk Across Tenants:** Even if a teacher teaches part-time or a trust runs two branches, every query, cache entry, and permission check is strictly locked to `(userId, organizationId)` — St. Xavier and Apex can never cross-read a single student row.

---

## 5. The 11 Modular Applications — What Exists Today vs What Is Next

When talking to clients, investors, or new teammates, **always be 100% honest about what is live vs in progress**. Over-promising breaks trust faster than anything else in Tier-2/3 markets.

| Module Code | What It Solves for the School | Current Codebase Status |
| :--- | :--- | :--- |
| **PLATFORM_CONTROL** | Internal console for our team to onboard institutions, manage plans/quotas, toggle per-school feature flags, and resend pending setup invites. | **Live** (`/platform`, `PlatformAdminController`, `PlatformOperatorController`) |
| **IAM_GOVERNANCE** | School Head creates custom roles, staff groups/departments, invites staff via OTP, suspends access anytime, and controls per-module permissions. | **Live** (`/[slug]/admin`, `RbacController`, L1-cached permission guards) |
| **STUDENT_MANAGEMENT** | Central student directory (`SCHOOL` & `COLLEGE` standards), enrollment with unique ID generation, fast search (name/mobile/admission no.), duplicate warning + logged override, status history, sensitive field masking. | **Active Build (Steps 1 & 2 Live; Step 3+ Profile Sections, Docs & PDFs in progress)** (`StudentController`, `StudentSettingsController`) |
| **COMMUNICATION** | School announcements, targeted notices, staff/inbox communication settings, and reliable outbox delivery tracking. | **Active Build (Backend + `/[slug]/communication` route)** (`AnnouncementController`, `InboxController`, `CommunicationSettingsController`) |
| **ADMISSIONS** | Enquiry tracking, online/desk registration forms, document verification, and one-click admission conversion to enrolled student. | **Planned (Phase 2)** — feature flag & permission keys defined |
| **ACADEMIC_MANAGEMENT** | Academic year setup, sections, subject mapping, faculty allocation, and daily timetables. | **Planned (Phase 2)** — standards/courses foundation active in Student Directory |
| **ATTENDANCE** | Daily student & staff attendance roll call, late/absent alerts, monthly register exports. | **Planned (Phase 2)** — permission catalog ready |
| **FEES_FINANCE** | Fee structures, installment schedules, receipt generation, concessions, and overdue reconciliation. | **Planned (Phase 2)** — permission catalog ready |
| **EXAMINATIONS** | Exam timetables, marks entry by subject teacher, moderation, and printable report cards. | **Planned (Phase 2)** — permission catalog ready |
| **STAFF_MANAGEMENT** | Employee directory, designations, HR documents, and service records beyond login access. | **Planned (Phase 2)** — IAM staff directory handles accounts today |
| **LIBRARY** | Book cataloging, ISBN/barcode tracking, issue/return logs, and fine tracking. | **Planned (Phase 3)** |
| **REPORTS_ANALYTICS** | Cross-module executive views for trustees/principals (enrollment growth, fee vs due trends, attendance summaries). | **Planned (Phase 3)** |

---

## 6. How We Help Tier-2 & Tier-3 Schools Learn and Adopt the System

Selling software to a Tier-2/3 school is 30% product and 70% **removing fear of technology**. If a Principal feels their 55-year-old clerk cannot learn it, they will not buy.

### Our 4-Step "No-Overwhelm" Rollout Method

```mermaid
flowchart TD
    D1["Day 1: 15-Min Principal Demo\nShow ONLY 3 Core Apps\nStudents + IAM + Notices"] --> D2["Day 2-3: Guided Data Setup\nConfigure School Classes/Courses\nImport First Batch of Students"]
    D2 --> D3["Week 1: Staff Role Assignment\nGive Clerk & Teachers Limited Access\nRun Parallel to Paper for 7 Days"]
    D3 --> D4["Month 2+: Turn On Next App\nEnable Admissions or Fees Only\nWhen Core Team Is Comfortable"]
```

1. **Hide what they don't need yet (Feature Flags as a Teaching Tool):**
   - On Day 1, do **not** show a school 11 icons if they only want Student Records and Notices. Keep the rest turned off in Platform Control so their dashboard shows 2–3 clean cards. Complexity drops by 70%.
2. **Teach by Desk, not by Software Feature:**
   - Do not train all staff on the full system together.
   - Give the **Principal** a 15-minute session on: *How to add a teacher and turn off access if someone leaves.*
   - Give the **Clerk** a 15-minute session on: *How to add a student, check duplicates, and search by parent phone number.*
3. **7-Day Parallel Confidence Run:**
   - Let them run MySchool Care alongside their register for one week on just one class (for example, Class 10 or First Year B.Sc.). Once they see search taking 2 seconds instead of flipping through 3 registers, adoption happens naturally.
4. **Zero Hardware & Zero Maintenance Pitch:**
   - Runs in any normal Chrome/Edge browser on existing school office laptops or even a tablet — no local server box, no daily pen-drive backup, no virus wiping out the database.

---

## 7. Pitching & Knowledge-Sharing Playbook

### A. For Clients (School Principal / College Director / Trust Chairman)

**30-Second Opening:**
> *"Most school software forces you to pay for 20 features you don't use, and still gives your clerk access to everything. With MySchool Care, your school gets its own private workspace where you choose only the modules you want today. Your clerk only sees student intake, your accountant only sees fees, and you control every permission with one click — at a price that fits a growing institution."*

**Common Client Objections & Real Answers:**

| Client Question / Fear | Practical Answer |
| :--- | :--- |
| **"Our office clerk is not good with computers."** | *"That's why we don't show them 20 menus. When they log in, they only see the 1 or 2 cards you assign to them — just 'Add Student' and 'Search'. If they can fill a web form, they can use this in 15 minutes."* |
| **"Can my clerk delete a student or misuse parent phone numbers?"** | *"No. You decide permissions desk by desk. Without delete permission, nobody can remove a record; phone numbers and sensitive details can stay masked unless a staff member has explicit reveal access, and every name/DOB edit records who changed it and why."* |
| **"Will another school see our data?"** | *"Every institution has a strict tenant boundary. Staff accounts, roles, and student tables are verified against your school ID on every single API request, not just hidden in the UI."* |
| **"We have a tight budget right now."** | *"You don't have to buy the whole ERP on Day 1. Start with the Starter/Standard tier for your core student records and notices, and add Fees or Exams next term when you're ready."* |
| **"What if we are a College, not a School?"** | *"The platform supports both `SCHOOL` and `COLLEGE` institution modes — your academic levels automatically adapt to courses/programs instead of Nursery–Class 12."* |

---

### B. For Sales & Marketing Teams

**Who to Target First:**
- **Sweet Spot:** Private K-12 schools (400–2,000 students) and semi-urban Degree / Junior Colleges in Tier-2 and Tier-3 cities currently using registers + Excel + WhatsApp, OR unhappy with expensive legacy desktop software that only works on one office PC.
- **Decision Makers:** School Chairman / Managing Trustee (budget approval) + Principal (daily operational sign-off).

**3 Selling Hooks That Actually Work in Tier-2/3 Markets:**
1. **"Pay & see only what your staff needs today"** — beats bulky ERP demos immediately.
2. **"Staff accountability without micromanagement"** — Principals love knowing no clerk can silently alter records or walk away with unmasked contact data.
3. **"15-minute cloud activation"** — no waiting 2 months for a technician to visit and install desktop software.

**Demo Order (10 Minutes Max):**
1. Show `/platform`: Onboard a demo school in 60 seconds, toggle only 3 apps, show the instant setup email/OTP flow.
2. Log in as Principal: Show that *only* those 3 apps appear (not 11 cluttered boxes).
3. Open IAM: Create a `Front Desk Clerk` role without delete/admin rights.
4. Open Student Directory: Add a student, trigger the duplicate phone/admission alert, and search by parent mobile in 1 second.
5. **Do not demo unfinished modules as live.** If they ask about Fees or Exams, show the Phase 2 roadmap cleanly.

---

### C. For New Team Members (10-Minute Engineering / Product Onboarding)

When a new developer, designer, QA, or intern joins the project, have them read in this order:
1. **This document** — to understand *why* we make product decisions (multi-tenancy, feature flags, dynamic permissions, Tier-2/3 simplicity).
2. **[Rules & Regulations](./01_rules_and_regulations.md)** — coding discipline, fail-closed security, no raw DB CRUD on shared DBs, small-step test-driven delivery.
3. **Core Architecture Pillars:**
   - **Control Plane (`platform` package):** Manages tenants (`organizations`), subscription plans (`FREE` / `STANDARD` / `ENTERPRISE`), `enabledApplications`, and platform operators.
   - **Identity & Guards (`iam` & `applications` packages):** JWT auth + 3-layer gating (**Platform Availability -> Tenant Feature Flag -> User RBAC Permission**). Never bypass permissions by checking role names like `"TEACHER"` in code.
   - **Domain Modules (`students`, `communication`, and upcoming apps):** Always tenant-scoped (`organizationId`), Flyway-migrated (`V1`–`V9`+), and tested locally with H2 / PGlite before merging.
4. **Module Status & Technical Deep Dives:** See [Documentation Index](./README.md) and [Student Directory Plan](./student_management/architecture/04_implementation_and_test_plan.md).

---

## 8. Key Strengths We Should Protect As We Grow

- **Never break tenant isolation:** Every new module (`Admissions`, `Fees`, `Exams`, `Library`) must require `organizationId` at the repository/query level and guard every endpoint with `@perm.has(...)`.
- **Keep the UI calm:** Every module we add should respect the tenant feature flag AND user permission filters so a school staff member's screen stays simple no matter how big the platform gets.
- **Ship in small verified steps:** Build -> Unit & Isolation Tests -> PostgreSQL migration verification -> Merge -> Demo.
