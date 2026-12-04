# RoadFlow — Demo Recording Script (v1.2; 4–5 minutes, live re-recording)

> **Purpose:** record the live demo on the user's machine, where the full
> stack can actually run. The MP4 delivered alongside this script
> (`files/RoadFlow_Project_Demo.mp4`) is **only a preview assembled from
> real screenshots and diagrams** — it is not a live recording. Use this
> script to re-record it live in one take.
>
> **Setup before recording:** `cd roadflow && docker compose up --build`,
> wait for `Started RoadFlowApplication`, open http://localhost:4000.
> All demo accounts use password `RoadFlow@123`.
> Record at 1920×1080, browser zoom 100%, hide bookmarks bar.
>
> **v1.2 UI note:** the login page changed since v1.1 — it now shows four
> role cards first (Contractor / Engineer / Project Manager / Admin). There
> are NO one-click demo-account buttons and the demo password is NOT shown
> on screen any more: pick a role card, then type the account email +
> password. The v1.1 login screenshot (`files/screenshots/01-login-page.png`)
> shows the old login page — do not present it as the current UI.

## 00:00 — Login (0:00–0:30)

- Show the login page with the four role cards. Say: *"RoadFlow — RFI
  workflow and layer-wise progress monitoring for road construction."*
- Click the **Project Manager** card, type `pm@roadflow.in` /
  `RoadFlow@123`, then **Sign in**.

## 00:30 — PM dashboard (0:30–1:00)

- Land on the PM dashboard. Point out overall progress per package,
  layer-wise progress bars, the planned-vs-actual chart and the stuck
  stretches panel.
- Say the numbers out loud: *"PKG-1 GSB is at 1.4 km approved; WMM is at
  zero — nothing approved yet, which is exactly the starting state."*

## 01:00 — The panel scenario: the gap (1:00–1:45)

- Go to **Strip view**, package PKG-1. Show the GSB row: approved
  10+000–10+500 and 10+700–11+000, with the 200 m gap 10+500–10+700.
- Say: *"This gap is the whole point of the chainage engine."*
- Switch to the contractor account (`con1@roadflow.in`), open **New RFI**,
  create a WMM RFI over 10+000–11+000 and submit it.
- Show the refusal, verbatim: **`GSB not approved on 10+500 to 10+700`**.
- Then create the WMM RFI over 10+000–10+500 only — it submits cleanly.

## 01:45 — Full RFI lifecycle (1:45–2:35)

- As the engineer (`eng1@roadflow.in`): open the new WMM RFI and walk it
  through **Schedule → Inspect (PASS) → Partial approve 10+000–10+300**.
- Say: *"Partial approval keeps only the approved sub-range; the rest
  becomes a new Draft revision for the contractor to fix."*
- Go back to the dashboard / strip view and show **WMM progress for PKG-1
  is now 0.3 km** — the union of approved segments, overlaps counted once.
- (Optional, v1.2:) open the inspection dropdown and point out the
  **PARTIAL** result option — a partial inspection is what partial
  approval is for; approving after a FAIL inspection is refused by the
  backend.

## 02:35 — Reports (2:35–3:05)

- Open **Reports**: show the **3 overdue RFIs** (SG 0003, GSB 0004,
  WMM 0001 — untouched for over 48 hours) and the **2 stuck stretches**
  (PKG-1 Embankment 15+000–20+000 and PKG-2 Embankment 0+000–8+000 —
  approved over 30 days ago with no Subgrade started).
- Open **Planned vs Actual** and point at one BEHIND row and its delay days.

## 03:05 — Authentication & role management, v1.2 (3:05–4:00)

- Log out. On the login page, click **Create one** and register a new
  Contractor account — show that the account cannot sign in yet (pending
  verification + approval).
- Sign in as admin (`admin@roadflow.in`), open the **Admin** panel →
  pending users, **Verify** then **Approve** the new account. Say: *"No
  token, no access until the email is verified and an admin approves —
  and admin accounts can never self-register."*
- Sign out, sign in with the new account to prove it works.
- (If SMTP is configured:) instead of the manual verify, show the emailed
  verification link; and show **Forgot password** → reset link → new
  password. Without SMTP, registration honestly reports that email is
  unavailable and the admin path is the fallback — say so on camera
  rather than faking a sent email.
- Also show the role-mismatch guard: pick the Contractor card and try to
  sign in as `eng1@roadflow.in` — the 403 names the account's real role.

## 04:00 — Architecture & proof (4:00–4:35)

- Show the Swagger UI at http://localhost:8081/swagger-ui.html briefly,
  then close with the summary slide / README:
  *"Java 21, Spring Boot, PostgreSQL 16, React + Vite. 102 tests, zero
  failures. Seed data verified row-for-row on real PostgreSQL, migrations
  V1–V3. One command to run: docker compose up --build."*

## 04:35 — Conclusion

- End card: *"RoadFlow — every layer, every chainage, one source of truth."*

---

## If something goes wrong while recording

- **Login fails:** check the backend container logs for
  `Started RoadFlowApplication` and that Flyway seeded the users
  (`docker compose logs backend`). A fresh account that has not been
  verified + approved is *supposed* to be refused — check the Admin
  panel, not the password.
- **The 409 message does not appear:** confirm you are submitting the WMM
  RFI over the full 10+000–11+000 range, not the 10+000–10+500 sub-range.
- **Progress still shows 0 km after partial approval:** refresh — progress
  is computed from approved segments; confirm the partial-approve call
  returned success and the approved sub-range was 10+000–10+300.
- **Registration says email is unavailable (503):** SMTP is not configured
  — that is the honest behaviour, not a bug. Use the admin Verify /
  Approve path, or set `SMTP_*` in `roadflow/.env` and restart the backend.
- Do not edit the video to hide an error — re-record the segment. The
  verification report already documents what was and was not verified live.
