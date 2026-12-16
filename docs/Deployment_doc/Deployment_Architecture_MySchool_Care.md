# MySchool Care

## Deployment Architecture & CI/CD Setup

![Status](https://img.shields.io/badge/status-architecture%20planning-blue)
![Scope](https://img.shields.io/badge/scope-deployment%20only-informational)
![Repository](https://img.shields.io/badge/repository-private-lightgrey)

> **Document purpose:** Define the deployment foundation for MySchool
> Care before additional application features are integrated.
>
> **Document boundary:** This README covers deployment architecture,
> infrastructure, environment configuration, Docker, CI/CD, release
> management, deployment security, and recovery. **Testing strategy,
> test automation, performance benchmarks, k6, Prometheus, and Grafana
> are intentionally excluded** and will be documented separately.

  Document detail        Value
  ---------------------- -------------------------------------------------------
  Project                MySchool Care --- Multi-Tenant School Management SaaS
  Document type          Technical Architecture & Engineering Setup
  Status                 Architecture Planning
  Hosting provider       To be decided
  Repository             Private GitHub repository
  Primary environments   Development, Testing, Production

------------------------------------------------------------------------

## Table of Contents

1.  [Purpose and objectives](#1-purpose-and-objectives)
2.  [Current project context](#2-current-project-context)
3.  [Deployment environment
    architecture](#3-deployment-environment-architecture)
4.  [Source control and branch
    strategy](#4-source-control-and-branch-strategy)
5.  [Proposed deployment technology
    stack](#5-proposed-deployment-technology-stack)
6.  [Docker and application
    packaging](#6-docker-and-application-packaging)
7.  [Container registry](#7-container-registry)
8.  [CI/CD architecture](#8-cicd-architecture)
9.  [Configuration management](#9-configuration-management)
10. [GitHub environments and deployment
    protection](#10-github-environments-and-deployment-protection)
11. [Server and infrastructure
    requirements](#11-server-and-infrastructure-requirements)
12. [Networking, domains, and reverse
    proxy](#12-networking-domains-and-reverse-proxy)
13. [PostgreSQL deployment and
    migrations](#13-postgresql-deployment-and-migrations)
14. [Release management](#14-release-management)
15. [Rollback and disaster recovery](#15-rollback-and-disaster-recovery)
16. [Deployment security](#16-deployment-security)
17. [Proposed repository structure](#17-proposed-repository-structure)
18. [Implementation roadmap](#18-implementation-roadmap)
19. [Deployment scenarios and design
    responses](#19-deployment-scenarios-and-design-responses)
20. [Architecture principles](#20-architecture-principles)
21. [Decisions pending](#21-decisions-pending)
22. [Definition of deployment foundation
    complete](#22-definition-of-deployment-foundation-complete)

------------------------------------------------------------------------

# 1. Purpose and Objectives

Before integrating additional applications and features, MySchool Care
needs a reliable deployment foundation.

Deployment should not become a one-time activity performed near the end
of development. It should be an established engineering process from the
beginning.

### Our objectives

-   Maintain three independent environments: **Dev, Testing, and
    Production**.
-   Package the frontend and backend consistently.
-   Automate build and deployment workflows.
-   Keep configuration and credentials separate per environment.
-   Promote the same application artifact through environments.
-   Control who can deploy to each environment.
-   Manage database schema changes deliberately.
-   Track every release and know exactly what is running.
-   Prepare application rollback and database recovery procedures.
-   Keep the initial infrastructure cost-conscious and evolvable.

### Expected deployment lifecycle

``` mermaid
flowchart LR
    A[Code] --> B[Review and merge]
    B --> C[Build image]
    C --> D[Publish artifact]
    D --> E[Deploy Dev]
    E --> F[Promote to Testing]
    F --> G[Approve release]
    G --> H[Deploy Production]
```

------------------------------------------------------------------------

# 2. Current Project Context

  Component               Current / planned technology
  ----------------------- ------------------------------
  Backend                 Java + Spring Boot
  Frontend                React
  Database                PostgreSQL
  Architecture            Modular monolith
  Authentication          JWT-based authentication
  Authorization           Tenant-aware RBAC
  Source control          GitHub
  Repository visibility   Private
  Application packaging   Docker --- planned
  CI/CD                   GitHub Actions --- planned

MySchool Care uses a shared PostgreSQL database model with tenant-level
data isolation. The deployment design must preserve environment
isolation: Dev, Testing, and Production must not share application
databases or credentials.

------------------------------------------------------------------------

# 3. Deployment Environment Architecture

## 3.1 Why three environments?

  -----------------------------------------------------------------------
  Environment             Main responsibility     Deployment approach
  ----------------------- ----------------------- -----------------------
  **Development**         Integrate ongoing       Frequent, automated
                          development work        deployment

  **Testing**             Host a controlled       Controlled promotion
                          release candidate       

  **Production**          Run the live customer   Explicit release
                          application             authorization
  -----------------------------------------------------------------------

These are three separate running environments, not simply three Git
branches.

## 3.2 Environment isolation requirements

Each environment should have its own:

-   Frontend deployment.
-   Backend deployment.
-   PostgreSQL database or database instance.
-   Credentials and secrets.
-   Application configuration.
-   Domain or URL.
-   Database migration execution context.
-   Resource allocation and access controls.

  ----------------------------------------------------------------------------
  Configuration     Dev                    Testing           Production
  ----------------- ---------------------- ----------------- -----------------
  Frontend          Independent            Independent       Independent

  Backend           Independent            Independent       Independent

  Database          Dev database           Testing database  Production
                                                             database

  Credentials       Dev-only               Testing-only      Production-only

  Domain            Dev URL                Testing URL       Live URL

  Deployment access Developer-controlled   Restricted        Strongly
                                                             restricted

  Backups           Recoverable as needed  As required       Mandatory
  ----------------------------------------------------------------------------

> **Non-negotiable:** Production must never share its database or
> credentials with Dev or Testing.

## 3.3 Environment architecture

``` mermaid
flowchart TB
    subgraph DEV["Development Environment"]
        DFE[React Frontend]
        DBE[Spring Boot Backend]
        DDB[(Dev PostgreSQL)]
        DFE --> DBE --> DDB
    end

    subgraph TEST["Testing Environment"]
        TFE[React Frontend]
        TBE[Spring Boot Backend]
        TDB[(Testing PostgreSQL)]
        TFE --> TBE --> TDB
    end

    subgraph PROD["Production Environment"]
        PFE[React Frontend]
        PBE[Spring Boot Backend]
        PDB[(Production PostgreSQL)]
        PFE --> PBE --> PDB
    end
```

The hosting topology may differ by provider, but the isolation
boundaries should remain.

------------------------------------------------------------------------

# 4. Source Control and Branch Strategy

Protected branches and pull-request approvals are already part of the
repository workflow. Deployment should align with that governance.

## 4.1 Branch responsibilities

  -----------------------------------------------------------------------
  Branch                              Responsibility
  ----------------------------------- -----------------------------------
  Feature branches                    Individual feature development

  `dev_main`                          Latest integrated development code

  `testing`                           Release-candidate preparation

  `main`                              Production-approved code

  Backup branch                       Recovery/reference branch; not a
                                      deployment environment
  -----------------------------------------------------------------------

## 4.2 Branch promotion flow

``` mermaid
flowchart TD
    A[Developer creates feature branch]
    B[Push changes]
    C[PR to dev_main]
    D[Review and approval]
    E[Merge to dev_main]
    F[Deploy to Dev]
    G[Promotion PR to testing]
    H[Review and approval]
    I[Merge to testing]
    J[Deploy to Testing]
    K[Production release PR]
    L[Final approval]
    M[Merge to main]
    N[Deploy to Production]

    A --> B --> C --> D --> E --> F
    F --> G --> H --> I --> J
    J --> K --> L --> M --> N
```

## 4.3 Governance rules

-   Do not push directly to protected branches.
-   Integrate changes through pull requests.
-   Apply the existing approval rules to protected-branch promotion.
-   Treat Production deployment approval as a separate control from code
    review.
-   Keep repository ownership and final release authority restricted.
-   Do not expose Production deployment credentials to ordinary feature
    workflows.

------------------------------------------------------------------------

# 5. Proposed Deployment Technology Stack

The initial stack should be simple, supportable, and cost-conscious.

  -----------------------------------------------------------------------
  Component               Proposed option         Responsibility
  ----------------------- ----------------------- -----------------------
  Source control          GitHub                  Version control

  CI/CD                   GitHub Actions          Build and deployment
                                                  automation

  Packaging               Docker                  Consistent application
                                                  packaging

  Image registry          GHCR or another         Store versioned images
                          registry                

  Backend runtime         Spring Boot container   Backend execution

  Frontend runtime        React production build  Frontend delivery
                          served by web           
                          server/container        

  Database                PostgreSQL              Persistent application
                                                  data

  Reverse proxy           Nginx or equivalent     Routing and TLS
                                                  termination

  TLS                     Let's Encrypt or        Encrypted public
                          managed TLS             traffic

  Configuration           Environment variables   Runtime settings
                          and templates           

  Migration tool          Flyway or Liquibase     Controlled schema
                                                  changes

  Hosting                 VPS or cloud provider   Runtime infrastructure
  -----------------------------------------------------------------------

These are proposals, not finalized vendor decisions. Hosting, pricing,
managed services, and operational effort must be compared before
selection.

------------------------------------------------------------------------

# 6. Docker and Application Packaging

## 6.1 Why Docker?

Docker packages the application and its runtime dependencies into a
consistent image. This reduces differences between local development and
deployed environments.

We should maintain separate build definitions for the frontend and
backend.

### Backend container responsibilities

-   Run the Spring Boot application.
-   Load environment-specific configuration at runtime.
-   Connect to the correct PostgreSQL database.
-   Expose the application port internally.
-   Provide suitable health endpoints.
-   Run as a non-root user where practical.

### Frontend container responsibilities

-   Build React production assets.
-   Serve static files.
-   Route API requests to the intended backend endpoint.
-   Avoid embedding private credentials in browser assets.

### Database runtime

If PostgreSQL is self-hosted, it needs persistent storage, backup,
recovery, access restrictions, and resource planning. A managed
PostgreSQL service is an alternative to compare.

Application containers should be replaceable without losing business
data.

## 6.2 Build once, promote the same artifact

This is a key architecture decision.

``` mermaid
flowchart TD
    A[Source commit abc123]
    B[Build frontend and backend]
    C[Create Docker images]
    D[Publish immutable images]
    E[Deploy exact image to Dev]
    F[Promote same image to Testing]
    G[Approve release]
    H[Promote same image to Production]

    A --> B --> C --> D --> E --> F --> G --> H
```

Example image identities:

``` text
myschool-backend:abc123
myschool-frontend:abc123
```

The same image should move through all environments. Only runtime
configuration changes.

**Benefits**

-   No environment-specific rebuild differences.
-   Clear release traceability.
-   Easier rollback.
-   Reproducible deployments.
-   Less ambiguity about which code is running.

For controlled deployments, use immutable image digests rather than
relying on mutable tags such as `latest`.

------------------------------------------------------------------------

# 7. Container Registry

A container registry stores images created by the CI/CD pipeline.

### Candidate options

-   GitHub Container Registry (GHCR).
-   Docker Hub.
-   A cloud-provider container registry.

GHCR is a reasonable candidate for a GitHub-based workflow.

### Requirements

-   Private image storage.
-   Authentication for publishing.
-   Authentication for deployment servers to pull images.
-   Versioned image tags.
-   Image retention and cleanup policy.
-   Production deployment by immutable digest.

Do not rebuild application images directly on Production servers. The
pipeline should build and publish; the deployment environment should
pull the approved artifact.

------------------------------------------------------------------------

# 8. CI/CD Architecture

CI/CD connects the repository, build process, image registry, and
deployment infrastructure.

We should separate Continuous Integration from Continuous Deployment.

## 8.1 Continuous Integration (CI)

CI runs when developers create or update pull requests.

Its deployment-related responsibility is to produce a valid, buildable
application artifact.

``` mermaid
flowchart TD
    A[Pull Request] --> B[Checkout source]
    B --> C[Set up Java and Node]
    C --> D[Build backend]
    C --> E[Build frontend]
    D --> F[Build validation result]
    E --> F
    F --> G[Publish PR check status]
    G --> H[PR review and merge decision]
```

The detailed automated test and code-quality stages belong in the
separate Testing and Quality Engineering document.

## 8.2 Continuous Deployment (CD)

CD moves approved application versions into the correct environment.

``` mermaid
flowchart TD
    A[Approved merge to dev_main]
    B[Build and publish versioned images]
    C[Deploy to Dev]
    D[Select release candidate]
    E[Deploy to Testing]
    F[Production release authorization]
    G[Deploy to Production]
    H[Record release identity]

    A --> B --> C --> D --> E --> F --> G --> H
```

The deployment pipeline must know the exact image version approved for
each deployment. It should not silently select an arbitrary image.

## 8.3 GitHub Actions workflow organization

Proposed workflow files:

``` text
.github/
└── workflows/
    ├── pull-request.yml
    ├── build-and-publish.yml
    ├── deploy-dev.yml
    ├── deploy-testing.yml
    └── deploy-production.yml
```

  Workflow                  Responsibility
  ------------------------- ---------------------------------------
  `pull-request.yml`        PR-triggered CI
  `build-and-publish.yml`   Build and publish versioned images
  `deploy-dev.yml`          Deploy approved image to Dev
  `deploy-testing.yml`      Deploy selected release to Testing
  `deploy-production.yml`   Deploy approved release to Production

These are logical responsibilities. Files may be combined or separated
during implementation.

------------------------------------------------------------------------

# 9. Configuration Management

Application code should remain separate from environment configuration.
Moving an application between environments should not require
source-code changes.

## 9.1 Backend configuration categories

-   Active Spring profile.
-   Database URL.
-   Database username and password.
-   JWT signing secret or key reference.
-   Refresh-token settings.
-   CORS allowed origins.
-   Frontend base URL.
-   File-storage configuration.
-   External-service configuration.
-   Application port.
-   Logging configuration.
-   Connection-pool configuration.

## 9.2 Frontend configuration categories

-   Backend API base URL.
-   Public application URL.
-   Environment-specific non-secret public settings.

> Frontend build-time variables can become visible in browser assets.
> Never put database passwords, JWT signing secrets, or private API
> credentials in frontend configuration.

## 9.3 Example environment configuration

``` text
Development:
  SPRING_PROFILES_ACTIVE=dev
  DATABASE_URL=<dev-database>
  FRONTEND_URL=<dev-domain>

Testing:
  SPRING_PROFILES_ACTIVE=testing
  DATABASE_URL=<testing-database>
  FRONTEND_URL=<testing-domain>

Production:
  SPRING_PROFILES_ACTIVE=production
  DATABASE_URL=<production-database>
  FRONTEND_URL=<production-domain>
```

These are illustrative names and placeholders, not actual credentials.

## 9.4 Configuration ownership

  Configuration            Storage / ownership
  ------------------------ -------------------------------------
  Non-sensitive defaults   Version-controlled templates
  Dev credentials          Dev environment secrets
  Testing credentials      Testing environment secrets
  Production credentials   Production environment secrets
  Deployment credentials   Deployment system / secure identity
  Database credentials     Environment-specific secret store

Never commit actual credentials to Git.

------------------------------------------------------------------------

# 10. GitHub Environments and Deployment Protection

Create three GitHub environments:

-   `development`
-   `testing`
-   `production`

  -----------------------------------------------------------------------
  Environment                         Configuration and controls
  ----------------------------------- -----------------------------------
  Development                         Dev credentials and application
                                      settings

  Testing                             Testing credentials and controlled
                                      promotion

  Production                          Production credentials and
                                      restricted deployment authorization
  -----------------------------------------------------------------------

### GitHub plan consideration

GitHub environment capabilities, particularly required reviewers and
protection rules for private repositories, depend on the GitHub plan.

The repository is private and currently uses GitHub Free. Verify
available protections before depending on them.

If a required environment protection is unavailable, do not assume a
YAML approval step provides equivalent protection. Select a supported
plan or a properly secured alternative release-authorization process.

------------------------------------------------------------------------

# 11. Server and Infrastructure Requirements

Final server design depends on the selected hosting provider. The
following requirements apply regardless of provider.

## 11.1 Compute

Resources must support:

-   Spring Boot backend.
-   React frontend serving.
-   PostgreSQL, if self-hosted.
-   Reverse proxy.
-   Operating system and container runtime.
-   Deployment operations.

Do not choose server capacity using an arbitrary user count alone.
Consider actual memory usage, database size, connection count, CPU
demand, and expected workload.

## 11.2 Storage

Provide:

-   Persistent PostgreSQL storage.
-   Space for application and container logs.
-   Backup storage.
-   File/object storage for future uploads.
-   Defined retention and cleanup policies.

Application containers should be replaceable without losing business
data.

## 11.3 Networking

Required components:

-   Public domain and DNS.
-   HTTPS termination.
-   Reverse proxy.
-   Internal backend communication.
-   Private database access.
-   Firewall rules.
-   Restricted administrative access.

The database should not be publicly accessible.

------------------------------------------------------------------------

# 12. Networking, Domains, and Reverse Proxy

A reverse proxy provides a controlled entry point for application
traffic. Nginx is a reasonable initial candidate.

### Responsibilities

-   Route frontend requests.
-   Route backend API requests.
-   Handle HTTPS termination.
-   Forward requests to internal services.
-   Apply appropriate request-size and timeout limits.
-   Avoid exposing internal service ports directly.

### Example request path

``` mermaid
flowchart TD
    A[User browser]
    B[DNS]
    C[HTTPS reverse proxy]
    D[React frontend]
    E[Spring Boot backend]
    F[(Private PostgreSQL)]

    A --> B --> C
    C --> D
    C --> E
    E --> F
```

Each environment should have its own domain or subdomain. TLS
certificates should renew automatically or through a managed certificate
service.

The exact frontend hosting and routing arrangement can change based on
the selected provider.

------------------------------------------------------------------------

# 13. PostgreSQL Deployment and Migrations

PostgreSQL stores MySchool Care's persistent business data and requires
separate deployment rules.

## 13.1 Database isolation

  Environment   Database
  ------------- ---------------------------------
  Development   Independent Dev database
  Testing       Independent Testing database
  Production    Independent Production database

Production credentials must never be reused in Dev or Testing.

## 13.2 Migration management

Use Flyway or Liquibase for controlled schema changes.

A migration should be:

-   Version-controlled.
-   Reviewed with its associated application change.
-   Applied in the correct environment.
-   Traceable to a release.
-   Designed to avoid accidental data loss.

Do not depend on automatic Hibernate schema updates in Production.
Prefer deliberate migrations.

## 13.3 Migration deployment sequence

``` mermaid
flowchart TD
    A[New application release]
    B[Identify pending migrations]
    C[Review migration]
    D[Prepare recovery plan]
    E[Apply migration]
    F[Deploy compatible application]
    G[Record migration version]

    A --> B --> C --> D --> E --> F --> G
```

For releases requiring compatibility across application versions, use an
**expand-and-contract** approach:

1.  Add backward-compatible schema changes.
2.  Deploy code that supports the transition.
3.  Migrate or backfill data where required.
4.  Remove old schema elements only after compatibility is confirmed.

Application rollback does not automatically reverse a database
migration.

------------------------------------------------------------------------

# 14. Release Management

Every release should have a traceable identity.

A release record should contain:

-   Release version.
-   Git commit SHA.
-   Backend image digest.
-   Frontend image digest.
-   Database migration version.
-   Target environment.
-   Deployment timestamp.
-   Deployment initiator or approval reference.

### Example release record

``` text
Release:       v1.0.0
Commit:        abc123
Backend image: sha256:<digest>
Frontend image: sha256:<digest>
Environment:   Production
```

The values above are illustrative.

## 14.1 Versioning

Use:

-   Commit SHA for exact source identification.
-   Semantic version for human-readable release identification.
-   Immutable image digest for deployment.

Avoid relying on `latest` for controlled releases.

## 14.2 Promotion rules

The release candidate should be identifiable and promoted through
environments.

The image deployed to Dev should be the same artifact selected for
Testing and Production, unless a new code change creates a new release
candidate.

A change after Testing approval must produce a new identifiable artifact
and follow the promotion process again.

------------------------------------------------------------------------

# 15. Rollback and Disaster Recovery

Recovery must be designed before the first Production release.

  -----------------------------------------------------------------------
  Scenario                            Required response
  ----------------------------------- -----------------------------------
  Application container fails         Restart or replace container

  New release has a critical defect   Restore previous compatible
                                      application image

  Server becomes unavailable          Recover or recreate infrastructure

  Database connection fails           Investigate database availability
                                      and connectivity

  Database data is corrupted          Restore from verified backup

  Configuration is incorrect          Restore known-good configuration

  Image pull fails                    Restore registry access or use
                                      retained image
  -----------------------------------------------------------------------

## 15.1 Application rollback

``` mermaid
flowchart TD
    A[New release deployed]
    B[Critical deployment issue identified]
    C[Stop further promotion]
    D[Select previous approved image]
    E[Check database schema compatibility]
    F[Restore previous application version]
    G[Record recovery event]

    A --> B --> C --> D --> E --> F --> G
```

Rollback should only use an application version compatible with the
current database schema.

## 15.2 Database recovery

Database recovery is separate from application rollback.

Required provisions:

-   Automated backups.
-   Retention policy.
-   Secure backup storage.
-   Recovery access controls.
-   Documented restoration procedure.
-   Periodic restoration verification.

Define these targets before Production launch:

  Term      Meaning
  --------- -----------------------------------------------
  **RPO**   Maximum acceptable data loss measured in time
  **RTO**   Maximum acceptable time to restore service

Actual RPO and RTO targets must be based on business requirements and
infrastructure budget.

------------------------------------------------------------------------

# 16. Deployment Security

Security must cover the repository, CI/CD pipeline, infrastructure, and
application runtime.

## Repository and pipeline

-   Protected branches.
-   Pull-request review.
-   Restricted workflow permissions.
-   Minimal GitHub token permissions.
-   Trusted and pinned third-party Actions.
-   Protected deployment environments.
-   No hardcoded secrets.
-   Restricted Production deployment access.

## Infrastructure

-   HTTPS for public traffic.
-   Database not publicly exposed.
-   Restricted administrative access.
-   Firewall configuration.
-   Non-root containers where practical.
-   Updated operating system and container images.
-   Restricted registry credentials.
-   Secure SSH access or provider-native deployment identity.

## Application configuration

-   Different JWT secrets across environments.
-   Different database credentials across environments.
-   Production-specific CORS restrictions.
-   Secure cookie and token configuration where applicable.
-   No Production data copied into Dev without approved sanitization.

------------------------------------------------------------------------

# 17. Proposed Repository Structure

Keep deployment assets organized and version-controlled alongside the
application.

``` text
myschool-care/
│
├── backend/
├── frontend/
│
├── deployment/
│   ├── docker/
│   │   ├── backend.Dockerfile
│   │   └── frontend.Dockerfile
│   │
│   ├── environments/
│   │   ├── dev/
│   │   ├── testing/
│   │   └── production/
│   │
│   ├── proxy/
│   │   └── nginx/
│   │
│   ├── database/
│   │   └── migrations/
│   │
│   ├── scripts/
│   └── documentation/
│
└── .github/
    └── workflows/
        ├── pull-request.yml
        ├── build-and-publish.yml
        ├── deploy-dev.yml
        ├── deploy-testing.yml
        └── deploy-production.yml
```

This is a proposed logical structure. Add actual files when their
responsibilities and configuration are finalized.

**Never put real credentials in this directory.**

------------------------------------------------------------------------

# 18. Implementation Roadmap

Implement the foundation in a controlled sequence. Close the
architecture decisions before writing all Docker and YAML configuration.

## Phase 1 --- Deployment decisions

-   [ ] Select hosting provider.
-   [ ] Compare VPS and managed cloud infrastructure.
-   [ ] Confirm hosting budget.
-   [ ] Decide PostgreSQL hosting approach.
-   [ ] Select container registry.
-   [ ] Decide domain and DNS structure.
-   [ ] Confirm GitHub Actions plan limitations.

**Deliverable:** Hosting and technology decisions finalized.

## Phase 2 --- Application packaging

-   [ ] Prepare backend Dockerfile.
-   [ ] Prepare frontend Dockerfile.
-   [ ] Define container users and ports.
-   [ ] Define runtime configuration requirements.
-   [ ] Define image tagging strategy.
-   [ ] Define persistent data requirements.

**Deliverable:** Application can be packaged consistently.

## Phase 3 --- Infrastructure preparation

-   [ ] Provision Dev infrastructure.
-   [ ] Provision Testing infrastructure.
-   [ ] Provision Production infrastructure.
-   [ ] Configure domains and DNS.
-   [ ] Configure HTTPS.
-   [ ] Configure reverse proxy.
-   [ ] Configure firewall and private networking.
-   [ ] Configure persistent database storage.

**Deliverable:** Three independent environments are ready.

## Phase 4 --- Configuration and secrets

-   [ ] Define Spring profiles.
-   [ ] Define environment variables.
-   [ ] Separate public and sensitive configuration.
-   [ ] Create environment-specific secrets.
-   [ ] Configure database credentials.
-   [ ] Configure JWT secrets.
-   [ ] Configure CORS and frontend URLs.
-   [ ] Restrict access to Production secrets.

**Deliverable:** Each environment can run independently.

## Phase 5 --- CI/CD implementation

-   [ ] Configure GitHub Actions.
-   [ ] Configure CI workflow.
-   [ ] Configure Docker image build.
-   [ ] Configure container registry.
-   [ ] Configure environment-specific deployment workflows.
-   [ ] Configure image promotion.
-   [ ] Configure deployment permissions.
-   [ ] Configure Production release authorization.

**Deliverable:** Approved releases can move through the three
environments.

## Phase 6 --- Database deployment management

-   [ ] Select Flyway or Liquibase.
-   [ ] Establish migration naming conventions.
-   [ ] Configure migration execution.
-   [ ] Define database backup policy.
-   [ ] Define database restoration procedure.
-   [ ] Define migration compatibility and recovery rules.

**Deliverable:** Database changes are managed safely and traceably.

## Phase 7 --- Release and recovery preparation

-   [ ] Define release versioning.
-   [ ] Define deployment records.
-   [ ] Define image retention.
-   [ ] Define application rollback procedure.
-   [ ] Define database recovery procedure.
-   [ ] Define RPO and RTO.
-   [ ] Document operational ownership.

**Deliverable:** Releases are traceable and recovery procedures are
documented.

------------------------------------------------------------------------

# 19. Deployment Scenarios and Design Responses

These scenarios should be considered while designing the deployment
architecture.

  -----------------------------------------------------------------------
  Scenario                Potential problem       Design requirement
  ----------------------- ----------------------- -----------------------
  Developer merges a      Wrong version or        Branch-to-environment
  feature                 environment gets        mapping and deployment
                          deployed                permissions

  Application runs in     Wrong database or       Environment-based
  multiple environments   secret is loaded        configuration

  Production release      Team cannot identify or Immutable images,
  contains a defect       restore previous        release history,
                          version                 rollback procedure

  Application and schema  Application runs        Version-controlled
  change together         against incompatible    migrations and
                          schema                  compatibility planning

  Production server is    Persistent data or      Persistent storage,
  replaced                configuration is lost   externalized
                                                  configuration, recovery
                                                  plan

  Production credentials  Credentials cannot be   Secure secret ownership
  are compromised         safely replaced         and rotation

  Multiple developers     One deployment          Controlled promotion
  deploy changes          overwrites another      and deployment
                                                  serialization

  Hosting costs increase  Infrastructure cannot   Resource separation and
                          scale without redesign  documented scaling
                                                  boundaries
  -----------------------------------------------------------------------

------------------------------------------------------------------------

# 20. Architecture Principles

These principles should guide future deployment decisions.

1.  Maintain three separate environments with independent runtime
    configuration and data.
2.  Use Docker-based packaging for consistent deployment.
3.  Build once and promote the same immutable artifact.
4.  Use GitHub Actions as the initial CI/CD platform.
5.  Keep secrets and configuration environment-specific.
6.  Restrict deployment permissions.
7.  Manage database changes through version-controlled migrations.
8.  Keep persistent data outside replaceable application containers.
9.  Use HTTPS and restrict infrastructure access.
10. Maintain traceable application releases.
11. Prepare application rollback and database recovery procedures.
12. Keep infrastructure cost-conscious and evolvable.

Avoid introducing Kubernetes, service mesh, or other operational
complexity until actual requirements justify them. A well-configured
container-based deployment is a suitable starting point for the current
modular monolith.

------------------------------------------------------------------------

# 21. Decisions Pending

The logical architecture is defined, but the following decisions must be
finalized before implementation.

  Decision                                  Current status
  ----------------------------------------- ---------------------
  Hosting provider                          Pending
  VPS vs managed infrastructure             Pending
  PostgreSQL hosting approach               Pending
  Container registry                        GHCR proposed
  Domain and DNS provider                   Pending
  Reverse proxy                             Nginx proposed
  Database migration tool                   Flyway or Liquibase
  GitHub plan and environment protections   Must verify
  Initial server sizing                     Pending
  Backup retention policy                   Pending
  RPO and RTO                               Pending

Make these decisions based on cost, reliability, security, operational
complexity, and future growth.

------------------------------------------------------------------------

# 22. Definition of Deployment Foundation Complete

The deployment foundation can be considered established when:

-   [ ] Dev, Testing, and Production are independently running.
-   [ ] Each environment has isolated configuration and credentials.
-   [ ] Frontend and backend are packaged consistently.
-   [ ] Docker images are stored in a registry.
-   [ ] CI/CD can deploy the correct version.
-   [ ] Approved releases follow branch and deployment governance.
-   [ ] Database changes use controlled migrations.
-   [ ] Production is protected from unauthorized deployment.
-   [ ] Release versions are traceable.
-   [ ] Application rollback and database recovery procedures exist.
-   [ ] Infrastructure and deployment ownership are documented.

> **Final objective:** When we begin integrating new MySchool Care
> applications, developers should be able to focus on product
> functionality while the deployment foundation provides a consistent,
> secure, and repeatable route from development to production.

------------------------------------------------------------------------

## Document Boundary

This document covers **deployment architecture and release
infrastructure only**.

The following will be addressed in a separate Testing and Quality
Engineering document:

-   Unit, integration, API, security, and end-to-end testing.
-   Test automation and test scripts.
-   Performance and load benchmarks.
-   k6 scenarios.
-   Prometheus and Grafana.
-   Application metrics, dashboards, and alerting.
