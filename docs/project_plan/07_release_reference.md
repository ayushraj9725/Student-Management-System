# What to use in a demonstration

[Project plan](README.md) · [Client presentation](03_client_presentation.md) · [Quality review](02_delivery_and_training.md)

Internal reference for the founder, trainers and sales team. This snapshot follows Student Directory Step 2, repository revision `8ac96ff`. It describes implementation, not production approval. Before a meeting, confirm the actual build and rehearse the chosen task with fictional records.

## Choose the right material

| Area | Evidence in this revision | How to present it |
| --- | --- | --- |
| Platform operations | Internal console at `/platform` for organisation setup, plans, applications and platform operators. | Explain what our team arranges. Keep the console and other institutions out of a client meeting. |
| Activation and staff access | Account setup at `/setup-password`, workspace at `/workspace`, institution administration at `/{slug}/admin`. | Rehearse with separate administrator and staff accounts. Show how a responsibility is assigned and what the staff member can do. |
| Communication | Announcements, inbox and settings services; communication page at `/{slug}/communication` and notification bell. | Rehearse a staff notice with one intended recipient and one non-recipient. Verify the inbox separately from delivery records. |
| Student Management | Backend operations for manual creation, Student ID, search, profile header, duplicate checks, status history and class or course settings. | Use the sibling example on a slide. For engineering, use the API tests. The workspace is not a finished student directory screen. |
| Remaining directory work | Profile sections and correction history, missing items, documents, health, custom fields, printouts, restricted values, retention and office screens are in the implementation plan. | Use the Monday handover as a proposed workflow for discussion. Demonstrate it as software only after the corresponding release passes review. |
| Admissions, Academic Management, Staff Management, Attendance, Fees & Finance, Examinations, Library, Reports & Analytics | Areas in the application catalogue and wider product plan. | Describe who will own the decision and where it fits. A catalogue entry is not evidence of a working application. |

`{slug}` stands for the institution's route identifier. The internal console is separate from the eleven institutional applications.

## Details worth getting right

- A school's default list runs from Nursery through Class 12, including LKG and UKG. A college defines its own courses. This is distinct from timetabling, yearly progression and university credit rules.
- A manual student entry starts active. A repeated first name, date of birth and parent mobile together suggest a possible duplicate within the institution. A repeated admission number within that institution is a separate constraint.
- The first communication audience resolver covers active members of the institution, groups, roles and named users. Use a staff example. Classroom parent lists and family self-service are separate work.
- The first directory scope uses manual entry. Agree the effort on a small sample first. Bulk migration, a parent portal and automatic promotion are outside that release.
- Use written commercial terms for prices, quotas and support. Use measured results from an approved exercise for speed or time savings.

## Before a meeting or a handover

Write down the build, scenario, practice accounts, presenter and reviewer. Check the result from the second person's point of view. Record which parts will be demonstrated, which will be illustrated and what the school is being asked to decide. If the build differs from this reference, have the release owner update the relevant row before the next briefing.

For a school handover, use the full [delivery and training plan](02_delivery_and_training.md). A successful demonstration is not the release decision.

## Where to check the detail

[Application catalogue](../../backend/src/main/java/com/student/management/applications/registry/ApplicationModule.java) · [Frontend routes](../../frontend/src/app) · [Student controller](../../backend/src/main/java/com/student/management/students/controller/StudentController.java) · [Student settings](../../backend/src/main/java/com/student/management/students/controller/StudentSettingsController.java) · [Directory implementation plan](../student_management/architecture/04_implementation_and_test_plan.md) · [Notice audiences](../../backend/src/main/java/com/student/management/communication/audience/IamAudienceResolver.java)
