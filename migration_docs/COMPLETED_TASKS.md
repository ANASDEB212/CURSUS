# Completed migration tasks

## M01 — Source inspection and feature mapping

- Date completed: 2026-12-07.
- Files: the four migration tracking documents.
- Implementation: mapped React routes, API calls and role gates to the Spring controllers, request/response contracts, service responsibilities and database schema. Recorded contract gaps and local host prerequisites.
- Verification: inspected Git source inventory, enumerated controller mappings/security annotations and page API usage, checked SDK, Wi-Fi route, listening ports and ADB.
- Result: documentation established. No claim of runtime feature verification.

## M02 — Flutter initialization

- Date completed: 2026-12-07.
- Files: `mobile/android/`, `mobile/pubspec.yaml`, `mobile/pubspec.lock`, `mobile/.metadata` and project ignore files.
- Implementation: initialized the Android application as `com.est.grade_management` and resolved Material, Dio, secure storage, file picker and share sheet dependencies against the installed stable SDK.
- Verification: Flutter dependency resolution completed, and `flutter analyze --no-pub` reported no issues.

## M03 — Shared Flutter architecture

- Date completed: 2026-12-07.
- Files: `mobile/lib/core/`, `mobile/lib/main.dart`, `mobile/lib/routing/`, and `mobile/test/widget_test.dart`.
- Implementation: reusable validated dialogs, searchable and filtered record lists, pagination, load/empty/error states, theme, file actions and centralized API transport.
- Verification: Flutter analysis reported zero issues. Six tests passed for configuration validation, sign-in form validation, concurrent token refresh, authorization denial, refresh rejection and logout during refresh.
- Scope: Android secure storage, file operations and live backend requests still need physical device verification.

## M14 — Automated migration checks

- Date completed: 2026-12-07.
- Files: `mobile/test/widget_test.dart` and `backend/src/test/java/com/est/grademanagement/security/JwtFilterTest.java`.
- Implementation: client tests exercise validated API origins, form validation, coalesced refresh, 403 handling, refresh rejection and logout during refresh. Spring filter tests exercise expired tokens, disabled accounts and bearer authentication for SSE.
- Verification: `flutter analyze --no-pub` passed without issues, `flutter test --no-pub` passed 6 tests, and `mvn test` passed 3 tests on Java 21. `git diff --check` passed.
- Scope: this is automated verification of the client and backend changes. The existing MySQL database, SMTP and phone checks are tracked under the corresponding live acceptance tasks.

## M15 — Android LAN release build

- Date completed: 2026-12-07.
- File: `mobile/build/app/outputs/flutter-apk/app-release.apk`.
- Implementation: built the universal Flutter release with `API_BASE_URL` set to the workstation’s Wi-Fi API address. The APK uses local debug signing for Android sideloading.
- Verification: Gradle reported BUILD SUCCESSFUL. Android tooling verified the v2 APK signature, internet permission, LAN cleartext setting, disabled backups, Android API 24 minimum, and arm64-v8a, armeabi-v7a and x86_64 support. The configured URL was present in all three native Flutter binaries.
- SHA-256: `3c748f7582ab3f6f30f5697185c4f377956d64887ab17213177d0342714d9e68`.

## M04B — Fresh MySQL and live Spring LAN verification

- Date completed: 2026-12-07.
- Files: `backend/src/main/resources/application.yml`, the mobile guide, and the migration trackers. The powered-on container and private runtime settings are local to the workstation.
- Implementation: initialized 19 schema tables in a persistent MySQL 8.4 container, created the bootstrap administrator, corrected Spring datasource credentials to read the environment, and started the packaged backend. No academic records were seeded.
- Verification: `mvn -B -o package` passed with three tests. On the APK's LAN address, admin login, JWT refresh, profile, empty student and academic-year lists, and unauthenticated HTTP 401 all passed. Confirmed that host port 3306 listens only on loopback. ADB listed no handset.

## M06B — EST Laâyoune Flutter theme

- Date completed: 2026-12-07.
- Files: `mobile/lib/main.dart`, `mobile/lib/features/auth/sign_in.dart`, `mobile/lib/features/dashboard/dashboard.dart`, `mobile/pubspec.yaml`, Inter font assets and migration trackers.
- Implementation: applied the supplied Canva palette, Inter, rounded surfaces and navy navigation styling to the existing UI. Retained the project layout, destinations and backend workflows.
- Verification: Flutter analysis passed, all six Flutter tests passed, and the APK v1.1.0 uses the previous signing certificate and unchanged LAN API URL. The backend returned HTTP 401 for an unauthenticated profile request as expected.

## M06C — EST Android launcher icon

- Date completed: 2026-12-07.
- Files: Android launcher resources under `mobile/android/app/src/main/res/` and `mobile/pubspec.yaml`.
- Implementation: used the EST mark from the supplied Canva AUTH splash screen for the Android launcher. Added an adaptive icon and updated the density-specific legacy assets.
- Verification: release APK v1.1.1 built successfully. Android tooling verified the launcher resource, adaptive foreground and the signing certificate shared with v1.1.0.

## M06D — Logout and password recovery navigation

- Date completed: 2026-12-07.
- Files: Flutter workspace, profile and sign-in screens, widget tests and mobile version metadata.
- Implementation: placed logout last in the bottom bar and removed its profile shortcut. The forgot-password dialog now groups email code requests and confirmation. The Spring endpoints and existing session behavior are retained.
- Verification: Flutter analysis and all seven tests passed, including logout cancellation, logout confirmation, and access to code entry from the recovery dialog. Android tooling verified signed upgrade APK v1.1.2.
