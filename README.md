# College Monitor (prototype 1.0.0)

A native Android prototype with an embedded college portal, manual session login, encrypted local cookie storage, and scheduled page-change checks.

## Current behaviour
- Opens `http://164.164.197.73/auth/login` inside Android WebView.
- User signs in manually and navigates to the notification page.
- Tap **Monitor this page** while the notification page is open.
- Stores the selected URL and current WebView cookies encrypted with an Android Keystore AES-GCM key.
- Schedules a persisted Android JobScheduler task every 30 minutes (Android controls exact execution timing).
- Downloads the selected page with the saved session cookie and compares its SHA-256 hash with the previous response.
- Sends an Android notification when the response changes or the session appears expired.

## Important prototype limitations
- The monitor currently compares the raw HTTP response, not the fully rendered WebView DOM. If the portal builds notification content with JavaScript, or if the response contains changing tokens/timestamps, the first real test will reveal that and the monitor needs a portal-specific extraction strategy.
- This detects a changed page, but does not yet identify exactly which notice was added/edited/deleted.
- The supplied portal uses HTTP. Login credentials and session cookies are not protected in transit. Local cookie storage is encrypted, but that does not secure network traffic. Use only if you accept this risk; the recommended fix is HTTPS from the college administrator.
- Android may delay periodic jobs due to Doze, battery saver, and manufacturer battery management. The 30-minute interval is a minimum scheduling period, not an exact alarm.
- Android 13+ requires notification permission. The app requests it on first launch.

## Build APK using GitHub Actions
1. Create a private GitHub repository and upload this project.
2. Push the files to the `main` branch.
3. Open **Actions → Build Android APK → Run workflow** (or wait for the push build).
4. Open the completed workflow run and download the `college-monitor-debug-apk` artifact.
5. Extract `app-debug.apk` and install it on your Android phone. Android may ask you to allow installation from that source.

## Build locally
Requires JDK 17, Android SDK platform 35, build-tools 35.0.0, and Gradle 8.9:

```bash
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.
