# Student Management: discussions before screen design

Planning only. Review the backend work through Steps 4–6 before finalising menu names, layouts or screens. The [requirements](../business_requirements/02_student_directory_requirements.md) list tasks, not an approved menu. Keep the [Step 3 decisions](../gap_and_bug_resolution/02_step_3_review.md) in view.

## 1. Start with the person at the counter

Ask a registrar to walk through a recent admission using made-up details. Which details were available at the counter? What came later? What did they look up twice? Where did a parent have to wait? Record the current steps and the point where the registrar knew the task was done.

Repeat with the principal, a teacher and a staff member allowed to see only contacts. Ask who may view, correct or approve each item. A teacher's daily class list belongs in Academic or Attendance, not automatically in Student Management.

## 2. Walk through the work before choosing pages

| Scenario | Flow to try | Decision to make with staff |
|---|---|---|
| A family arrives | Search by name, ID or phone → check matches → open the existing student or add one | Can staff distinguish two children with the same name without exposing unnecessary details? Is Add easy to find without encouraging duplicates? |
| A new student has only a sister as contact | Enter minimum identity, class/course and sister's contact → check possible duplicate → save → show Student ID | Which words make it clear a parent is not required? If a match exists, how do staff open it or give a reason to continue? |
| A family comes back later | Find the student → see missing details → fill one section → save → return to the same place | Is it clear what was saved, what is optional, and what still prevents registration? |
| The main contact changes | Review everyone → choose one primary → separately check fee payer and pickup → confirm removals | Can staff tell who gets calls, pays fees and may collect the child? How should they handle two relatives with the same relationship? |
| A spelling mistake is corrected | Edit the name → enter a reason → save → review history | If another person saved first, how do we show the latest record and let staff review their draft without overwriting it? |
| A section is not assigned | Save admission class only → later use the published academic plan for placement | Where should staff see the current year and section without confusing it with the class at admission? What if no plan is published? |
| A college adds a student | Choose a course → enter previous college details | What should staff see when no courses exist? Who can set them up? |

## 3. Agree on the menu and the words

- Ask staff where they would look for an existing student, a new admission, missing documents and class setup. Decide what deserves a menu item and what is an action on a page. A duplicate warning is a decision during entry, not necessarily another page.
- Try “Students”, “Add student”, “Class” or “Course”, “Parents & guardians”, “Main contact” and “Who can pick up the child?” as **candidates**, not final copy. Ask staff to explain each in their own words. Do not display API keys like `standardId` or `parents`.
- Separate a profile section such as Address from an academic section such as 5-B. Never ask the registrar to create a year, section or teacher on the short form.
- Review Documents, Health and school-specific fields with the staff who use them after Steps 4–6. Decide what belongs in the header, a task list, a tab or settings. Do not turn every database table into a screen.

## 4. Check the difficult moments

- Walk through no results, slow loading, an unavailable service and retry. Keep a failed save distinct from a successful one. What happens if staff leave with unsaved work?
- Test a contacts-only user and a suspended school. Hide unavailable sections and restricted history. Explain read-only access. Do not expose hidden details in completion hints, warnings or search results.
- Try a single name, local-script names, a long address, two unrelated children sharing a guardian phone, and a possible sibling. Never present a phone match as a confirmed relationship.
- Try keyboard-only entry on a school desktop and a narrow phone. Check focus order, visible labels, readable errors next to the field and confirmation that does not depend on colour.

## 5. Record a decision before drawing each screen

| Question | Record in the review |
|---|---|
| Who opens it and why? | Role, trigger, one main task and what success looks like. |
| What must be visible? | Required and optional fields, source of each value, permissions and plain labels. |
| How does the user leave? | Main action, back/cancel, next destination and what happens to unfinished work. |
| What did staff try? | Scenario, where they hesitated, wording they used and a change to retest. |
| Who agreed? | Decision, alternative rejected and why, owner, date and remaining questions. |

Only after this discussion, sketch the smallest useful flow. Ask a registrar to complete it without coaching and an owner to check permissions and academic boundaries. Resolve confusion before implementing the screen.
