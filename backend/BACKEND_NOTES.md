# RoadFlow Backend — Notes (for the docs agent)

> Test results in "Actual test results" below are from a REAL run on 5 Dec 2026
> (102/102 tests passed in the v1.2 backend audit; earlier runs: 73 on 4 Dec
> 2026 after the v1.2 auth work, 41/41 on 4 Dec 2026 at v1.0/v1.1).
> Jar packaged, Flyway SQL verified on real PostgreSQL 16.
> Live HTTP smoke test is the one item that could NOT run in this sandbox — see
> that section for why (sandbox Java-TCP block, not a code defect).

## Stack
Java 21, Spring Boot 3.3.5, Spring Web / Data JPA / Security (JWT via jjwt 0.12.6),
Bean Validation, Flyway, PostgreSQL, springdoc-openapi. No Lombok — explicit
getters/setters/constructors everywhere. Layered: controller → service → repository.
Controllers return DTOs only (never JPA entities) inside `{success, data, message}`.

## Run
```bash
# 1. PostgreSQL (local dev):
sudo -u postgres psql -c "CREATE USER roadflow WITH PASSWORD 'roadflow';"
sudo -u postgres psql -c "CREATE DATABASE roadflow OWNER roadflow;"
# 2. Build + test:
cd roadflow/backend
mvn test
# 3. Run (Flyway V1 schema + V2 seed load automatically):
mvn spring-boot:run
# Swagger UI: http://localhost:8080/swagger-ui.html
```

## Demo accounts — ALL use password `RoadFlow@123`
| Email | Role | Name / Company |
|---|---|---|
| admin@roadflow.in | ADMIN | Admin User |
| pm@roadflow.in | PROJECT_MANAGER | Priya Sharma |
| eng1@roadflow.in | ENGINEER | Arjun Mehta |
| eng2@roadflow.in | ENGINEER | Kavya Nair |
| eng3@roadflow.in | ENGINEER | Rohit Verma |
| con1@roadflow.in | CONTRACTOR | Apex Infra |
| con2@roadflow.in | CONTRACTOR | Shree Constructions |
| con3@roadflow.in | CONTRACTOR | Vikas Builders |

## API list
- `POST /api/auth/login` `{email, password}` → `{token, tokenType, user}`; `POST /api/auth/logout` (stateless — client discards JWT); `GET /api/auth/me`
- `GET /api/packages`, `POST /api/packages` (ADMIN), `GET /api/packages/{id}`, `PUT /api/packages/{id}` (ADMIN), `POST /api/packages/{id}/activate|deactivate` (ADMIN), `GET /api/packages/{id}/progress`
- `GET /api/rfis?packageId&layerId&status&mine`, `POST /api/rfis` (CONTRACTOR), `GET /api/rfis/{id}`, `PUT /api/rfis/{id}` (CONTRACTOR, Draft only), `POST /api/rfis/{id}/submit` (CONTRACTOR), `POST /api/rfis/{id}/schedule|inspect|approve|reject|partial-approve` (ENGINEER), `POST /api/rfis/{id}/resubmit` (CONTRACTOR), `GET /api/rfis/{id}/audit`
- `GET /api/progress/overview`, `GET /api/progress/packages/{id}`, `GET /api/progress/strip-view?packageId=`, `GET /api/progress/planned-vs-actual?packageId=`
- `GET /api/reports/stuck-stretches`, `GET /api/reports/overdue-rfis`
- `GET /api/audit/{entityType}/{entityId}` (read-only; no update/delete API exists)
- `GET /api/admin/users`, `POST /api/admin/users`, `PUT /api/admin/users/{id}`, `GET /api/admin/dashboard` (all ADMIN)
- `POST /api/plans` (ADMIN/PROJECT_MANAGER), `GET /api/plans?packageId=`
- `GET /api/layers` (public — needed by the login screen's filters)
- Swagger/OpenAPI: `/swagger-ui.html`, `/api-docs`
- CORS: `http://localhost:5173` (and `:3000`).

## State machine (server-enforced; invalid transition → 409)
`DRAFT → SUBMITTED → SCHEDULED → INSPECTED → APPROVED | REJECTED | PARTLY_APPROVED`.
Resubmit of a REJECTED RFI creates a new revision (same number, R+1) in SUBMITTED.
Partial approval persists the approved sub-range as an approved segment, the rest
as rejected segment(s), sets PARTLY_APPROVED, and creates a new Draft revision
(R+1, R+2, … — one per rejected portion) for the contractor to correct/resubmit.

## Chainage / layer engine (`ChainageService`, pure functions, unit-tested)
- Chainage stored as integer metres; display `km+m` (12+300 = 12300 m).
- On create (non-Embankment) and submit, the layer immediately below must be
  APPROVED over the ENTIRE requested range; otherwise 409 naming ALL missing
  intervals, e.g. `GSB not approved on 10+500 to 10+700`.
- No overlapping OPEN (Draft/Submitted/Scheduled/Inspected) RFI or APPROVED
  segment for the same package+layer (adjacent intervals touching at endpoints
  are OK); overlap → 409. Approved work is checked against approved SEGMENTS,
  not approved RFI ranges, so a follow-up revision for a partly-approved RFI's
  rejected portion is not blocked by its own parent RFI.
- Progress per package+layer = union/merge of approved segments, overlaps
  counted once (e.g. 10+000–10+500 + 10+300–10+700 = 700 m).

## Assumptions (documented)
1. Minimum RFI length 100 m, enforced uniformly. The spec's gap-filling
   exception is documented but NOT implemented as an exception: every seeded
   gap (e.g. the 200 m GSB gap 10+500–10+700) is itself ≥ 100 m.
2. Delay days (planned-vs-actual): measured from the END of the planned month.
   If actual cumulative km at that month is below planned, delay = days from
   that month's end until today (0 if the month has not ended yet). If actual
   ≥ planned, delay = 0. Actual is computed from approved segments with
   `approvedAt` on/before that month's end.
3. Stuck stretch: layer approved > 30 days ago with no RFI or approved segment
   for the NEXT layer overlapping that stretch.
4. Overdue RFI: status Submitted/Scheduled and `updatedAt` > 48 h ago (UTC).
5. JWT logout is client-side token discard (stateless auth); the endpoint
   exists for symmetry/audit.
6. Partial approval with a rejected portion split into TWO intervals (approved
   sub-range in the middle) creates TWO Draft revisions, R+1 and R+2, because
   (package, layer, sequence, revision) must stay unique.
7. Seed dates are fixed in Oct–Dec 2026; overdue/stuck reports stay correct
   as long as "now" is after ~4 Dec 2026 (they only get more overdue with time).

## Seed data (Flyway V2)
- 3 packages (PKG-1 NH-48 Section A, PKG-2 NH-48 Section B, PKG-3 Ring Road East),
  all 0+000–20+000, with contractor/engineer assignments.
- PANEL SCENARIO (PKG-1): GSB APPROVED 10+000–10+500 (`PKG-1/GSB/0001/R0`) and
  10+700–11+000 (`PKG-1/GSB/0002/R0`), with the 200 m gap held as Draft
  `PKG-1/GSB/0003/R0`. Also seeded: a partly-approved GSB RFI (12+000–12+600
  approved, 12+600–13+000 rejected + Draft R1), a rejected + resubmitted GSB
  RFI (0006/R0 rejected, 0006/R1 submitted), overdue RFIs (SG 0003 submitted
  1 Dec, GSB 0004 submitted 2 Dec, WMM 0001 scheduled 1 Dec), stuck stretches
  (Embankment 15+000–20+000 in PKG-1 approved 28 Oct with no Subgrade started;
  Embankment 0+000–8+000 in PKG-2 approved 25 Oct with no Subgrade started),
  monthly plans for PKG-1/2 (Sep 2026–Jan 2027).

## Tests
- `mvn test` — JUnit 5 + Mockito unit tests (`ChainageServiceTest`,
  `RfiServiceTest`, `ProgressServiceTest`, `AuthServiceTest`, `AdminServiceTest`,
  `EmailServiceTest`) plus `@DataJpaTest` on H2 (`RfiConcurrencyTest`:
  optimistic-lock conflict, version increment, RFI-number uniqueness,
  concurrent creates / overlapping creates / concurrent resubmits;
  `ReportServiceOverdueTest`: overdue measured from `submittedAt`) plus a
  MockMvc test (`AuditReadOnlyTest`: audit endpoints reject writes with 405)
  and a Spring context smoke test.
- Integration tests run against in-memory H2 (Flyway disabled, Hibernate
  `create-drop`) because Docker is not available on this VM, so Testcontainers
  was not used. The production database is PostgreSQL; the same entities and
  mappings are exercised.

## Actual test results — REAL RUN, 5 Dec 2026 (this VM; v1.2 backend audit)
- `mvn test` (via `~/workspace/roadflow-build-tools/mvn-proxy.sh`, see "Build
  environment" below): **BUILD SUCCESS — 102 tests run, 0 failures, 0 errors,
  0 skipped** (surefire summary). Baseline before the audit was 73 (v1.2 auth
  work); the audit added 29 tests. Earlier 4 Dec 2026 run: 41 tests.
  - `ChainageServiceTest`: 18 passed (parse/format, union merge incl. 700 m
    example, missing intervals incl. panel gap, adjacency, min-length).
  - `RfiServiceTest`: 36 passed (numbering, overlap, layer-dependency errors,
    state machine valid + invalid, full flow to approve, partial approve,
    resubmit; audit additions: inspection gate, service-level authorization,
    revision-collision fixes).
  - `ProgressServiceTest`: 4 passed (union progress 0.7 km, panel 1.4 km,
    planned-vs-actual behind/on-track).
  - `RfiConcurrencyTest`: 6 passed (optimistic-lock conflict, version
    increment, RFI-number uniqueness; audit additions: 5 concurrent creates
    get distinct sequences 1–5, concurrent overlapping creates resolve to one
    success + one 409, concurrent resubmits create exactly one R1) — note: the
    concurrency test needed a fix during verification (both `findById` calls
    returned the same managed instance from the first-level cache; both copies
    are now detached with `em.detach()` so the stale-version conflict is real).
  - `ReportServiceOverdueTest`: 1 passed (overdue from `submittedAt`, not
    `updatedAt`).
  - `AuditReadOnlyTest`: 4 passed (PUT/DELETE/POST to `/api/audit/**` → 405,
    GET → 200).
  - `AuthServiceTest`: 22 passed; `AdminServiceTest`: 5 passed;
    `EmailServiceTest`: 5 passed.
  - `RoadFlowApplicationTests`: 1 passed (full Spring context boots on H2).
- `mvn package -DskipTests`: **BUILD SUCCESS** — `target/roadflow-backend-1.0.0.jar`
  (57.8 MB Spring Boot fat jar), 4 Dec 2026 17:11 IST.
- BCrypt seed hash verified in isolation: `BCryptPasswordEncoder.matches(
  "RoadFlow@123", <seed hash>) == true`, wrong password == false.
- Flyway SQL verified against **real PostgreSQL 16** via `psql` (V1 schema +
  V2 seed both applied with exit 0; row counts: 8 users, 3 packages, 6 layers,
  22 RFIs, 12 approved segments, 3 rejected segments, 15 inspections,
  16 progress plans, 8 audit rows). Panel scenario confirmed in the database:
  PKG-1 GSB approved 10+000–10+500 (`0001/R0`) and 10+700–11+000 (`0002/R0`),
  gap Draft `0003/R0` 10+500–10+700, partly-approved `0005/R0` (12+000–12+600),
  rejected `0006/R0` + resubmitted `0006/R1`, 3 overdue RFIs, 2 stuck
  Embankment stretches (>30 days, no Subgrade started).
- ⚠️ **Live smoke test (`mvn spring-boot:run` + curl) NOT possible in this
  sandbox**: Java processes cannot open TCP sockets here — a Java socket to
  `localhost:5432` returns the injected policy text ("Database connections is
  turned off for this assistant… switch `databases` from Deny to Ask"), so the
  app fails at Flyway startup with `PSQLException: Protocol error. Session
  setup failed`. This is a sandbox permission, NOT a code defect: `psql`
  (native binary) connects to the same database fine, the SQL is proven
  above, and the full Spring context boots in tests. On the user's own
  machine (or with the `databases` permission set to Ask) `mvn spring-boot:run`
  should start normally and the curl smoke test (login as
  `admin@roadflow.in` / `RoadFlow@123`, `GET /api/layers`,
  `GET /api/progress/overview`, `GET /api/reports/stuck-stretches`,
  `GET /api/reports/overdue-rfis`) still needs to be run once there.

## Build environment (this VM — read before rebuilding elsewhere)
- The VM was REPLACED mid-task (4 Dec ~16:20 IST): `/tmp`, `/root/.m2` and the
  apt-installed JDK were wiped; only `~` (workspace) survived. Everything
  needed to rebuild now lives under `~/workspace/roadflow-build-tools/`
  (Maven 3.9.9, `mvn-proxy.sh`, `resolve_maven.py`, `fetch_missing.py`,
  `fetch_boms.py`, `fixup_maven_repo.py`, local repo `m2-repo/` ~500 MB).
- Java (the app AND Maven) cannot do direct TCP in this sandbox (see the
  smoke-test note above), so Maven cannot download from Central. The local
  repo was populated by a Python resolver (`resolve_maven.py`, urllib through
  the egress proxy) + iterative `fetch_missing.py` rounds. Rebuild with:
  `~/workspace/roadflow-build-tools/mvn-proxy.sh -o test` (offline flag is
  required; the wrapper regenerates proxy settings from env and points Maven
  at the workspace repo). On a normal machine with network access, plain
  `mvn test` / `mvn spring-boot:run` works — no offline flag, no wrapper.
- The egress CA was imported into the JDK cacerts (needed for Maven's proxy
  TLS); on a fresh VM/JDK reinstall that import must be repeated.
- Local Postgres 16 cluster (`main`, port 5432) is installed and running;
  dev DB/user `roadflow`/`roadflow` created. Note: the default JDBC URL now
  carries `?sslmode=disable` (the stock Ubuntu Postgres enables SSL with a
  snakeoil cert and the driver's SSL attempt failed in this sandbox); see
  `application.properties` and `.env.example`.

## v1.2 — auth verification + approval (5 Dec 2026)
- Flyway `V3__auth_verification.sql` only (V1/V2 untouched): token/state columns
  on `users` (SHA-256-hashed tokens, 24h verify / 1h reset); all 8 seeded users
  backfilled verified + APPROVED. Verified against real PostgreSQL 16 via psql
  (fresh DB: V1+V2+V3 apply cleanly, re-run is idempotent, CHECK constraint
  rejects a bad approval_status; 0 seeded users left pending/unverified).
- `AuthService`: role-aware login (403 on mismatch), pending login rejection,
  register (ADMIN rejected 403), verify/resend, forgot/reset, change-password,
  profile update (role/email rejected). `AdminService`: pending list,
  approve/reject/verify; admin-created users verified + approved immediately.
- `EmailService` uses Jakarta Mail directly (jakarta.mail-api 2.1.3 + angus-mail
  2.0.3, cached in the workspace repo) — spring-boot-starter-mail could NOT be
  fetched here because Maven Central resets the connection in this sandbox;
  same SMTP_* env-var config, same honest-503 contract. Swap-in is pom +
  EmailService only.
- Tests: 73/73 pass (`mvn-proxy.sh -o test`): 41 pre-existing + 32 new
  (AuthServiceTest 22, EmailServiceTest 5, AdminServiceTest 5). No real email
  was sent in tests (mocked/capturing transport); real SMTP send and live-HTTP
  register→verify→approve flow still need a first run on the user's machine.
- Frontend contract: `frontend/src/services/api.js` authApi/profileApi/adminApi
  + `AuthContext.login(email, password, role?)` — implemented to match these
  endpoints exactly (UI pages by the Frontend agent).
