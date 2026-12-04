# RoadFlow — CHANGELOG v1.2

**Date:** 5 December 2026
**Previous release:** v1.1 (4 Dec 2026 — CORS fix, live-verified on the user's Windows machine)
**What v1.2 is:** (1) login / signup with email verification + admin approval,
(2) a backend audit pass that found and fixed six real defects (A–F below),
(3) a small frontend fix (PARTIAL inspection option). No RFI workflow, chainage
engine, progress logic, ports or JWT implementation changed behaviour except
where listed under A–F.

---

## 1. Authentication & role management (new in v1.2)

### Backend

- **Flyway `V3__auth_verification.sql`** — the ONLY new migration. V1 and V2
  are byte-identical to v1.1 (verified by `diff` against the v1.1 ZIP).
  `users` gains 8 columns: `email_verified` (BOOLEAN, default FALSE),
  `approval_status` (VARCHAR, `PENDING`/`APPROVED`/`REJECTED`, default
  `PENDING`), `approved_by` / `approved_at`, `verification_token` /
  `verification_token_expiry` (24 h), `reset_token` / `reset_token_expiry`
  (1 h), plus indexes on the two token columns and on `approval_status`.
  Tokens are stored as **SHA-256 hashes**, never raw, and are cleared on
  use/expiry. Tokens live as columns on `users`, not a separate table: at
  most one live token of each kind exists per user, so a table would add a
  join and a cleanup job for no benefit. The 8 seeded users are backfilled
  `email_verified=TRUE, approval_status='APPROVED'`, so every demo account
  keeps working with no verification/approval step.
- **Login** `POST /api/auth/login {email, password, role?}` — `role`, when
  supplied, must equal the account's real role, otherwise **403**
  `This account is registered as ENGINEER, not CONTRACTOR`. Login is also
  rejected 403 while the account is unverified ("Email not verified yet…")
  or unapproved ("awaiting admin approval") / rejected. No-role login is
  unchanged for the seeded accounts.
- **Registration** `POST /api/auth/register` — matching passwords, unique
  email, BCrypt hash; new accounts are `PENDING` + unverified and get **no
  token and no protected access** until BOTH email-verified AND
  admin-approved.
  - **ADMIN self-registration is REJECTED with 403 (deliberate choice).**
    Admin accounts can only be created by an existing admin
    (`POST /api/admin/users`, verified + approved immediately). The
    alternative — letting anyone register as PENDING-admin and relying on
    approval — was not used: a pending admin row is a privilege-escalation
    footgun if any approval path is ever misconfigured, and the simplest
    safe rule is "admins are created by admins".
- **Email verification:** `GET /api/auth/verify?token=…` (24 h),
  `POST /api/auth/resend-verification` (regenerates the token).
- **Forgot/reset password:** `POST /api/auth/forgot-password` always returns
  the same generic reply (no email enumeration; a 1 h link is mailed only
  when the account exists), `POST /api/auth/reset-password`
  `{token, newPassword, confirmPassword}`.
- **Change password:** `POST /api/auth/change-password` (old password
  validated). **Profile:** `GET/PUT /api/profile/me` — own record only,
  `fullName`/`company` editable; `role`/`email` in the body are rejected 400.
- **Admin approval:** `GET /api/admin/pending-users`,
  `POST /api/admin/users/{id}/approve` / `/reject` (records approver +
  time), `POST /api/admin/users/{id}/verify` (manual verification fallback
  when the user cannot use the emailed link).
- **SMTP (env vars only):** `SMTP_HOST`, `SMTP_PORT` (587), `SMTP_USERNAME`,
  `SMTP_PASSWORD`, `SMTP_FROM` — `MAIL_*` aliases work for each;
  `FRONTEND_URL` (default `http://localhost:4000`) builds the `/verify`
  and `/reset-password` links. See `.env.example` (project root and
  `backend/`). When SMTP is unconfigured or a send fails,
  registration/resend return an **honest 503** — never a faked success; the
  account stays unverified and can be re-sent or admin-verified.
  (Forgot-password is the one deliberate exception: it always returns the
  generic reply, so a 503 there would leak whether the account exists; the
  failure is logged server-side.)
- **Mail implementation deviation (documented):** `EmailService` uses
  **Jakarta Mail directly** (the API Spring Mail wraps) with the
  `jakarta.mail-api` + Angus Mail jars, NOT `spring-boot-starter-mail` —
  Maven Central is unreachable from the build sandbox (connection reset on
  every new-artifact download), so the starter cannot be fetched there.
  Same env-var config, same 503 contract; swapping in the starter later is
  a contained change (pom + `EmailService` only). No real email was sent
  during verification — tests use a mocked transport.

### Frontend

- **Login rewritten** (`pages/Login.jsx`): role-card picker (Contractor /
  Engineer / Project Manager / Admin) — the chosen role is sent with the
  login so a role mismatch is caught and shown verbatim; backend error
  messages (role mismatch / pending account) are displayed as-is, with a
  "Resend verification email" button when the account is unverified.
  **The demo password `RoadFlow@123` is no longer shown anywhere on the
  login page** (v1.1 displayed it). There are no one-click demo-account
  buttons in v1.2: pick a role, then type the account email + password
  (demo accounts are listed in `README.md` §11). The old v1.1 login
  screenshot (`files/screenshots/01-login-page.png`) therefore shows the
  superseded login UI — it is still a real screenshot, of v1.1.
- **New pages:** `Register.jsx`, `ForgotPassword.jsx`,
  `ResetPassword.jsx`, `VerifyEmail.jsx`, `Profile.jsx`; shared
  `components/AuthShell.jsx`; `utils/roles.js` (shared role cards/labels).
- **Admin panel** (`pages/Admin.jsx`): pending-users section (list, approve,
  reject, manual verify) backed by the new admin endpoints.
- **API client / context / routing:** `services/api.js` (auth, profile,
  admin endpoints), `context/AuthContext.jsx`, `App.jsx` (routes
  `/register`, `/forgot-password`, `/reset-password`, `/verify`,
  `/profile`), `components/Layout.jsx`.
- **v1.2 final fix (this pass):** the inspection-result dropdown in
  `pages/RfiDetail.jsx` now offers **PARTIAL** in addition to PASS/FAIL
  (`PARTIAL — partly meets spec (partial approval possible)`). The backend
  and seed data already supported PARTIAL; only the dropdown was missing
  it. One option added, no other change; frontend rebuilt after.

---

## 2. Backend audit — per-item verdicts (A–F)

Audited against the v1.2 code as built by the auth agent; every fix is
covered by tests in the 102-test suite.

| # | Item | Verdict |
|---|---|---|
| A | Inspection gate on approve / partial-approve | **CONFIRMED + fixed.** `approve()` now requires the latest inspection to be PASS; `partialApprove()` requires PASS or PARTIAL; `inspect()` requires an explicit result in `{PASS, FAIL, PARTIAL}` (missing/invalid → 400, lowercase normalised). A FAIL inspection can no longer be approved or partly approved. |
| B | Service-level package/role authorization | **CONFIRMED + fixed.** Authorization is now enforced in `RfiService` via `PackageAssignmentRepository`, not only at the controller role level: a contractor must hold a package assignment AND be the RFI creator for edit/submit/resubmit; an engineer must be the RFI assignee or hold an ENGINEER assignment on the package; list/get are scoped to the caller's packages. |
| C | Concurrent overlap / sequence race | **CONFIRMED + fixed.** Package-row `FOR UPDATE` lock (`SELECT … FOR UPDATE`) is taken before the overlap/sequence checks in create/update/submit/resubmit; resubmit re-looks-up the parent after locking. Concurrency tests: 5 concurrent creates get distinct sequence numbers 1–5; concurrent overlapping creates resolve to exactly one success + one 409; concurrent resubmits create exactly one R1. |
| D | Progress double-counting / revision collision | **Progress double-counting: CONFIRMED no fix needed** — progress is computed from approved segments only (union, overlaps merged once). **Revision collision: CONFIRMED + fixed** — revision allocation now uses `maxRevision + 1` instead of `parent.revision + 1`, so a partial-approve follow-up never collides with an existing revision (resubmit-when-R1-exists creates R2). |
| E | Overdue RFIs measured from `updatedAt` | **CONFIRMED + fixed.** Overdue now uses `submittedAt`, NOT `updatedAt` — no schema change needed, the column already existed. Scheduling the inspection or any other edit no longer resets the 48 h clock. Test: submitted-50h/edited-1h is overdue; submitted-1h/edited-50h is not; scheduled-1h-ago but submitted-49h-ago is overdue. |
| F | Audit log writable via repository | **CONFIRMED + hardened.** `AuditLogRepository` now extends the plain `Repository` marker (not `JpaRepository`): only `save` + the two read finders exist, so no update/delete methods exist on the audit API at all. A wrong-method call now returns **405** via `GlobalExceptionHandler` (verified by MockMvc: PUT/DELETE/POST to `/api/audit/**` → 405, GET still 200). |

**Audit observations carried forward (not fixed, by design):**

- `ReportController` has no `@PreAuthorize` — left as-is. Its two endpoints
  (`/stuck-stretches`, `/overdue-rfis`) are authenticated-only and read-only
  reporting endpoints; adding a role restriction is a one-line change if the
  panel wants it, but it was not part of the audit scope and no behaviour
  depends on it. Documented here so it is a known decision, not an oversight.
- The audit agent's **optional V3 SQL was NOT applied**: a `btree_gist`
  exclusion constraint and a `parent_rfi_id` column were considered and
  **deferred** — the package-row `FOR UPDATE` lock + concurrency tests
  (item C) already close the race at the service level, and adding a GiST
  exclusion constraint would require the `btree_gist` extension plus a
  schema change with no failing test behind it. Revisit only if a
  concurrent-overlap failure is ever observed in production use.

---

## 3. Files changed vs v1.1

(Verified by `diff -rq` of the v1.1 ZIP contents against this checkout,
excluding `node_modules/`, `target/`, `dist/`.)

### New files

- `backend/src/main/resources/db/migration/V3__auth_verification.sql`
- `backend/src/main/java/com/roadflow/controller/ProfileController.java`
- `backend/src/main/java/com/roadflow/service/EmailService.java`
- `backend/src/main/java/com/roadflow/model/ApprovalStatus.java`
- `backend/src/main/java/com/roadflow/dto/RegisterRequest.java`
- `backend/src/main/java/com/roadflow/dto/ResendVerificationRequest.java`
- `backend/src/main/java/com/roadflow/dto/ResetPasswordRequest.java`
- `backend/src/main/java/com/roadflow/dto/ForgotPasswordRequest.java`
- `backend/src/main/java/com/roadflow/dto/ChangePasswordRequest.java`
- `backend/src/main/java/com/roadflow/dto/UpdateProfileRequest.java`
- `backend/src/test/java/com/roadflow/service/AuthServiceTest.java` (22 tests)
- `backend/src/test/java/com/roadflow/service/AdminServiceTest.java` (5 tests)
- `backend/src/test/java/com/roadflow/service/EmailServiceTest.java` (5 tests)
- `backend/src/test/java/com/roadflow/service/ReportServiceOverdueTest.java` (1 test)
- `backend/src/test/java/com/roadflow/AuditReadOnlyTest.java` (4 tests)
- `frontend/src/components/AuthShell.jsx`
- `frontend/src/pages/Register.jsx`, `ForgotPassword.jsx`,
  `ResetPassword.jsx`, `VerifyEmail.jsx`, `Profile.jsx`
- `frontend/src/utils/roles.js`
- `backend/.env.example`
- `CHANGELOG_V1.2.md`, `TESTING_REPORT_V1.2.md` (this release)

### Modified files

- `README.md` (§1 status, §4 auth row, §7 overdue rule, §8 API table,
  §9/§13 test counts, §15 limitations, §16 auth section, project structure)
- `backend/BACKEND_NOTES.md` (102-test results, new test classes)
- `frontend/FRONTEND_NOTES.md` (v1.2 auth pages + PARTIAL dropdown note)
- `backend/pom.xml` (Jakarta Mail API + Angus Mail deps, with the
  starter-mail deviation documented in a comment)
- `backend/src/main/resources/application.properties` (SMTP env vars,
  `FRONTEND_URL`, mail settings)
- `backend/src/main/java/com/roadflow/config/SecurityConfig.java`
  (public auth endpoints, `/api/admin/**` ADMIN-only; CORS
  `http://localhost:*` / `http://127.0.0.1:*` unchanged from v1.1)
- `backend/src/main/java/com/roadflow/controller/AuthController.java`
  (register/verify/resend/forgot/reset/change-password; role-aware login)
- `backend/src/main/java/com/roadflow/controller/AdminController.java`
  (pending-users, approve/reject/verify)
- `backend/src/main/java/com/roadflow/controller/RfiController.java`
  (audit-driven service changes surfaced)
- `backend/src/main/java/com/roadflow/dto/LoginRequest.java` (optional role),
  `UserDto.java`, `OverdueRfiDto.java`
- `backend/src/main/java/com/roadflow/model/User.java` (V3 fields)
- `backend/src/main/java/com/roadflow/exception/ApiException.java`,
  `GlobalExceptionHandler.java` (405 for wrong-method audit calls)
- `backend/src/main/java/com/roadflow/repository/AuditLogRepository.java`
  (narrowed to `Repository` marker),
  `PackageAssignmentRepository.java`, `PackageRepository.java`
  (FOR UPDATE lock), `RfiRepository.java`, `UserRepository.java`
- `backend/src/main/java/com/roadflow/service/AuthService.java`,
  `AdminService.java`, `RfiService.java` (A–E fixes), `ReportService.java`
  (overdue from `submittedAt`)
- `backend/src/test/java/com/roadflow/service/RfiServiceTest.java`,
  `RfiConcurrencyTest.java` (audit additions; suite grew 73 → 102)
- `docker-compose.yml` (SMTP_* / FRONTEND_URL passed to backend; ports
  unchanged: frontend `4000:80`, backend `8081:8080`)
- `frontend/src/App.jsx`, `components/Layout.jsx`,
  `context/AuthContext.jsx`, `services/api.js`, `pages/Admin.jsx`,
  `pages/Login.jsx`, `pages/RfiDetail.jsx` (PARTIAL option, this pass)
- `.env.example` (SMTP section)
- `docs/DEMO_RECORDING_SCRIPT.md` (v1.2: auth walkthrough, ports, counts)

### Unchanged (verified)

- `backend/src/main/resources/db/migration/V1__schema.sql` — identical to v1.1
- `backend/src/main/resources/db/migration/V2__seed.sql` — identical to v1.1
- `docker-compose.yml` ports: frontend `4000:80`, backend `8081:8080`
- `SecurityConfig.java` CORS: `http://localhost:*`, `http://127.0.0.1:*`
- `frontend/src/pages/Dashboard.jsx`, `RfiList.jsx`, `RfiCreate.jsx`,
  `RfiEdit.jsx`, `Packages.jsx`, `PackageDetail.jsx`, `StripView.jsx`,
  `PlannedVsActual.jsx`, `Reports.jsx` — untouched in v1.2
- `files/RoadFlow_Project_Demo.mp4` — unchanged preview (see §4)

---

## 4. Known limitations carried into v1.2

- **Not live-verified in this sandbox:** no live backend boot, no Docker
  run, no real SMTP send, no live HTTP login of a freshly registered
  account, no live click-through of the new auth pages. See
  `TESTING_REPORT_V1.2.md` for exactly what was and was not run, and the
  first-run checks for the user's Windows machine (where v1.1 was already
  live-verified).
- **Login screenshot is v1.1 UI:** `files/screenshots/01-login-page.png`
  shows the v1.1 login page (demo buttons + visible password). The v1.2
  login page (role cards, no visible password, no one-click demo buttons)
  has no screenshot yet — capture on first run; do not present the old
  screenshot as the current UI.
- **Preview video unchanged:** `files/RoadFlow_Project_Demo.mp4` is still
  the preview assembled from real screenshots/diagrams, labelled as such
  on its first title card. A live re-recording needs the running stack and
  cannot be made in this VM; the updated script is in
  `docs/DEMO_RECORDING_SCRIPT.md`.
- **ReportController has no `@PreAuthorize`** (see §2, carried forward).
- **Chunk-size warning** in the frontend build (> 500 kB, Recharts) —
  cosmetic, unchanged from v1.1.

---

## 5. v1.2.1 — Auth UI polish only (5 Dec 2026)

UI-only change; **no backend, migration, database, API, or auth-logic change**.
Seeded users, credentials, approval workflow, SMTP verification, forgot/
change password, profile, and all RFI logic are untouched.

- `frontend/src/pages/Register.jsx` — "Create Admin Account" card removed.
  Role selection now offers only Contractor, Engineer, Project Manager
  (`REGISTER_ROLES = ROLE_CARDS.filter(r => r.value !== 'ADMIN')`); the
  shared `ROLE_CARDS` (including Admin) is unchanged, so Admin login is
  unaffected. Removed the now-unreachable admin-specific notices from the
  register form/outcome views. Registration forms restyled: password and
  confirm-password side by side on wider screens, helper text under each,
  same fields, same validation rules, same `authApi.register` call.
- `frontend/src/pages/Login.jsx` — split-screen layout and branding kept.
  Brand panel: the three stat mini-cards replaced by a quiet definition
  list (value + description, hairline dividers); role picker changed from
  a 2-column icon-card grid to a single-column bordered list of rows
  (icon, label, description, chevron). Inputs/buttons use `rounded-md`
  and a softer teal focus ring. All login logic, handlers, and API calls
  unchanged.
- `frontend/src/components/AuthShell.jsx` — card `rounded-2xl/shadow-pop`
  → `rounded-md` with a subtle border and `shadow-card`; same change to
  the shared input/label/button classes used by the register, forgot,
  reset, and verify screens.

Verification (5 Dec 2026): `npm run build` passes (2,269 modules,
9.36 s; only the pre-existing Recharts chunk-size warning). Grep checks:
no "Create Admin Account" string remains in `frontend/src/`; Login still
renders all four roles via `ROLE_CARDS` (Admin included in
`src/utils/roles.js`, untouched); all three registration forms still call
the same register endpoint with the same payload. Not live-verified in
this sandbox (no Docker run / browser click-through here); first-run
check on the user's machine: open /register (3 cards only), open /login
(4 roles incl. Admin), register a Contractor account.

## v1.2.2 — Login left panel, minimal (5 Dec 2026)
- UI-only, one file: `frontend/src/pages/Login.jsx` (`BrandPanel` only).
- Left panel now contains only the teal RoadFlow logo + "RoadFlow" name (horizontal, upper-left) and the tagline "Every stretch. Every layer. On track." on the dark navy background. Removed from this panel only: "RFI Workflow & Layer-wise Progress", "Road construction, inspected stretch by stretch", "Every layer, every chainage, one source of truth.", the descriptive paragraph, the 6 / km+m / Live stats, and the bottom assignment text.
- Right-side login panel, role cards, forms, signup, backend, auth, SMTP, DB and all other functionality untouched. Frontend build passes.

## v1.2.3 — Login left panel balance (5 Dec 2026)
- UI-only, one file: `frontend/src/pages/Login.jsx` (`BrandPanel` only).
- Logo/name made slightly bigger and more prominent at the top (12x12 teal logo, xl name, aligned row); tagline moved to the bottom of the panel via justify-between, set in three balanced lines ("Every stretch." / "Every layer." / "On track." — last line in teal) at 2rem. No extra text, stats, illustrations or decorations added; navy background and branding unchanged.
- Right-side login panel, signup, backend, auth, SMTP, DB and all other functionality untouched. Frontend build passes.

## v1.2.4 — Login page restyle, centered workspace layout (5 Dec 2026)
- UI-only, one file: `frontend/src/pages/Login.jsx`. Split-screen layout and left branding panel removed entirely.
- New centered layout: full-page off-white (#F7F9FC) background, RoadFlow logo + name centered near the top, heading "Welcome to RoadFlow", subtitle "Select your workspace to continue.", four role options in a balanced 2x2 grid (subtle borders, restrained teal accents, single-column stack on mobile), Create Account link below the roles.
- Functionality unchanged: same role-selection flow, same login submit/resend/error handling, same API calls, Admin login preserved, Create Account destination unchanged. No other page, global style, backend, DB or auth logic touched. Frontend build passes.
