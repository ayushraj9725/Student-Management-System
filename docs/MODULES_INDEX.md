# Documentation Modules Directory

## Documentation & Decision Logging Standard
1. **Per-Module Placement:** Every discussion, architecture decision, gap/bug, stability audit, or test record must be saved inside its exact module folder under `docs/<module>/<category>/`:
   - `architecture/` — System/module design & schema specs
   - `gap_and_bug_resolution/` — Identified gaps, root causes, and concise fixes
   - `stability_audits/` — Scale, concurrency, and security audit reports
   - `technical_discussions/` — Important engineering decisions & trade-offs
   - `testing/` — Test plans, coverage reports, and verification logs
2. **Professional Naming & Conciseness:** Use numbered, descriptive `snake_case` filenames (e.g., `01_iam_rbac_gaps.md`, `02_username_uniqueness_decision.md`) and keep entries concise, structured, and up-to-date after each decision or fix.

Every platform domain and tenant application has its own dedicated folder under `docs/<module>/` containing these 5 standard sub-folders.

## Core Platform & Security Modules
- `docs/platform/` — [01_platform_control_gaps.md](./platform/gap_and_bug_resolution/01_platform_control_gaps.md)
- `docs/iam/` — [01_iam_rbac_gaps.md](./iam/gap_and_bug_resolution/01_iam_rbac_gaps.md)
- `docs/authentication/` — [01_authentication_and_user_gaps.md](./authentication/gap_and_bug_resolution/01_authentication_and_user_gaps.md)

## Tenant School Applications (10 Modules)
1. `docs/student_management/` — [01_baseline_guardrails.md](./student_management/gap_and_bug_resolution/01_baseline_guardrails.md)
2. `docs/admissions/` — [01_baseline_guardrails.md](./admissions/gap_and_bug_resolution/01_baseline_guardrails.md)
3. `docs/staff_management/` — [01_baseline_guardrails.md](./staff_management/gap_and_bug_resolution/01_baseline_guardrails.md)
4. `docs/academic_management/` — [01_baseline_guardrails.md](./academic_management/gap_and_bug_resolution/01_baseline_guardrails.md)
5. `docs/attendance/` — [01_baseline_guardrails.md](./attendance/gap_and_bug_resolution/01_baseline_guardrails.md)
6. `docs/fees_finance/` — [01_baseline_guardrails.md](./fees_finance/gap_and_bug_resolution/01_baseline_guardrails.md)
7. `docs/examinations/` — [01_baseline_guardrails.md](./examinations/gap_and_bug_resolution/01_baseline_guardrails.md)
8. `docs/library/` — [01_baseline_guardrails.md](./library/gap_and_bug_resolution/01_baseline_guardrails.md)
9. `docs/communication/` — [01_baseline_guardrails.md](./communication/gap_and_bug_resolution/01_baseline_guardrails.md)
10. `docs/reports_analytics/` — [01_baseline_guardrails.md](./reports_analytics/gap_and_bug_resolution/01_baseline_guardrails.md)
