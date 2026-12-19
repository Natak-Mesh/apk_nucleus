# HANDOFF — apk_nucleus (session 3 start)

Paste this whole file into the new chat. Written 2026-12-06 at the end of
session 2. Everything below was verified on the machine, phone and node at
that time.

## 0. Who I am / how to work with me

- I'm Nathan (Natak Mesh). Linux laptop user `natak`, hostname `natak-mobile`.
- I build **Nucleus** MANET radio nodes (Raspberry Pi, Debian 13) running my
  **V3 OS**. Each node runs a Wi-Fi AP and a web dashboard. Phones join the AP
  and run ATAK.
- **Project goal:** a standalone Android **APK** that **duplicates the existing
  V3 OS web dashboard** — same pages, values and actions — talking straight to
  the node API, no browser.
- **Hard scope rules:**
  - Duplicate the dashboard. **No new features**, no "nice to haves" unless I ask.
  - **No ATAK plugin, no ATAK integration** — V3_OS already has its own ATAK
    pipeline. It is a separate app.
  - **Do not expand scope** beyond what I explicitly lay out.
  - **All work and notes go in the `apk_nucleus` repo** (docs + code).
  - Go **one step at a time**; confirm before destructive actions.
  - **When I tell you something, believe it.** Re-check current state; never
    repeat an old observation as if it's current (in session 1 I had to correct
    this when told V3_OS was already updated).
  - Prefer plain, direct answers. I rely on you to do the work.
  - **Be concise.** Answer exactly the question asked, in 1–3 sentences when
    possible. No reports, no unrequested status recaps, no option lists unless
    asked.
  - **Never run long commands with repeated sleep/poll loops.** Tool commands
    are killed after ~30 s. Anything long (Gradle builds, installs) → give me
    the command in one copyable code block; I run it and paste the result.
    Builds: `./gradlew assembleDebug > /tmp/build.log 2>&1; grep -nE '^e: |What went wrong|BUILD' -A4 /tmp/build.log | head -60`
    (then you can read `/tmp/build.log` yourself).
  - Short adb / curl checks against the phone are fine to run yourself.

## 1. Repo

| Item | Value |
|---|---|
| Path | `/home/natak/Desktop/Repos/apk_nucleus` |
| Remote | `https://github.com/Natak-Mesh/apk_nucleus` (branch `main`) |
| Last commit | `d04f4a0` Step 3 spec + handoff. **All session-2 work (project + code + docs) may be uncommitted** — run `git status`; if so, give me: `git add -A && git commit -m "Step 3 group 1: shell, header, home; per-phone install doc; session-3 handoff" && git push` |
| Docs | `README.md`, `docs/01-android-tooling.md`, `docs/02-lineageos-pixel4xl.md`, `docs/03-dashboard-app.md` (spec + decisions §6 + Log), **`docs/04-install-on-a-phone.md`** (per-phone setup), `docs/HANDOFF.md` |
| Git author | Nathan Boyette |

I commit and push myself — **give me the git command, ask before committing.**

**Read before doing anything:** `README.md`, `docs/03-dashboard-app.md`
(spec; §3 = per-page detail from `app.js`; §6 decisions; Log at the end),
`docs/04-install-on-a-phone.md`.

## 2. Status

| # | Step | Status |
|---|---|---|
| 1 | Android tooling on the laptop | **Done** |
| 2 | LineageOS (no Google apps) on Pixel 4 XL | **Done** |
| 3 | Build the dashboard app | **In progress.** Group 1 (shell + header + home) **works on the phone against node 42**. 33 pages are placeholders ("not built yet") |

### Decisions (settled session 2 — `docs/03-dashboard-app.md` §6)
Compose (Kotlin) · native Material look with the classic web colours · touch
only (tap = ENTER, system Back = BACK) · voice handset = built on branch `ptt` ·
build order below · `org.natak.nucleus` / "Nucleus" · minSdk 29, compile/target
SDK 37 · debug-signed, `adb install`.

### Project (repo root)
- Gradle wrapper **9.6.0**, AGP **9.5.3**, Kotlin 2.3.20, Compose BOM
  2026.03.01, OkHttp 5.5.1, kotlinx-serialization-json 1.10.0, JDK 21.
- `app/build.gradle.kts`: `compileSdk { version = release(37) { minorApiLevel = 0 } }`
  (SDK ships `android-37.0`); no `jvmToolchain`.
- Build: `./gradlew assembleDebug` · Install: `adb install -r app/build/outputs/apk/debug/app-debug.apk`.
- Code (`app/src/main/kotlin/org/natak/nucleus/`):
  - `NucleusApp.kt` — singletons (link, api, prefs).
  - `MainActivity.kt` — edge-to-edge dark; requests `ACCESS_LOCAL_NETWORK` on API 37+.
  - `net/NodeLink.kt` — requests Wi-Fi without INTERNET capability,
    `bindProcessToNetwork`, node address = Wi-Fi default-route gateway.
  - `net/NodeApi.kt` — OkHttp `get(path)` → `ApiResult(ok, status, d)` (like web `jget`).
    **Only GET exists so far; add POST/PUT/DELETE (web `jsend`) when needed.**
  - `net/JsonExt.kt` — null-safe `j["a"]["b"].str/.bool/.num/.arr/.obj`.
  - `data/Prefs.kt` — SharedPreferences, key `nucleus-rns-read` (read only so far;
    add `rnsMarkRead` + theme when those pages are built).
  - `data/Unread.kt` — `mcHasUnread`, `rnsHasUnread`.
  - `ui/shell/` — `Page.kt` (PageDef, PageCtx, `Item` = only `Nav` + `Content` so far),
    `ShellViewModel.kt` (stack, go/back, msg), `ShellRefresh.kt` (build, dynamic timer,
    header every 5 s), `ShellHelp.kt` (`?` → `/api/v1/manual/...`), `Markdown.kt`,
    `ShellScreen.kt` (UI).
  - `ui/pages/Pages.kt` — all 34 pages (key, title, help, dynamic) with
    `notBuilt` placeholders; `HomePage.kt` — the real home menu.
  - `ui/theme/` — `NucleusColors` (classic palette), dark Material scheme.
- `res/xml/network_security_config.xml` — cleartext HTTP allowed.
- Gotcha: **no `--` inside XML comments** (broke a build).

### How the shell works / how to add a page
- Mirrors `cli.js`: `ShellViewModel.go(key, params)` pushes the current page on
  a stack, sets the new page, runs its `build(PageCtx)`, and (if `dynamic`)
  re-runs build every N ms while the app is visible. `back()` closes help
  first, then pops the stack (system Back via `BackHandler`).
- A page = `PageDef(key, title, help, dynamic, build)` in `ui/pages/Pages.kt`.
  To implement one: write `suspend fun buildX(ctx: PageCtx): List<Item>` in a
  new `ui/pages/XPage.kt` (port `PAGES.x.build()` from `app.js` line by line —
  same endpoints, same labels, same conditions), then replace `notBuilt` for
  that key in `Pages.kt`.
- `ctx.api.get(path)` returns `ApiResult(ok, status, d)` like the web's
  `jget`; read JSON with `d["a"]["b"].str` etc. (`net/JsonExt.kt`).
- Build errors become "page error: …" on the page (like the web). Header
  errors leave the header unchanged.
- Help: `PageDef.help` = manual page, optionally `#section`; same subset of
  markdown as `cli.js` `mdToHtml`.

### Session 2 history (what happened, so you don't repeat it)
1. Settled the 8 decisions (above), recorded in spec §6.
2. `android create empty-activity` into `/tmp/nucleus-scaffold`, fixed
   compileSdk to `release(37){minorApiLevel=0}`, removed `jvmToolchain(17)`,
   built, copied into the repo root. Template "Hello Android" ran on the phone.
3. Upgraded AGP 9.0.1 → 9.5.3 (9.0.1 warned it was too old for compileSdk
   37.0); AGP 9.5 requires Gradle ≥ 9.6.0 → wrapper updated (with sha256).
4. Removed template sample code (`ui/main`, `DataRepository`, Navigation 3).
5. Wrote group 1. Build failed once: `--` in an XML comment in `colors.xml`.
6. App showed `failed to connect to 10.20.42.1 port 80 … after 500 ms` —
   two causes, both fixed: (a) Android 17 `ACCESS_LOCAL_NETWORK` runtime
   permission (added to manifest + requested at launch); (b) LineageOS
   per-app firewall had the app at `REJECT_ALL` → turned Network access ON in
   Settings. Documented in `docs/04-install-on-a-phone.md`.
7. Verified on phone (screenshot): header `node 0042-nucleus · ip 10.20.1.42 ·
   mesh 1 node` (green), Main Menu in web order with TAK SERVER, no HALOW.

### Per-phone setup (REQUIRED on every phone — `docs/04-install-on-a-phone.md`)
1. Tap **Allow** on the "Nearby devices" prompt (Android 17 `ACCESS_LOCAL_NETWORK`).
2. LineageOS: **Settings → Apps → Nucleus → Mobile data & Wi-Fi → Network
   access ON**. A new install was blocked (`dumpsys netpolicy` →
   `policy=262144 (REJECT_ALL)`).
Without both: `failed to connect to 10.20.42.1 port 80 ... after 500 ms`.
Note: `adb shell curl` working proves nothing about the app (different UID).

## 3. Build laptop (step 1 — done)

- Ubuntu 24.04 x86_64, 8 cores, 7.4 GB RAM, ~190 GB free. User in `plugdev`.
- **JDK:** OpenJDK 21 (`/usr/bin/java`, `javac`).
- **Android SDK:** `~/Android/Sdk` (outside the repo). In `~/.bashrc`:
  ```bash
  export ANDROID_HOME="$HOME/Android/Sdk"
  export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
  ```
  Non-login tool shells may not load `.bashrc` — prefix commands with
  `export PATH=$HOME/Android/Sdk/platform-tools:$HOME/Android/Sdk/cmdline-tools/latest/bin:$PATH`.
- Installed packages: `platform-tools` 37.0.3 (adb/fastboot),
  `platforms/android-37.0`, `build-tools/37.0.0`, `cmdline-tools/latest`
  (24.0.0 update available, not needed).
- **Android CLI** (`android`, v1.1.17123800) replaces `sdkmanager` (deprecated):
  - `android sdk install|list|update|remove <pkg>` — names use `/`
    (e.g. `platforms/android-37.0`), not `;`.
  - `android create [--name --application-id --namespace --min-sdk -o DIR] <template>`;
    templates: `empty-activity` (default; tags compose, activity, agp-9) and
    `empty-activity-lightbuild` (experimental).
  - Also `android build`, `android install`, `android describe`, `android info`.
  - **Metrics disabled**: `~/.androidrc` contains `--no-metrics`.
  - Did **not** run `android init` (agent "skills" — not wanted).
- udev rules: Ubuntu package `android-sdk-platform-tools-common` (Google `18d1`).
- **Not installed on purpose:** Android Studio, Ubuntu `adb` package, system
  Gradle (project will use a Gradle wrapper).

## 4. Phone (step 2 — done)

| Item | Value |
|---|---|
| Model | Google **Pixel 4 XL**, codename **`coral`** (NOT Pixel 4 / `flame`) |
| adb serial | `18CACS00001BTX` |
| OS | **LineageOS 24.0** (`24.0-20261204-NIGHTLY-coral`), Android 17, **API 37**, patch 2026-11-01, build type userdebug |
| Google | No GApps / no Play services / no Play Store. ~20 `com.google.*` Pixel vendor packages remain — **do not uninstall** (LineageOS warns it breaks the system) |
| Bootloader | Unlocked (`verifiedbootstate=orange`, boot warning screen is expected) |
| Screen | 1440×3040 |
| USB debugging | On, laptop authorised |
| Nucleus app | Installed (`org.natak.nucleus`, UID 10201); Nearby devices **allowed**; LineageOS Network access **ON** |
| Network | **Airplane mode ON, Wi-Fi ON**, connected to **`0042-nucleus-ap`**, phone IP **`10.20.42.25/24`**, gateway/DNS `10.20.42.1` |
| Saved Wi-Fi | `SETUP-B8AD` (id 0, has internet) and `0042-nucleus-ap` (id 1). Android may rejoin `SETUP-B8AD` — **check before testing**. I have not decided whether to forget it (`adb shell cmd wifi forget-network 0`) — ask me |
| Tools on phone | `curl`, `nc`, `toybox` in `/system/bin` (handy for `adb shell curl ...` API tests) |

Install history (for reference): stock was Android 13 `TP1A.221005.002.B2`
(the required firmware) → `fastboot flashing unlock` → `dtbo.img` + Lineage
recovery `boot.img` → format data → `adb sideload` LineageOS zip → no add-ons.
Files kept in `~/Downloads/lineage-coral-20261204/`. Note: fastboot 37.0.3
prints a harmless `Fetching super ... Invalid command` before each flash.

Useful checks:
```bash
adb devices -l
adb shell cmd wifi status | grep 'connected to'
adb shell settings get global airplane_mode_on
adb shell curl -s -m 4 http://10.20.42.1/api/v1/version
```

## 5. Nucleus node used for testing

| Item | Value |
|---|---|
| Node | id **42**, hostname `0042-nucleus`, short `0042` |
| V3 OS version | **0.26.3** |
| AP | SSID `0042-nucleus-ap`, 5 GHz; `br-lan` = **`10.20.42.1/24`** (AP clients get `10.20.42.x` by DHCP) |
| Names | `0042.local`, `0042-nucleus.local` (resolve from the phone; dnsmasq + mDNS) |
| Mesh | wlan1 `10.20.1.42/24` (SSID `natak_mesh`, ch 3); one peer seen: node 47 (`10.20.1.47`) |
| HaLow | configured (ch 27, 1 MHz) but radio **not present** (`radios.halow.present=false`) → HALOW menu hidden |
| TAK | **installed**, `variant: "official"`, active, certs `truststore-0042-nucleus-ca.p12`, `webadmin.p12` → TAK SERVER menu shows |
| Meshtastic | radio detected, bridge running |
| Voice | daemon up, channel 1 "Command", `hardware:false`, transport `ip`, `stream.enabled/ready: true` |

**API:** `http://10.20.42.1/api/v1/...` (nginx :80 → nucleusd/FastAPI :8080).
**No auth** for AP / mesh / Tailscale clients (nginx `satisfy any` + trusted
CIDRs); HTTP Basic auth only for clients arriving over eth0. HTTPS :443 also
exists with a **self-signed** cert. Live spec: `http://10.20.42.1/openapi.json`;
interactive docs `/docs`. `GET /api/v1/version` → `{"version":"0.26.3"}`.

Real `GET /api/v1/status` shape (captured from node 42):
```
top keys: interfaces, services, babel_neighbours, neighbour_nodes, babel_routes,
          mesh_nodes, wifi_peers, halow_peers, meshtastic, radios
radios: {"mesh":{"on":true,"rf_blocked":false,"rf_mismatch":false,"persistent":true},
 "halow":{"on":false,"enabled":true,"present":false,"channel":27,"bandwidth_mhz":1,
          "freq_mhz":915.5,"service":"inactive","persistent":true},
 "meshtastic":{"on":true,"receive_only":false,"daemon":"active","persistent":true},
 "ap":{"on":true,"rf_blocked":false,"hostapd":"active","persistent":false},
 "eth0_dhcp":{"on":false,"persistent":true}}
wifi_peers[0]: {"mac":"00:c0:ca:bd:80:29","inactive_ms":244,"signal_avg_dbm":-11,
 "plink":"ESTAB","connected_s":2624,"ipv6":"fe80::...","link_pct":94,
 "ipv4":"10.20.1.47","cost":341}
mesh_nodes[0]: {"node":"10.20.1.47","via":null,"metric":341,"direct":true,
 "iface":"wlan1","reachable":true,"last_seen":1796590895.83}
neighbour_nodes: [{"node":"10.20.1.47","ifaces":["wlan1"]}]
services: {"systemd-networkd":"active","nucleus-mesh":"active","babeld":"active",
 "smcroute":"active","hostapd":"active"}
interfaces.<name>: {"state":"present|absent","addrs":[...],"oper_state":"UP",...}
```
Other real responses:
```
GET /api/v1/tak/status   {"installed":true,"variant":"official","unit":"takserver",
                          "service":"active","certs":["truststore-0042-nucleus-ca.p12","webadmin.p12"]}
GET /api/v1/meshtastic/status {"bridge_enabled":true,"service_active":true,
                          "service_enabled":true,"radio_detected":true}
GET /api/v1/voice/status {"ok":true,"node_id":42,"channel":1,"channel_label":"Command",
  "group":"239.10.10.1","channels":[{"n":1,"label":"Command"}],"ptt":false,"sources":[],
  "card":null,"hardware":false,"wrong_ptt":null,"transport":"ip","tx_cleanup":true,
  "lora":{"enabled":false,"ready":false,...},"stream":{"enabled":true,"ready":true}}
GET /api/v1/config → full config + "_derived" (hostname, local_names, node_id,
  node_short, mesh_ip, mesh_subnet, halow_ip, halow_ssid, halow_channels {bw:[ch..]},
  ap_name, br_lan_ip, ...). Note: _derived contains mesh/halow passwords.
```

## 6. V3_OS source (what we're duplicating)

| Item | Value |
|---|---|
| Path | `/home/natak/Desktop/Repos/V3_OS` (I keep it updated — it matches the node) |
| Version | **0.26.3**, HEAD `1752d08` (2026-12-06, captive-portal feature) |
| Backend | `nucleusd/api.py` (FastAPI) + routers: `meshtastic/router.py`, `messaging/router.py`, `voice/router.py`, `tailscale_router.py`, `reticulum_router.py`, `modem73/router.py`, `linktest_router.py` |
| Config contract | `nucleusd/schema.py` (pydantic); `GET /api/v1/config/schema` |
| **Dashboard** | `nucleusd/web/index.html` (shell), **`nucleusd/web/app.js`** (2971 lines: data helpers 1–499, **`const PAGES` 512–2184 = 34 pages**, actions 2187–2971), `nucleusd/web/cli.js` (shell: nav stack, refresh timers, keyboard, help), `nucleusd/web/cli.css` (themes) |
| Voice handset | `nucleusd/web/voice.html` (page `/voice`, forces HTTPS) |
| Captive portal | `nucleusd/web/portal.html` (not part of the dashboard; not to duplicate) |
| API docs | `docs/API.md`, `docs/manual/*.md` (help text served by `/api/v1/manual/{page}`) |

If V3_OS changes, re-diff `PAGES` keys against the spec:
```bash
cd ~/Desktop/Repos/V3_OS/nucleusd/web && grep -n 'const PAGES' app.js
sed -n '/^const PAGES = {/,/^};/p' app.js | grep -oE '^  [a-z0-9_]+: \{' | tr -d ' :{'
```

## 7. Dashboard summary (full detail in `docs/03-dashboard-app.md`)

**Shell model** (what the app reproduces):
- Header on every page, refreshed every 5 s: `node` (`config._derived.hostname`),
  `ip` (`status.interfaces.wlan1.addrs[0]`), `mesh` (RF OFF if
  `radios.mesh.on==false`; DOWN if `services["nucleus-mesh"]!="active"`; else
  `neighbour_nodes.length` "N nodes"), `?` help.
- Page = list of items: `nav`, `button` (optional inline secondary action /
  ON-OFF switch), `fselect`, `fnum` (min/max/step), `ftext` (max, placeholder),
  `content` (read-only tables/text), `compose` (pinned message box + Send).
- `dynamic: N` pages auto-refresh every N ms (3 s / 5 s / 10 s) without
  disturbing an edit. Status message line after every action. Confirm dialogs
  for destructive actions, prompt dialogs for renames.
- Help: `GET /api/v1/manual/{page}[?section=...]` → markdown.
- Themes (client-side): classic, htop, day, dark, night. Classic colours: bg
  `#0c0c0c`, card `#111111`, text `#c8c8c8`, ok/accent `#00ff88`, off
  `#ff4444`, warn `#ffaa00`.
- Unread `●`: Meshtastic = any `GET /api/v1/meshtastic/client` `chats[].unread>0`;
  Reticulum = `GET /api/v1/messaging/rns/latest` incoming `ts` newer than a
  locally stored read mark per peer.

**34 pages** (key — title):
`home` Main Menu · `monitor` Monitor · `linktest` Link Test · `tak` TAK Server ·
`radios` Radios and Interfaces · `halow` HaLow · `tailscale` Tailscale ·
`reticulum` Reticulum · `rns_node` Reticulum Node · `rns_rnode` RNode LoRa ·
`rns_modem73` modem73 · `meshtastic` Meshtastic Radio · `mc_chats` Chats ·
`mc_chat` Chat · `mc_pick` Reply/React · `mc_react` React · `mc_nodes` Nodes ·
`mc_node` Node · `mc_positions` Positions · `mt_radio` Radio Configuration ·
`mt_channel` Set Channel · `mt_ch_share` Share Channel · `mt_ch_apply` Apply
Channel URL · `mt_ch_join` Join Peer Channel · `mt_heartbeat` Presence
Heartbeat · `mt_txrate` CoT TX Rate Limit · `config` Config · `update` Update ·
`node` Node Settings · `rns_heard` Network · `rns_add` Add Contact · `rns_chat`
DM · `rns_contact` Contact · `voice` Voice. Plus the separate `/voice` handset.

Main menu order: MESH CONNECTIONS, VOICE (PTT), MESHTASTIC, RADIOS AND
INTERFACES, RETICULUM, TAILSCALE (VPN), RADIO CONFIGURATION (→ `config`),
[HALOW if present], [TAK SERVER/OPENTAKSERVER if installed], SYSTEM UPDATE,
NODE SETTINGS.

**Key action patterns:**
- *Config save + apply* (radios switches, heartbeat, tx rate, rnode, halow):
  `GET /api/v1/config` → delete `_derived` → change key(s) → `PUT /api/v1/config`
  (422 = validation, show `detail`) → `POST /api/v1/apply?dry_run=false` →
  show `changed` / `units_restarted`.
- *Meshtastic radio ops* (read / apply / channel-url / join-peer): POST returns
  `{success, started}` → poll `GET /api/v1/meshtastic/config/op-status` every
  2 s (≤ 90×) until `status` = `done` / `error` (409 = busy, 404 = no radio).
- *AP toggle* is live, not config: `POST /api/v1/rf/ap {on}`. **The phone is on
  this AP — turning it off cuts the app's own link** (web UI confirms first).
- *Update*: `POST /api/v1/update/start` → poll `/api/v1/update/progress` every
  2 s up to 10 min; API drops while nucleusd restarts — tolerate it.
- *WebSockets*: `/api/v1/messaging/ws` (Reticulum DMs push
  `{event:"rns_message",message}`), `/api/v1/modem73/ws`
  (`{event:"modem73",view}`), `/voice-ws` (audio). Fall back to polling if the
  WS fails.

**Voice handset protocol** (`voice.html`, for decision 4):
- WebSocket `/voice-ws` (web forces HTTPS for mic access; nginx proxies it on
  :80 and :443 to the voice daemon on 127.0.0.1:5557).
- Audio: **16 kHz mono signed 16-bit little-endian, 20 ms frames = 320
  samples = 640 bytes**, sent/received as binary messages. Web keeps a ~4-frame
  (80 ms) playback jitter buffer.
- JSON control (text messages): send `{"type":"hello"}` on open,
  `{"type":"ptt","down":true|false}`, `{"type":"channel","n":N}`,
  `{"type":"transport","mode":"ip"|"stream"}` (stream only if
  `stream.enabled && stream.ready`). Server pushes status JSON (`node_id`,
  `hardware`, `wrong_ptt`, `channels`, `channel`, `transport`, `stream`,
  `sources`). Reconnect after 1.5 s on close.
- On Android this needs `RECORD_AUDIO` + `AudioRecord`/`AudioTrack` at 16 kHz
  (no browser secure-context issue).

## 8. App-only requirements (to work as an app — not new features)

| # | Requirement | State |
|---|---|---|
| 1 | Node address = Wi-Fi gateway | **Done** (`NodeLink`). Manual override (IP / `0042.local`, check `/api/v1/version`) — **not done**; goes with the `node` page |
| 2 | Cleartext HTTP | **Done** |
| 3 | Bind traffic to Wi-Fi (AP has no internet) | **Done** |
| 4 | Local storage (theme, Reticulum read marks) | Read marks read-only; write (`rnsMarkRead`) + theme **not done** |
| 5 | Confirm / prompt dialogs | **Not done** (needed from the radios page on) |
| 6 | TAK cert downloads (`/api/v1/tak/certs/{name}`) | **Not done** (tak page) |
| 7 | `ACCESS_LOCAL_NETWORK` permission (Android 17) | **Done** |
| 8 | LineageOS Network access ON | Manual per phone — documented in `docs/04-install-on-a-phone.md` |

## 9. Remaining work (in the agreed build order)

First: ask me to confirm group 1 bits I haven't checked yet: `?` help panel,
● unread markers, Back from a placeholder page.

Shell pieces still to add (as the pages below need them, in `ui/shell/`):
`Item` types `button` (with optional inline action / ON-OFF switch),
`fselect`, `fnum` (min/max/step), `ftext` (max, placeholder), `compose`
(pinned box + Send); POST/PUT/DELETE in `NodeApi`; confirm + prompt dialogs;
status-line `msg` from actions; "don't refresh while editing"; stick-to-bottom
for `mc_chat` / `rns_chat`; WebSockets (`/api/v1/messaging/ws`,
`/api/v1/modem73/ws`) with polling fallback.

| Group | Pages | Notes |
|---|---|---|
| 1 | shell + header + `home` | **Done** |
| 2 | `monitor`, `linktest` | read-only tables + link test buttons |
| 3 | `radios` | ON/OFF switches (config save + apply; AP = live `POST /api/v1/rf/ap`) — **AP off cuts the phone's link, confirm first** |
| 4 | `meshtastic`, `mc_chats`, `mc_chat`, `mc_pick`, `mc_react`, `mc_nodes`, `mc_node`, `mc_positions`, `mt_radio`, `mt_channel`, `mt_ch_share`, `mt_ch_apply`, `mt_ch_join`, `mt_heartbeat`, `mt_txrate` | radio ops poll `/config/op-status` |
| 5 | `reticulum`, `rns_node`, `rns_rnode`, `rns_modem73`, `rns_heard`, `rns_add`, `rns_chat`, `rns_contact` | DM WebSocket, read marks |
| 6 | `config`, `update`, `node` | `node` also gets theme select (5 themes) + node-address override |
| 7 | `tak`, `halow`, `tailscale`, `voice` (page) | TAK cert download; HALOW can't be tested on node 42 (no radio) |
| later | `/voice` handset | **Built** on branch `ptt` (page `voice_ptt`, `net/VoiceLink.kt`, `ui/shell/HandsetView.kt`); see `03-dashboard-app.md` §3.35 |

Per group: write code → give me the build command → I install → you check on
the phone (screenshot: `adb exec-out screencap -p > /tmp/s.png`, then read it)
against the web UI at `http://10.20.42.1/` → log in `docs/03-dashboard-app.md`
Log → give me the git command.

Source for each page: `docs/03-dashboard-app.md` §3 and
`~/Desktop/Repos/V3_OS/nucleusd/web/app.js` (`const PAGES`, actions from ~line 2187).

## 10. Cautions

- Don't toggle the **AP off** or the **Wi-Fi mesh off** on node 42 while
  testing without asking — AP off drops the phone's link; mesh off drops node
  47. Same for **reboot / power off / update** buttons.
- Meshtastic **apply / channel changes reboot the LoRa radio** and can change
  the channel key — don't run them as tests without asking.
- `config` Save/Apply on the real node changes the node — test with dry-run
  or ask first.
- Don't uninstall LineageOS system apps on the phone.
- `_derived` in `/api/v1/config` contains Wi-Fi passwords — don't log it.
