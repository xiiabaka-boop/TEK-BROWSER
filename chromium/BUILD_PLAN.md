# Chromium Android build plan (developer workstation)

The following are **starting instructions**, not a completed or verified build of TEK BROWSER.

## Prerequisites

- Linux x86_64 host with ample SSD space, RAM and bandwidth.
- Git, Python 3, required Linux build dependencies and Android debugging tools.
- Chromium `depot_tools` in PATH.
- A pinned, supported Chromium revision and verified Android build prerequisites from upstream documentation.

## Bootstrap

Follow the official upstream Android build guide:
https://chromium.googlesource.com/chromium/src/+/main/docs/android_build_instructions.md

Typical source workflow (adapt to the pinned revision and upstream instructions):

```bash
mkdir -p ~/chromium && cd ~/chromium
fetch --nohooks android
cd src
gclient sync
build/install-build-deps.sh
gclient runhooks
gn gen out/TEKAndroid --args='target_os="android" target_cpu="arm64" is_debug=false'
autoninja -C out/TEKAndroid chrome_public_apk
```

The build target and GN arguments may change between revisions. Confirm the exact target in the upstream Android build instructions before treating any command as release-ready.

## TEK integration

Keep upstream sources reproducible and carry TEK modifications as reviewable patches:
- Package name / launcher label / icons / branding
- Navigation, tabs and download UI
- Private browsing, permissions and storage
- TEK Shields request interception and filter engine
- Locale translations and accessibility
- Upgrade / data migration testing
- Security patch tracking and license notices

## Definition of done

- A real Chromium browser APK builds and installs.
- It renders pages using Chromium's full browser architecture rather than embedding Android WebView.
- Navigation, downloads, privacy, permissions and data migration pass on physical Android devices.
- No claims of complete extensions support or Brave-equivalent blocking without implementation and tests.
