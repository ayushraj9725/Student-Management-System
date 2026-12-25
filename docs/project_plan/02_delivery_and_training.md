# From a school visit to independent use

[Project plan](README.md) · [Functional walkthrough](01_functional_walkthrough.md)

The first school should receive a product we have already checked. Its staff are there to judge whether it fits their work. They should not have to discover whether basic functions work or whether one school's records are visible to another.

## Agree the boundaries of the first introduction

Meet the principal and the people who actually run the desk. Ask each of them what a good result would look like. A principal may want an accurate list by Friday. The clerk may want to stop writing the same child's details three times. Write down both answers. The Friday list is a poor success if it takes a second evening shift to produce it.

Here is a proposed first brief for Hill Road School, to be agreed after the relevant workflows pass our quality review.

| Decision | Proposed arrangement |
| --- | --- |
| Starting group | Class 6, the registrar, two office assistants and the principal. |
| Work included | Find a student, enter a new child, review a possible duplicate, resume an incomplete file and issue a staff duty notice. |
| Work left alone | Accounts, examinations, previous years' registers and parent messaging. |
| Record used to settle differences | The school identifies its signed register and the registrar who can resolve a discrepancy. |
| School's responsibility | Confirm staff duties, verify the class list, decide exceptions and nominate a backup. |
| Our responsibility | Prepare the agreed release, train both shifts, investigate faults and document the agreed result. |
| Decision at the review | Extend to another class, repeat a specific exercise, or return to the earlier process while we resolve a problem. |

## Before handing the product to a school

The functional lead writes the expected result in the school's language. Engineering and quality assurance run it with fictional records in an isolated test environment. Use the same release candidate for the demonstration and the final check. If a fix changes the result, repeat the affected tasks and the checks they depend on.

| Exercise | What must be demonstrated |
| --- | --- |
| Start and resume | One clerk begins a file. Another signs in separately, identifies the right child among siblings and continues without retyping the first entry. |
| Handle an exception | An existing admission number cannot be reused. A possible identity match can be reviewed without automatically merging records. |
| Respect a responsibility | A person allowed to look up a student cannot perform an unassigned update. Restricted information stays out of screens and printouts. |
| Keep institutions separate | Two institutions use the same admission number. A lookup, document request or staff notice remains within the correct institution. |
| Recover from interruption | Interrupt a save, check whether it completed and resume without creating two entries. Two people changing the same status must not lose an earlier decision. |
| Work at the actual desk | Check the browser, screen size, printer where required and the time taken over a connection similar to the school's. Repeat with a representative list size. |
| Support a problem | Staff can identify the affected task; support can trace it without requesting a password, student file or unedited screenshot. |

Record the build, examples used, expected and observed results, unresolved issues and named reviewer. The technical lead and functional lead review the evidence together. Wrong records, unexplained changes, unintended access or inability to complete the agreed work block handover. No institution is asked to work around those faults.

## Teach the work at the desk

Keep the first lesson to one task per person. Use a practice workspace with invented names. Demonstrate once, let the staff member repeat it and then change one detail. The changed case tells us much more than asking, “Was that clear?”

### Principal or authorised administrator

Ask the principal to arrange cover for Saturday. The substitute should receive the duty notice and retain their normal job. Ask which group carries that notice, whether membership also gives access to other work and how the principal will remove the temporary duties afterwards. Finish by checking both accounts separately.

### Reception and registrar

Give the first assistant a short paper case: a new Class 6 pupil, an older brother at the school and no admission number yet. Give the second assistant only the family contact and the document brought on Monday. The trainer should stay quiet while the second assistant finds the file.

Then change the example. The same first name, date of birth and parent number are already recorded. Ask the registrar what evidence would justify another entry. If the answer is uncertain, stopping is the correct outcome. Never teach staff to dismiss a warning just to complete a form.

### Staff coordinator

Ask the coordinator to send a revised reporting time to the Saturday group. One person in the room should receive it, another should not. Ask the coordinator how they would follow up if a member of staff missed an urgent change. The answer needs to include the school's escalation procedure as well as the inbox.

### College registrar

Use one programme intake instead of a class. Ask the registrar to prepare the course list and locate a returning student. Introduce a change of programme and ask who approves it and which term it belongs to. Record the answer before proposing any change to the academic process.

## Move from practice to a small working group

1. **Agree authority and data handling.** Before using any student information, the institution and our team agree what data is necessary, who may access it, the arrangements for storage, retention, support and return of data, and the approval for its use. A demonstration always uses invented data.
2. **Prepare one list.** The registrar checks the chosen class against the school's agreed source. For the first directory release, plan for authorised manual entry. Estimate effort from a small sample before committing to a larger class. Do not collect the school's complete spreadsheet for a sales exercise.
3. **Set a review date.** For a proposed first week, the existing register remains authoritative. Name the person responsible for reconciling changes at close of day. Agree in advance when this temporary double entry will stop or be reviewed.
4. **Compare individuals, not just totals.** Match entries by the school's reference where available. Resolve missing numbers with the registrar. Two lists of 40 may still hide one missing child and one duplicate. Keep a count of discrepancies and record their resolution in the school's authorised process.
5. **Make a deliberate switch.** The principal identifies which record staff will use from the agreed date. Keep any register the school is required to maintain. If the service is interrupted, use the agreed fallback, record pending actions securely and reconcile them before resuming. Do not assume an interrupted save failed.

## What happens when staff need help?

The school nominates a primary contact and a deputy. The contact records the task, approximate time, role, expected outcome and what happened instead. Use a reference approved for support, never a password, one-time code or personal student details. Agree the contact channel and support hours with the school before handover.

- **An incorrect or exposed record:** stop the affected work, prevent further sharing and escalate immediately to the designated school and product leads. Resume only after review and explicit clearance.
- **Work cannot continue:** use the agreed alternative, assign a support owner and tell the office when to expect the next update. Record what needs reconciling.
- **Staff repeatedly ask the same question:** observe the task. If the label or sequence misleads several people, change the design rather than scheduling the same lesson indefinitely.

## The review with the principal

Bring the original brief, the observations from both shifts and the [measures in the project plan](README.md). Compare repeat requests, successful handovers, unresolved records and staff effort. Record the number of cases observed alongside each result. A small trial is useful for decisions at this school; it is not a general claim about every school.

Close the meeting with a written decision. For example: “Both assistants could resume the same file. Two entries still differ from the register. The registrar will resolve them before we add another class. Accounts continues unchanged.” This is a sample decision, not a reported customer result.
