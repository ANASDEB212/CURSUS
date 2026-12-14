# Remaining migration tasks

| ID | Priority | Dependencies | Status | Remaining work and next action |
| --- | --- | --- | --- | --- |
| M04 | High | M02, physical Android handset | [/] | Spring binds all interfaces and Android LAN configuration is sourced from API_BASE_URL. The APK manifest is verified. Test the phone’s HTTP connection to Spring. |
| M05 | High | M04, existing account, SMTP | [/] | Session storage, login, refresh, recovery, profile and logout are implemented. Verify against Spring, with production mail settings for recovery. |
| M06 | High | M05, four role accounts | [/] | Role dashboard and navigation are implemented. Check live dimensions and routes in all four roles. |
| M07 | High | M05, representative academic data | [/] | Student and teacher directory, lifecycle, assignment, transcript and results screens are integrated. Verify scopes and persisted changes using existing test records. |
| M08 | High | M05, representative academic data | [/] | Academic year, department, group, module, prerequisite and semester screens are implemented. Verify allowed mutations and summaries. |
| M08A | Medium | Backend deletion policy | [!] | React references DELETE /modules/{id}. Spring has no mapping or service implementation. Establish referential-deletion rules before implementing it. |
| M09 | High | M05, representative academic data | [/] | Grade, period and retake screens are integrated. Verify open/closed, assigned-group and deliberation-lock behavior with data. |
| M10 | High | M05, representative academic data | [/] | Claims, period administration, staff review/transmission, deliberation processing and PV actions are integrated. Run the workflow with separate users. |
| M10A | Medium | Backend claim workflow policy | [!] | A head-decision DTO exists without a controller route. The app supports backend-mapped head transmission and review of claims assigned to the head as teacher. Establish if a distinct decision is required. |
| M11 | High | M05, representative academic data | [/] | Statistics and rankings are implemented with filters and charts. Verify values and ordering with data. |
| M12 | High | M05, representative academic data, handset | [/] | SSE foreground reconnection, inbox and audit filters are integrated. Verify notification delivery, unread state and audit contents. |
| M13 | High | M05, representative academic data, handset | [/] | Multipart uploads and backend-generated downloads are implemented. Verify real imports and Android save/share. |
| M16 | High | M15, running backend and authorized Android handset | [!] | Spring and the newly initialized MySQL instance are running. ADB lists no handset. Install the APK on a same-Wi-Fi phone and execute the checklist in mobile/README.md. |
