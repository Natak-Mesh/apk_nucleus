# apk_nucleus
android app for interfacing w/ v3_os Nucleus

A standalone Android app (APK) that duplicates the Nucleus V3 OS web
dashboard, talking directly to the node's `/api/v1` API — no browser.
Target phone: Google Pixel 4 XL (`coral`) running LineageOS without Google
apps, alongside ATAK.

Scope is limited to the three steps below. ATAK integration is out of scope
(already handled by V3_OS).

## Steps

| # | Step | Status | Notes |
|---|---|---|---|
| 1 | Android tooling on the build laptop | Done | [docs/01-android-tooling.md](docs/01-android-tooling.md) |
| 2 | LineageOS (no GApps) on the Pixel 4 XL | Done (LineageOS 24.0, Android 17; on Nucleus AP, airplane mode) | [docs/02-lineageos-pixel4xl.md](docs/02-lineageos-pixel4xl.md) |
| 3 | Build the dashboard app | In progress — group 1 (shell + header + home) works on the phone; 33 pages left | [docs/03-dashboard-app.md](docs/03-dashboard-app.md) |

**Installing on a phone:** [docs/04-install-on-a-phone.md](docs/04-install-on-a-phone.md)
— on every phone you must allow *Nearby devices* and turn on LineageOS
*Network access* for the app, or it cannot reach the node.

Next session: start from [docs/HANDOFF.md](docs/HANDOFF.md).
