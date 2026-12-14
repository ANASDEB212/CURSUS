# Migration roadmap

Statuses are [ ] Not started, [/] In progress, [x] Completed and [!] Blocked.

## Phase 1 — Existing project analysis

- [x] M01 Inventory source and map React routes and server contracts.
  Acceptance criteria — Route, role, DTO, schema and feature map reviewed.

## Phase 2 — Flutter project initialization

- [x] M02 Create Android-only Flutter project and resolve dependencies.
  Acceptance criteria — Flutter dependencies resolve with the installed stable SDK.

## Phase 3 — Flutter architecture and shared components

- [x] M03 Build reusable forms, lists, errors and theme.
  Acceptance criteria — Analyze passes and automated tests exercise shared behavior.

## Phase 4 — Local network and API configuration

- [/] M04 Configure Spring binding and LAN/HTTPS Android builds.
  Acceptance criteria — Base URL validation passes and phone can contact the API.
- [x] M04B Provision an empty MySQL database on the workstation and verify Spring on the LAN address.
  Acceptance criteria — Apply the project schema, create a bootstrap admin, and verify protected API requests and token refresh.

## Phase 5 — Authentication and JWT integration

- [/] M05 Implement secure sessions, token refresh, profile and password flows.
  Acceptance criteria — Concurrent refresh, denial, restore and account operations verified.

## Phase 6 — Dashboard and navigation

- [/] M06 Add role-dependent dashboard and navigation.
  Acceptance criteria — Four roles see allowed screens and real statistics.
- [x] M06B Apply the supplied EST Laâyoune theme to the existing frontend without changing app structure or backend contracts.
  Acceptance criteria — Theme, login and dashboard presentation updated, with a verified upgrade APK.
- [x] M06C Replace the default Android launcher icon with the EST mark.
  Acceptance criteria — Legacy and adaptive launcher assets are included in a signed upgrade APK.
- [x] M06D Move logout to the last bottom navigation position and group password recovery inside its dialog.
  Acceptance criteria — Sign-out confirmation and recovery navigation pass widget tests in the signed upgrade build.

## Phase 7 — Student and teacher management

- [/] M07 Implement directories, lifecycle, assignments and student views.
  Acceptance criteria — CRUD and scoped directory/assignment views verified.

## Phase 8 — Academic management

- [/] M08 Implement years, departments, groups, modules, prerequisites and semesters.
  Acceptance criteria — Catalog operations and summaries verified.
- [!] M08A Resolve React module deletion. The Spring controller and service supply no deletion contract.
  Acceptance criteria — A backend deletion policy and route exist and are verified before exposing a mobile action.

## Phase 9 — Grade management

- [/] M09 Implement student/staff grades, entry/retake and restrictions.
  Acceptance criteria — Server rules and grade period controls verified.

## Phase 10 — Claims and deliberations

- [/] M10 Implement claims workflows, periods, processing and PVs.
  Acceptance criteria — Supported student/staff actions verified against Spring.
- [!] M10A Resolve the unused head-decision DTO. The backend maps transmission and teacher review but has no distinct head-decision route.
  Acceptance criteria — Establish which backend decision workflow is authoritative and verify its supported actions.

## Phase 11 — Statistics and rankings

- [/] M11 Integrate statistic scopes, charts and ranking filters.
  Acceptance criteria — Correct scoped data and ranking ordering verified.

## Phase 12 — Notifications and audit logs

- [/] M12 Implement notification stream/badge and audit filters.
  Acceptance criteria — SSE reconnection, read state and audit paging verified.

## Phase 13 — Import and export

- [/] M13 Integrate multipart imports and Android document saving/sharing.
  Acceptance criteria — Supported real Excel/PDF files complete round trip.

## Phase 14 — Testing and bug fixing

- [x] M14 Run analysis, Flutter tests and backend security tests.
  Acceptance criteria — All checks pass and deviations are recorded.

## Phase 15 — APK generation

- [x] M15 Build LAN release for detected Wi-Fi IPv4.
  Acceptance criteria — Release APK built and signing/manifest checked.

## Phase 16 — Physical Android device testing

- [!] M16 Install on handset and run end-to-end checklist.
  Acceptance criteria — Physical Wi-Fi, login, refresh, CRUD, notifications, exports and logout pass.
