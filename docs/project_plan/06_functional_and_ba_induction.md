# Joining the functional and business analysis team

[Project plan](README.md) · [Functional walkthrough](01_functional_walkthrough.md) · [Training plan](02_delivery_and_training.md)

## The work you own

When a principal asks for a “pending admission report”, we need to find out what decision the report will support. The principal may mean children who have applied but have no offer. The registrar may mean accepted students with missing documents. Accounts may mean families who have yet to pay. Three people can agree on a heading and still expect three different lists.

The business analyst establishes what happens now, what should change and who can decide an exception. The functional consultant works out how the institution will organise that work in MySchool Care, rehearses it with staff and checks the result. One person can do both jobs. Keep the school's rule separate from the way we happen to implement it.

## Your first school visit

Sit with the person who performs the task. Ask them to reconstruct a recent example using invented details or a blank form. Do not ask them to hand over a student file.

1. **Start:** What happened immediately before this reached you? Had the school already accepted the student?
2. **Evidence:** Which document or register do you trust when two entries disagree? Who has authority to settle it?
3. **Decision:** What can you accept yourself? What goes to the registrar? What happens when the registrar is away?
4. **Handover:** What does the afternoon shift see? How could they tell a document was received but not yet checked?
5. **Exception:** Tell me about the last case you sent back. What did the parent need to do next?
6. **Finish:** When can you say the case is complete? Does someone else use that decision for registration, a list or a payment?

Read the sequence back in ordinary language. If two people use the same word differently, give them an example that forces the distinction. “The copy is on your desk and nobody has checked it. Is this file complete?”

## Worked analysis: the Monday counter

This is a proposed example for Hill Road School, not a finding from a customer visit.

**Original request:** “Add a checkbox for documents.”

**Problem discovered in the example:** The morning assistant uses a tick to mean “copy received”. The afternoon assistant reads the tick as “registrar approved”. A family can be sent home without knowing that a replacement is needed.

**Desired result:** Any authorised person covering the desk can explain the next action accurately. Only the authorised reviewer can decide whether the evidence meets the requirement.

| Stage | How work gets stuck | Proposed work and responsibility |
| --- | --- | --- |
| Identify the child | The family gives a number shared by two children. | Assistant confirms name and class against the existing record before handling evidence. |
| Receive a copy | The original tick has no agreed meaning. | Assistant records receipt against the child and document type. The reviewer can distinguish it from an accepted copy. |
| Check the copy | The registrar sees that the issue date is cut off. | Reviewer records the reason for rejection and the exact replacement needed. |
| Explain the outcome | A different person serves the parent. | Authorised staff can explain the outstanding item without accessing unrelated sections. |
| Receive a replacement | A fresh copy can obscure why the earlier one failed. | Keep the earlier version and submit the replacement for review. The reviewer makes a fresh decision. |
| Close the item | Someone mistakes one accepted document for an entire complete profile. | Close this requirement only. Check remaining fields and evidence separately. |

### Decisions to take back to the principal

Who may receive, verify and reject a document? Can the same member of staff perform both tasks? What makes the document mandatory, and does the rule vary by intake? If the reviewer is away, who can take responsibility? Can a student attend while a particular item is outstanding?

Record the school's answer, decision maker and effective date. Where a distinction needs a permission the product does not provide, raise it with the product lead. A written school procedure and a restriction enforced by software are different controls.

## Turn the case into requirements that the team can check

The following is a sample for review with the registrar. The first three rows concern directory entry. The others describe intended document behaviour. Check the [release reference](07_release_reference.md) before using them in a rehearsal.

| Reference | Starting situation and action | Expected outcome |
| --- | --- | --- |
| D1 | Two pupils at the school share their parent's number. The clerk searches by that number. | Both records can be found and distinguished. The office does not combine them. |
| D2 | A new entry matches the first name, date of birth and parent mobile of an existing record in the school. | The clerk reviews a possible match. A separate entry requires a recorded reason. |
| D3 | The clerk supplies an admission number already used by the school, even with a reason for a different child. | The number cannot be reused. The clerk must resolve it with the office. |
| D4 | A copy has been submitted but has not been checked. | The next authorised assistant can tell that the office, rather than the family, owes the next action. |
| D5 | A reviewer rejects an unreadable copy. | The reason identifies what must be replaced. The item remains outstanding. |
| D6 | A replacement is accepted, but another mandatory item is absent. | The accepted item is satisfied. The missing item remains visible and the file is not described as complete. |
| D7 | A different institution uses the same admission number. | Neither office sees the other institution's file or evidence. |

A reviewer should be able to act out each row. If the expected result says only “system works correctly”, rewrite it so two people can independently reach the same conclusion.

## Define a report before drawing it

Suppose the principal wants a list for calls to families. A file awaiting internal review should not trigger a call asking the parent to return. Propose separate lists for **waiting for the family** and **waiting for school review**. Confirm whether a student with two outstanding items can appear on both.

Take three fictional pupils: Tara has one copy awaiting review, Nikhil has two missing documents, and Leela has one rejected copy and another awaiting review. If the principal agrees to count each pupil once per list, Nikhil and Leela need family follow-up. Tara and Leela need school review. That gives us four list entries, three distinct pupils and five documents. The office needs to know which of those figures the principal is asking for.

For each figure agree the unit being counted, class or programme, included statuses, date of the list and treatment of overlapping cases. Name the person allowed to see the detail and the office responsible for correcting it. A report is useful when somebody can act on it.

## A college exercise

A registrar asks to “change B.Com to B.Sc.” Work through two cases: a typing error noticed before registration and a formally approved transfer after teaching began. Ask which office authorised the change, when it takes effect, which lists already went out and whether earlier attendance or results must retain the old programme.

Bring back two separate flows. Mark the point at which identity, annual registration and academic placement diverge. Identify decisions that still require college policy. Do not turn a change of programme into a second student record.

## What to bring to the review

Bring a short note the school can read, the decision table engineering can implement and the examples quality assurance can repeat. Identify what stays outside the change. For the Monday case that includes admission approval, fees, automatic messages to parents and the school's decision on attendance eligibility.

For each unresolved point, record who will decide, what work depends on it and when it will be reviewed. Link any accepted change to the relevant [student requirements](../student_management/business_requirements/02_student_directory_requirements.md) and check its impact on the other offices in the [functional walkthrough](01_functional_walkthrough.md).

Finish by giving the case to someone who did not attend the meeting. If they can tell who owes the next action, what evidence they need and what they must not change, the team is ready to discuss the design.
