# How an institution runs MySchool Care

[Project plan](README.md) · [Release reference](07_release_reference.md)

This walkthrough describes the intended working product. The people and institutions are fictional. Use their decisions when explaining a feature, then ask the school how it would handle the same case.

## Who decides what at Hill Road School?

The principal, Mrs Rao, wants the office to handle student records and the senior coordinator to issue staff notices. The school's accounts office is happy with its present arrangement. We agree to leave accounts alone.

Our team sets up Hill Road's workspace and enables the agreed applications. Mrs Rao verifies the invitation sent to her email and sets her own password. She nominates the people responsible for staff access, student records and official notices. The same person can cover two jobs; each person still works under their own name.

Mrs Rao uses three different controls:

- An **application** is a part of the service the institution uses, such as Communication.
- A **role** describes work someone is allowed to do. The office assistant can look up and add students. The registrar can also update records. Neither job automatically includes staff administration.
- A **group** brings people together, for example the Saturday Duty team. The school can use a group as a notice audience or assign a role to it. If it does both, changing the group can also change access.

When deciding what someone can do, check duties given directly and those inherited through a group. A job title alone tells us very little.

## Saturday: getting Tara into the register

Tara has already been accepted by the school. We are recording that decision. The office assistant is not deciding admission by creating a student record.

1. The assistant searches using the parent's mobile number. Tara's brother is on the list. The assistant checks the child's name and class before opening a record. A family contact is useful for finding children; it cannot identify one child on its own.
2. There is no entry for Tara. The assistant records her name, date of birth, gender, Class 6 and one parent's relationship, name and mobile. A child who uses a single name does not need an invented surname. The admission number can follow later.
3. The system checks for a possible match within Hill Road. A repeated admission number, if supplied, must be resolved. A possible identity match needs judgement. The two checks have different outcomes.
4. Once saved, Tara has a permanent Student ID and is active. The office can refer to the ID even before the school issues its admission number. The two numbers serve different purposes.
5. In the completed profile workflow, the office records what the family has supplied and identifies the previous school's outstanding document. A file can be active while paperwork is incomplete.

```mermaid
flowchart TD
    A["Look for the child in this institution"] --> B{"Existing record confirmed?"}
    B -->|Yes| C["Continue with that record"]
    B -->|No| D["Enter the minimum details"]
    D --> E{"Admission number already used?"}
    E -->|Yes| F["Resolve the number with the office"]
    F --> A
    E -->|No| G{"First name, birth date and parent mobile match?"}
    G -->|No| H["Save a new student and assign a Student ID"]
    G -->|Yes| I{"What did the office confirm?"}
    I -->|Same child| C
    I -->|Different child| J["Record the reason for creating a separate file"]
    I -->|Uncertain| K["Pause and refer to the registrar"]
    J --> H
```

The referral is an office procedure. The software cannot decide whether two similar entries refer to the same person. If the office cannot tell, it should wait for evidence rather than enter a convenient reason.

## Monday: finishing work started by somebody else

Another assistant searches for the family, selects Tara and checks the Student ID against Saturday's note. The file tells the assistant which document was requested. The family brings a copy with one corner missing. Receiving the copy and accepting it as evidence are different events.

In the planned document workflow, the assistant records receipt. An authorised reviewer checks legibility and the details. If the document is rejected, the reason should tell the family exactly what to bring back: “The issue date is cut off. Please provide a copy showing the full page.” A replacement keeps the earlier version available for review. Only a document meeting the school's requirement should close that item.

The registrar still needs to distinguish three questions:

| Question | Where to look | Why it matters |
| --- | --- | --- |
| Is Tara currently on our register? | Student status | Missing paperwork alone is not a withdrawal. |
| What is still missing from her file? | Required profile fields and document checks | A percentage can help sort the work; the missing item tells the clerk what to do. |
| Which class is she attending this year? | Yearly registration and academic placement | Her original entry class must not be mistaken for every later year's placement. |

### What belongs in the student file?

The directory holds personal details, address, parents, emergency and pickup arrangements, previous institution, documents and health information. Staff should be able to complete their part without rewriting somebody else's. A parent who pays the fees may not be the first person to telephone in an emergency. A person authorised for pickup need not be either parent.

The plan gives health its own access requirements. The person checking a school-leaving document has no reason to read clinical notes. A permitted printout should follow the same restrictions as the screen. Corrections to name, date of birth or gender need a reason and a history so the office can explain a discrepancy later.

If Hill Road asks for another field, first establish who uses it and which decision depends on it. A local dropdown may be appropriate for a school-specific category. A second copy of the admission number is not. Retiring a field should preserve earlier entries.

### When a student leaves

The registrar checks what actually happened. A temporary inactive period can be reversed. A withdrawal, a transfer certificate already issued or completion of studies closes the record to further status changes. The office should confirm the event before recording a final status. Recording that a transfer certificate was issued does not generate the certificate.

If someone else has changed the file since it was opened, the second person needs to review the latest version before continuing. A silent overwrite would leave two staff members confident about different decisions.

## Friday: a change of duty

The coordinator needs Saturday staff to report to the library at 8:30 rather than the assembly hall. A substitute has joined the rota. Mrs Rao checks the Saturday Duty group, removes the person no longer covering and adds the substitute. She checks whether the group also carries a role.

The coordinator selects that group and sends a notice with the date, revised room, reporting time and contact person. The substitute checks the institutional inbox. The office can examine delivery records if someone is missing. A delivery entry does not establish that the recipient understood the change; an urgent duty change may still need a call.

When cover ends, Mrs Rao reviews the substitute's individual and group duties. Removing someone from the roster should not take away their unrelated teaching work. When a staff member leaves the institution altogether, the administrator reviews their membership rather than handing their account to a replacement.

## The same service at a private college

Riverbank College has a registrar, programme coordinators and an examination cell. The college defines entries such as “B.Com Semester 1” and “B.Sc. Semester 1”. A school starts with Nursery, LKG, UKG and Classes 1 to 12; a college starts with an empty course list. The college decides its vocabulary.

A student is accepted for B.Com but later requests a change to B.Sc. The registrar must first establish whether this is a clerical error at entry or a formal change after the term began. The first calls for a correction. The second needs an effective date and a record of the earlier placement. Neither calls for a second person in the directory.

The registrar can already describe the distinction before the academic workflow is built. It determines which students the examination cell should expect on a particular date. The college must agree the eligibility rule; our team should not infer it from the current course label.

Hill Road and Riverbank may both issue admission number 104. Each is meaningful inside its own institution. The two offices do not share a register, staff list or notice audience.

## How the applications fit together

The platform console is our team's tool for managing institutions. The following eleven applications describe the work inside an institution. This is a division of responsibilities, not a list of features in a release.

| Application | Decision or record it owns | Example of a handover |
| --- | --- | --- |
| Identity & Access | Who belongs to this institution and what they may do | The principal assigns cover without sharing a password. |
| Communication | Which notice was sent, to whom and through which channel | The duty coordinator checks the audience and follows up on an exception. |
| Student Management | Who the student is, family details, supporting evidence and status | The registrar supplies a consistent student identity to other offices. |
| Admissions & Registration | Enquiry, application, acceptance and registration for a year | An accepted application links to the correct student rather than starting another file. |
| Academic Management | Academic years, sections, subjects, teacher allocation and timetables | A teacher receives the appropriate class list for the term. |
| Attendance | Presence or absence for a particular session and corrections | A disputed absence is reviewed against that day's roll. |
| Fees & Finance | Charges, concessions, receipts, reversals and outstanding amounts | Accounts can explain why two pupils in one class owe different amounts. |
| Examinations & Results | Assessments, marks, review and publication | The exam cell can separate a draft mark from a published result. |
| Staff Management | Employment details, designations and service documents | A changed assignment prompts a review of access; it is not itself permission. |
| Library | Copies, loans, returns and overdue items | A librarian can identify the borrower without needing the entire student file. |
| Reports & Analytics | Agreed summaries drawn from the offices that own the figures | The principal can ask which date and student statuses a count includes. |

A useful test for a new feature is to ask which office can correct the underlying fact. If a report shows the wrong student name, the fix belongs in the directory. If the name is right but the receipt amount is wrong, it belongs with accounts.
