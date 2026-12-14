# Gestion des notes for Android

Use Flutter stable with the Android SDK and command-line tools. The migration used Flutter 3.50.1 and Android SDK 36. Native dependencies also install SDK Platform 35 and CMake 3.22.1 on the first build. The APK requires Android 7.0 (API 24) or later. Java 21 and Maven are required to build the backend. The APK can be tested on a physical phone over Wi-Fi.

## Run Spring Boot and MySQL

Follow the [project setup guide](../README.md#mysql-et-api-spring-boot) to start MySQL and the API on port 8080.

## Configure the Wi-Fi connection and build

1. Connect the smartphone and computer to the same Wi-Fi. On Linux, use `ip -4 -br addr` and `ip -4 route show default` to find the computer's IPv4 on the active wireless interface.
2. If UFW is active, allow TCP 8080 from the local Wi-Fi subnet only. Substitute your real interface and subnet.

   ```bash
   sudo ufw allow in on wlan0 from 192.168.1.0/24 to any port 8080 proto tcp
   ```

   Check the backend listener with `ss -ltn '( sport = :8080 )'`.
3. Build the APK from `mobile/`.

   ```bash
   flutter pub get
   flutter analyze
   flutter test
   flutter build apk --release
   ```

   On first launch, tap **Configurer le serveur** and enter the computer's private IPv4 (for example, `192.168.1.100`). A bare IP uses port 8080 and the `/api` path. A full API URL also works. To switch servers later, use **Adresse du serveur** on the sign-in screen. The app saves the new address on the phone, so there is no need to rebuild. `--dart-define=API_BASE_URL=...` can still supply an optional initial default for new installations. Android permits cleartext for private-IPv4 HTTP LAN builds. Use an HTTPS base URL for deployment. The local release uses Flutter's generated debug signing configuration for sideloading. Configure your own signing key before distribution.

## Install and test on the phone

Copy `build/app/outputs/flutter-apk/app-release.apk` to the phone and open it using the Android file manager. Allow installs from that app when Android prompts. With USB debugging enabled and authorized, you can instead use:

```bash
adb devices -l
adb install -r build/app/outputs/flutter-apk/app-release.apk
```

On the phone browser, open `http://192.168.1.100:8080/api/profile/me` using the same address as the build. An HTTP 401 response before login confirms the phone reached Spring Security. A timeout or connection error points to the listener, firewall, routed Wi-Fi or guest-network device isolation.

Run these checks using existing test accounts and records:

- Sign in as each of the four roles and check the dashboard, menu, profile and granted actions.
- Relaunch while logged in. Use an expired access token with a valid refresh token to check restoration and automatic retry. Log out, relaunch and confirm that sign-in is required.
- Check student/teacher administration, academic catalogs and assignments with an admin account. Check student isolation and teacher/head scope.
- Enter and edit marks during a normal period, verify the closed-period response, and submit an eligible retake in a retake period.
- Open a claim period, submit a claim, then review/transmit it with the appropriate staff account. Process and validate a semester deliberation and access the student result.
- While signed in on the phone, trigger a notification from a separate account. Check the foreground badge, mark the notification as read, and verify that reopening the app catches up.
- Import a known valid Excel file. Generate an Excel export and PDF, then check Android's save picker and share sheet and open the files.
- Request a password reset and confirm with the code delivered through the configured SMTP server.
