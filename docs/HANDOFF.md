# Handoff prompt — paste into the next chat

---

We're building a standalone Android app (APK) that duplicates my Nucleus V3 OS
web dashboard. All work is done and documented in the repo
`/home/natak/Desktop/Repos/apk_nucleus`. Read these first, in order:

1. `README.md` — scope and step status
2. `docs/01-android-tooling.md` — step 1 (done)
3. `docs/02-lineageos-pixel4xl.md` — step 2 (done)
4. `docs/03-dashboard-app.md` — step 3 spec: every dashboard page, field,
   action and API call, plus open decisions (section 6)

**Scope rules (strict):**
- The app duplicates the existing web dashboard. Do not add features, do not
  build an ATAK plugin, do not touch ATAK integration (V3_OS already handles it).
- Don't expand scope beyond what I explicitly lay out.
- Record all work and decisions in the `apk_nucleus` repo docs.
- When I tell you something (e.g. "I updated X"), believe it and check the
  current state — don't repeat old observations.

**Current state:**
- Laptop: Ubuntu 24.04, JDK 21, Android SDK at `~/Android/Sdk`
  (platform-tools 37.0.3, `platforms/android-37.0`, `build-tools/37.0.0`),
  Android CLI with metrics off (`~/.androidrc`). No Android Studio; build from
  the terminal with a Gradle wrapper in the project. Use `android sdk ...`
  (sdkmanager is deprecated).
- Phone: Pixel 4 XL (`coral`), LineageOS 24.0 (Android 17, API 37), no Google
  services, USB debugging on (serial `18CACS00001BTX`), airplane mode on,
  Wi-Fi on `0042-nucleus-ap` at `10.20.42.25`.
- Node: `0042`, V3 OS **0.26.3**, API at `http://10.20.42.1/api/v1`
  (also `http://0042.local`), no auth from the AP, `/openapi.json` available.
- V3_OS source: `/home/natak/Desktop/Repos/V3_OS` (0.26.3, same as node).
  Dashboard = `nucleusd/web/app.js` (`PAGES`) + `cli.js` + `cli.css`.
- The phone has a second saved Wi-Fi network (`SETUP-B8AD`) it may rejoin;
  check it's on `0042-nucleus-ap` before testing.

**Next steps:**
1. Walk me through the open decisions in `docs/03-dashboard-app.md` §6 and
   record my answers there.
2. Scaffold the Android project in `apk_nucleus` (Gradle wrapper, Kotlin).
3. Build in the agreed order, installing on the phone with `adb install` and
   testing against node 0042 after each page group. Log progress in
   `docs/03-dashboard-app.md`.

Repo changes from the previous session are not committed yet — check
`git status` and ask me before committing.
