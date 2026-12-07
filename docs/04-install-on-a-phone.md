# Installing the Nucleus app on a phone

Do this on **every** phone. Steps 3 and 4 are required: without them the app
shows `failed to connect to 10.20.x.1 port 80`.

## 1. Build (laptop)

```bash
cd ~/Desktop/Repos/apk_nucleus && ./gradlew assembleDebug
```

## 2. Install (phone on USB, USB debugging on)

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## 3. Allow "Nearby devices" (Android 17+)

On first launch the app asks for **Nearby devices** — tap **Allow**.

Android 17 (API 37) blocks app traffic to local network addresses unless the
app has the runtime permission `ACCESS_LOCAL_NETWORK`. The app requests it at
launch. If it was denied: Settings → Apps → Nucleus → Permissions → Nearby
devices → Allow.

Check: `adb shell dumpsys package org.natak.nucleus | grep LOCAL_NETWORK`
→ `granted=true`.

## 4. Turn on Network access (LineageOS)

LineageOS has a per-app network firewall, and it can leave a newly installed
app with **no network at all**. Turn it on:

**Settings → Apps → See all apps → Nucleus → Mobile data & Wi-Fi →
Network access: ON** (and Wi-Fi ON if shown). Then close and reopen the app.

Check (UID from `adb shell pm list packages -U org.natak.nucleus`):
```bash
adb shell dumpsys netpolicy | grep "UID=<uid> policy"
```
Blocked shows `policy=262144 (REJECT_ALL)`; no line, or a line without
`REJECT_ALL`, means allowed.

## 5. Join the node's AP

Connect Wi-Fi to the node's AP (`<id>-nucleus-ap`). The app uses the Wi-Fi
gateway (the node, `10.20.<id>.1`) and binds to Wi-Fi even though the AP has
no internet. Airplane mode with Wi-Fi on is fine.

## Troubleshooting

| Symptom | Cause | Fix |
|---|---|---|
| `failed to connect to 10.20.x.1 port 80 ... after 500 ms` | Step 3 or 4 missing | Do steps 3 and 4 |
| Header stays `—` | Not on a Nucleus AP | Step 5 |
| `adb shell curl http://10.20.x.1/api/v1/version` works but the app doesn't | adb shell is not subject to the app's permissions or firewall | Steps 3 and 4 |
