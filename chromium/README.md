# TEK BROWSER — Chromium migration

This branch starts the migration from Android System WebView to a **full Chromium Android browser**.

## Current status

**Planning / bootstrap only.** This branch does not yet build a Chromium-based TEK BROWSER APK. The existing Java/WebView app remains untouched on `main`.

## Target architecture

- Upstream Chromium Android browser sources, built with depot_tools, GN and Ninja on a supported Linux build host.
- A branded Android browser APK (TEK BROWSER / GATTEK) with Chromium's own tab, navigation, networking, download and rendering infrastructure.
- Gradual port of existing UI, bookmarks, tabs, privacy controls, voice search and download UX.
- TEK Shields: use Chromium's request-blocking integration points and maintained filter lists; review privacy and performance.
- Preserve the current app's user data where feasible, with explicit backup/export and migration testing before replacing the installed package.

## First milestones

1. Establish a reproducible Linux/Android build of an upstream Chromium revision.
2. Build an unmodified Android browser APK and verify launch on a test device.
3. Add TEK branding without changing browser security properties.
4. Port the navigation UI and tab manager, fixing layout and flicker.
5. Implement shields, private browsing and downloads, and test each on Android 13 and newer.
6. Add user-data migration and release signing; only then consider replacing the WebView build.

## Important constraints

- Chromium is **not** a Gradle dependency that can replace `android.webkit.WebView`.
- A complete build needs a large source checkout, Android SDK/NDK/toolchain and a capable Linux machine/CI runner. Standard lightweight GitHub Actions runners are unlikely to be sufficient.
- Chrome Web Store extensions are not automatically supported just because the app uses Chromium.
- Security patches must track upstream Chromium releases.
- Chromium source and dependencies have multiple licenses; review and retain upstream notices.
- Avoid distributing experimental Chromium builds as a drop-in upgrade before package-signature and data migration checks.

See `chromium/BUILD_PLAN.md` for the initial build workflow.
