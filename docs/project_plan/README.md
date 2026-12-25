# MySchool Care | Project plan

## Why I want us to build this

Imagine a parent visits a school on Saturday to enrol her daughter, Tara, in Class 6. The office takes the details it needs and asks her to bring one more document on Monday. On Monday a different person is at the counter. The mother has the document, but no admission number yet. Her son already studies at the same school.

What should happen next? The person at the counter should be able to find both children using the number the family gave on Saturday, identify Tara, see what is outstanding and take the document against the right record. The mother should be able to leave knowing whether she needs to come back.

That is the experience I want us to design for. It depends on several decisions we make well before we draw a screen. When does a child get a record? Can two children share a phone number? Who can accept a document? Who decides it is valid? What can the next person at the counter see?

**MySchool Care is a web-based management system for schools and colleges.** Each institution gets its own workspace. Its head decides how responsibilities are shared among staff. We are building the student record, staff access and internal communication first, so that future work in admissions, academics, fees and examinations can refer to the same student.

This is the plan I use to explain the product to our team. It describes the experience we intend to deliver. The [release reference](07_release_reference.md) separates that experience from what we can demonstrate at a particular build.

## Who we are building for

Our first customers are private schools in Tier-2 and Tier-3 Indian towns and cities. We will start with institutions where the principal can bring the office team into the discussion, where several people work from the same student list and where the school wants to improve one part of its operations without replacing everything at once. Our product and training materials will be in English.

The reason to start here is the way responsibilities can overlap. In one school the receptionist also handles admissions. In another, a registrar verifies records for three reception desks. A product that assumes everyone called “office staff” can do the same things forces at least one of those schools to change a working arrangement.

A private college faces a related problem. Its registrar may work by programme and semester, and the examination cell may need a list only after the registrar has settled discrepancies. We can share the student record and access model while letting the college name its courses and organise its staff differently. We will validate college workflows with a registrar rather than treating a semester as another name for a school class.

## The problem we are taking on

A register can be a perfectly good record. A spreadsheet can make an excellent working list. The trouble starts when a second person needs to act on a copy and cannot tell whether it is still correct.

| Where work stalls | What it costs the institution | What we want to change |
| --- | --- | --- |
| Reception starts a fresh entry because the family has no admission number. | The office later has to decide which of two records is genuine. | Give the child a stable identity early and help staff check for an existing entry first. |
| A parent corrects a name at reception. The examination office has last week's list. | The family may have to request the same correction again. | Keep the verified name with the student. Let future departmental work use that record, with separate rules for documents already issued. |
| A coordinator covers for the registrar during a busy week. | Management must choose between delaying work and handing over broad access. | Let the head assign the specific duties and review them when cover ends. |
| The reporting time changes for staff on Saturday duty. | Someone has to reconstruct a list of recipients and chase several versions of the notice. | Use a maintained staff group and keep the notice in each recipient's institutional inbox. |
| The principal asks how many files are outstanding. | The office stops serving families to compile a fresh list. | Make missing items part of the record so the office can follow up and explain the count. |

These are situations to investigate in a school visit. Ask to see how the last case was handled, with personal details removed. A school that has already solved one of them should be able to keep that process.

## Purpose, value and vision

Our purpose is to help a school carry on with its work when the person who usually handles it is away. The registrar should be able to take a day off without getting six calls about the same file.

**What makes our offer different is the combination of one student record, locally assigned responsibilities and a choice of where to start.** A school can keep its existing accounting arrangement while it improves the front office. A second clerk can find Tara without being made an administrator. When the school later takes up another application, our design calls for that application to use Tara's existing identity.

For the principal, that means being able to delegate a job and still explain who is responsible for it. For the clerk, it means fewer occasions to ask a family for something the school already has. For the family, it means getting a consistent answer even when the person behind the counter changes. These are the benefits we need to demonstrate in practice.

Our longer-term vision is for a student to enter an institution once and carry that identity through successive years, classes or courses, payments, examinations and departure. The facts about the person should remain consistent. The history of each year, payment or result should remain understandable on its own terms. A later address change, for example, must not quietly rewrite an old receipt.

Consider Tara a year later. She is moving into Class 7. Her parents should not have to supply her birth details again. The academic office needs to place her in a new section, the teacher needs her on the new roll and accounts needs to know which charges apply. If the family questions last year's result, the examination office still needs her Class 6 record. That is why we separate who Tara is from what happened in a particular year.

## How we intend to serve more than one school

We plan to offer the service to the institution by subscription. Before quoting, agree which applications it needs, who will prepare existing records and how much training and support the staff require. Show setup work separately from the recurring cost. A principal should be able to tell what the school is paying for this year and what would change if another department joined.

We will maintain one product across institutions. A local choice, such as the name of a course or which assistant covers reception, belongs in the school's settings. A change to a shared rule, such as what makes a student a possible duplicate, deserves a review with other schools before we change it for everyone.

For our business, the first test of growth is whether we can introduce the same workflow at a second school with different staffing, without writing a separate version or doing the school's daily work ourselves. We will compare setup hours, repeated support calls and what the school can manage on its own before expanding further.

## How the product works

There are three decisions behind each task. Our team agrees the scope with the institution and configures the applications in its workspace. The institution decides which staff members have which responsibilities. The application then applies its own rules to the particular record. Permission to add a student, for instance, does not make a repeated admission number valid.

```mermaid
flowchart TD
    A["MySchool Care sets up the institution and agreed applications"] --> B["The head activates the workspace"]
    B --> C["The head assigns staff to duties and groups"]
    C --> D["Office staff maintain the student record"]
    C --> E["Coordinators send notices to staff groups"]
    D --> F["Planned: admissions, classes, attendance, fees and exams refer to the student"]
    F --> G["Management reviews exceptions and results"]
```

The school runs ordinary staff changes, office work and internal notices. Our team looks after the service, the agreed applications, training and product support. We should not become the person a principal has to call every time a teacher changes duty.

The [functional walkthrough](01_functional_walkthrough.md) follows Tara's file, a change of staff and a college registration desk. It also explains who owns each part of the work across the eleven institutional applications.

## What we will deliver, and in what order

### 1. Give the institution control of its workspace

Set up the institution, activate the head's account, organise staff and agree who can act for each desk. Use a staff notice to check the arrangement with real job descriptions and fictional records. The head should be able to change the duty roster and explain who will receive the next notice without our help.

### 2. Finish the front-office journey

Start with a short student entry, search, duplicate review and status changes. Follow with the separate profile sections, outstanding items, supporting documents, restricted health information, school-specific fields and printable records. Bring those steps together in the office screens. A successful handover is our test: a second authorised clerk must be able to pick up the right file, explain what remains and finish the work.

We will keep the first introduction small. Choose one class, agree how to reconcile its list with the school's register and train the two people who will cover the desk. Starting with every historical file would make it difficult to tell whether a problem came from old data or from the way the new product works.

### 3. Connect the offices that depend on the register

Admissions should carry an accepted application into the directory without a second entry. Academic Management should map the student to a year, class or course, section and teaching arrangements. Attendance and Examinations then have an agreed list to work from. Staff Management will keep employment details distinct from login access.

Fees needs its own review with the accounts team. Before proposing it to a school, we must be able to explain a concession, reconcile a collection with a receipt and account for a correction after the day is closed. A student lookup alone is insufficient grounds to replace an accounts process.

### 4. Extend the service as institutions grow

Library circulation and management reports become useful once the underlying registers are dependable. For colleges, validate progression across semesters, programme changes and examination rules. For families, start with the question they ask most often and establish who can see which child's information before offering self-service.

A trust operating several campuses may want a combined view. The first discussion should be about which totals it needs and who can see them. A request for enrolment figures does not imply permission to open individual files across schools.

## How we will run the project

As founder and technical lead, I own the choice of problem, the business rules we adopt and the decision to release. I want the person who does the work involved twice: when we define the problem and when we decide whether we have solved it.

| Decision | Who prepares it | What we expect to review |
| --- | --- | --- |
| Which job to improve first | Business analyst and school office lead | One recent case, where it waited, who made the decision and what counted as complete. |
| How the product should handle it | Functional lead, designer and engineer | A worked example, the information each person needs, and what happens if a detail is missing or wrong. |
| Whether the work is ready | Engineering and quality assurance | A complete run through the screens, including an interrupted task, a refused action and a separate institution. |
| Whether the school can use it independently | Trainer, office lead and principal | Staff repeat the work unprompted, reconcile the result and know whom to contact if it differs. |
| Whether to widen use | Founder and principal | Results, outstanding risks, support effort and a named owner for the next group. |

We will work in small, reviewable steps. A finished screen or a passed technical test is evidence for one part of the decision. The [delivery and training plan](02_delivery_and_training.md) describes the quality review before a school receives a release and the office rehearsal before wider use.

## How we will judge value

Before a trial, ask the office to record a normal working session. Repeat comparable tasks after training, using similar cases and the same start and finish points. Agree the improvement the school considers worthwhile before seeing the results.

| Objective | Evidence to collect | What would make us reconsider |
| --- | --- | --- |
| Reduce repeat work for families | Of returning cases, how many required the family to supply information already on file? | Staff find the record but still ask families to fill the same form. |
| Make a handover dependable | Of files started by one person, how many could a second person continue without calling the first? | Only the trained operator can finish the work. |
| Improve record quality | Compare the class list with the register; count unexplained differences and unresolved possible duplicates. | The totals agree but two individual records have been confused. |
| Give management control | Ask the head to change a duty and confirm both the new access and the old restriction. | Cover depends on a shared account or our team changing permissions. |
| Make adoption sustainable | Track repeat support requests and time spent maintaining a second list. | The new process leaves the office doing more work every week. |

A wrong student's file, unintended access or an unexplained change to a record stops the affected rollout. Faster service cannot compensate for any of those outcomes.

## Using this plan with others

| When I need to… | Material to use |
| --- | --- |
| Explain the daily work and product decisions | [Functional walkthrough](01_functional_walkthrough.md) |
| Plan quality checks, staff training and a school handover | [Delivery and training](02_delivery_and_training.md) |
| Present the proposal to a principal, director or trustee | [Client presentation and speaking notes](03_client_presentation.md) |
| Brief the people finding and following up with schools | [Sales and marketing guide](04_sales_and_marketing.md) |
| Bring a developer or tester into the project | [Technical induction](05_technical_induction.md) |
| Train a functional consultant or business analyst | [Functional and business analyst induction](06_functional_and_ba_induction.md) |
| Confirm the scope of a demonstration | [Release reference](07_release_reference.md) |
