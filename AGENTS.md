# TQL Store SaaS repository instructions

## Scope and precedence

This file governs the whole repository. A closer `AGENTS.md` may add stricter rules for its subtree. Direct user instructions take precedence. Before changing a module, read its nearest `README.md`, `AGENTS.md`, and the relevant document linked from `docs/README.md`.

## Product and architecture boundaries

- This is a multi-tenant SaaS platform, not a single-store application and not one undifferentiated business module.
- Keep platform administration, merchant administration, mobile execution, domain services, integrations, and shared infrastructure separate.
- A business capability does not automatically deserve a deployable service. Split a service only when it needs an independent release cycle, scaling model, availability boundary, security boundary, or team ownership. Keep cohesive capabilities inside their current domain module otherwise.
- `tql-store-operation` owns operational workflows, including the AI content center and short-video workflows. Generic model/provider orchestration belongs in `tql-store-ai`; third-party platform synchronization belongs in `tql-store-integration`; files and object-storage concerns belong in `tql-store-file`.
- Do not create cross-module database access as a shortcut. Expose a service API or an explicit shared contract.

## SaaS invariants

- Every merchant business table, query, cache key, event, file path, job, and export must be tenant-scoped unless it is explicitly platform-global.
- Never trust a client-supplied tenant or data-scope value without server-side authorization.
- Platform and merchant identities, roles, menus, sessions, and permissions remain isolated.
- Store, organization, department, employee, and business-unit visibility must be enforced by the backend; UI hiding is not authorization.
- New APIs require authentication, permission checks, tenant isolation, validation, stable error handling, and an audit decision for sensitive operations.

## Repository ownership

- `tql-store-admin/`: Java 17, Spring Boot/Cloud Maven multi-module backend.
- `tql-store-web/`: Vue 3 + TypeScript + pnpm workspace for platform and merchant PC applications. Its own `AGENTS.md` is mandatory for UI work.
- `tql-store-app/`: current uni-app x mobile client. Its own `AGENTS.md` and `docs/development/uni-app-x-development.md` are mandatory for mobile work. Pages and business components use `.uvue`; business logic uses `.uts`; the entry files are `App.uvue` and `main.uts`. Do not copy ordinary uni-app `.vue`, `.js`, or `.ts` code. `unpackage/` is generated and must not be edited or committed.
- `docs/`: durable cross-project documentation. Temporary delivery plans live in `docs/plans/`.
- Runtime uploads, logs, build products, IDE state, dependency caches, screenshots, secrets, and customer data do not belong in Git.

## Backend rules

- Use JDK 17 and keep the root Maven module list authoritative.
- Follow controller → service → repository/client boundaries. Controllers do not contain business logic or direct SQL.
- Reuse `tql-store-common` only for genuinely cross-service, stable primitives; do not turn it into a business dumping ground.
- Database migrations are immutable after use. Add the next unique version; never introduce duplicate `V###` numbers. Verify the migration sequence before creating a file.
- Every table and column requires a meaningful Chinese comment. Run `sql/check/validate_database_comments.sql` after schema changes.
- Secrets are environment variables only. Do not commit passwords, tokens, certificates, real tenant data, or production endpoints.

## Frontend and mobile rules

- PC dependencies use pnpm only; do not create or update `package-lock.json`.
- Shared API/auth/types/config/components belong in `tql-store-web/packages/*`; application-only business composition belongs in `apps/platform` or `apps/merchant`.
- Web and App business code must be decomposed by cohesive business responsibility. A page is a composition boundary, not a container for API calls, types, state, validation, formatting, permissions, every subview, and every workflow in one file. Extract independently changing responsibilities into feature components, composables/state modules, API modules, types, constants, and domain helpers; do not create unrelated catch-all components, stores, or utility files.
- Do not split mechanically by line count. Keep simple code together, and avoid pass-through wrappers with no behavior or stable reuse value. Split when a unit has an independent business meaning, state lifecycle, reuse/testing value, or reason to change.
- Preserve route, menu, permission-code, API-contract, and tenant/data-scope behavior unless the task explicitly changes them.
- Mobile is an execution experience, not a copy of the PC console. Keep page flows task-oriented and touch-friendly.
- All mobile development uses the current `tql-store-app` uni-app x project only. Do not create `tql-store-app-x` or `tql-store-uniappx`, add ordinary uni-app compatibility code, or introduce plugins that only support JavaScript/WebView-based uni-app.
- Never edit `node_modules/`, `dist/`, `target/`, `unpackage/`, generated code, or runtime asset directories.

## Documentation rules

- `README.md`: short repository entry point only.
- `docs/PROJECT_GUIDE.md`: current system truth—architecture, modules, local development, and constraints.
- `docs/architecture/`: durable architecture and ADRs; decisions use `ADR-####-short-title.md`.
- `docs/product/`: product domains, roles, workflows, and metrics.
- `docs/development/`: setup, testing, migrations, and coding workflows.
- `docs/operations/`: deployment, observability, incident, backup, and runbooks.
- `docs/plans/`: dated implementation plans; plans are not architecture truth.
- `docs/archive/`: superseded documents kept only for traceability.
- Update the nearest durable document in the same change as behavior. Do not add another root-level Markdown file.

## Verification and delivery

- Backend: from `tql-store-admin`, run `mvn test`; use `mvn -DskipTests package` only as an additional packaging check.
- PC web: from `tql-store-web`, run `pnpm ui:check`, `pnpm typecheck`, and the build appropriate to the touched apps; run `pnpm verify` for shared or cross-app changes.
- Mobile: verify with HBuilderX for the affected target and inspect the relevant flows; do not treat `unpackage/` output as source.
- Schema/API/permission changes require focused tests and a migration/rollback note.
- Report commands actually run and any unverified risk. Do not claim success based only on code inspection.

## Change safety

- Preserve unrelated and uncommitted user changes.
- Do not delete local runtime assets or rewrite migrations without explicit confirmation and a verified backup decision.
- Prefer small, reversible changes. New production dependencies, service splits, public API breaks, or data migrations require an explicit rationale.
