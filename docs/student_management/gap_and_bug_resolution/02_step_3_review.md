# Step 3 review: what changed and why

Scope: Student Directory through profile sections. The [implementation plan](../architecture/04_implementation_and_test_plan.md) still stops for review before Documents. No Academic workflows or screens are implemented here.

## 1. Does the slug decide whose records we read?

No. The tenant filter verifies the signed organization claim and membership. `CallerContext.require` checks active membership and matches the URL slug. Repositories receive the verified organization ID, not a school ID from the form. The application and section permissions still apply.

- Wrong slug or another school's student: 404. Missing section permission: 403.
- An active member of a suspended school can read allowed sections, not save. The GET cache could show an old edit flag for 30 seconds. `profileAccess` now reads current school status with the student. Writes already check live status.
- `StudentConcurrencyApiTest` reuses workers across two schools with the same admission number and mobile. Two editors starting with the same student version get one 200, one 409, and only one history entry. Different sections share that version.

## 2. What belongs to Student and what belongs to Academic?

| Owner | Decision |
|---|---|
| Student Directory today | Keep the admission class/course ID. Use `ClassCatalog` for active choices and bulk names. Inactive classes remain readable on existing records. No section, year or teacher on Add Student. |
| School onboarding | `OrganizationCreated` provisions 15 school defaults, not a first GET. Colleges supply courses. V10 fills only existing schools with an empty catalog. |
| Academic later | The tenant owner or delegated academic manager drafts the year plan, chooses offered classes, sections and teacher assignments, then publishes it. Draft choices are not available for allocation. |
| Admission / Registration later | Refer to the published offering for a student's year-wise placement. Keep the earlier year intact. Read the student through `StudentDirectoryApi`, not another module's tables. |

Example: Meena records Class 5 today. If the plan is not published, the profile still works. Later Academic can offer 5-A and 5-B. Moving a student between them must not rewrite admission class or personal details. Decide the rules for changing an already published plan before building Academic.

## 3. What if neither parent is available?

Use the actual relationship, including a brother, sister or guardian. The existing `parent` and `parents` API keys remain. V11 expands allowed relationships without relabelling old contacts. One row per relationship is still the limit, so two brothers cannot both occupy the Brother slot.

- One named primary contact with a mobile. Fee payer, pickup permission and emergency contact are separate decisions. Relationship does not grant legal authority.
- All responsible contacts count for phone search and duplicate warnings. Only a matching father/mother number on both profiles in one school suggests siblings. It is not proof or a permanent link.
- `StudentFamilyApiTest` checks registration without parents, primary changes, custody restrictions and shared numbers. `StudentSchemaMigrationTest` checks every allowed relationship and rejects invalid or repeated ones.

## 4. Where should the next business rule go?

Controllers inject interfaces from `service/`. Business logic lives in the matching `service/impl/` classes. `StudentProfileServiceImpl` checks access and version and owns the transaction. `ProfileSectionServiceImpl` selects the section. `ProfileSections` and `FamilySectionServiceImpl` merge and validate inputs. `ProfileMapper` builds responses. `StudentHistoryServiceImpl` checks identity reasons and filters history. `ProfileRequirements` defines missing items; `ProfileCompletionServiceImpl` calculates scores. A change to a family rule should not require changing address logic or the controller.

## 5. How do we investigate a failed save?

Use the request ID, operation, organization, user, student, section and outcome. Method notes describe the business rule. DEBUG records reads, INFO reports committed writes, WARN gives a rejection code such as `stale_version`, ERROR identifies unexpected failures. Never log the payload, mobile, identity values or free-text reasons. Change history is permission-filtered business data, not a server log.

## 6. Can a partial save erase another field?

Each PUT binds a specific `ProfileRequest` type and returns a `StudentProfile.Section`. Send the last `version` and only changed fields in `data`. An omitted field stays unchanged, null clears an optional field, and false and zero are values. Invalid shapes are rejected. Name, birth date or gender changes need a reason. A supplied family list replaces membership: include everyone to keep; omitted fields of retained contacts are preserved. Omit the entire list when only editing the emergency number.

`StudentProfileApiTest` checks these cases, masking, safe logs, rejected edits and suspension. `StudentCompletionApiTest` checks readiness and restricted missing items.

## 7. Will the query count grow with the page?

`StudentQueryBudgetApiTest` uses 50,000 synthetic matches in memory. With a warm request path, pages of 1 and 100 both used 5 prepared statements, including the request checks. Completion used 4. Joining the primary number to the address reduced a one-field address save from 14 to 13. Saves reuse stored completion for unaffected sections. More changed fields can add history writes.

In-memory PGlite checked V7 with V10/V11, existing contacts, custom catalogs and college defaults. A synthetic prefix page plus count took 94 ms in one run. This is not a production latency guarantee. Before rollout, the deployment owner should validate migrations and measure mixed searches and concurrent traffic on representative infrastructure. Masking is active; `SensitiveTextConverter` still passes through stored values. Encryption at rest is a separate pending decision.

## 8. Before building screens

Use the [UI/UX discussion guide](../ui_ux/01_flow_and_screen_planning.md). Review the business flow, permissions, names, error recovery, logs, query counts and test evidence before accepting each step. Steps 4–6 and the frontend remain separate work.
