# Student Management: screen and workflow requirements

**Design review draft · 13 screens · 6 entry steps · 1 final review**

This is a proposed layout for schools and colleges, not a list of live screens. The first decision is what each person needs to do. The second is where it belongs. Menu labels, card order and button placement below are recommendations for review.

**Counting rule for the proposed design:** A new entry is a draft until the registrar reviews it and selects **Save student**. Only a successful final save adds one student to the school directory. Completing a profile, verifying a document and registering for an academic year are separate events.

## Screen map

| No. | Screen title | Where it opens | Main task |
|---|---|---|---|
| 01 | [Student access](#01-student-access) | Administration → Staff & Identity → Roles & Capabilities | Decide who can see and change student records. |
| 02 | [Student overview](#02-student-overview) | Student Management → Overview | See school totals and choose work to follow up. |
| 03 | [Student directory](#03-student-directory) | Student Management → Students | Search first, open a record or start a new entry. |
| 04 | [Student details](#04-student-details) | Add student → Step 1 of 6 | Identify the student and admission class or course. |
| 05 | [Address](#05-address) | Step 2 of 6 | Record where the student lives. |
| 06 | [Parents and guardians](#06-parents-and-guardians) | Step 3 of 6 | Confirm the main contact and check possible duplicates. |
| 07 | [Previous school](#07-previous-school) | Step 4 of 6 | Record prior education, if applicable. |
| 08 | [Documents](#08-documents) | Step 5 of 6 | Collect evidence and identify outstanding documents. |
| 09 | [Health](#09-health) | Step 6 of 6, when permitted | Record consent and optional health information. |
| 10 | [Review and save](#10-review-and-save) | After the last visible step | Check the entries, correct mistakes and save once. |
| 11 | [Student profile](#11-student-profile) | Student name, search result or final save | Read, update, print or continue an existing record. |
| 12 | [Completion report](#12-completion-report) | Student Management → Completion report | Find what is missing and open the right section. |
| 13 | [Student settings](#13-student-settings) | Student Management → Settings | Manage classes, document rules, lists and additional fields. |

**What counts as a screen:** 01 is a view in existing administration. 04–09 share one form layout. The duplicate warning, document review, status change and print preview open in context. They do not need additional sidebar entries. Future family access reuses the form, not the staff workspace.

## Navigation and entry points

| Location | Show | Keep out |
|---|---|---|
| School workspace home | A compact **Students** summary and **View students** for eligible staff. Show **Add student** only with create access. | Student names, contact details, medical notes and a second full dashboard. |
| Student Management sidebar | **Overview**, **Students**, **Completion report**, **Settings**, in that order. Hide inaccessible destinations. | Separate links for Student records, Student profile, each step, uploads or duplicate checks. |
| Administration | Application availability, staff, groups and role permissions. | Student answers, documents and health records. |
| Admission & Registration | Applications, admission decisions and yearly registration. | Another editable copy of the student master record. |
| Academic | Published year, class sections and teacher allocation. | Changes to the original admission class or course. |

Use **Class** and **Previous school** for schools; **Course** and **Previous college** for colleges. Use **Student ID** for the permanent system code and **Admission number** for the institution's separate reference. Never show internal database IDs in labels or browser URLs.

## 01 Student access

**Owner:** Principal or an administrator allowed to manage roles. This is not a second permission system inside Student settings.

1. **Platform:** Confirm Student Management is included for this institution. A school cannot grant an application outside its subscription.
2. **School administration:** Under **Applications → Student Management**, show whether the school has enabled it. If unavailable, explain why to the administrator only.
3. **Staff & Identity → Roles & Capabilities:** Select a role, then **Student Management**. Put the school and role name at the top. Show sections down the left and **View** / **Edit** across the top. Group separate actions below: **Add students**, **Change status**, **Make inactive**, **Reveal sensitive details**, **Print and download**, **Manage student settings**.
4. **Departments & Groups:** Assign the role through **Role-Group Mapping** and staff through **User-Group Mapping**. Check the user's combined access, not just the selected role. A narrow grant does not cancel wider access inherited elsewhere.
5. **Review before saving:** Show a plain summary such as “Office staff can edit contact details. They cannot view Health or reveal government IDs.” Place **Cancel** and **Save permissions** at the bottom right. Preview with sample labels, not a real student.

**Visibility rule:** Check the current school, active staff membership, application availability and effective permissions for every menu, card, count, action, record and download. Hiding a button is not enough; enforce the same rule on the server. On school switch, clear open records, filters, counts and revealed values before loading the next school.

### Who sees what

These are starting points, not hard-coded job titles. Two schools may assign different permissions to the same role name.

| Person or access level | Landing view | Student information and actions |
|---|---|---|
| Principal with full access | Overview | School totals, reports, records and settings. Role administration still requires its own permission. Sensitive values start masked. |
| Registrar | Overview or Students | Search, add, edit non-health sections, review ordinary documents and print permitted sections. No Health, sensitive reveal, make inactive or settings by default. |
| Medical staff | Students → Health | The default includes general read access plus Health read/edit. For a narrower role, grant only Health access. Counselling notes require a separate grant. |
| Contacts-only staff | Students → Parents and guardians | Basic header and allowed contact fields only. No other tabs, restricted history, document counts or hidden missing-item labels. |
| Document reviewer | Students or Completion report → Documents | Checklist and permitted files. Review requires document edit access. Sensitive files need reveal access as well. |
| Create-only staff | Students → Add student | Basic directory and header, plus the minimum creation fields. Creation alone must not unlock existing profile sections. |
| Settings-only administrator | Settings | Student configuration and the basic directory header allowed by policy. No profile answers or role administration from settings access alone. |
| Teacher or accounts staff | Academic, Attendance or Fees | No Student Management menu by default. Show only the information needed for the assigned task in that application. |
| Platform operator | Platform administration | Application entitlement, not student personal data. |
| Student or parent, later | My profile or My children | Own record or verified linked children only. No school directory, staff reports or access to other families. |

**Directory baseline:** Under the current Student policy, any student permission allows the list and basic header: name, Student ID, admission number, admission class/course, status and overall completion. It is not permission to read every section. General view/edit excludes Health. A section edit grant includes that section's view. A custom question follows its section's access.

**Sensitive information:** Reveal one field at a time only with section access and reveal permission. Mask it again on navigation. Custody notes also require role-management access; counselling notes need counselling access. Keep sensitive history masked. Log reveals, print previews and downloads without recording the exposed values. A suspended school is read-only: no entry, edits, document review or field reveal.

## 02 Student overview

**Purpose:** Let the principal see how many records exist and the registrar see what needs attention. A user without meaningful school-wide work should land on **Students** or **Settings** instead.

| Position | Content and behaviour |
|---|---|
| Top left | **Student overview**, school name and the active filter summary. |
| Top right | **Add student** as the primary action. **View students** as a secondary link. |
| Filter row | **Class / Course**, **Status**, **Apply filters**, **Clear**. Default to all classes and statuses. Show the selected scope above the cards. |
| First row | Up to four cards below. Use one large number and a short label per card. No trend arrows without comparison data. |
| Main area, left | **Profile completion by class**: class, saved students, ready, incomplete. Select a row to open that class in the report. |
| Main area, right | **Follow-up**: missing documents, documents awaiting review, returned documents and expired documents. Each opens the matching work list. |
| Bottom | Up to five **Recent entries** with name, ID, class and date added. Show only for staff allowed to use the directory. **View all** opens Students. |

### Card definitions and click behaviour

| Card | Count once per student in the selected school and filter scope | Accent | On selection |
|---|---|---|---|
| Total students | Saved, accessible records across selected statuses. Exclude drafts and pseudonymised records. | Navy | Students with the same filters. |
| Active students | Saved records with Active status. | Green | Students filtered to Active. |
| Incomplete profiles | Saved students not ready for registration. This is not a count of empty fields. | Amber | Completion report with the same filters. |
| Documents awaiting review | Students with at least one current, unexpired upload awaiting verification. Two uploads for one student count once. | Blue | Document review list filtered to Awaiting review, not every missing document. |

- Count the **full filtered result**, never the current page. Cards overlap; do not add their values together. A student may be active and incomplete at the same time.
- If a status filter makes Active students redundant or incompatible, omit that card. Hide document figures without document access. Reserve school-wide incomplete totals for staff who can review the full registration checklist; limited users see only their permitted follow-up work.
- Keep filters when drilling down and returning. **Clear** restores defaults. Show zero for a confirmed empty result, not for a failed request. Do not show a card until its count and destination use the same definition.
- This is a student-record dashboard, not an enrolment report. Do not show academic-year enrolment, fee collection or attendance here. Dashboard aggregates and review-status filters are proposed requirements, not assumed existing APIs.

## 03 Student directory

**Top:** **Students** on the left, filtered record count beside it and **Add student** on the right. Open this screen before creating a record when a family returns.

**Search and filters:** Search by name, Student ID, admission number or contact mobile. Keep phone numbers out of the result columns. Put Class/Course, Status and Profile completion beside search. Offer **All**, **Ready** and **Incomplete** for completion. Show applied filters as removable labels. Do not filter on custom answers in the first release.

**Table, left to right:** Student name with Student ID below → Admission number → Admission class/course → Status → Profile completion with percentage → Actions. Make the name the link. Keep the header visible while scrolling. Default to 20 rows; never exceed 100. On mobile, use one card per student.

**Actions:** Open profile, Continue profile when editable, Preview, Download PDF and Emergency card when authorised. Keep secondary actions in one row menu. A profile action always belongs to the selected student, never a standalone sidebar link.

**Empty states:** “No students have been added” offers **Add student** if permitted. “No students match these filters” offers **Clear filters**. A service error offers **Try again**, not an invitation to add a duplicate.

## Entry form shared by screens 04–10

Follow the [form and review guidelines](../../09_ui_ux_design_system_and_layout_guide.md#5-forms-progress-and-review). Use a left-aligned horizontal tracker in the header: navy for the current step, green with a check for saved work and grey for unfinished steps. Keep **Previous**, **Save and exit** and **Save and next** in a consistent footer. On phones, keep the active step visible without widening the page. Allow direct editing from review and a shortcut to review once minimum details are ready.

**Student details → Address → Parents and guardians → Previous school → Documents → Health → Review and save**

- **Header:** Show the student name when known, admission class/course and draft status. Keep the school visible. Separate the step count from the name so a long name cannot hide it on a phone. The numbered step indicator shows where the user is, not a completion score.
- **Steps:** Use the six sections in this order. Hide unauthorised sections and renumber the visible steps. A registrar without Health goes from Documents to Review. Never make a hidden section a required stop.
- **Body:** Group related fields under short headings. Use two columns on desktop and one on mobile. Keep labels visible. Mark **Required to save**, **Needed for registration** and **Optional** distinctly. Show conditional fields only when relevant.
- **Footer:** **Back to list** on the first step and **Previous** on later steps, on the left. Keep **Save and exit**, **Review now** and the primary **Save and next** on the right. On the last visible section use **Review details**. Save progress before leaving a step. Returning to a step must preserve entered values, including explicit No, zero and cleared answers.
- **Section preview:** Open **Review section** inline to read the current answers and use **Edit section** to return to the form. On final review, use **Edit** beside a group to go directly to it. This is not the printable PDF preview. Never expose a masked value in a summary.
- **Additional questions:** Put school-defined fields at the end of their assigned section. Standalone questions appear under **Additional information** before final confirmation, not as a seventh step. Suggested defaults are not answers until accepted.
- **New versus existing:** A new entry needs a private, resumable draft to support final-save counting. For an existing student, save only the edited section and refresh completion; never create another student. Do not promise autosave.

## 04 Student details

**Step 1 · Identify the student.** Show the short identity group first. Expand the remaining details below it.

| Group | Fields and rules |
|---|---|
| Name | First name, optional middle name, last name or **Single name**. Show the resulting full name. Support local scripts. |
| Birth and admission | Date of birth in the past, gender, active admission class/course and optional admission number. The school number must be unique. Do not ask for academic year, section or teacher. |
| Personal details | Nationality, mother tongue, place of birth, preferred name, local-script name, student phone and email. Nationality is needed for profile completion. |
| Photo | Show a placeholder and **Add photo**. Use the same photo as Documents, not a second upload. JPG/JPEG or PNG, maximum 2 MB. |
| Identification and declarations | Birth certificate number, identification marks, blood group, applicable category and special-needs declarations. Keep sensitive values masked. Show India-specific fields only where applicable. Aadhaar requires consent; government IDs, PEN and APAAR must not block entry. |

If no active class or course exists, show **Set up classes** to authorised managers. Other staff see “Ask your school administrator to add a class.” An unpublished academic plan must not stop student entry.

## 05 Address

**Step 2 · Record the current address first.**

- **Current address:** Address line 1, optional landmark or line 2, village/town/city, district, state, postal code and country. District is required for India. Show local address labels, such as **PIN code**.
- **Permanent address:** Ask **Same as current address?** Show a second address block only for No. Switching to Yes must not silently erase an earlier permanent address.
- **Other details:** Residence type, urban/rural where applicable, alternate number and family email. Show the main contact number from Parents and guardians only when allowed. Do not request it twice. On first entry, explain that it comes from the next step.
- **Preview:** Show the formatted current address and either the permanent address or “Same as current address”. Allow an incomplete address to be saved for follow-up.

## 06 Parents and guardians

**Step 3 · Choose who receives the first call.** Start with one contact card, not separate compulsory Father and Mother forms.

| Area | What to show |
|---|---|
| Main contact | Relationship, full name and mobile. A sister, brother or guardian can be the main contact. Require exactly one main contact. |
| Other contacts | **Add contact** below the first card. Optional email, occupation, organisation, qualification, address and communication preference. Keep income, ID and restricted custody notes protected. |
| Responsibilities | Show **Main contact**, **Pays fees** and **Authorised for pickup** separately. Do not infer one from another. Confirm a removal or change of main contact. |
| Emergency and pickup | **Use an existing contact** or enter name, relationship and phone. List additional authorised pickup people separately. Emergency details are needed for completion, not initial creation. |

**Duplicate check:** Once first name, date of birth and contact mobile are available, check this school for possible matches. Repeat before final save if details change. A matching phone alone does not prove a duplicate or sibling relationship.

- Open **Possible match** over the form. Show only permitted identifying details: name, Student ID, class/course and birth date where allowed. Keep the draft intact.
- Offer **Open existing student**, **Go back** and **Different student**. A registrar continuing with a different student must give a reason. A reused admission number cannot be overridden.
- If the family is in a hurry, offer **Review now** once the minimum identity, active class/course and main contact are complete. Do not force empty document or health pages.
- The current contact model allows one entry per relationship. Explain a conflict rather than overwriting the first person. Review support for multiple relatives with the same relationship separately.

## 07 Previous school

**Step 4 · Ask “Is this the student's first school?”** Use the college equivalent where appropriate. Do not assume Yes from a blank answer.

- **Yes:** Collapse the remaining questions. Keep existing information until the user confirms any removal.
- **No:** Show institution, board or university, last class/course completed, last year attended and any applicable transfer certificate number and date.
- **Optional details:** City, medium, languages, result, reason for leaving, achievements and interests. Mask learning support notes. Admission-owned assessment results are read-only here.
- **Preview:** Show the institution and last attendance, or “First school”. Link a required transfer certificate to Documents instead of asking for a second upload.

## 08 Documents

**Step 5 · Show a checklist, not a row of empty upload boxes.** Put required documents first, then conditional items that apply, then optional items. Display required, verified and outstanding counts for this student.

**Columns:** Document → Requirement → Status → Expiry date → Action. Open a side panel for file selection, number, issue date, expiry date and version history. Make the current copy unmistakable.

| Status | What the user sees and can do |
|---|---|
| Pending | **Upload** or leave for later. Explain why a conditional document is needed. |
| Uploaded | “Awaiting review”. Authorised staff can **Verify** or **Reject**. If a second reviewer is required, tell the uploader who must act next. |
| Verified | Reviewer and date, permitted download and **Replace**. Retain previous versions. |
| Rejected | Show the reason next to **Upload replacement**. Require a reason when rejecting. |
| Expired | Show expiry date and **Replace**. Do not count this copy as verified. |

Accept PDF, JPG/JPEG and PNG up to **2 MB per file**. Student photos accept images only. Show format and size before selection. Failed uploads must not replace a valid file. Sensitive documents show requirement and status only without the additional permission. Only verified, unexpired required documents contribute to readiness.

## 09 Health

**Step 6 · Optional and restricted.** Do not display this step, its missing fields or a locked placeholder to staff without Health access.

- Start with the guardian's emergency treatment consent: **Yes**, **No** or unanswered. Only Yes allows entry of new medical details and measurements. A refusal must not erase existing information.
- Group allergies, conditions, medication, medical alert and emergency instructions first. Put dated height and weight, disability information where applicable and support needs below. Keep counselling notes separately restricted.
- Show masked values by default. Put **Reveal** beside an eligible field, never a page-wide “Show all”.
- **Skip for now** leads to Review. Health has its own checklist and never reduces overall completion or prevents registration.

## 10 Review and save

**Top:** Show the student's name, admission class/course and main contact summary when permitted. Label the page **Review details**, not “Registration complete”.

**Body:** Display the visible sections in entry order. Each has a summary, **Edit** link and text state: Complete, Missing information, Not applicable or Awaiting review. Return from Edit to the same summary. Separate **Required before saving** from **Can be provided later**. Show only authorised answers and missing items.

**Footer:** **Edit details**, **Save and exit** and one primary **Save student** button. Recheck minimum fields, permissions, duplicate matches and admission-number uniqueness. Disable repeat submission while saving. After success show “Student saved” and the permanent Student ID. Open the profile directly if permitted; otherwise offer **Back to list**. A failed save preserves the draft and does not show a success message.

### When the school count changes

| Event | Directory and dashboard result |
|---|---|
| Start entry, save a step, exit or resume | No new student. Show the draft only to authorised staff under **Students → Drafts**, outside directory counts. |
| First successful Save student | Create one student in this school, issue one permanent Student ID and add one to the unfiltered saved total. The current creation rule starts the student as Active. |
| Fail, double-click or retry after a timeout | Never add another record. Confirm the previous result before offering another save. Reuse the same submission reference. |
| Edit an existing record or verify a document | Recalculate readiness and affected cards, not the total student count. |
| Mark inactive | Reduce the active count, retain the record in the all-status total while accessible. Never present this as permanent deletion. |
| Register for another academic year | Update yearly registration in Admission & Registration. Do not create another student. |

**Example:** A school has 820 saved students. A registrar saves steps 1–3 and goes home: 820. The next morning the registrar reviews and saves the new student: 821. The birth certificate is still missing. Verification later may change readiness, but the total remains 821.

**Draft ownership and submission:** Both the short form and the full form use [student drafts](../../../backend/src/main/java/com/student/management/students/controller/EntryController.java). Only the owner in the same school can resume or discard a draft. Check section permissions again on resume and submission. Keep attachments private until submission. In review, mark missing required documents **Required later** and attached documents **Awaiting review**. Do not call the [live creation operation](../architecture/api_design/student_directory.md#create-a-student) on a step change. Only **Save student** submits the reviewed draft. Reuse the same draft reference on retry.

## 11 Student profile

| Position | What belongs here |
|---|---|
| Header left | Permitted photo or initials, name, Student ID, admission number, admission class/course and status. If available, label current academic placement separately with the year. |
| Header right | Overall completion, **Ready for registration** or **Incomplete**, and **Continue profile** for editors. Do not label a saved student “Registered”. |
| Below header | **Missing information** with links to the relevant editable sections. If no visible item explains the incomplete state, say “Further review is needed” without identifying restricted sections. |
| Tabs | Personal, Address, Parents and guardians, Previous school/college, Documents, Health, Additional information, History. Render only permitted tabs with relevant content. |
| Section body | Readable values first. **Edit section** opens the same field groups as entry. **Save changes** and **Cancel** affect that section only. |
| Actions menu | **Preview**, **Download PDF**, **Emergency card**, **Change status** and **Make inactive** only where permitted. Keep status actions separate from printing. |

- **History:** Show when, who, field, previous value, new value and reason where permitted. Changing a name, date of birth or gender requires a reason. Never display unmasked sensitive history.
- **Printing:** Require export and relevant section access. Allow section selection for preview/PDF. Use saved values only. The emergency card includes only permitted name, photo, blood group, allergies and emergency contact. Warn before printing sensitive details.
- **Status:** Offer only allowed transitions. Require a reason for exit. **Make inactive** is a separate permission; do not show a Delete button. Confirm the student name, new status and effect before saving.
- **Completion:** Use the saved readiness result, not the number of steps visited. Personal 30, Address 10, Parents 25, Previous institution 10 and Documents 15 are divided by a total weight of 90. Required additional answers can block readiness without adding weight. Health is excluded.

## 12 Completion report

**Header:** **Completion report** and number of matching students. This is a working list for follow-up, not another copy of the directory.

- **Filter bar:** Class/course, student status, incomplete section and document state. Default to accessible registration sections. Health is a separate explicit selection for permitted staff only. Keep **Apply filters** and **Clear** together.
- **Rows:** Student name and ID → Class/course → Status → Completion → Missing items → **Review**. Show one row per student. Expand multiple missing items inline. Never include the private answers themselves.
- **Action:** Open the selected section or document checklist. After saving, return to the same filters and page. Remove resolved items and refresh totals. Say “No outstanding items for these filters” when empty.
- **Scope:** Missing, rejected, expired and awaiting review are different tasks. The current section filter alone cannot distinguish all four. Apply filters before counting and paging. Do not infer school-wide readiness from a restricted user's empty report.

## 13 Student settings

**Access:** Staff with student settings permission. Keep access management in screen 01. Use one Settings page with four tabs, not four more sidebar menus.

| Tab | What the manager configures | Actions and safeguards |
|---|---|---|
| Classes / Courses | Admission options, display order and active state | **Add class** or **Add course**, rename, reorder, deactivate. Preserve existing references. No yearly sections here. |
| Document requirements | Type, mandatory/conditional/optional rule, sensitivity, separate reviewer policy and storage usage | **Add document type**, edit, retire. Explain who is affected. Keep the built-in photo image-only. |
| Custom fields | Label, section, type, help, order, required, sensitive, default and choices | **Add field**, preview, edit, retire. Show active count out of 20. Support text, number, date and dropdown. No sensitive defaults. |
| Lists | Shared choices and school additions, such as nationality and mother tongue | **Add choice**, edit school choices, deactivate. Preserve prior answers and distinguish school choices from shared ones. |

Keep global fields and their required levels fixed. Before changing a requirement, explain that existing profiles may need follow-up. Do not let settings access grant the ability to read student answers.

## Future student and parent entry

Use the same field names, sequence, validation and review layout as staff entry. Change the available actions and record scope, not the meaning of a field. This is a future proposal, not current portal access.

| Entry point | What the person can do | Final action |
|---|---|---|
| Registrar → Students | Start a new entry, resume an authorised draft or update an existing student. | **Save student** for a new record; **Save changes** for an existing record. |
| Student → My profile | Review their own permitted information, complete assigned fields and provide requested documents. | **Submit for review**. Show what was submitted and whether corrections are requested. |
| Parent → My children | Choose a verified linked child first. Keep the child's name visible throughout. Complete permitted family details, consent and requested documents. | **Submit for review** for that child only. Never copy one child's answers to another automatically. |

1. The school invites a family to a specific draft or existing record. A shared phone number is not proof of access. Do not give families staff roles or show other students in a duplicate warning.
2. Save progress privately. Do not expose staff notes, private custody or counselling details, internal history, document approval, status changes or school settings. Family members cannot verify their own uploads.
3. The registrar opens **Students → Submissions**, compares changes with the saved record and chooses **Request corrections** with a reason or **Accept changes**. Recheck access, duplicates and any staff changes made since submission.
4. A submission is not another student. For a new draft, only the registrar's final **Save student** counts. For an existing student, acceptance updates that same record. Preserve who submitted and who accepted the changes.

## Shared visual and interaction rules

| Element | Recommended treatment |
|---|---|
| Workspace | Keep the existing school switcher and left navigation. Use a soft `#f8fafc` background, white surfaces, `#e2e8f0` borders and generous spacing. Do not put every field in a card. |
| Page heading | Title on the left, one primary action on the right. Use sentence case, 24–28 px headings, 14–15 px body text and clear field labels. Avoid decorative icons and all-capital labels. |
| Primary button | Navy `#172b4d`, white text. Use a specific verb: **Add student**, **Save and next**, **Save student** or **Save changes**. Secondary buttons are white with a border. |
| Cards and progress | White cards, navy values and small accent areas. Use navy for the current step and green with a check for saved steps. Show completion percentages as text, separate from the step number. |
| Status labels | Green `#dcfce7` / `#15803d` for Ready or Verified; amber `#fef3c7` / `#b45309` for Pending; rose `#fce7f3` / `#be185d` for Rejected, Expired or errors. Use neutral grey for Inactive. Include the words, not colour alone. |
| Filters | Keep search first, then common filters and **Clear**. Use the shared dropdown control. On mobile, open filters in a sheet with **Apply filters** at the bottom. Show the number of applied filters. |
| Mobile and keyboard | Use single-column forms, a compact “Step 2 of 6” header and visible **Previous** and **Save and next** actions. Keep keyboard focus visible, announce save results and return focus after closing a dialog. |

**Failure and recovery:** Show loading placeholders rather than false zero counts. Display validation errors beside the field and link the summary to the first error. Warn before leaving an unsaved section. On a failed save keep entered values. If another person has saved first, show **Review latest changes** and let staff compare before resubmitting. Never silently overwrite their work.

## Suggested design review order

| Review | Screens | Decision to make before drawing the next set |
|---|---|---|
| 1. Access and navigation | 01–03 | Confirm the four sidebar labels, landing view for each role, header visibility and which cards each role can open. |
| 2. New entry | 04–10 | Walk through a student with one name, a sister as main contact and no documents. Confirm the minimum fields, shortcut to Review, draft ownership and exact counting point. |
| 3. Daily work | 11–12 | Reopen that student, correct a name, replace a rejected file and return to the filtered report. Repeat with a contacts-only role and a suspended school. |
| 4. School setup | 13 | Review a college with no courses, a school needing a second reviewer and a new required question. Decide which settings need impact confirmation. |
| 5. Family access, later | Reuse 04–11 | Confirm invitations, child linking, editable fields and which submissions require staff approval before enabling access. |

**Reference material:** [Student requirements](../business_requirements/02_student_directory_requirements.md) · [Existing API contracts](../architecture/api_design/README.md) · [Staff walkthrough questions](01_flow_and_screen_planning.md) · [Workspace design guide](../../09_ui_ux_design_system_and_layout_guide.md)
