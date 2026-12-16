# MySchool Care

## Testing, Performance Benchmarking & Observability

![Status](https://img.shields.io/badge/status-architecture%20planning-blue)
![Scope](https://img.shields.io/badge/scope-testing%20%7C%20performance%20%7C%20observability-informational)
![Project](https://img.shields.io/badge/project-MySchool%20Care-lightgrey)

> **Document purpose:** Define the testing, quality engineering,
> performance benchmarking, and observability foundation for MySchool
> Care.
>
> **Relationship to deployment:** This document complements the separate
> Deployment Architecture & CI/CD Setup document. It does not define
> hosting-provider selection, Docker deployment design, environment
> provisioning, or release infrastructure.

  Document detail           Value
  ------------------------- -------------------------------------------------------
  Project                   MySchool Care --- Multi-Tenant School Management SaaS
  Document type             Testing & Quality Engineering Architecture
  Status                    Architecture Planning
  Backend                   Java + Spring Boot
  Frontend                  React
  Database                  PostgreSQL
  Architecture              Multi-tenant modular monolith
  Performance tool          Grafana k6 --- proposed
  Metrics                   Prometheus --- proposed
  Dashboards and alerting   Grafana --- proposed

------------------------------------------------------------------------

## Table of Contents

1.  [Purpose and objectives](#1-purpose-and-objectives)
2.  [Quality engineering approach](#2-quality-engineering-approach)
3.  [Testing environments and test
    data](#3-testing-environments-and-test-data)
4.  [Testing layers](#4-testing-layers)
5.  [MySchool Care critical test
    areas](#5-myschool-care-critical-test-areas)
6.  [Multi-tenant isolation and authorization
    testing](#6-multi-tenant-isolation-and-authorization-testing)
7.  [API and integration testing](#7-api-and-integration-testing)
8.  [Frontend and end-to-end
    testing](#8-frontend-and-end-to-end-testing)
9.  [Performance benchmarking
    architecture](#9-performance-benchmarking-architecture)
10. [k6 performance test types](#10-k6-performance-test-types)
11. [Business-oriented performance
    scenarios](#11-business-oriented-performance-scenarios)
12. [Performance metrics and acceptance
    criteria](#12-performance-metrics-and-acceptance-criteria)
13. [Prometheus and Grafana
    observability](#13-prometheus-and-grafana-observability)
14. [Application, database, and infrastructure
    metrics](#14-application-database-and-infrastructure-metrics)
15. [Dashboards and alerting](#15-dashboards-and-alerting)
16. [Logs and distributed tracing](#16-logs-and-distributed-tracing)
17. [CI/CD integration](#17-cicd-integration)
18. [Test scripts and repository
    structure](#18-test-scripts-and-repository-structure)
19. [Failure scenarios and what they
    reveal](#19-failure-scenarios-and-what-they-reveal)
20. [Implementation roadmap](#20-implementation-roadmap)
21. [Decisions pending](#21-decisions-pending)
22. [Definition of testing and observability foundation
    complete](#22-definition-of-testing-and-observability-foundation-complete)

------------------------------------------------------------------------

# 1. Purpose and Objectives

Before integrating more applications and features, MySchool Care needs a
repeatable way to verify correctness, security, reliability, and
performance.

Testing should not be limited to checking whether a page opens or an API
returns HTTP 200. We need confidence that the system behaves correctly
across tenants, roles, records, workflows, and realistic usage levels.

The observability foundation should also help us understand what is
happening when the application is running.

### Objectives

-   Verify individual business logic and application components.
-   Verify interactions between Spring Boot, PostgreSQL, security
    filters, and other dependencies.
-   Verify API contracts and user journeys.
-   Protect tenant isolation and authorization rules through automated
    regression tests.
-   Measure application capacity under realistic workloads.
-   Identify latency, throughput, database, JVM, and infrastructure
    bottlenecks.
-   Establish dashboards and alerts for important system health signals.
-   Preserve benchmark results so future changes can be compared against
    a baseline.

### Quality engineering lifecycle

``` mermaid
flowchart TD
    A[Feature or code change]
    B[Unit and component tests]
    C[Integration and API tests]
    D[Security and tenant-isolation checks]
    E[End-to-end user journeys]
    F[Performance benchmark when applicable]
    G[Review results and fix issues]
    H[Release confidence]

    A --> B --> C --> D --> E --> F --> G --> H
```

Not every test needs to run at every stage. The pipeline should run fast
feedback checks frequently and reserve longer-running suites for
suitable stages.

------------------------------------------------------------------------

# 2. Quality Engineering Approach

We should use a layered testing approach. Each layer answers a different
question.

  -----------------------------------------------------------------------
  Layer                   Main question           Example
  ----------------------- ----------------------- -----------------------
  Unit                    Does this isolated      Permission evaluator
                          logic work?             rejects an unauthorized
                                                  action

  Integration             Do components work      Repository query
                          together?               applies tenant context

  API                     Does the endpoint       Unauthorized request
                          behave as specified?    returns 403

  End-to-end              Does a real user        Principal creates a
                          journey work?           teacher and assigns a
                                                  role

  Security                Can a user bypass a     School A cannot access
                          security boundary?      School B data

  Performance             How does the system     Student listing under
                          behave under load?      concurrent requests

  Resilience              How does the system     Database outage is
                          behave when a           handled without
                          dependency fails?       uncontrolled failure
  -----------------------------------------------------------------------

### Important principles

1.  Test business behavior, not only implementation details.
2.  Prefer repeatable automated tests for critical rules.
3.  Keep test data isolated and deterministic.
4.  Verify both successful and rejected operations.
5.  Test authorization at the backend, not only through hidden frontend
    controls.
6.  Measure performance with a known workload and documented
    environment.
7.  Keep test results and benchmark history.
8.  Fix the root cause of failures rather than weakening assertions to
    make a pipeline green.

------------------------------------------------------------------------

# 3. Testing Environments and Test Data

The deployment architecture defines Dev, Testing, and Production as
separate environments. Testing activities should use appropriate
environments and data.

## 3.1 Where tests should run

  Test category                Typical execution location
  ---------------------------- ------------------------------------------
  Unit tests                   Developer machine and CI
  Component tests              Developer machine and CI
  Integration tests            CI with isolated dependencies
  API regression               CI and Testing environment
  End-to-end journeys          Testing environment
  Tenant security regression   CI and Testing environment
  Load and stress tests        Dedicated Testing environment
  Production health checks     Production, using safe low-impact checks

Do not run aggressive load or stress tests against Production.

## 3.2 Test data requirements

Create controlled test tenants and users, for example:

-   School A and School B.
-   Principal, teacher, accountant, and staff users.
-   Users with multiple roles.
-   Users with no active membership.
-   Students assigned to different classes.
-   Records owned by different tenants.
-   Records in different workflow states.

Test data should be generated or seeded through repeatable setup
scripts.

### Data safety rules

-   Do not use real Production personal data in test environments unless
    an approved, lawful, and properly sanitized process exists.
-   Keep test credentials separate from real user credentials.
-   Reset or isolate test data so repeated runs are predictable.
-   Avoid tests that depend on execution order or manually created
    records.
-   Use realistic record volumes for performance tests, without copying
    sensitive Production data.

------------------------------------------------------------------------

# 4. Testing Layers

## 4.1 Unit testing

**Purpose:** Verify an individual method, service, validator, or
business rule in isolation.

For Spring Boot, JUnit 5 and Mockito are suitable candidates. For React,
use a suitable component testing setup such as React Testing Library
with the project's chosen test runner.

Examples:

-   Permission evaluation.
-   Tenant-context resolution logic.
-   Student admission validation.
-   Fee calculation rules.
-   Attendance status validation.
-   Input validation and error mapping.

Unit tests should be fast and should not require a live Production-like
database.

## 4.2 Integration testing

**Purpose:** Verify that application components work together.

Examples:

-   Spring service and repository interaction.
-   Spring Security filters and tenant context.
-   PostgreSQL queries and constraints.
-   Transaction boundaries.
-   Database migration execution.
-   Cache behavior and invalidation.

A disposable PostgreSQL test instance, often through Testcontainers, can
help make database integration tests repeatable.

## 4.3 API testing

**Purpose:** Verify the behavior exposed to frontend clients and
external consumers.

For each important endpoint, cover:

-   Valid request.
-   Invalid request.
-   Missing authentication.
-   Insufficient permission.
-   Inactive membership.
-   Wrong tenant context.
-   Non-existent resource.
-   Invalid state transition.
-   Expected response body and status.
-   Pagination, filtering, and sorting where applicable.

Examples:

  -----------------------------------------------------------------------
  API operation                       Expected behavior to verify
  ----------------------------------- -----------------------------------
  Create student                      Authorized user can create a
                                      student in the active tenant

  List students                       Results are restricted to the
                                      active tenant and permitted scope

  Update student                      User cannot update records outside
                                      their scope

  Delete student                      Permission and business constraints
                                      are enforced

  Export students                     Export respects the same tenant and
                                      record scope

  Mark attendance                     Only eligible users can mark
                                      attendance for permitted classes
  -----------------------------------------------------------------------

## 4.4 End-to-end testing

**Purpose:** Verify a complete user journey across the frontend and
backend.

Examples:

1.  Principal signs in.
2.  Principal creates an employee.
3.  Principal assigns a role.
4.  Employee signs in.
5.  Employee sees permitted applications.
6.  Employee performs an allowed action.
7.  Employee is denied an unauthorized action.

End-to-end tests should focus on critical journeys. Avoid creating a
huge number of fragile UI tests for every minor visual detail.

## 4.5 Security and resilience testing

Security tests verify that authorization boundaries cannot be bypassed.

Resilience tests verify behavior during dependency failures, timeouts,
resource pressure, and recovery.

Examples:

-   Database unavailable.
-   Slow database response.
-   Connection pool exhausted.
-   Expired or invalid JWT.
-   Permission revoked while a session is active.
-   Cache unavailable or stale.
-   Application restarted during normal operation.

These tests should use controlled conditions and should not endanger
shared environments.

------------------------------------------------------------------------

# 5. MySchool Care Critical Test Areas

The test suite should follow the actual architecture and business rules
of MySchool Care.

## 5.1 Authentication and identity

-   Valid login.
-   Invalid credentials.
-   Expired access token.
-   Invalid refresh token.
-   Revoked refresh token.
-   Suspended user.
-   Inactive tenant membership.
-   Logout and session invalidation behavior.

## 5.2 Tenant context

-   Correct tenant resolved for each request.
-   Missing tenant context rejected where required.
-   Invalid tenant rejected.
-   Tenant context cleared after request completion.
-   No tenant context leakage across reused threads.
-   Concurrent requests from different tenants remain isolated.

## 5.3 RBAC and application entitlements

-   Application unavailable to a tenant cannot be accessed.
-   User without application permission is denied.
-   Role changes affect effective permissions.
-   Multiple roles combine according to the defined policy.
-   Permission revocation takes effect within the intended consistency
    window.
-   Backend APIs enforce permissions even if the frontend is bypassed.
-   Tenant application entitlement is not confused with user-level
    permission.

## 5.4 Core school workflows

As features are integrated, add tests for:

-   School onboarding.
-   Employee creation and role assignment.
-   Student admission and registration.
-   Student profile management.
-   Class and section assignment.
-   Teacher assignment.
-   Attendance operations.
-   Timetable and academic records.
-   Fee and finance operations.
-   Examination and result workflows.

Only test workflows that have actually been implemented. Do not treat
planned functionality as existing behavior.

------------------------------------------------------------------------

# 6. Multi-Tenant Isolation and Authorization Testing

This is one of the highest-priority test areas because MySchool Care
uses a shared database with tenant-level data isolation.

A bug here can expose one school's data to another school.

## 6.1 Core tenant-isolation scenarios

  -----------------------------------------------------------------------
  Scenario                            Expected result
  ----------------------------------- -----------------------------------
  School A requests its own student   Allowed if permission and scope
                                      permit

  School A requests School B student  Denied or safely not found
  by ID                               

  School A updates School B student   Denied; no data changed

  School A deletes School B student   Denied; no data changed

  School A lists students             Only permitted School A records
                                      returned

  School A exports students           Export contains only permitted
                                      records

  Request has invalid tenant          Rejected

  User has no active membership       Rejected

  Concurrent requests use different   No cross-request context leakage
  tenants                             
  -----------------------------------------------------------------------

## 6.2 Authorization dimensions

Test these separately because they answer different questions:

  -----------------------------------------------------------------------
  Dimension                           Question
  ----------------------------------- -----------------------------------
  Tenant entitlement                  Is this application enabled for the
                                      tenant?

  RBAC                                Can this user perform this action?

  Record scope                        Is this particular record within
                                      the user's permitted scope?

  Relationship                        Is the user assigned or related to
                                      this record?

  Context                             Are conditions such as department
                                      or status satisfied?

  Workflow                            Is the user allowed to perform this
                                      transition at this stage?
  -----------------------------------------------------------------------

## 6.3 Critical bypass scenarios

-   Call a protected API directly without using the frontend.
-   Change a resource ID in the request.
-   Change tenant identifiers in request parameters or headers.
-   Attempt bulk operations with mixed-tenant IDs.
-   Attempt export through an endpoint with weaker authorization.
-   Attempt to use a stale permission after role revocation.
-   Attempt access after membership suspension.
-   Attempt to use another user's assigned workflow task.

### Example isolation flow

``` mermaid
flowchart TD
    A[Authenticated user from School A]
    B[Request student record]
    C{Does record belong to active tenant?}
    D{Does user have required permission?}
    E{Is record within user scope?}
    F[Allow operation]
    G[Deny operation]

    A --> B --> C
    C -- No --> G
    C -- Yes --> D
    D -- No --> G
    D -- Yes --> E
    E -- No --> G
    E -- Yes --> F
```

The backend must enforce these rules. Hiding a menu item or button is
not a security boundary.

------------------------------------------------------------------------

# 7. API and Integration Testing

API tests should validate both the response and the side effects.

For example, when a request to update a student is denied, verify that
the underlying student record was not changed.

### API test coverage checklist

-   [ ] Authentication required.
-   [ ] Correct authorization decision.
-   [ ] Tenant context enforced.
-   [ ] Record scope enforced.
-   [ ] Request validation.
-   [ ] Correct HTTP status.
-   [ ] Correct response structure.
-   [ ] No unintended database mutation on failure.
-   [ ] Pagination and filtering work correctly.
-   [ ] Bulk operations enforce all applicable restrictions.
-   [ ] Error responses do not expose internal secrets or stack traces.

### Integration dependencies to cover

-   Spring Security and JWT filters.
-   Tenant context and request lifecycle.
-   RBAC and entitlement services.
-   PostgreSQL repositories and transactions.
-   Cache invalidation.
-   File storage, if implemented.
-   External integrations, when introduced.

------------------------------------------------------------------------

# 8. Frontend and End-to-End Testing

Frontend testing should verify the user experience and its interaction
with backend authorization.

### Frontend scenarios

-   Login and logout.
-   Route protection.
-   Dynamic application/menu visibility.
-   Read-only versus actionable UI.
-   Permission-aware buttons and actions.
-   Form validation and error display.
-   Loading, empty, and failure states.
-   Pagination and filtering.
-   Session expiration and re-authentication.

### Important rule

Frontend visibility is a usability feature, not a substitute for backend
authorization.

A user who manually calls an API must receive the same authorization
decision as a user interacting through the UI.

------------------------------------------------------------------------

# 9. Performance Benchmarking Architecture

Performance benchmarking measures how the application behaves under
controlled workloads.

The initial proposed stack:

  Component                     Responsibility
  ----------------------------- ------------------------------------------
  Grafana k6                    Generate controlled virtual-user traffic
  Application metrics           Expose backend and runtime measurements
  Prometheus                    Collect and store time-series metrics
  Grafana                       Visualize metrics and benchmark behavior
  PostgreSQL metrics exporter   Expose database measurements
  Node Exporter                 Expose host-level measurements
  Container metrics collector   Expose container resource measurements

## 9.1 Architecture

``` mermaid
flowchart TD
    K[k6 Load Generator]
    APP[MySchool Care Frontend and Backend]
    DB[(PostgreSQL)]

    APP --> DB
    K --> APP

    APP --> M[Application Metrics Endpoint]
    DB --> PE[PostgreSQL Exporter]
    HOST[Host] --> NE[Node Exporter]
    CON[Containers] --> CE[Container Metrics Collector]

    M --> P[Prometheus]
    PE --> P
    NE --> P
    CE --> P

    P --> G[Grafana Dashboards]
```

k6 generates workload. Prometheus collects system metrics. Grafana helps
correlate application behavior with the workload.

These components have separate responsibilities; Grafana does not itself
generate load.

## 9.2 Environment requirements

-   Run load and stress tests in the Testing environment.
-   Keep the test environment isolated from Production data.
-   Document its CPU, memory, database, and network configuration.
-   Use controlled test accounts and tenant data.
-   Record the application image/version used for each benchmark.
-   Avoid running multiple uncontrolled load tests at the same time.
-   Keep benchmark duration and workload parameters documented.

A small Testing server cannot reliably predict the capacity of a much
larger Production environment. Record infrastructure differences when
interpreting results.

------------------------------------------------------------------------

# 10. k6 Performance Test Types

k6 is the proposed open-source load-testing tool.

It can model virtual users and generate repeatable traffic against
application endpoints.

  -----------------------------------------------------------------------
  Test type               Purpose                 Example workload
  ----------------------- ----------------------- -----------------------
  Load test               Measure behavior under  Gradually reach a
                          expected usage          planned concurrent-user
                                                  level

  Stress test             Find the point where    Increase load beyond
                          performance degrades    expected demand

  Spike test              Observe sudden traffic  Increase traffic
                          changes                 sharply over a short
                                                  period

  Soak test               Detect long-running     Maintain a steady
                          degradation             workload for an
                                                  extended period
  -----------------------------------------------------------------------

The numbers used in the examples below are planning examples, not known
MySchool Care capacity.

## 10.1 Load test

Question: Can the application handle the expected normal workload?

Observe response times, throughput, failures, and resource usage.

## 10.2 Stress test

Question: At what load does the application stop meeting its performance
expectations?

Increase workload gradually and identify the bottleneck or failure
point.

## 10.3 Spike test

Question: What happens when many users arrive suddenly?

Observe request failures, queueing, connection-pool pressure, and
recovery.

## 10.4 Soak test

Question: Does performance degrade after sustained operation?

Observe memory, garbage collection, connection usage, database behavior,
and error rates over time.

------------------------------------------------------------------------

# 11. Business-Oriented Performance Scenarios

Do not begin with random API traffic. Model realistic school operations.

  -----------------------------------------------------------------------
  Scenario                Workload to model       What to observe
  ----------------------- ----------------------- -----------------------
  Login                   Concurrent sign-ins     Authentication latency
                                                  and throughput

  Dashboard               Many users loading      Query latency and
                          dashboards              database load

  Student listing         Concurrent paginated    Query performance and
                          requests                tenant filtering

  Student creation        Concurrent record       Write throughput and
                          creation                transaction behavior

  Attendance              Bulk attendance         Batch processing and
                          submission              database writes

  Permission checks       Protected API requests  Authorization overhead
                                                  and cache behavior

  Fee records             Filtering and           Query plans and
                          aggregation             database resource usage

  Concurrent tenants      Several schools         Tenant isolation and
                          operating together      workload interference
  -----------------------------------------------------------------------

### Multi-tenant performance is essential

We need to measure not only how many users the platform supports, but
also how it behaves when several schools use the system at the same
time.

Example scenario:

-   School A performs bulk attendance operations.
-   School B loads student lists and dashboards.
-   School C performs fee-record searches.

Observe whether one tenant's workload causes unacceptable latency or
resource pressure for others.

Do not assume that a shared database automatically provides fair
resource usage between tenants.

------------------------------------------------------------------------

# 12. Performance Metrics and Acceptance Criteria

A benchmark report should record the workload and the system response.

## 12.1 Core performance measurements

  Metric                  Meaning
  ----------------------- -------------------------------------------
  Virtual users           Simulated concurrent users
  Requests per second     Request throughput
  Average latency         Mean response time
  p90 latency             90% of requests complete within this time
  p95 latency             95% of requests complete within this time
  p99 latency             99% of requests complete within this time
  Failure rate            Proportion of failed requests
  CPU usage               Processor consumption
  Memory usage            Application and host memory
  Database connections    Connection-pool and database usage
  Slow queries            Queries taking unusually long
  Throughput under load   Work completed as load increases

## 12.2 Define thresholds from requirements

Do not choose arbitrary performance targets and call them capacity.

For each important endpoint or user journey, define:

-   Expected workload.
-   Maximum acceptable p95 latency.
-   Maximum acceptable p99 latency where relevant.
-   Maximum acceptable failure rate.
-   Required throughput.
-   Maximum resource utilization.
-   Test duration.

Example acceptance criteria (illustrative only):

``` text
Scenario: Student listing

Virtual users:       Defined workload
Failure rate:        < 1%
p95 latency:         Below agreed endpoint target
Throughput:          Meets expected demand
CPU and memory:      Within agreed resource budget
Database pool:       No sustained exhaustion
```

The actual values must be established after the first baseline runs and
business requirements are understood.

## 12.3 Benchmark report template

Every benchmark should record:

  Field                 Value to record
  --------------------- ---------------------------------------
  Benchmark ID          Unique run identifier
  Application version   Commit SHA and image digest
  Environment           Testing
  Infrastructure        CPU, RAM, database size/configuration
  Scenario              Login, listing, attendance, etc.
  Virtual users         Configured workload
  Duration              Test duration
  Requests per second   Observed throughput
  p95 / p99             Observed latency
  Failure rate          Observed failures
  Bottleneck            Identified issue, if any
  Result                Pass, fail, or investigation required

Preserve results so a future release can be compared with the previous
baseline.

------------------------------------------------------------------------

# 13. Prometheus and Grafana Observability

Prometheus and Grafana are proposed as the initial open-source metrics
and dashboard stack.

## 13.1 Responsibilities

**Prometheus**

-   Scrapes metrics from configured targets.
-   Stores time-series metrics.
-   Supports queries and alert rules.
-   Helps correlate system behavior over time.

**Grafana**

-   Connects to Prometheus as a data source.
-   Displays dashboards.
-   Supports alert visualization and notification configuration.
-   Helps investigate changes in system behavior.

## 13.2 Spring Boot metrics

Use Spring Boot Actuator with Micrometer and the Prometheus registry.

The application can expose a Prometheus-format metrics endpoint,
commonly:

``` text
/actuator/prometheus
```

The dependency and endpoint exposure must be configured deliberately.

### Security requirement

Do not expose management endpoints publicly without access restrictions.
Restrict metrics endpoints to the monitoring network or an authenticated
management path.

Avoid exposing sensitive environment details, credentials, or user data
through metrics.

## 13.3 Monitoring architecture

``` mermaid
flowchart TB
    subgraph SOURCES["Metric Sources"]
        APP[Spring Boot + Micrometer]
        DB[PostgreSQL Exporter]
        HOST[Node Exporter]
        CONT[Container Metrics]
    end

    APP --> PROM[Prometheus]
    DB --> PROM
    HOST --> PROM
    CONT --> PROM

    PROM --> GRAF[Grafana]
    GRAF --> DASH[Dashboards]
    GRAF --> ALERT[Alert Rules and Notifications]
```

Keep monitoring sufficiently independent from the application runtime.
If the application becomes unavailable, monitoring should remain
available where the infrastructure allows.

------------------------------------------------------------------------

# 14. Application, Database, and Infrastructure Metrics

Organize metrics into meaningful groups.

## 14.1 Backend and JVM

Monitor:

-   HTTP request count.
-   Request latency.
-   HTTP status/error rates.
-   JVM heap usage.
-   Garbage collection activity.
-   Thread count.
-   CPU usage.
-   Application restarts.
-   Connection-pool usage.
-   Application availability.

## 14.2 PostgreSQL

Monitor:

-   Active and total connections.
-   Connection utilization.
-   Transaction rate.
-   Query latency.
-   Slow queries.
-   Locks and blocked queries.
-   Database size.
-   Cache hit ratio.
-   Deadlocks.
-   Replication metrics if replication is introduced.

## 14.3 Infrastructure

Monitor:

-   Host CPU.
-   Host memory.
-   Disk capacity and utilization.
-   Disk I/O.
-   Network traffic and errors.
-   Container CPU and memory.
-   Container restarts.
-   Container health.

## 14.4 Product and business metrics

Business metrics can help us understand usage, but they should be
selected carefully.

Potential examples:

-   Successful and failed login counts.
-   Active tenant count.
-   Student admission operations.
-   Attendance submission operations.
-   Fee transaction operations.
-   Workflow failures.

Do not turn every business event into a high-cardinality Prometheus
metric.

Avoid labels containing student IDs, user IDs, email addresses,
tenant-specific unique identifiers, or other unbounded values. Such
labels can cause excessive time-series growth and may expose sensitive
information.

Use application logs or a suitable analytics/audit store for detailed
per-entity events.

------------------------------------------------------------------------

# 15. Dashboards and Alerting

Prepare dashboards around operational questions, not just around
available metrics.

## 15.1 Application Health dashboard

Should answer:

-   Is the application available?
-   How many requests are arriving?
-   Are errors increasing?
-   Which endpoints are slow?
-   Is latency changing over time?

## 15.2 JVM and Backend dashboard

Should answer:

-   Is heap usage increasing continuously?
-   Is garbage collection consuming too much time?
-   Are threads or connection pools exhausted?
-   Is the application approaching resource limits?

## 15.3 PostgreSQL dashboard

Should answer:

-   Are database connections approaching limits?
-   Are queries slowing down?
-   Are locks or deadlocks increasing?
-   Is database storage growing unexpectedly?

## 15.4 Infrastructure dashboard

Should answer:

-   Is CPU saturated?
-   Is memory under pressure?
-   Is disk space running low?
-   Are containers restarting?
-   Is network behavior abnormal?

## 15.5 Initial alert categories

  Alert category   Example condition
  ---------------- ----------------------------------------------
  Availability     Application target is unavailable
  Error rate       5xx rate remains above agreed threshold
  Latency          p95 latency remains above agreed threshold
  JVM              Heap or GC pressure remains high
  Database         Connection usage approaches configured limit
  Storage          Disk capacity approaches critical level
  Container        Repeated restarts or unhealthy state

Set alert thresholds after understanding normal behavior. Avoid creating
alerts for every temporary spike; alerts should represent actionable
conditions.

Define who receives alerts and what action they should take.

------------------------------------------------------------------------

# 16. Logs and Distributed Tracing

Prometheus is for metrics. It does not automatically provide searchable
application logs or distributed traces.

For the initial modular monolith, structured application logs may be
sufficient.

Potential future additions:

  -----------------------------------------------------------------------
  Tool                                Responsibility
  ----------------------------------- -----------------------------------
  Grafana Loki                        Centralized log storage and
                                      querying

  Grafana Tempo                       Distributed tracing

  OpenTelemetry                       Standardized instrumentation and
                                      trace/metric context
  -----------------------------------------------------------------------

These are optional future components, not mandatory day-one
requirements.

### Logging requirements

-   Structured logs where practical.
-   Consistent timestamp and severity.
-   Request or correlation ID.
-   Useful error context.
-   No passwords, access tokens, or sensitive personal data.
-   Defined log retention.
-   Restricted access to logs.

For multi-tenant systems, tenant context can help investigate issues,
but avoid using raw tenant identifiers as unbounded metric labels. Apply
appropriate access controls to tenant-related log data.

------------------------------------------------------------------------

# 17. CI/CD Integration

Testing should be integrated into the deployment lifecycle defined in
the separate deployment document.

## 17.1 Pull-request checks

A typical PR workflow should run fast checks:

``` mermaid
flowchart TD
    A[Pull Request]
    B[Build]
    C[Unit tests]
    D[Selected integration tests]
    E[Code and dependency checks]
    F[PR status]

    A --> B --> C --> D --> E --> F
```

Only merge when required checks and review policies are satisfied.

## 17.2 Testing environment release checks

After deployment to Testing, run the relevant suites:

``` mermaid
flowchart TD
    A[Deploy release candidate]
    B[API regression]
    C[Security and tenant-isolation regression]
    D[End-to-end critical journeys]
    E[Performance benchmark when scheduled]
    F[Review results]
    G[Release readiness decision]

    A --> B --> C --> D --> E --> F --> G
```

Long-running performance tests do not need to run on every pull request.
Run them on a controlled schedule or for important release candidates.

## 17.3 Production checks

Production should use safe, low-impact health verification. Do not run
stress tests or destructive test suites against live customer data.

------------------------------------------------------------------------

# 18. Test Scripts and Repository Structure

Keep test assets organized and version-controlled.

Proposed structure:

``` text
myschool-care/
│
├── backend/
│   └── src/
│       └── test/
│           ├── unit/
│           └── integration/
│
├── frontend/
│   └── src/
│       └── tests/
│
├── tests/
│   ├── api/
│   ├── security/
│   ├── e2e/
│   ├── test-data/
│   └── performance/
│       ├── login.js
│       ├── student-management.js
│       ├── attendance.js
│       ├── multi-tenant.js
│       └── scenarios/
│
├── monitoring/
│   ├── prometheus/
│   │   ├── prometheus.yml
│   │   └── rules/
│   ├── grafana/
│   │   ├── dashboards/
│   │   └── provisioning/
│   └── exporters/
│
└── docs/
    └── Testing_doc/
        └── README_Testing_Observability.md
```

This is a proposed logical structure. Adapt it to the existing
repository rather than moving current test files unnecessarily.

### Script responsibilities

  Asset                      Responsibility
  -------------------------- ----------------------------------------------
  Unit test classes          Validate isolated business logic
  Integration tests          Validate component and database interactions
  API test suite             Validate endpoint behavior and authorization
  E2E scripts                Validate critical user journeys
  k6 scripts                 Generate repeatable performance workloads
  Prometheus configuration   Define metric scrape targets
  Alert rules                Define actionable conditions
  Grafana dashboards         Visualize system health and trends
  Test-data scripts          Create predictable test tenants and records

Do not commit real credentials or sensitive test data into the
repository.

------------------------------------------------------------------------

# 19. Failure Scenarios and What They Reveal

  -----------------------------------------------------------------------
  Scenario                            What we want to discover
  ----------------------------------- -----------------------------------
  School A requests School B record   Tenant isolation failure

  User's permission is revoked        Authorization/cache consistency
                                      issue

  Tenant context leaks across         Request lifecycle or thread-context
  requests                            bug

  Database connection pool is         Connection management bottleneck
  exhausted                           

  Student list becomes slow with more Query, indexing, or pagination
  records                             bottleneck

  Attendance bulk submission causes   Write throughput or transaction
  latency                             bottleneck

  Several tenants use the system      Cross-tenant workload interference
  together                            

  Sudden login traffic increase       Authentication or database capacity
                                      limit

  Application memory grows during a   Potential memory leak or resource
  soak test                           retention

  Database becomes unavailable        Failure handling and recovery
                                      behavior

  Metrics endpoint becomes            Monitoring coverage gap
  unavailable                         

  Alerts fire repeatedly without      Poor alert thresholds or noisy
  action                              monitoring
  -----------------------------------------------------------------------

Each discovered issue should result in a tracked defect or engineering
improvement, with the test or benchmark preserved where practical so the
issue does not silently return.

------------------------------------------------------------------------

# 20. Implementation Roadmap

Implement testing and observability in manageable stages.

## Phase 1 --- Testing foundation

-   [ ] Confirm backend and frontend test frameworks.
-   [ ] Define test naming and organization conventions.
-   [ ] Establish unit-test execution.
-   [ ] Establish integration-test execution.
-   [ ] Prepare isolated test database setup.
-   [ ] Define repeatable test-data strategy.

**Deliverable:** Developers can run reliable automated tests locally and
in CI.

## Phase 2 --- Critical security regression

-   [ ] Add authentication tests.
-   [ ] Add tenant-context tests.
-   [ ] Add tenant-isolation tests.
-   [ ] Add RBAC and entitlement tests.
-   [ ] Add record-scope tests.
-   [ ] Add permission-revocation tests.
-   [ ] Add cross-tenant bulk/export tests.

**Deliverable:** Critical multi-tenant security rules have repeatable
regression coverage.

## Phase 3 --- API and end-to-end coverage

-   [ ] Identify critical APIs.
-   [ ] Add API regression coverage.
-   [ ] Add principal onboarding journey.
-   [ ] Add employee and role-assignment journey.
-   [ ] Add implemented student-management journeys.
-   [ ] Add implemented attendance and academic journeys as they become
    available.

**Deliverable:** Important user journeys are verified automatically.

## Phase 4 --- Performance baseline

-   [ ] Select and configure k6.
-   [ ] Define Testing environment workload profile.
-   [ ] Prepare controlled test tenants and data.
-   [ ] Create login workload.
-   [ ] Create student-list workload.
-   [ ] Create student-write workload.
-   [ ] Create attendance workload.
-   [ ] Create concurrent-tenant workload.
-   [ ] Record baseline latency and throughput.
-   [ ] Define acceptance thresholds.

**Deliverable:** Initial application performance baseline is documented.

## Phase 5 --- Metrics and dashboards

-   [ ] Add Spring Boot Actuator and Micrometer.
-   [ ] Configure Prometheus metrics exposure.
-   [ ] Configure Prometheus scraping.
-   [ ] Configure PostgreSQL metrics exporter.
-   [ ] Configure host metrics exporter.
-   [ ] Configure container metrics collection.
-   [ ] Connect Grafana to Prometheus.
-   [ ] Create application dashboard.
-   [ ] Create JVM dashboard.
-   [ ] Create PostgreSQL dashboard.
-   [ ] Create infrastructure dashboard.

**Deliverable:** Application and infrastructure health are visible.

## Phase 6 --- Alerting and operational visibility

-   [ ] Define availability alerts.
-   [ ] Define error-rate alerts.
-   [ ] Define latency alerts.
-   [ ] Define database alerts.
-   [ ] Define resource alerts.
-   [ ] Configure notification recipients.
-   [ ] Document alert response ownership.
-   [ ] Review alert noise and thresholds.

**Deliverable:** Important operational problems can be detected and
routed.

## Phase 7 --- Continuous improvement

-   [ ] Compare benchmarks across releases.
-   [ ] Investigate regressions.
-   [ ] Expand coverage as modules are integrated.
-   [ ] Review test stability.
-   [ ] Review metric cardinality and retention.
-   [ ] Review dashboard and alert usefulness.
-   [ ] Update performance targets as usage requirements evolve.

**Deliverable:** Testing and observability evolve with the product.

------------------------------------------------------------------------

# 21. Decisions Pending

  Decision                                    Current status
  ------------------------------------------- ----------------------------
  Backend unit/integration test conventions   To finalize
  Frontend test runner and component setup    To finalize
  API testing approach                        To finalize
  E2E testing tool                            To finalize
  Testcontainers usage                        Proposed
  k6 execution method                         To finalize
  Prometheus hosting and retention            To finalize
  Grafana deployment approach                 To finalize
  PostgreSQL exporter                         To select
  Host/container metrics collection           To select
  Log aggregation                             Optional future decision
  Distributed tracing                         Optional future decision
  Initial workload targets                    To define
  Performance acceptance thresholds           To establish from baseline
  Alert recipients and response ownership     To define

Do not install every tool before the requirements are clear. Start with
the smallest useful set and expand when it solves a real operational
need.

------------------------------------------------------------------------

# 22. Definition of Testing and Observability Foundation Complete

The foundation can be considered established when:

-   [ ] Unit and integration tests run reliably.
-   [ ] Critical API behavior has automated coverage.
-   [ ] Multi-tenant isolation and authorization have regression tests.
-   [ ] Important end-to-end user journeys are covered.
-   [ ] Test data can be created repeatably.
-   [ ] k6 can run documented workload scenarios in Testing.
-   [ ] Initial performance baselines are recorded.
-   [ ] Prometheus collects application and infrastructure metrics.
-   [ ] Grafana dashboards show application, JVM, database, and
    infrastructure health.
-   [ ] Important alerts are configured and have clear owners.
-   [ ] Benchmark results can be compared across releases.
-   [ ] Test and monitoring configuration is version-controlled.
-   [ ] Production is monitored using safe, low-impact checks.

> **Final objective:** When new MySchool Care features are integrated,
> the team should be able to verify correctness, protect tenant
> boundaries, measure performance, and understand the health of the
> running system instead of relying on manual checks and assumptions.

------------------------------------------------------------------------

## Document Boundary

This document covers **testing, quality engineering, performance
benchmarking, metrics, dashboards, and observability**.

Deployment infrastructure, hosting-provider selection, Docker
environment setup, CI/CD deployment workflows, domain configuration, and
release infrastructure are covered in the separate **Deployment
Architecture & CI/CD Setup** document.
