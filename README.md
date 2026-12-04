# RoadFlow — RFI Workflow & Layer-wise Progress Monitoring

> **Assignment 4 — Full Stack Developer Case Study**
> **Author:** Nishant Gurjar
> **Stack:** Java 21 · Spring Boot 3.3.5 · PostgreSQL 16 · React + Vite · Docker

RoadFlow digitises the Request for Inspection (RFI) workflow on road-construction
projects. A contractor raises an RFI for a stretch of road (a *chainage* range) on
one pavement layer; an engineer schedules, inspects and approves/rejects it; and
the system tracks, layer by layer, how much of each package is actually approved
— with planned-vs-actual progress, stuck stretches and overdue RFIs surfaced
automatically.

---

## 1. Overview

On a highway project, work proceeds in layers — Embankment, Subgrade, GSB, WMM,
DBM, BC — and no layer may start until the layer below it is approved over the
full stretch. Today that approval is tracked on paper/WhatsApp, so nobody can
answer "how much of GSB is really approved on PKG-1, and what is blocking WMM?"
RoadFlow answers that in one place:

- **RFI lifecycle** with a server-enforced state machine and role-based actions.
- **Layer-wise progress** computed as the union of approved segments — overlaps
  counted once, never double-counted.
- **Chainage engine** that refuses a WMM RFI until GSB is approved over the
  *entire* requested range, and names every missing interval in the error.
- **Dashboards** per role, a chainage strip view, planned-vs-actual charts,
  stuck-stretch and overdue-RFI reports, and a read-only audit log.

**Verification status (5 Dec 2026, v1.2):** backend tests **102/102 pass**; frontend
production build passes (2269 modules); Flyway V1+V2+V3 apply cleanly to real
PostgreSQL 16 and the seeded panel scenario is confirmed row-for-row. Live HTTP
end-to-end and `docker compose up --build` could **not** run in the build
sandbox (see §15 Known limitations) and are marked for first-run checks on the
user's machine — nothing in this README claims they were run.

## 2. Problem Statement

1. RFI approvals are manual and opaque: status lives in chats and spreadsheets,
   so a PM cannot see, per package and per layer, what is approved, pending or
   stuck.
2. Layer discipline is unenforced: work on an upper layer can start (or be
   claimed) before the lower layer is approved over that stretch, causing
   rework and disputes.
3. Overlapping RFIs and double-counted progress inflate reported completion.
4. Delays hide: nobody is alerted when an RFI sits unanswered for days, or
   when an approved stretch has had no next-layer work for a month.
5. No audit trail: who approved what, when, and what changed is not recorded.

## 3. Proposed Solution

A three-tier web application:

- **Contractor** creates an RFI (package, layer, chainage range), submits it,
  and resubmits rejected work as a new revision.
- **Engineer** schedules the inspection, records PASS/FAIL, then approves,
  rejects (with reason) or partly approves a sub-range.
- **Project Manager** sees layer-wise progress, planned-vs-actual, stuck
  stretches and overdue RFIs; **Admin** manages users and packages.
- The backend enforces every rule: state machine (invalid transition → 409),
  layer-dependency gate (409 naming missing intervals), overlap rules,
  optimistic locking for concurrent approvals (409), and role checks (403).
- Progress is derived from **approved segments** in the database, never from
  RFI statuses, so partial approvals and revisions can never inflate it.

## 4. Tech Stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 3.3.5, Spring Web / Data JPA / Security, Bean Validation, Flyway, springdoc-openapi (Swagger) |
| Auth | JWT (jjwt 0.12.6), BCrypt password hashing, stateless sessions; **v1.2:** self-registration with email verification (24 h link) + admin approval, role-aware login, forgot/reset password (1 h link), Jakarta Mail via `SMTP_*` env vars (see §16) |
| Database | PostgreSQL 16 (Flyway V1 schema + V2 seed + **V3 auth verification**) |
| Frontend | React 18 + Vite 5, plain JavaScript, Tailwind CSS 3, React Router 6, Axios, Recharts, lucide-react, react-hot-toast |
| Testing | JUnit 5 + Mockito, Spring `@DataJpaTest` on H2, Spring context smoke test |
| DevOps | Docker (multi-stage Dockerfiles), Docker Compose, nginx (SPA + `/api` proxy) |
| Build | Maven 3.9.9 (backend), npm / Vite (frontend) |

No Lombok anywhere — explicit getters/setters/constructors. 74 Java files.

## 5. Architecture

![System architecture](docs/architecture-diagram.png)

- **Browser → React SPA** (dev `:5173`, Docker nginx `:4000`). JWT stored in
  `localStorage`; a 401 logs out and redirects to `/login`. All calls go to
  `/api` (Vite dev proxy or nginx proxy to the backend).
- **Spring Boot REST API** (`:8080`), layered controller → service →
  repository. Controllers return DTOs only (never JPA entities) inside the
  envelope `{ success, data, message }`.
- **PostgreSQL 16** (`:5432`), Flyway-managed. Services: `ChainageService`
  (pure chainage functions), `RfiService` (state machine, numbering, partial
  approval), `ProgressService` (union progress, planned-vs-actual),
  `ReportService` (stuck/overdue), `AuditService`, `AdminService`, `AuthService`.
- **Docker Compose**: `db` (postgres:16-alpine, `pg_isready` healthcheck) →
  `backend` (Maven build → temurin:21-jre) → `frontend` (node:20 build →
  nginx:1.27-alpine).

## 6. Database Design

PostgreSQL, 10 tables (Flyway `V1__schema.sql`; seed `V2__seed.sql`). Chainage
is stored as **integer metres**; the display format is `km+m`
(`12+300` = 12300 m).

| Table | Purpose | Seed rows |
|---|---|---|
| `users` | Accounts; role `ADMIN` / `CONTRACTOR` / `ENGINEER` / `PROJECT_MANAGER`; BCrypt `password_hash`; **v1.2 (V3):** `email_verified`, `approval_status` (`PENDING`/`APPROVED`/`REJECTED`), `approved_by`/`approved_at`, SHA-256-hashed `verification_token`/`reset_token` + expiries | 8 |
| `packages` | Road packages, e.g. PKG-1, with chainage extent 0+000–20+000 | 3 |
| `package_assignments` | Which contractor/engineer is assigned to which package (unique per package+user+role) | — |
| `layers` | The 6 pavement layers with `order_index` (Embankment 0 … BC 5) | 6 |
| `rfis` | One row per RFI **revision**; `rfi_number` unique; `status` check constraint; `version` for optimistic locking; `UNIQUE (package_id, layer_id, sequence_no, revision)` | 22 |
| `inspections` | Engineer inspection records per RFI (PASS/FAIL + remarks) | 15 |
| `approved_segments` | Approved chainage stretches (the source of truth for progress) | 12 |
| `rejected_segments` | Rejected stretches with a reason | 3 |
| `progress_plans` | Planned cumulative km per package+layer+month (`YYYY-MM`), unique per triple | 16 |
| `audit_logs` | Append-only audit trail (`action`, `entity_type`, `entity_id`, old/new value) | 8 |

Key design decisions:

- **Progress comes from `approved_segments`, not from RFI status.** A partly
  approved RFI contributes only its approved sub-range; a resubmitted revision
  for the rejected portion is not blocked by its own parent RFI.
- **One row per revision.** Resubmitting a rejected RFI creates a new row with
  the same number and revision R+1, so history is never overwritten.
- **Optimistic locking.** `rfis.version` (`@Version`) makes two concurrent
  approves resolve to one success + one 409.
- **Audit is read-only.** There is no update/delete API for `audit_logs`.

### ER Diagram

![ER diagram](docs/er-diagram.png)

## 7. Business Rules

**Layers (bottom → top):** Embankment → Subgrade → GSB → WMM → DBM → BC.
A higher layer may only be inspected/approved where the layer below is approved.

**RFI state machine (server-enforced; invalid transition → 409):**

```
DRAFT → SUBMITTED → SCHEDULED → INSPECTED → APPROVED | REJECTED | PARTLY_APPROVED
```

Resubmitting a REJECTED RFI creates a new revision (same number, R+1) in
SUBMITTED.

**RFI numbering:** `PKG-1/GSB/0042/R1` = package / layer / sequence / revision.

**Chainage rules (`ChainageService`):**

- Minimum RFI length **100 m**, enforced uniformly.
- **Layer-dependency gate:** on create (non-Embankment) and on submit, the
  layer immediately below must be APPROVED over the **entire** requested range;
  otherwise 409 naming **all** missing intervals, e.g.
  `GSB not approved on 10+500 to 10+700`.
- **Overlap rules:** no overlapping OPEN RFI (Draft/Submitted/Scheduled/
  Inspected) or APPROVED segment for the same package+layer; adjacent
  intervals touching at endpoints are OK; overlap → 409.
- **Progress = union of approved segments**, overlaps merged and counted once
  (e.g. 10+000–10+500 + 10+300–10+700 = 700 m).

**Partial approval:** persists the approved sub-range as an approved segment,
the rest as rejected segment(s), sets `PARTLY_APPROVED`, and creates a new
Draft revision (R+1, R+2 — one per rejected portion) for the contractor to
correct/resubmit. A middle approved sub-range creates two Draft revisions.

**Reports:**

- **Stuck stretch:** a layer approved > 30 days ago with no RFI or approved
  segment for the NEXT layer overlapping that stretch.
- **Overdue RFI:** status Submitted/Scheduled and `submitted_at` > 48 h ago (UTC) — measured from submission, so scheduling the inspection or any other edit does not reset the clock (fixed in the v1.2 backend audit; it previously used `updated_at`).
- **Delay days (planned-vs-actual):** measured from the END of the planned
  month. If actual cumulative km at that month is below planned, delay = days
  from that month's end until today (0 if the month has not ended yet);
  if actual ≥ planned, delay = 0. Actual is computed from approved segments
  with `approvedAt` on/before that month's end.

**Roles & permissions:** CONTRACTOR creates/edits (Draft only)/submits/
resubmits; ENGINEER schedules/inspects/approves/rejects/partially approves;
ADMIN manages users and packages; PROJECT_MANAGER plans and reports.
Wrong-role action → 403. JWT logout is client-side token discard (stateless auth).

## 8. API Documentation

Base URL: `http://localhost:8081`. Interactive docs: `/swagger-ui.html`,
OpenAPI JSON: `/api-docs`. Every response is `{ success, data, message }`.
Auth: `Authorization: Bearer <JWT>` (from `POST /api/auth/login`).

| Method & path | Who | Description |
|---|---|---|
| `POST /api/auth/login` | Public | `{email, password, role?}` → `{token, tokenType, user}`. `role`, when supplied, must match the account's real role or login is rejected 403 (`This account is registered as ENGINEER, not CONTRACTOR`). Unverified or unapproved accounts are rejected 403 with the missing step named. |
| `POST /api/auth/register` | Public | `{fullName, email, password, confirmPassword, role, company?}` → creates a PENDING, unverified account and emails a 24 h verification link. `role=ADMIN` is rejected 403 (admin accounts are created by an existing admin only). No token/access until email-verified AND admin-approved. |
| `GET /api/auth/verify?token=…` | Public | Activates `email_verified` from the emailed link (24 h). |
| `POST /api/auth/resend-verification` | Public | `{email}` — re-sends the verification email (new 24 h token). |
| `POST /api/auth/forgot-password` | Public | `{email}` — always the same generic reply (no email enumeration); a 1 h reset link is actually mailed only when the account exists. |
| `POST /api/auth/reset-password` | Public | `{token, newPassword, confirmPassword}` — resets the password (BCrypt). |
| `POST /api/auth/change-password` | Authenticated | `{oldPassword, newPassword, confirmPassword}` — old password is validated. |
| `GET /api/profile/me`, `PUT /api/profile/me` | Authenticated | Own profile; only `fullName`/`company` editable — `role`/`email` in the body are rejected 400. |
| `POST /api/auth/logout` | Authenticated | Stateless — client discards the JWT |
| `GET /api/auth/me` | Authenticated | Current user |
| `GET /api/packages` | Authenticated | List packages |
| `POST /api/packages` | ADMIN | Create package `{code, name, startChainage, endChainage}` |
| `GET /api/packages/{id}` | Authenticated | Package detail |
| `PUT /api/packages/{id}` | ADMIN | Update package |
| `POST /api/packages/{id}/activate` / `deactivate` | ADMIN | Activate / deactivate |
| `GET /api/packages/{id}/progress` | Authenticated | Layer-wise progress for a package |
| `GET /api/rfis?packageId&layerId&status&mine` | Authenticated | List RFIs (filters) |
| `POST /api/rfis` | CONTRACTOR | Create RFI (Draft) |
| `GET /api/rfis/{id}` | Authenticated | RFI detail |
| `PUT /api/rfis/{id}` | CONTRACTOR | Edit a Draft RFI |
| `POST /api/rfis/{id}/submit` | CONTRACTOR | Submit (runs the layer gate) |
| `POST /api/rfis/{id}/schedule` | ENGINEER | Schedule inspection |
| `POST /api/rfis/{id}/inspect` | ENGINEER | Record inspection `{inspectionResult: PASS\|FAIL\|PARTIAL, remarks}` — PARTIAL offered in the UI since v1.2 |
| `POST /api/rfis/{id}/approve` | ENGINEER | Approve `{remarks}` |
| `POST /api/rfis/{id}/reject` | ENGINEER | Reject `{remarks}` |
| `POST /api/rfis/{id}/partial-approve` | ENGINEER | Partial approve `{approveStartChainage, approveEndChainage, remarks}` |
| `POST /api/rfis/{id}/resubmit` | CONTRACTOR | Resubmit rejected RFI as R+1 |
| `GET /api/rfis/{id}/audit` | Authenticated | Audit history for an RFI |
| `GET /api/progress/overview` | Authenticated | Layer-wise progress for all packages |
| `GET /api/progress/packages/{id}` | Authenticated | Progress for one package |
| `GET /api/progress/strip-view?packageId=` | Authenticated | Approved segments for the strip view |
| `GET /api/progress/planned-vs-actual?packageId=` | Authenticated | Planned-vs-actual rows per month/layer |
| `GET /api/reports/stuck-stretches` | PM / Engineer / Admin | Stuck stretches (>30 days) |
| `GET /api/reports/overdue-rfis` | PM / Engineer / Admin | Overdue RFIs (>48 h) |
| `GET /api/audit/{entityType}/{entityId}` | Authenticated | Read-only audit trail |
| `GET /api/admin/users`, `POST /api/admin/users`, `PUT /api/admin/users/{id}` | ADMIN | User management (admin-created users are verified + approved immediately) |
| `GET /api/admin/pending-users` | ADMIN | Registrations awaiting approval |
| `POST /api/admin/users/{id}/approve`, `/reject` | ADMIN | Approve / reject a registration (records approver + time) |
| `POST /api/admin/users/{id}/verify` | ADMIN | Manual email-verification fallback (when the user cannot use the emailed link) |
| `GET /api/admin/dashboard` | ADMIN | `{totalUsers, totalPackages, totalRfis, rfisByStatus}` |
| `POST /api/plans` | ADMIN / PROJECT_MANAGER | Create plan `{packageId, layerId, month YYYY-MM, plannedCumulativeKm}` |
| `GET /api/plans?packageId=` | Authenticated | List plans |
| `GET /api/layers` | Public | The 6 layers in order (needed by the login screen's filters) |

**Error contract:** invalid state transition / chainage gate / overlap →
`409 CONFLICT` with the reason in `message` (e.g. `GSB not approved on 10+500
to 10+700`); wrong role → `403 FORBIDDEN`; missing/expired token → `401`;
validation failure → `400`.

## 9. How to Run Locally (without Docker)

**Prerequisites:** Java 21, Maven 3.9+, Node 20+, PostgreSQL 16.

```bash
# 1. Database
sudo -u postgres psql -c "CREATE USER roadflow WITH PASSWORD 'roadflow';"
sudo -u postgres psql -c "CREATE DATABASE roadflow OWNER roadflow;"

# 2. Backend (Flyway V1 schema + V2 seed load automatically on boot)
cd roadflow/backend
mvn test          # optional: run the 102 tests first (see §13)
mvn spring-boot:run
# Backend: http://localhost:8081   Swagger: http://localhost:8081/swagger-ui.html

# 3. Frontend (new terminal)
cd roadflow/frontend
npm install
npm run dev       # http://localhost:5173 — /api proxied to http://localhost:8080
```

> **First-run checks (the build sandbox could not run these — see §15):**
> after starting, log in as each of the 4 demo accounts (§11), call
> `GET /api/layers`, `GET /api/packages`, `GET /api/progress/overview`,
> `GET /api/reports/stuck-stretches`, `GET /api/reports/overdue-rfis`, then
> run the panel scenario in §14. If all return 200 with the seeded data,
> the live stack is verified.

## 10. Docker Instructions

**Prerequisites:** Docker Desktop (or Docker Engine + Compose v2); ports
4000, 8081, 5432 free.

```bash
cd roadflow
docker compose up --build
```

- Frontend: **http://localhost:4000** — log in with any demo account (§11).
- Backend: http://localhost:8081 — Swagger: http://localhost:8081/swagger-ui.html
- PostgreSQL: localhost:5432 (db/user `roadflow`, password `roadflow`).
- First boot takes a few minutes (Maven + npm builds, then Flyway loads the
  seed data). Wait until the `roadflow-backend` logs show
  `Started RoadFlowApplication`.
- Stop: `docker compose down` (add `-v` to wipe the database and re-seed).
- To use a real JWT secret, create `roadflow/.env` with
  `JWT_SECRET=<long random string>` before `docker compose up`. The secret
  shipped in `docker-compose.yml` is a **dev placeholder** — change it before
  any shared deployment.

> **Verification status:** `docker-compose.yml`, both Dockerfiles and
> `frontend/nginx.conf` were created during verification and YAML/review
> checked, but **`docker compose up --build` was NOT run** — Docker was not
> installed in the build sandbox. Run it once on the target machine and
> confirm the first-run checks in §9.

## 11. Demo Credentials

All demo accounts use password **`RoadFlow@123`**.

| Email | Role | Name / Company |
|---|---|---|
| admin@roadflow.in | ADMIN | Admin User |
| pm@roadflow.in | PROJECT_MANAGER | Priya Sharma |
| eng1@roadflow.in | ENGINEER | Arjun Mehta |
| con1@roadflow.in | CONTRACTOR | Apex Infra |

Four more seeded accounts exist (eng2@ / eng3@ / con2@ / con3@roadflow.in,
same password) — see `backend/BACKEND_NOTES.md`.

## 12. Seeded Panel Scenario (what you will see on first login)

PKG-1 (NH-48 Section A, 0+000–20+000), GSB layer:

| RFI | Range | Status |
|---|---|---|
| `PKG-1/GSB/0001/R0` | 10+000–10+500 | APPROVED |
| `PKG-1/GSB/0002/R0` | 10+700–11+000 | APPROVED |
| `PKG-1/GSB/0003/R0` | 10+500–10+700 | DRAFT (the 200 m gap) |
| `PKG-1/GSB/0004/R0` | 11+000–12+000 | SUBMITTED |
| `PKG-1/GSB/0005/R0` | 12+000–13+000 | PARTLY_APPROVED (12+000–12+600 approved) |
| `PKG-1/GSB/0005/R1` | 12+600–13+000 | DRAFT |
| `PKG-1/GSB/0006/R0` | 13+000–14+000 | REJECTED |
| `PKG-1/GSB/0006/R1` | 13+000–14+000 | SUBMITTED |

Derived facts, verified against the seeded database on 4 Dec 2026:

- PKG-1 GSB approved union = **1.400 km**; PKG-1 WMM approved = **0 km**.
- GSB covers 800 m of 10+000–11+000 — missing exactly the **200 m gap
  10+500–10+700**. A WMM RFI over 10+000–11+000 must therefore be refused
  with `GSB not approved on 10+500 to 10+700`.
- **3 overdue RFIs** (SG 0003, GSB 0004, WMM 0001) and **2 stuck stretches**
  (PKG-1 Embankment 15+000–20+000; PKG-2 Embankment 0+000–8+000).

## 13. Test Execution & Results

```bash
cd roadflow/backend
mvn test                 # full suite
mvn test -Dtest=ChainageServiceTest   # one class
cd roadflow/frontend
npm run build            # production build
npm run preview          # serve the build (http://localhost:4173 by default)
```

**Real results — run 5 Dec 2026 (v1.2 final verification pass; the suite was
re-run in full by the verification agent, not copied from a handoff):**

| Test class | Tests | Result |
|---|---|---|
| `ChainageServiceTest` | 18 | pass — parse/format, union merge (incl. the 700 m example), missing intervals incl. panel gap, adjacency, min-length |
| `RfiServiceTest` | 36 | pass — RFI numbering, overlap, layer-dependency errors, state machine valid + invalid, full flow to approve, partial approve, resubmit, plus audit additions: inspection gate (approve/partial-approve blocked after FAIL, PARTIAL flow, invalid/missing result rejected), service-level authorization (unassigned contractor/engineer → 403, non-creator → 403, non-engineer assignee → 400), revision-collision fixes (resubmit R2, partial-approve follow-up skips existing revision) |
| `ProgressServiceTest` | 4 | pass — union progress 0.7 km, panel 1.4 km, planned-vs-actual behind/on-track |
| `RfiConcurrencyTest` (`@DataJpaTest`, H2) | 6 | pass — optimistic-lock conflict, version increment, RFI-number uniqueness, plus audit additions: 5 concurrent creates get distinct sequence numbers 1–5, concurrent overlapping creates resolve to exactly one success + one 409, concurrent resubmits create exactly one R1 |
| `ReportServiceOverdueTest` (`@DataJpaTest`, H2) | 1 | pass — overdue measured from `submittedAt`, not `updatedAt` (submitted-50h/edited-1h is overdue; submitted-1h/edited-50h is not; scheduled-1h-ago but submitted-49h-ago is overdue) |
| `AuditReadOnlyTest` (MockMvc) | 4 | pass — PUT/DELETE/POST to `/api/audit/**` return 405, GET still 200 |
| `AuthServiceTest` | 22 | pass |
| `AdminServiceTest` | 5 | pass |
| `EmailServiceTest` | 5 | pass |
| `RoadFlowApplicationTests` (context smoke) | 1 | pass — full Spring context boots |
| **Total** | **102** | **0 failures, 0 errors, 0 skipped — BUILD SUCCESS (~50 s)** |

**v1.2 auth tests — run 5 Dec 2026 (32 new, all pass):**

| Test class | Tests | Result |
|---|---|---|
| `AuthServiceTest` | 22 | pass — seeded login (no role + correct role), role-mismatch 403 with the exact message, pending-unverified / pending-unapproved / rejected login rejected, registration (PENDING + unverified, duplicate 409, mismatched passwords 400, ADMIN rejected 403), verify via the emailed token (fake-but-real path: token captured from the mocked mail send), expired/invalid token rejected, resend, forgot→reset via the emailed token, generic reply for unknown email, change-password old-password check, profile role/email rejection + name/company edit |
| `EmailServiceTest` | 5 | pass — verification/reset messages contain the `/verify` / `/reset-password` links with the token; unconfigured SMTP and send failure both return honest 503 (mocked transport — no real email sent) |
| `AdminServiceTest` | 5 | pass — pending list, approve/reject with decider + timestamp, manual verify (does not auto-approve), admin-created user verified + approved immediately |
| **Total (v1.2)** | **73** | **0 failures, 0 errors, 0 skipped — BUILD SUCCESS** (`mvn-proxy.sh -o test`, 5 Dec 2026) |

> **Note on the 73:** the pre-existing `SQL Error: 23505` line in the log is
> inside `RfiConcurrencyTest`, which deliberately triggers the duplicate-number
> conflict; the test passes. The "73 tests" figure quoted in the v1.2 auth
> section below was the intermediate count after the auth work, before the
> backend audit added 29 tests — the final suite is 102 (table above).

Additional verified results:

- `mvn package -DskipTests` — **BUILD SUCCESS**, fat jar
  `target/roadflow-backend-1.0.0.jar` (57.8 MB, 4 Dec 2026 17:11 IST).
- Flyway SQL verified against **real PostgreSQL 16** via `psql`: V1 + V2 + V3
  all applied with exit 0 on a fresh database (5 Dec 2026, v1.2 final pass);
  row counts 8 users, 3 packages, 6 layers, 22 RFIs,
  12 approved segments, 3 rejected segments, 15 inspections, 16 progress
  plans, 8 audit rows; all 8 seeded users verified + approved via the V3
  backfill. V1/V2 confirmed byte-identical to v1.1.
- Frontend `npm run build` — **✓ 2269 modules transformed**, `dist/index.html`
  0.62 kB, CSS 26.70 kB, JS 834.60 kB (gzip 231.17 kB), built in 10.19 s
  (5 Dec 2026, v1.2 final pass, after the PARTIAL dropdown fix).
  Only warning: chunk > 500 kB (Recharts) — cosmetic.
- `vite preview` smoke test — `GET /` → **200**, `GET /login` → **200**.
- Frontend chainage utils verified by direct Node test: 12/12 checks pass.

## 14. Assumptions

1. Minimum RFI length 100 m, enforced uniformly. The spec's gap-filling
   exception is documented but NOT implemented as an exception: every seeded
   gap (e.g. the 200 m GSB gap 10+500–10+700) is itself ≥ 100 m.
2. Delay days (planned-vs-actual) measured from the END of the planned month
   (see §7).
3. Stuck stretch: layer approved > 30 days ago with no RFI or approved
   segment for the NEXT layer overlapping that stretch.
4. Overdue RFI: status Submitted/Scheduled and `submittedAt` > 48 h ago (UTC).
5. JWT logout is client-side token discard (stateless auth); the endpoint
   exists for symmetry/audit.
6. Partial approval with a rejected portion split into TWO intervals (approved
   sub-range in the middle) creates TWO Draft revisions, R+1 and R+2, because
   (package, layer, sequence, revision) must stay unique.
7. Seed dates are fixed in Oct–Dec 2026; overdue/stuck reports stay correct
   as long as "now" is after ~4 Dec 2026 (they only get more overdue with time).
8. Integration tests run against in-memory H2 (Flyway disabled, Hibernate
   `create-drop`) because Docker/Testcontainers were unavailable in the build
   sandbox; the production database is PostgreSQL and the same entities and
   mappings are exercised.

## 15. Known Limitations

**Verification gaps (sandbox, not code defects) — to be closed on first run:**

1. **Live HTTP end-to-end was NOT run here.** The build sandbox intercepts
   Java processes' database-protocol traffic and substitutes a policy denial
   (`PSQLException: Protocol error. Session setup failed` at Flyway startup),
   while `psql` and Python connect to the same database fine. Login, the RFI
   lifecycle, reports/progress endpoints, 409/403 responses, concurrency over
   HTTP and persistence across a backend restart therefore still need one
   live run on the user's machine (first-run checks in §9).
2. **`docker compose up --build` was NOT run** — Docker was not installed in
   the build sandbox. Compose + Dockerfiles were created and review-checked
   only.
3. **Frontend in a real browser was not exercised** in the build sandbox
   beyond `vite preview` HTTP 200s — no console-error check, no click-through,
   no login flow against a live backend. (Login-page screenshots in
   `files/screenshots/` are real renders of the production build; dashboard
   screenshots require the backend — see `files/screenshots/SCREENSHOTS_NOTE.md`.)
4. **Flyway's own boot migration** was not observed (same sandbox block as
   #1); the SQL was proven via `psql` instead — V1+V2+V3 apply cleanly to a
   fresh PostgreSQL 16 database with the seed counts confirmed (see §13).
5. **BCrypt seed-hash check** was verified by the backend agent on 4 Dec
   (`matches("RoadFlow@123", hash) == true`), not re-run in the final
   verification pass.

**Product limitations:**

- Minimum RFI length 100 m enforced uniformly; the spec's gap-filling
  exception is documented, not implemented (every seeded gap is ≥ 100 m).
- Delay days measured from the end of the planned month (see §7).
- JWT logout is client-side token discard (stateless auth).
- Partial approval with a middle approved sub-range creates two Draft
  revisions (R+1, R+2).
- Frontend production bundle warns about a > 500 kB chunk (Recharts) — cosmetic.
- Seed dates are fixed Oct–Dec 2026; overdue/stuck reports stay correct after
  ~4 Dec 2026.

---

## 16. v1.2 — Login / signup with email verification + admin approval

**What changed (backend only; no RFI workflow, chainage engine or progress
logic touched, no port changes, JWT implementation unchanged):**

- **Flyway `V3__auth_verification.sql`** (only new migration; V1/V2
  untouched): `users` gains `email_verified`, `approval_status`
  (`PENDING`/`APPROVED`/`REJECTED`), `approved_by`/`approved_at`, plus
  `verification_token`/`verification_token_expiry` (24 h) and
  `reset_token`/`reset_token_expiry` (1 h) as **columns on `users`** — a
  separate token table was considered and rejected: at most one live token
  of each kind exists per user, so a table would add a join and a cleanup
  job for no benefit. Tokens are stored as **SHA-256 hashes**, never raw.
  The 8 seeded users are backfilled `email_verified=TRUE`,
  `approval_status='APPROVED'`, so every demo account keeps working with
  no verification/approval step.
- **Login** (`POST /api/auth/login`, `{email, password, role?}`): `role`,
  when supplied, must equal the account's real role — otherwise 403
  `This account is registered as ENGINEER, not CONTRACTOR`. Login is also
  rejected 403 while the account is unverified ("Email not verified yet…")
  or unapproved ("awaiting admin approval") / rejected. No-role login is
  unchanged for the seeded accounts.
- **Registration** (`POST /api/auth/register`): matching passwords, unique
  email, BCrypt hash; new accounts are `PENDING` + unverified and get **no
  token and no protected access** until BOTH email-verified AND
  admin-approved. **ADMIN self-registration is REJECTED with 403** — admin
  accounts can only be created by an existing admin (the simplest safe
  choice; the "PENDING without admin rights" alternative was not used).
- **Email verification:** `GET /api/auth/verify?token=…` (24 h),
  `POST /api/auth/resend-verification`. **Forgot/reset:**
  `POST /api/auth/forgot-password` (always the same generic reply — no
  email enumeration; a 1 h link is mailed only when the account exists),
  `POST /api/auth/reset-password`. **Change password:**
  `POST /api/auth/change-password` (validates the old password).
  **Profile:** `GET/PUT /api/profile/me` — own record only, `fullName` /
  `company`; `role`/`email` in the body are rejected 400.
- **Admin approval:** `GET /api/admin/pending-users`,
  `POST /api/admin/users/{id}/approve` / `/reject` (records approver +
  time), `POST /api/admin/users/{id}/verify` (manual verification
  fallback). Admin-created users are verified + approved immediately.
- **SMTP (env vars only):** `SMTP_HOST`, `SMTP_PORT` (587), `SMTP_USERNAME`,
  `SMTP_PASSWORD`, `SMTP_FROM` — `MAIL_*` aliases work for each; `FRONTEND_URL`
  (default `http://localhost:4000`) builds the `/verify` and
  `/reset-password` links. See `.env.example` (project root and `backend/`).
  When SMTP is unconfigured or a send fails, registration/resend return an
  **honest 503** — never a faked success; the account stays unverified and
  can be re-sent or admin-verified. (Forgot-password is the one deliberate
  exception: it always returns the generic reply, so a 503 there would leak
  whether the account exists; the failure is logged server-side.)
- **Mail implementation note:** `EmailService` uses **Jakarta Mail directly**
  (the API Spring Mail wraps) with the `jakarta.mail-api` + Angus Mail jars,
  NOT `spring-boot-starter-mail` — Maven Central is unreachable from the
  build sandbox (connection reset on every new-artifact download), so the
  starter cannot be fetched there. Same env-var config, same 503 contract;
  swapping in the starter later is a contained change (pom + `EmailService`
  only). No real email was sent during verification — tests use a mocked
  transport (see §13).

**SMTP setup:**

```bash
# Gmail (app password, NOT your login password):
#   Google Account → Security → 2-Step Verification → App passwords → 16-char code
SMTP_HOST=smtp.gmail.com
SMTP_PORT=587
SMTP_USERNAME=you@gmail.com
SMTP_PASSWORD=<16-char app password>
SMTP_FROM=you@gmail.com

# Local test, no real mail — MailHog (read mail at http://localhost:8025):
docker run -p 1025:1025 -p 8025:8025 mailhog/mailhog
SMTP_HOST=localhost
SMTP_PORT=1025
SMTP_FROM=test@roadflow.in
```

Put these in `roadflow/.env` (Docker Compose passes `SMTP_*` /
`FRONTEND_URL` through to the backend) or `roadflow/backend/.env` for a
plain `mvn spring-boot:run`. With SMTP unset, the app runs fine without
email — register/resend return 503 and the admin verifies + approves from
the Admin panel instead.

**Not live-tested in the sandbox:** a real SMTP send (no SMTP credentials
in the sandbox; MailHog/Docker unavailable here), live HTTP login of a
freshly registered account end-to-end, and the frontend verify/reset pages
against a live backend — all marked for first run on the user's machine.

---

## Project structure

```
roadflow/
├── README.md                     # this file
├── CHANGELOG_V1.2.md             # v1.2 changes, audit verdicts A–F, deferred items
├── TESTING_REPORT_V1.2.md        # v1.2 real test/build/DB results + first-run checks
├── docker-compose.yml            # db + backend + frontend (one command)
├── docs/
│   ├── er-diagram.png            # ER diagram (source: docs/make_diagrams.py)
│   ├── architecture-diagram.png  # system architecture diagram
│   └── DEMO_RECORDING_SCRIPT.md  # 3–4 min live demo script (for re-recording)
├── backend/
│   ├── BACKEND_NOTES.md          # build/test notes, API list, seed data
│   ├── Dockerfile  .dockerignore
│   ├── pom.xml
│   └── src/main/java/com/roadflow/   # 74 Java files, no Lombok
│       ├── controller/  service/  repository/  model/  dto/
│       ├── security/  config/  exception/  util/
│       └── resources/db/migration/   # V1__schema.sql, V2__seed.sql, V3__auth_verification.sql
└── frontend/
    ├── FRONTEND_NOTES.md         # pages, API contract alignment, build result
    ├── Dockerfile  nginx.conf  .dockerignore
    └── src/                      # pages, components, services, context, hooks, utils
```

**Full verification report:** `files/FINAL_VERIFICATION_REPORT.md` (in the
deliverables folder; also copied into the project ZIP).
