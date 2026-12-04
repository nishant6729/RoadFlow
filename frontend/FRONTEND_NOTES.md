# RoadFlow Frontend — Notes

React + Vite + plain JavaScript (no TypeScript), Tailwind CSS 3, React Router 6,
Axios, Recharts, lucide-react, react-hot-toast. No mock data — every screen reads
from the Spring Boot API at `http://localhost:8080` (via the Vite dev proxy).

## How to run

```bash
cd roadflow/frontend
npm install
npm run dev        # http://localhost:5173 — /api proxied to http://localhost:8080
npm run build      # production build into dist/
npm run preview    # serve the production build
```

`.env.example` documents `VITE_API_URL` (leave empty to use the proxy).

## Pages built

| Route | Page | Who |
|---|---|---|
| `/login` | Branded login + 4 demo-account one-click fill buttons (all password `RoadFlow@123`) | Public |
| `/dashboard` | Role dashboards: Contractor (own RFIs, pending/approved/rejected), Engineer (assigned, pending inspections, overdue), PM (overall + layer-wise progress, planned-vs-actual chart, stuck stretches), Admin (users/packages/RFIs, overdue) + submission trend + status mix charts | All roles |
| `/rfis` | RFI list — search, package/layer/status filters, mine-only toggle, pagination | All roles |
| `/rfis/new` | Create RFI — package, layer (from API), chainage from/to in km+m with inline parse + range validation and live length preview | Contractor / PM / Admin |
| `/rfis/:id` | RFI detail — status timeline, key dates, approved segments on the stretch, audit history, role+status-gated actions (submit, schedule, inspect with PASS/FAIL, approve, reject with reason, partial-approve, resubmit, edit draft) | All roles |
| `/rfis/:id/edit` | Edit a DRAFT RFI | Contractor / Admin |
| `/strip-view` | Chainage strip view — horizontal chainage axis, vertical layers, coloured segments (approved green, inspection amber/blue, rejected red, draft grey), package/layer filters, legend, click a segment → its RFIs | All roles |
| `/planned-vs-actual` | Planned vs Actual — cumulative line chart, monthly bar chart, per-layer table (variance km, delay days, ON_TRACK/BEHIND/AHEAD), plan upload form (package, layer, month YYYY-MM, planned cumulative km) | PM / Engineer / Admin |
| `/reports` | Stuck stretches + overdue RFIs tabs, client-side package/layer filters | PM / Engineer / Admin |
| `/packages` | Package cards with overall progress; admin create/edit/activate/deactivate | All (admin manages) |
| `/packages/:id` | Package detail — overall progress, per-layer progress, RFIs on the package | All roles |
| `/admin` | User management (create/edit/activate, counts by role) + layer configuration view (ordered Embankment → BC) | Admin |
| `/access-denied`, `*` | Access denied / 404 pages | — |

## Key files

- `src/services/api.js` — Axios instance (JWT from `localStorage`, 401 → logout + redirect to login, `{success, data, message}` envelope unwrapped defensively, backend error text surfaced verbatim), plus `authApi`, `packageApi`, `rfiApi`, `progressApi`, `reportApi`, `auditApi`, `adminApi`, `planApi`, `layerApi` (with cached `getLayersCached()`).
- `src/context/AuthContext.jsx` — auth state, login/logout, role normalisation (`ADMIN` / `PROJECT_MANAGER` / `ENGINEER` / `CONTRACTOR`), layer order constant.
- `src/hooks/useLayers.js` — loads `GET /api/layers` once (cached), falls back to the standard 6-layer order if the call fails.
- `src/utils/chainage.js` — `formatChainage` (12300 → `12+300`), `parseChainage` (accepts `12+300`, plain metres, decimal km), `validateChainageRange`, `lengthKm`.
- `src/utils/dto.js` — normalises real backend DTO shapes (`fullName`, `layerName`/`layerCode`, `startChainage` string + `startChainageM`, `packageCode`, …).
- `src/components/` — `Layout` (fixed navy sidebar + topbar, role-aware nav, responsive), `ProtectedRoute`, `ChainageStrip`, `ui` (status badges, stat cards, progress bars, modals, confirm dialogs, spinner/empty/error states).

## API contract alignment (verified against `../backend` source)

The task brief's contract differed from the real backend in several places; the
frontend follows the **real backend DTOs** (read from `backend/src/main/java/com/roadflow`):

- `UserDto` uses `fullName` (not `name`).
- RFIs use `layerId` (Long) — the layer is picked from `GET /api/layers`, never a name string; list filter is `layerId`.
- Chainage is sent/received as `"km+m"` strings (`"12+300"`); metres arrive as `startChainageM`/`endChainageM`. The frontend parses strings only for validation/preview.
- `RfiActionRequest` = `{remarks, approveStartChainage, approveEndChainage, engineerId, inspectionResult}` — partial approval sends `approveStartChainage`/`approveEndChainage` (strings) + `remarks`; inspect sends `inspectionResult` (`PASS`/`FAIL`); reject/approve send `remarks`. There is no schedule-date field (schedule sets the timestamp server-side).
- `GET /progress/overview` returns a **list** of `PackageProgressDto` (`{packageId, packageCode, packageName, totalKm, layers: [{layerId, layerCode, layerName, orderIndex, approvedKm, totalKm, percentComplete, approvedSegments: [{startChainage, endChainage, startChainageM, endChainageM, lengthKm, status}] }]}`); the dashboard aggregates layer-wise progress from it.
- `GET /progress/planned-vs-actual` **requires** `packageId` and returns `PlannedVsActualDto` rows (`{month, layerCode, layerName, plannedCumulativeKm, actualCumulativeKm, varianceKm, delayDays, status}`); charts aggregate per month.
- Reports take **no** query params; filtering is client-side. `StuckStretchDto` = `{packageId, packageCode, approvedLayerCode/Name, nextLayerCode/Name, startChainage, endChainage, lengthKm, approvedAt, daysSinceApproval}`; `OverdueRfiDto` = `{rfiId, rfiNumber, packageCode, layerCode, status, startChainage, endChainage, lastUpdatedAt, hoursWaiting}`.
- `CreatePackageRequest` = `{code, name, startChainage, endChainage}` (strings, no description/contractor). `PackageDto` adds `startChainageM/endChainageM/active/totalKm`.
- `CreatePlanRequest` = `{packageId, layerId, month ("YYYY-MM"), plannedCumulativeKm}`.
- `CreateUserRequest` = `{email, password, fullName, role, company}` — **password is `@NotBlank` for both create and update**, so the admin edit form requires a password too.
- `GET /admin/dashboard` returns `{totalUsers, totalPackages, totalRfis, rfisByStatus}`.
- `AuditLogDto` = `{id, userId, action, entityType, entityId, oldValue, newValue, timestamp}` (no actor name).
- The strip view has no dedicated "under inspection" segments in the API: approved stretches come from `strip-view` (`approvedSegments`), and in-flight/rejected stretches are overlaid from the live RFI list for the package.
- `RfiDto` has no `segments`/`inspections` arrays — the detail page shows key dates (`submittedAt/scheduledAt/inspectedAt/decidedAt`) and approved segments overlapping the RFI range (from package progress) instead.

## Build result (real, run 4 Dec 2026)

```
npm install  -> added 192 packages (clean)
npm run build -> ✓ 2262 modules transformed, built in ~6.6s
  dist/index.html 0.62 kB, dist/assets/*.css 25.79 kB, dist/assets/*.js 797.00 kB (gzip 224.53 kB)
  Only warning: chunk > 500 kB (Recharts + app in one bundle) — cosmetic, not an error.
```

Chainage utils verified by direct Node test: 12/12 checks pass
(format/parse round-trips, `12+300`/`12300`/`12.3` inputs, invalid input rejected,
range validation, `10+500 – 10+700` = 0.20 km).

`vite preview` smoke test: `/` and `/login` both return HTTP 200 with the SPA shell.

## What is NOT yet verified against the live backend

The backend was **not running** during this build (`http://localhost:8080` unreachable;
no Java/Maven/Docker/PostgreSQL on this VM, so it could not be started here either).
The frontend was aligned to the backend's actual Java source instead (see above),
but these still need a live check once the backend is up with seed data:

1. Login with each demo account (`admin@` / `pm@` / `eng1@` / `con1@roadflow.in`, `RoadFlow@123`) and confirm the JWT + `/api/auth/me` flow.
2. Full RFI lifecycle end-to-end (create → submit → schedule → inspect → approve / partial-approve / reject → resubmit) and that backend chainage errors (e.g. "GSB not approved on 10+500 to 10+700") surface verbatim in toasts.
3. Strip view, planned-vs-actual, reports and dashboard with real seeded progress data.
4. Any field-name drift in seed data vs DTOs (e.g. layer `code` values, `Role` serialisation).

## v1.2 — auth pages + PARTIAL inspection (5 Dec 2026)

- Login rewritten: 4 role cards (shared `utils/roles.js`), chosen role sent
  with the login; backend messages shown verbatim; "Resend verification
  email" button on unverified-login errors. Demo password `RoadFlow@123`
  is NOT shown on the page; there are no one-click demo-account buttons —
  pick a role, then type email + password.
- New pages: Register, ForgotPassword, ResetPassword, VerifyEmail, Profile;
  shared AuthShell; Admin panel pending-users section (list / approve /
  reject / manual verify); routes `/register`, `/forgot-password`,
  `/reset-password`, `/verify`, `/profile` in App.jsx; api.js auth/profile/
  admin endpoints; AuthContext updated.
- v1.2 final fix: RfiDetail.jsx inspection dropdown now offers PARTIAL
  (PASS / PARTIAL / FAIL); backend already supported it.
- Build re-verified 5 Dec 2026: `npm run build` PASS — 2269 modules,
  10.19 s, JS 834.60 kB (gzip 231.17 kB). Only warning: chunk > 500 kB
  (Recharts), cosmetic.
- Still NOT live-verified: the new auth pages and Admin pending-users
  section were never clicked through against a live backend in this VM
  (no live backend boot here); first-run checks are in
  `TESTING_REPORT_V1.2.md` §7. The v1.2 login page has no screenshot yet —
  `files/screenshots/01-login-page.png` shows the v1.1 login UI.
