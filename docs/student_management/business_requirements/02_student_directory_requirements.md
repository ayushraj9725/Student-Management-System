# Student Directory: Requirements (Version 1)

Module code: `STUDENT_MANAGEMENT`. Based on the BRD (v0.1) and the discussions after it.
This document is the single base for design and build. Anything not written here is not in version 1.

## 1. Purpose
One place for every student's profile (the Student Directory), separate for each tenant (school or college).
Other modules (Admission, Academic, Fee, Attendance, Communication) read from it and never keep their own copy.

## 2. Scope
**In version 1**
- Student profile in 6 sections: Personal, Address, Parents, Previous Institution, Health, Documents.
- A ready-made **global field set** for all tenants (Core plus India pack), as in the BRD.
- Register a student manually (by authorised staff), edit, search, deactivate.
- Custom fields added by the tenant, rarely (max 20).
- Access by permission (read, create, update, health, reveal, export, manage) using the platform's existing roles; protection of sensitive data; change history.
- Profile completion tracking and a "missing items" list.
- Duplicate check.
- Preview and PDF download of the full profile.

**Not in version 1** (planned later)
- Services and Preferences, Consent records (version 1 uses simple consent ticks inside fields).
- Parent portal and parent self-fill; student self-view.
- Bulk import/export, ID card and certificate templates, country packs other than India.
- Search and filter on custom fields.
- Yearly offerings, sections and teacher assignments (Academic). The tenant owner or academic manager prepares and publishes the year plan. Student keeps the admission class/course, independent of that plan.
- Admission workflow, yearly registration, fees (Admission and Registration module).

## 3. Rules agreed
1. **Global fields are fixed.** The global field set (section 6) is given to every tenant. A tenant cannot rename, hide, delete or change the type or required-level of a global field. Most tenants are expected to use only global fields.
2. **Custom fields are the rare exception:** max **20 active per tenant**; types: text, number, date, dropdown. Retiring a field hides it and frees a slot without deleting old answers or reusing its code.
3. Custom fields are only shown and saved. No search or filter on them in version 1.
4. **Sensitive data** is stored encrypted, shown masked, and revealed only to roles allowed to see it. Every reveal is logged.
5. **No hard delete.** A student is made Inactive. Exited-student data is pseudonymised after three years (section 10).
6. **Mandatory means minimal.** Only what is needed to create a student is mandatory; the rest can be filled later (save partial, resume later).
7. The profile does not depend on the academic year. Year-wise class or course change is kept by Admission and Registration with its own versions.
8. Every record and every query is limited to its own tenant.
9. Every list is paged (max 100 per page).

## 4. Roles and access
Access uses the platform's existing roles and permissions (the same role builder used by every other application). There is no separate access setting inside this module. The Principal gives these permissions to roles as needed.

| Permission | What it allows |
|---|---|
| `student:read` | **All sections except Health**, read only (Personal, Address, Parents, Previous Institution, Documents, Custom, History). This is the registrar's view permission. |
| `student:update` | **All sections except Health**, edit; upload and verify documents; change status. This is the registrar's edit permission. |
| `student:create` | Add Student. |
| `student:<section>:read` | View **only that section**. Sections: `personal`, `address`, `parents`, `previous`, `documents`, `health`. |
| `student:<section>:update` | Edit **only that section**. Same six sections. |
| `student:reveal` | See sensitive values unmasked (each reveal is logged). |
| `student:export` | Preview and download the profile, emergency card. |
| `student:delete` | Make a student Inactive. |
| `student:manage` | Settings pages: custom fields, standards, document types, lists. |

- **Section-wise access:** to show someone only part of a student (for example an accounts clerk sees only Parents), give that role just `student:parents:read`. They see only that section; every other section is absent for them.
- **Health** is never covered by `student:read` or `student:update`. It needs `student:health:read` or `student:health:update`.
- **Header:** anyone with any student permission sees the Student List and profile header (name, Student ID, admission number, standard, status, completion %), and only the sections they are allowed.
- A custom field follows the permission of the section it sits in.
- Default for a new tenant: Principal = all; Registrar (office staff) = read, create, update, export, no Health, no reveal; Medical staff = read, `student:health:read`, `student:health:update`. **Teachers and Accounts get none of these by default** and do not open the Student Management app. They see student information inside their own application (Academic, Attendance, Fee), limited to what that application needs (name, photo, standard, parent contact, medical alert flag), through the read-only directory interface (section 8). If a school wants a role to see one more section here, the Principal gives that section permission.
- Sensitive values are masked for everyone without `student:reveal`, even if they can read the section.
- Other modules do not see the whole profile. They get only the small set of fields they need through the read-only directory interface (section 8).
- Student and parent self-view is later (portal); it will not be a role, it will be "own record only".
- Platform team cannot see student personal data unless the tenant grants it.

## 5. Pages
These are tasks to cover, not final menu labels or layouts. See the [UI/UX discussion guide](../ui_ux/01_flow_and_screen_planning.md).

| # | Page | What it does |
|---|------|--------------|
| 1 | Student List | Search and filter, completion % per student, status, button to add. Search by name, Student ID, admission number, contact mobile. Filter by status, standard/course, completion state. |
| 2 | Add Student | Short form with minimum fields only (section 6 "Minimum"). Runs duplicate check before saving. Opens the profile after save. |
| 3 | Student Profile | Header (photo, name, Student ID, status, completion %). Tabs: Personal, Address, Parents, Previous Institution, Health, Documents, Custom, History. Each tab edits and saves separately. Shows the "missing items" list. Buttons: Preview and Download (see section 7). |
| 4 | Duplicate Warning | Pop-up listing matching students. User opens the existing one or confirms it is a different student (with a reason). |
| 5 | Completion Report | Students with incomplete profiles or missing documents, filter by section, standard, status. |
| 6 | Settings: Custom Fields | Add, edit, retire custom fields (label, section, type, help text, required or not, default, dropdown choices, sensitive yes or no). |
| 7 | Settings: Lists | Admission standards or courses (e.g. "Class 5", "B.Com Sem 1"), document types, dropdown values like nationality and mother tongue. |

## 6. Sections and global fields
All fields in 6.2 to 6.7 are **global fields**: the same set for every tenant, available from day one, no setup needed.
Two kinds, as in the BRD: **Core** (every tenant, every country) and **India pack** (marked "India"; used when the tenant's country is India). Other countries get their own pack later, without changing Core.
Key: **M** mandatory, **C** conditional, **O** optional, **S** sensitive (encrypted and masked).
"Minimum" = the field is asked on Add Student.

### 6.1 Student record (always present, directly searchable)
| Field | Rule |
|---|---|
| Student ID | System generated, permanent, never reused. |
| Admission number | Given by the school, unique within the tenant. Optional at creation (it can arrive from Admission). |
| Status | Applicant, Active, Inactive, TC Issued, Passed Out, Withdrawn. System managed. |
| Class or course admitted to | M. Picked from the tenant's active list. No academic section required. |
| Profile completion % | System managed. |

### 6.2 Personal
| Field | Req | Notes |
|---|---|---|
| First name | M, Minimum | Letters, space, hyphen, apostrophe. |
| Middle name | O | |
| Last name | C, Minimum | Required unless "single name" is ticked. |
| Full name as per record | M | Auto-built from the names above. |
| Name as per government ID | O | India. Avoids mismatch in government systems. |
| Preferred name or nickname | O | |
| Name in local script | O | For certificates in regional languages. |
| Date of birth in words | system | India. Auto-made for certificates. |
| Date of birth | M, Minimum | Not in future. |
| Gender | M, Minimum | Male, Female, Other, Prefer not to say. |
| Nationality | M | |
| Mother tongue | O | |
| Place of birth | O | |
| Photograph | C | Needed before ID card or hall ticket. JPG/JPEG or PNG only, up to 2 MB. |
| Religion | O, S | Never required. |
| Social category | O, S | India. General, SC, ST, OBC, EWS. |
| Minority status | O, S | India. |
| Blood group | O, S | Also on the emergency card. |
| Identification marks (2) | O | India. Printed on transfer certificate. |
| Child with special needs (yes/no and type) | O, S | If yes and consent is given, disability details count within Health only. |
| Birth certificate number | O | |
| Government ID (Aadhaar) | O, S | Masked, needs consent tick. |
| PEN, APAAR | O, S | Must not block admission. |
| Student's own mobile and email | O | |

### 6.3 Address
| Field | Req |
|---|---|
| Current address line 1 | M |
| Line 2 or landmark | O |
| City or town or village, State, PIN code, Country | M |
| District | M (India) |
| Permanent address same as current | switch; if no, the same fields become M |
| Residence type (own, rented, hostel, other) | O |
| Urban or rural | O (India) |
| Map pin (geo-location) | O |
| Primary contact mobile | Taken from the primary contact, shown here, stored once |
| Alternate contact number, family email | O |

### 6.4 Parents and guardians
At least one responsible contact, one record per relationship. A brother, sister or guardian can be the primary contact without a father or mother on file. Choose fee payer and pickup permission separately.

| Field | Req | Notes |
|---|---|---|
| Relationship | M, Minimum | Father, Mother, Brother, Sister, Grandfather, Grandmother, Uncle, Aunt, Legal guardian or Other. |
| Full name | M, Minimum | |
| Mobile | M, Minimum | Required for the primary contact. |
| Email | O | Used for communication. |
| Is primary contact | M | Exactly one per student. Its mobile is the student's primary contact number. |
| Is fee payer (billing contact) | C | At least one per student before fees are generated. |
| Qualification, Occupation, Organisation and designation | O | |
| Annual income | O, S | |
| Government ID | O, S | Masked. |
| Address, if different from student | C | |
| Photograph | O | For pick-up verification. |
| Authorised for pick-up | O | |
| Legal custody or court-order note | O, S | Principal and admin only. |
| Preferred communication language and channel (SMS, app, email, WhatsApp) | O | |
| Emergency contact (name, relation, phone) | M | May repeat a parent. |
| Additional authorised pick-up persons (name, relation, phone, photo) | O | |

Possible siblings: within one tenant, the same mobile must be recorded for a father or mother on both profiles. A shared number is a suggestion, not a confirmed link.
Parent mobile verification by OTP is planned with the parent portal (later).

### 6.5 Previous Institution
Label shows "Previous school" or "Previous college" by tenant type.
| Field | Req |
|---|---|
| First-time admission (no previous institution) | M, yes/no. If yes, the rest are optional. |
| Name, board/university, last class or course completed, last year attended | C |
| Transfer certificate number and date | C (when joining after the first level) |
| Address or city, medium of instruction, last result and percentage/grade, reason for leaving | O |
| Languages studied, previous institution registration/affiliation number | O |
| Entrance test or assessment score | O (written by Admission) |
| Academic achievements and awards, co-curricular interests | O |
| Learning support needs noted by previous institution | O, S |

### 6.6 Documents
- Tenant picks the document types (page 8). Defaults: Photo (M), Birth certificate (M), Transfer certificate (C), Previous marksheet (O), Address proof (O), Parent ID proof (O, S), Category certificate (C).
- Each document: type, file (PDF, JPG/JPEG or PNG, up to 2 MB), number, issue and expiry date (optional), status. The student photo cannot be a PDF.
- Status: Pending, Uploaded, Verified, Rejected (reason required), Expired. Verified needs "verified by and on". Replaced files are kept.

### 6.7 Health
Health is optional for schools and colleges. It never affects overall completion or registration. All fields are sensitive (S); encryption, masking and role restrictions are requirements. See [current limitations](../architecture/api_design/student_health.md). New medical information requires guardian consent.
| Field | Req | Notes |
|---|---|---|
| Emergency medical treatment consent | O | Yes/no. Only yes permits recording medical details. No completes the Health decision without requiring further details. |
| Preferred hospital or doctor (name, phone) | O | |
| Known allergies (food, drug, other) | O | Shown as an alert flag to teachers (flag only). |
| Chronic conditions | O | |
| Regular medication and dosage | O | |
| Vaccination record | O | Text or file. |
| Vision, hearing, speech issues | O | |
| Disability: yes/no, type, percentage, certificate details | C | Details count only in Health when consent and the Personal "special needs" flag are both yes. |
| Special education or learning support plan | O | Text or file. |
| Height and weight with date measured | O | Repeated yearly; old entries kept. |
| Dietary restrictions | O | |
| Health insurance (provider, policy number) | O | |
| Counselling or behavioural notes | O | Counsellor/medical role only. |
| Medical alert | system | Auto-set when a serious allergy or condition is entered. Other modules see only this flag. |

### 6.8 Custom fields
Rarely used: the global fields above are meant to cover almost every tenant. A tenant adds custom fields only for something truly specific to it.
Placed in any of the 6 sections or in a "Custom" tab. Each has label, type, required or not, help text, sensitive yes or no. It follows the permissions of the section it sits in (a Health field needs the Health permissions).

Required answers outside Health affect registration readiness without adding another section weight. Defaults are suggestions, not saved answers. School additions to shared lists are visible only to that school. Deactivating a choice prevents new selections but keeps existing answers.

## 7. Behaviour
- **Duplicate check:** on Add Student, if first name, date of birth and any responsible contact's mobile match an existing student in this tenant, show Duplicate Warning. Saving anyway needs a reason.
- **Completion:** shown per section and overall, with the missing items listed.
  - Minimum profile: all M fields filled.
  - Complete profile: all fields that apply are filled and mandatory documents are Verified.
  - Weighted average: Personal 30, Address 10, Parents 25, Previous Institution 10, Documents 15. Divide the weighted sum of section percentages by 90. Health is tracked separately and never adds or removes points.
- **Ready for registration:** a flag and a missing-items list that Admission and Registration reads. The registration itself, once per year, is done by that module.
- **Change history:** for every field: who, when, old value, new value. Name, date of birth and gender need a reason to edit. Sensitive values are masked in history.
- **Audit log:** every reveal of a sensitive value, every preview and every download is logged.
- **Preview and download:**
  - Preview shows the whole profile (all sections the user can see, global and custom fields) in a print layout on screen, before downloading.
  - Download gives the same profile as a PDF. Sections can be selected (for example only Personal and Parents).
  - Same role rules apply: a section the user cannot view is not in the preview or file. Sensitive values stay masked unless the user has "can reveal"; revealing in a download is logged.
  - Preview and download are available from the Student Profile page and as a row action on the Student List.
  - Printable emergency card (name, photo, blood group, allergies, emergency contact) is a ready download option.

## 8. What other modules get (read only)
Student ID, names, date of birth, gender, status, standard or course, photo, parent contacts and primary contact, emergency contact, sibling link, medical alert flag (flag only, never health details), completion state and missing items. Only this module writes the profile (Admission may create the first short record through it).

## 9. Non-functional
- Search within 2 seconds for 50,000 students in one tenant; profile loads within 2 seconds.
- Mobile-friendly forms.
- Strict tenant separation; access allowed only to tenants that have the application enabled.

## 10. Retention and decisions
- **Exited students:** data is kept for **three years after the student leaves** (status Inactive, TC Issued, Passed Out or Withdrawn). After that it is **pseudonymised** (names, contacts, IDs, address, health and documents replaced so the person cannot be identified) and is **no longer accessible** to any user. The record number and non-identifying counts stay for reports. Runs automatically; the date is counted from the exit date.
- **Aadhaar and other government IDs:** stored in full (encrypted, masked on screen, reveal logged). We can change this to last 4 digits later if needed.
- **Role access:** uses the platform's existing roles and permissions (section 4). Principal changes what a role can do in the same role screen used for all other applications; this module has no separate access screen.
- **Section weights:** as in section 7, can be revised later.
