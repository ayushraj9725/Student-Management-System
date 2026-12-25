# Joining the engineering and quality team

[Project plan](README.md) · [How an institution works](01_functional_walkthrough.md) · [Release reference](07_release_reference.md)

## Your first assignment

Read the Saturday and Monday example in the project plan. Now explain why the system should let an assistant find two children with the same family phone number, warn about a possible repeat entry and refuse a repeated admission number. Those are three different decisions. They happen to use some of the same data.

Start with this case because it cuts across the project. You will need to know which school is asking, which member of staff is acting, what the school has enabled and which facts the student directory owns.

## A map of the code

The browser uses Next.js and React. The Java/Spring Boot backend is one application divided into business areas. PostgreSQL holds the institution's records. Each area should have a clear reason to change.

| Business question | Where to start | Distinction to remember |
| --- | --- | --- |
| Which institution are we setting up? | [Platform API guide](../platform/architecture/api_design/README.md) | Our platform operator manages the service. The principal manages people in one institution. |
| Who is acting and what may they do? | [Identity and access guide](../iam/architecture/api_design/README.md) | A role name is local vocabulary. Code checks permissions. |
| Which applications may they use? | [Application catalogue](../../backend/src/main/java/com/student/management/applications/registry/ApplicationModule.java) | A catalogue entry is distinct from entitlement, action permission and a finished browser workflow. |
| Who is this student? | [Directory requirements](../student_management/business_requirements/02_student_directory_requirements.md) | A permanent identity is distinct from annual registration or class allocation. |
| Who receives this notice? | [Communication guide](../communication/README.md) | Resolving recipients, dispatching a message and a person reading it are separate events. |

## Trace a request from the front desk

Under the default base path, the office submits `POST /api/v1/{slug}/students`. The slug is the institution's name in the route. The authenticated context determines who is actually making the request. A value supplied in a form cannot establish the institution.

1. Start at [StudentController](../../backend/src/main/java/com/student/management/students/controller/StudentController.java). The controller requires the student application. Creation and duplicate checking require permission to create. List and header access use the view rule. These checks apply even when a menu item is hidden.
2. Read `create` in [StudentService](../../backend/src/main/java/com/student/management/students/service/StudentService.java). Follow `CallerContext.require(slug, true)` to the organisation ID. Note the validation of the person's name, the selected class and the optional admission number. Compare a repeated number with a possible identity match.
3. Open [StudentRepository](../../backend/src/main/java/com/student/management/students/repository/StudentRepository.java). Compare `search` and `findPossibleDuplicates`. One helps a person find a file. The other compares first name, date of birth and a parent's mobile together. Notice the institution restriction on the student and on the related parent lookup.
4. Return to the service. Identify the records created together, when the permanent code is assigned and how an override reason is recorded. Consider what the next clerk would see if only part of that work were saved.
5. Read [StudentCreateApiTest](../../backend/src/test/java/com/student/management/students/api/StudentCreateApiTest.java). It exercises the public request with different permissions and institutions. Explain why testing only the service would miss part of the contract.

`POST /duplicate-check` under the same base helps a caller review possible matches. Creation checks again. An earlier empty result cannot reserve an admission number. A conflict on creation needs a useful decision from the user; silently repeating the request with an invented reason defeats the rule.

### A second trace: a change made by someone else

Take `POST /api/v1/{slug}/students/{id}/status`. Two clerks have opened the same record. The first changes its status. The second sends the older version. Read [StudentStatusApiTest](../../backend/src/test/java/com/student/management/students/api/StudentStatusApiTest.java) and explain the `409` response in office language: “The file has changed since you opened it. Review the latest status before deciding again.”

Notice that `student:delete` is the permission used to make a student inactive. It is not an instruction to delete the student's history. Other status changes use `student:update` and must still be valid transitions.

## Where one area ends and another begins

If a future attendance screen needs a pupil's name, start with [StudentDirectoryApi](../../backend/src/main/java/com/student/management/students/api/StudentDirectoryApi.java) and [its implementation](../../backend/src/main/java/com/student/management/students/service/StudentDirectoryApiImpl.java). `findSummary(organizationId, studentId)` returns a small optional summary, not a student entity. The calling module still decides whether the staff member is entitled to see that pupil for this task. Do not send every available field to the browser by default.

For the Saturday notice, the equivalent boundary is the [audience resolver](../../backend/src/main/java/com/student/management/communication/audience/IamAudienceResolver.java). It asks the identity area for active members of the institution, a group, a role or a list of individuals. A notice to a staff group is not a notice to the parents of a class.

On the frontend, trace a working institutional page through the [application routes](../../frontend/src/app) and the [communication components](../../frontend/src/components/communication). Compare the head's and recipient's tasks. When designing a student screen, account for an empty register, a genuine no-match result, a refused action, an interrupted save and a conflicting update. Each needs different wording and a different next action.

## A first review exercise for a developer and a tester

Work from examples before proposing a change. Use fictional data in local tests only.

| Example | Expected result | Starting point |
| --- | --- | --- |
| Two children share a parent phone but have different names and dates of birth. | Searching by that number can find both; sharing it alone does not make them duplicates. | [Search tests](../../backend/src/test/java/com/student/management/students/api/StudentSearchApiTest.java) |
| Another school uses the same admission number. | The local search and number check are independent of the other institution. | [Creation tests](../../backend/src/test/java/com/student/management/students/api/StudentCreateApiTest.java) |
| A module requests another institution's student summary. | No summary is returned. | [Directory interface tests](../../backend/src/test/java/com/student/management/students/api/StudentDirectoryApiTest.java) |
| A substitute is outside the notice group. | Only eligible recipients should receive the notice. | [Communication integration tests](../../backend/src/test/java/com/student/management/communication/CommunicationModuleIntegrationTest.java) |

Use the linked tests as starting points. Determine which examples are covered and propose a test for any uncovered decision. Bring the expected user-visible outcome, not just the response code, to the review.

## How we work safely

Read [repository guidance](../../AGENTS.md) and the [database rules](../../.augment/rules/no-database-changes.md) before running anything. Use only local temporary H2 or in-memory PGlite for database tests. Write migrations as files for the owner to run. Never connect to a shared database, read environment secrets or use school records as fixtures.

Follow the [directory delivery sequence](../student_management/architecture/04_implementation_and_test_plan.md). Take one agreed behaviour at a time. Verify the successful case, the refusal, the other institution and the relevant failure path through the public entry point. Keep personal details out of logs. Review the effect on the browser and on callers in other areas before handing the work to quality assurance.

At the end of your first walkthrough, explain the sibling case to a registrar without mentioning a table or an endpoint. Then explain the same decision to a reviewer with the request, permission, query and test in front of you.
