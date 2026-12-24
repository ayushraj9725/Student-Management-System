# Agent guidance

## Database: no CRUD, ever
Never read, create, update, delete or alter anything in a real (dev, Render, Neon) database, and never run commands that connect to one. Migrations are written as files only; the user deploys or runs them. Tests use local temporary databases only (H2, in-memory PGlite). If real data is needed, ask the user to run the query and give them the statement.
Full list of forbidden and allowed commands: `.augment/rules/no-database-changes.md`.

## Working style
- Build in small steps (see `docs/student_management/architecture/04_implementation_and_test_plan.md`): implement, test, review, fix, then continue.
- Keep replies simple and short, in plain Hinglish; avoid jargon and over-engineering.
