# RoadFlow — TESTING REPORT v1.2

**Date:** 5 December 2026 (all runs below were executed on this date, in this VM)
**Release:** v1.2 — auth (email verification + admin approval) + backend audit fixes (A–F)
**Previous verified baseline:** v1.1, 4 Dec 2026 — 41/41 tests, frontend build 2262 modules,
Flyway V1+V2 on real PostgreSQL 16, live-verified on the user's Windows machine (CORS fix).

> Every number in this report comes from a command actually run by the
> verification agent on 5 Dec 2026. Nothing here is copied from an earlier
> agent's handoff without re-running it. Where something could NOT be run,
> it is listed under "Not verified live" with the reason — no result is
> invented.

---

## 1. Backend test suite — `mvn test` — 102/102 PASS

Command: `~/workspace/roadflow-build-tools/mvn-proxy.sh -o test`
in `roadflow/backend` (plain `mvn` was not used: the sandbox has no Maven
Central access, so the offline proxy wrapper + repaired local repo is the
working route; it succeeded first time, no repo repair was needed in this
pass). Exit code 0, **BUILD SUCCESS, 43.3 s**.

| Test class | Tests | Failures | Errors | Skipped | What it covers |
|---|---|---|---|---|---|
| `ChainageServiceTest` | 18 | 0 | 0 | 0 | parse/format, union merge (700 m example), missing intervals incl. panel gap, adjacency, min-length |
| `RfiServiceTest` | 36 | 0 | 0 | 0 | numbering, overlap, layer-dependency errors, state machine valid + invalid, full flow to approve, partial approve, resubmit; audit additions: inspection gate (approve/partial-approve blocked after FAIL, PARTIAL flow, invalid/missing result rejected), service-level authorization (unassigned contractor/engineer → 403, non-creator → 403), revision-collision fixes (resubmit R2, partial-approve follow-up skips existing revision) |
| `ProgressServiceTest` | 4 | 0 | 0 | 0 | union progress 0.7 km, panel 1.4 km, planned-vs-actual behind/on-track |
| `RfiConcurrencyTest` (`@DataJpaTest`, H2) | 6 | 0 | 0 | 0 | optimistic-lock conflict, version increment, RFI-number uniqueness, 5 concurrent creates → distinct sequences 1–5, concurrent overlapping creates → exactly one success + one 409, concurrent resubmits → exactly one R1 |
| `ReportServiceOverdueTest` (`@DataJpaTest`, H2) | 1 | 0 | 0 | 0 | overdue measured from `submittedAt`, not `updatedAt` (submitted-50h/edited-1h overdue; submitted-1h/edited-50h not; scheduled-1h-ago but submitted-49h-ago overdue) |
| `AuditReadOnlyTest` (MockMvc) | 4 | 0 | 0 | 0 | PUT/DELETE/POST to `/api/audit/**` → 405, GET still 200 |
| `AuthServiceTest` | 22 | 0 | 0 | 0 | seeded login (no role + correct role), role-mismatch 403 with exact message, pending-unverified / pending-unapproved / rejected login rejected, registration (PENDING + unverified, duplicate 409, mismatched passwords 400, ADMIN rejected 403), verify via emailed token, expired/invalid token rejected, resend, forgot→reset via emailed token, generic reply for unknown email, change-password old-password check, profile role/email rejection + name/company edit |
| `AdminServiceTest` | 5 | 0 | 0 | 0 | pending list, approve/reject with decider + timestamp, manual verify (does not auto-approve), admin-created user verified + approved immediately |
| `EmailServiceTest` | 5 | 0 | 0 | 0 | verification/reset messages contain the `/verify` / `/reset-password` links with the token; unconfigured SMTP and send failure both return honest 503 (mocked transport — no real email sent) |
| `RoadFlowApplicationTests` (context smoke) | 1 | 0 | 0 | 0 | full Spring context boots |
| **Total** | **102** | **0** | **0** | **0** | **BUILD SUCCESS** |

**Coverage check against the required cases (all present, no new tests added):**
seeded login ✓, role-mismatch ✓, registration / ADMIN-not-granted ✓, approval
gate (pending-unverified, pending-unapproved, rejected) ✓, forgot/change
password ✓, FAIL-blocks-approve ✓, overdue-from-`submittedAt` ✓, concurrent
overlap ✓, audit read-only ✓. No genuine gap was found, so **no test was
added in this pass** — the suite already covered every listed case. (The
"73/73" figure in the auth agent's handoff was its intermediate count before
the audit agent added 29 tests; the final suite is 102.)

**Notes:**
- Tests run against embedded H2 with Flyway disabled
  (`spring.flyway.enabled=false` in the smoke test) and Hibernate
  `create-drop` — see §3 for the separate real-PostgreSQL migration check.
- The `SQL Error: 23505` line in the log is inside `RfiConcurrencyTest`,
  which deliberately triggers the duplicate-number conflict; the test passes.

---

## 2. Frontend production build — `npm run build` — PASS

Command: `npm run build` in `roadflow/frontend` (after adding the PARTIAL
option to `RfiDetail.jsx`). Exit code 0.

- **2269 modules transformed**, built in **10.19 s**
- `dist/index.html` 0.62 kB (gzip 0.40 kB)
- `dist/assets/index-SJT4tczZ.css` 26.70 kB (gzip 5.29 kB)
- `dist/assets/index-Dk6A0dk7.js` 834.60 kB (gzip 231.17 kB)
- Only warning: chunk > 500 kB after minification (Recharts) — cosmetic,
  unchanged from v1.1 (v1.1: 2262 modules, JS 797.00 kB, gzip 224.53 kB).
  The +7 modules / +37 kB are the five new auth pages + AuthShell + roles.js.

---

## 3. Database — Flyway V1+V2+V3 on fresh real PostgreSQL 16 — PASS

PostgreSQL 16 is installed in this VM and `psql` connects fine. A fresh
database was created, the three migration files applied in order with
`psql -v ON_ERROR_STOP=1`, then row counts queried, then the database
dropped (no persistent state left behind).

- **Apply exit code: 0** — V1 + V2 + V3, no errors.
- **Seed counts (fresh DB):**

| Table | Rows |
|---|---|
| users | 8 |
| packages | 3 |
| layers | 6 |
| rfis | 22 |
| approved_segments | 12 |
| rejected_segments | 3 |
| inspections | 15 |
| progress_plans | 16 |
| audit_logs | 8 |
| users verified + approved | 8 / 8 |

- **V3 columns present on `users`:** `email_verified`, `approval_status`,
  `approved_by`, `approved_at`, `verification_token`,
  `verification_token_expiry`, `reset_token`, `reset_token_expiry`
  (confirmed via `information_schema`).
- **V1/V2 unedited:** `diff` of both files against the v1.1 ZIP contents —
  identical, no differences.
- **V1/V2 seed data unchanged:** counts match the v1.1 verified run exactly.

### Flyway-managed boot — attempted, blocked by sandbox (not a code defect)

The Flyway **library** was also exercised directly (Flyway 10.10.0 from the
local Maven repo, `Flyway.configure().load().migrate()` against a fresh
PostgreSQL 16 database): it fails before any SQL runs with
`PSQLException: Protocol error. Session setup failed` — the sandbox
intercepts Java processes' database-protocol traffic. The same failure was
seen at v1.0/v1.1 for the Spring Boot startup path, while `psql` and Python
connect to the same database fine. This is why the migration is verified
here via `psql` (the SQL itself, in order, on real PostgreSQL 16) and the
**Flyway-managed boot remains a first-run check on the user's Windows
machine**, where v1.1 already booted via `docker compose up --build`.

---

## 4. Static checks — PASS

- **CORS:** `SecurityConfig.java` still allows
  `http://localhost:*` and `http://127.0.0.1:*` (v1.1 fix intact).
- **Compose ports:** frontend `4000:80`, backend `8081:8080` (unchanged).
- **Auth endpoints present** (grep of controllers): `POST /api/auth/login`,
  `/logout`, `GET /api/auth/me`, `POST /api/auth/register`,
  `GET /api/auth/verify`, `POST /api/auth/resend-verification`,
  `/forgot-password`, `/reset-password`, `/change-password`;
  `GET /api/admin/pending-users`, `POST /api/admin/users/{id}/approve|reject|verify`;
  `GET/PUT /api/profile/me`.
- **Audit hardening present:** `AuditLogRepository` extends the plain
  `Repository` marker with only `save` + two read finders.
- **Inspection gate present:** `RfiService` requires PASS for approve,
  PASS/PARTIAL for partial-approve, explicit result in
  `{PASS, FAIL, PARTIAL}` for inspect; package-row `FOR UPDATE` lock
  present in `PackageRepository`; overdue uses `submittedAt` in
  `ReportService`.
- **Login page:** no visible `RoadFlow@123` anywhere in `Login.jsx` or
  `roles.js`; role cards select a role, then email + password are typed
  (no one-click demo-account buttons in v1.2 — the frontend agent's
  handoff wording on this point was inaccurate and is corrected here).
- **ZIP:** rebuilt from `roadflow/` (see §6), `unzip -t` clean.

---

## 5. What was NOT verified live here

1. **Live backend boot / HTTP end-to-end** — Java→Postgres traffic is
   sandbox-blocked (see §3). No login, RFI lifecycle, report or progress
   call was exercised over HTTP; no JWT was issued in this VM. The new
   auth flow (register → verify link → admin approve → login) is covered
   by 22 `AuthServiceTest` + 5 `AdminServiceTest` + 5 `EmailServiceTest`
   unit/integration tests, but **not** by a live browser + backend run.
2. **Docker** — Docker is not installed in this VM; `docker compose
   up --build` was not run. Compose file, Dockerfiles and nginx config
   were review-checked only (same as v1.0/v1.1).
3. **Real SMTP email** — no SMTP credentials in this VM and no MailHog
   (needs Docker). No verification or reset email was actually sent; the
   503-on-unconfigured/failure contract is verified with a mocked
   transport only.
4. **Frontend in a real browser against a live backend** — the new auth
   pages (Register / Verify / Forgot / Reset / Profile) and the Admin
   pending-users section were build-verified only, never clicked through.
   The v1.2 login page has **no screenshot yet**; the only screenshot in
   the delivery (`01-login-page.png`) shows the v1.1 login UI.
5. **Flyway-managed boot migration** — see §3; SQL proven via `psql`.
6. **Preview video** — `RoadFlow_Project_Demo.mp4` is unchanged from v1.1:
   a preview assembled from real screenshots/diagrams, labelled as such
   on its first title card. A live re-recording needs the running stack;
   the updated script is `docs/DEMO_RECORDING_SCRIPT.md`.

---

## 6. Packaging

- `files/RoadFlow_Complete_Project.zip` rebuilt from `roadflow/` with
  `zip -r`, excluding `node_modules/`, `target/`, `dist/`, `.git`, secrets
  (non-example `.env` files); includes `.env.example` (root + `backend/`),
  `CHANGELOG_V1.2.md`, `TESTING_REPORT_V1.2.md`.
- Verified with `unzip -t` (no errors) + file count (recorded in the
  delivery report to the parent agent).
- `CHANGELOG_V1.2.md` and `TESTING_REPORT_V1.2.md` also copied to `files/`.
- No real secrets in the ZIP: only `.env.example` files with dev
  placeholders; the JWT secret in `docker-compose.yml` /
  `application.properties` is the documented dev placeholder.

---

## 7. First-run checks for v1.2 (user's Windows machine, where v1.1 was live-verified)

In the project folder (the v1.1 folder, replacing its contents with the v1.2 ZIP):

```powershell
docker compose down
docker compose up --build
```

Wait for `Started RoadFlowApplication` in the backend logs, then:

1. **Flyway boot:** backend log shows V1, V2, V3 applied (or "already
   applied" if the volume was kept — for a clean check use
   `docker compose down -v` first, which re-seeds).
2. **Seeded login still works:** open http://localhost:4000, pick the
   Project Manager role card, sign in as `pm@roadflow.in` / `RoadFlow@123`
   — dashboard loads with PKG-1 GSB 1.4 km approved.
3. **Role mismatch:** sign in as `eng1@roadflow.in` while the Contractor
   role card is selected — expect the 403 message naming the real role.
4. **Registration flow (no SMTP):** register a new Contractor account →
   expect the "check your email" screen; the account cannot log in yet.
   As admin, open the Admin panel → pending users → **Verify** then
   **Approve** → the new account can now log in.
5. **Registration flow (with SMTP):** set `SMTP_*` in `roadflow/.env`
   (Gmail app password — see `README.md` §16), re-register, click the
   emailed verification link, get admin approval, log in.
6. **Forgot password:** request a reset for a seeded account, use the
   emailed link, set a new password, log in with it (then set it back to
   `RoadFlow@123` if the demo accounts should stay standard).
7. **PARTIAL inspection:** as `eng1@roadflow.in`, inspect any SCHEDULED RFI
   and confirm PARTIAL is offered; partial-approve after a PARTIAL
   inspection works; approve after a FAIL inspection is refused.
8. **Panel scenario (unchanged):** WMM RFI over 10+000–11+000 is refused
   with `GSB not approved on 10+500 to 10+700`; reports still show
   3 overdue RFIs / 2 stuck stretches.
9. **Capture the missing screenshots:** v1.2 login page (role cards),
   Register, Admin pending-users, Profile — add as
   `files/screenshots/02-…` onwards and replace the v1.1 login screenshot
   in the deck; then re-record the demo video with
   `docs/DEMO_RECORDING_SCRIPT.md`.
