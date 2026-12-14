# Grade Management migration context

## Source and target

The supplied Git worktree is `Gestion Notes/`. The original `frontend/` uses React 19, TypeScript, Vite, Ant Design, Axios, TanStack Query and React Router. `backend/` uses Java 21, Spring Boot 3.4.1, MVC, Security, JJWT, JPA/Hibernate, MySQL Connector, Apache POI, iText and Spring Mail. Keep both directories and add the Flutter Android client under `mobile/`.

The authoritative backend package `com.est.grademanagement` separates controllers, request/response DTOs, services, repositories, entities, enums, security/config, exceptions, scheduler and export utilities. The supplied SQL schema and JPA mappings cover users, academic years, departments, groups, students, teachers, semesters, modules, teacher assignments, prerequisites, grades, deliberations/PVs, claims/periods, grade periods, notifications, audit and import logs. Keep the existing `est_grades` database and all calculations, academic restrictions, authorization, and document generation on the backend.

The native client uses the existing JSON REST API under `/api`, with multipart files, binary responses and SSE where applicable. It uses Dio, secure storage, Material 3, and feature folders, with shared form and list widgets for similar administration workflows. The phone connects over Wi-Fi to the Linux host's port 8080. MySQL stays on loopback port 3306. Build-time API_BASE_URL must end in /api. A dedicated Android LAN build permits HTTP and a production build requires HTTPS.

## Authentication and feature map

JWT auth is stateless with BCrypt passwords and backend method security. The login and refresh endpoints return both tokens, username, email and role. Profile is returned separately. Flutter restores secure local sessions, reconciles role from the server, and coalesces simultaneous refresh requests. Logout clears the client session since there is no server logout endpoint. Password recovery has request and confirmation operations.

| React surface | Flutter feature | Backend routes under /api |
| --- | --- | --- |
| Login, AuthContext, ProtectedRoute | Sign-in, recovery, secure restore and role gating | /auth/login, /auth/refresh, /auth/reset-password/{request,confirm} |
| Dashboard and MyProfile | Role-specific overview, editable profile and password | /profile/me, /auth/change-password, scoped student/teacher/department/grade/claim APIs |
| StudentList, StudentTranscript, MyTranscript, MyResults | Directory, administration, reports and self-service | /students, /students/me, /students/department/{id}, /students/{id}/{transcript,group,enabled}, /deliberations/student/{id} |
| TeacherList, TeacherModules | Directory, administration and assignment maintenance | /teachers, /teachers/{id}/summary, /teachers/me/modules, /teacher-modules |
| AcademicYearList, DepartmentList, GroupList, ModuleList, SemesterList | Academic catalogs, summaries, activation and prerequisites | /academic-years, /departments, /groups, /modules, /semesters |
| GradeManagement, AllGradesView, MyGrades, GradePeriodList | Scoped marks, grade entry, retake and period controls | /grades, /grades/group/{id}, /grades/student/{id}, /grades/{id}/retake, /grade-periods |
| ClaimGate, MyClaims, ClaimList, ClaimPeriodAdmin | Student submission, staff review/transmission and periods | /claims, /claims/my, /claims/teacher/assigned, /claims/department/{id}, /claim-periods |
| DeliberationList | Semester processing, validation, results and PV generation | /deliberations/semester/{id}, /deliberations/{id} |
| StatsDashboard, RankingPage | Department/module/semester statistics and rankings | /stats/{department,module,semester}/{id}, /rankings/{department,group}/{id}?semesterId=… |
| NotificationBell, useNotificationStream | Inbox, unread count, read/clear, live updates | /notifications/me, /notifications/{id}/read, /notifications/read-all, /notifications/stream |
| AuditLog | Lookup by grade, user or entity, local pagination | /audit/{grade,user}/{id}, /audit/entity/{type}/{id} |
| Import dialogs and export buttons | Excel selection, templates, PDF/Excel sharing | /{students,teachers,grades}/import/{excel,template}, /export/* |

Roles are ROLE_ADMIN, ROLE_HEAD_OF_DEPARTMENT, ROLE_TEACHER and ROLE_STUDENT. Admin maintains all catalogs and directories. Heads work within their department, teachers within their assigned modules/groups, and students use their own grades, claims and results. Spring remains authoritative for every request.

## Contract findings

- React references module deletion, module/semester department filtering and an unfiltered deliberation list that lack matching controller operations. Use the implemented list and scoped results APIs. Module deletion requires a separate backend policy decision.
- Claim review and head transmission have real routes. The supplied HeadDecisionRequest has no mapped endpoint. The backend owns the review state machine and any grade changes.
- Grades have no general validate endpoint. Deliberations have individual and semester validation. Audit exposes keyed arrays and provides neither a global list nor server paging.
- Notification SSE sends named `connected` and `notification` events, one emitter per user. Use bearer headers and refresh the notification list when events arrive. Existing React uses a token query parameter.
- The reset service currently logs an in-memory token instead of delivering email. Wire existing Spring Mail for the mobile flow and remove token logging.
- Tracked configuration contains database credentials, a JWT fallback, and a seeded admin password. Move secrets to environment settings and rotate the old values. Git history still contains the old values.
- The JWT filter can throw on expired tokens before a controller runs. Verify an expired access token yields 401 and preserve 403 for authorization failures.
- Initial host inspection found Flutter 3.50.1, Android SDK API 36 and ADB, with zero devices connected. No MySQL listener or local MySQL executable was found. The system Java is 17 and Maven is absent from PATH.

## Implementation notes

- The extracted Git baseline matches all 274 comparable files in the supplied archive. The frontend remains the reference.
- Flutter 3.50.1 uses the extracted Material UI package. Flutter uses a small native Navigator shell with a new navigation stack when the signed-in identity or role changes. Spring remains the endpoint authority. Shared record widgets provide local search, field filters, details and pages for server arrays.
- The Android build derives its manifest cleartext flag from API_BASE_URL so HTTPS builds have cleartext disabled. LAN release signing uses the local debug key for sideloading.
- The password reset endpoint uses the existing Spring Mail transport and the in-memory reset token store. Mobile enters the emailed code manually. Email delivery needs the original SMTP settings.
- Spring returns 401 for missing, expired or rejected authentication and preserves 403 for authenticated denial. Native SSE sends the JWT in the Authorization header, reconnects in the foreground and uses a periodic badge refresh as fallback.
- MySQL and Android phone access are required for live acceptance tests. No original schema or records have been changed.

```text
Gestion Notes/
  backend/        Spring API, JPA entities, SQL schema and security checks
  frontend/       Original React reference
  mobile/         Android build, Flutter core and feature modules, tests and setup
  migration_docs/ Source map, roadmap and verification tracking
  README.md       Project entry point
```

## Fresh database provisioned on the workstation

The user clarified that no populated database existed. MySQL 8.4.13 now runs in the Docker container `gestion-notes-mysql` with persistent volume `gestion-notes-mysql-data`. The supplied SQL initializes `est_grades`. Docker publishes MySQL only at `127.0.0.1:3306`. Spring runs on port 8080, and the packaged backend was tested over the local Wi-Fi. There is an initial administrator and no academic data. Local credentials are stored in private files outside the repository. The physical phone and representative records are still needed for full workflow verification.

## EST Laâyoune theme

The supplied Canva PDFs are the visual reference for the existing Flutter app. The shared theme uses the EST blue and navy palette, amber navigation states, Inter, and the reference corner radii. The login screen and dashboard receive the same visual treatment using their existing data and actions. Navigation destinations, role checks, API calls and backend contracts are unchanged by the theme.
