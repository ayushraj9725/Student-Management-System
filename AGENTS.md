# Agent guidance

## Database: no CRUD, ever
Never read, create, update, delete or alter anything in a real (dev, Render, Neon) database, and never run commands that connect to one. Migrations are written as files only; the user deploys or runs them. Tests use local temporary databases only (H2, in-memory PGlite). If real data is needed, ask the user to run the query and give them the statement.
Full list of forbidden and allowed commands: `.augment/rules/no-database-changes.md`.

## Engineering checklist for every module
Before each task, including after a session restart, read `.agents/rules/coding_governance.md` and `.augment/rules/no-database-changes.md`. Scan `docs/` for current rules, especially `docs/01_rules_and_regulations.md`, `docs/05_technology_stack_document.md` and `docs/09_engineering_learnings_and_decoupling_guide.md`. Read the affected module's requirements, architecture, gap tracker and test plan. Check existing callers, tests and working-tree changes before editing.

Apply these checks during design and repeat them against the actual diff before committing or declaring completion:
- Preserve API contracts and existing data. Keep responsibilities small (SOLID), document non-obvious method rules, and use public interfaces and DTOs across modules, never another module's repositories or tables.
- Backend: keep controllers thin. Define each business interface in `service/` and its matching `*Impl` in `service/impl/`. Inject interfaces only, via `private final` fields and `@RequiredArgsConstructor`. Use validated `dto/request/` and `dto/response/`, Lombok and Spring MapStruct mappers. Never expose entities over HTTP.
- Use service transaction boundaries, read-only reads, atomic writes and audit history, version checks for concurrent edits, and standard exceptions and HTTP errors. Distinguish omitted fields from null, false and zero.
- Check entitlement, permissions and suspension. Derive tenant identity from verified context. Scope every tenant query by `organizationId` with explicit `@Query` and `@Param`; bound pagination, batch lookups and check for N+1 queries.
- Use `@Slf4j` structured logs without personal data, payloads or secrets. Report write success only after commit. Verify masking and encryption separately; do not claim a planned safeguard is active.
- Frontend: keep HTTP calls in the service layer, use tenant-aware routes, and follow the UI and role visibility rules. Enforce access on the backend regardless of UI visibility.
- Verify through public entry points. Cover permissions, cross-tenant isolation, invalid input, rollback, concurrency and query counts where applicable. Run relevant architecture checks (including `StudentArchitectureTest` for Students), regression tests and builds. Check migrations only on temporary in-memory databases. Report failures, skips and outstanding production risks explicitly. Passing tests alone do not establish architecture compliance.

## Working style
- Build in small steps (see `docs/student_management/architecture/04_implementation_and_test_plan.md`): implement, test, review, fix, then continue.
- Keep replies simple and short, in plain Hinglish; avoid jargon and over-engineering.
