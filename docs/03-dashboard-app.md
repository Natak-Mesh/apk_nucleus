# Step 3 — Nucleus dashboard app (APK)

Status: **spec drafted, awaiting review** (2026-12-06). No app code yet.

Goal: a standalone Android app that **duplicates the existing V3 OS web
dashboard** — same pages, same values, same actions — calling the node's
`/api/v1` API directly instead of through a browser. Nothing more.

Out of scope: ATAK plugin/integration, new features the web UI doesn't have,
changes to V3_OS.

## Source of truth

| Item | Value |
|---|---|
| Repo | `/home/natak/Desktop/Repos/V3_OS` |
| Version | **0.26.3** (HEAD `1752d08`, 2026-12-06) — same as node `0042` |
| Dashboard page definitions | `nucleusd/web/app.js` — `const PAGES` (lines 512–2184) + actions (2187–2971) |
| Shell (navigation, refresh, help) | `nucleusd/web/cli.js` |
| Layout / themes | `nucleusd/web/index.html`, `nucleusd/web/cli.css` |
| Soft-PTT handset | `nucleusd/web/voice.html` (separate page, `/voice-ws`) |
| API reference | `docs/API.md`; live spec at `http://<node>/openapi.json` |

When V3_OS changes, re-check `PAGES` in `app.js` against this document.

## Target environment (verified in step 2)

| Item | Value |
|---|---|
| Phone | Pixel 4 XL (`coral`), LineageOS 24.0, Android 17 (API 37), no Google services |
| Network | Phone on node AP (`0042-nucleus-ap`), airplane mode on, Wi-Fi on |
| Node address | Phone's gateway / DNS = node `br-lan` (`10.20.42.1` for node 42); also `0042.local` |
| API access | `http://<gateway>/api/v1/...` — no auth for AP clients (nginx trusted CIDRs) |
| Build tools | `~/Android/Sdk`, `platforms/android-37.0`, `build-tools/37.0.0`, JDK 21 (see step 1) |

---

## 1. How the web dashboard works (what the app must reproduce)

The web UI is a **menu-driven TUI**, not a set of free-form screens.

**Persistent header** (all pages), refreshed every **5 s**:

- `node` = `GET /api/v1/config` → `_derived.hostname` (loaded once)
- `ip` = `GET /api/v1/status` → `interfaces.wlan1.addrs[0]` (without `/24`)
- `mesh` = from `GET /api/v1/status`:
  - `radios.mesh.on == false` → **RF OFF** (warn)
  - `services["nucleus-mesh"] != "active"` → **DOWN** (bad)
  - else `neighbour_nodes.length` → **"N node(s)"** (ok if > 0, warn if 0)
- `?` help button

**Page body** is a list of *items*:

| Type | Behaviour | Android equivalent |
|---|---|---|
| `nav` | opens another page (optionally with params) | list row → navigate |
| `button` | runs an action; may have an inline secondary `action` (e.g. "req path", ON/OFF switch) | row + trailing button/switch |
| `fselect` | pick one of `options` | dropdown / picker |
| `fnum` | integer with `min`/`max`/`step` | number stepper / field |
| `ftext` | text input (`max` length, `placeholder`) | text field |
| `content` | read-only info (tables, key/value lines, warnings) | read-only cards / tables |
| `compose` | message input pinned at the bottom + Send | bottom compose bar |

Shell behaviour:

- **Auto-refresh**: pages with `dynamic: N` rebuild every N ms without losing
  the cursor or interrupting an edit.
- **Status message line**: every action reports success/failure text
  (`S.msg(text, ok)`). App needs an equivalent (snackbar / status bar).
- **Confirm dialogs** before destructive actions; **prompt dialogs** for rename.
- **Help (`?`)**: `GET /api/v1/manual/{page}[?section=<heading>]` → markdown
  "Quick help" for the page (each page has a `help` key, listed below).
- **Controls**: ▲ ▼ ENTER BACK buttons + keyboard. On Android, touch replaces
  these; system Back = BACK.
- **Themes**: `classic`, `htop`, `day`, `dark`, `night` — client-side only,
  stored per device. Colours in `cli.css` (classic: bg `#0c0c0c`, card
  `#111111`, text `#c8c8c8`, ok/accent `#00ff88`, off `#ff4444`, warn `#ffaa00`).
- **Unread markers** (`●`) on menu entries — see `home`.
- Request helper returns `{ok, status, d}`; errors show `d.detail`.

---

## 2. Page map

```
home (Main Menu)
├── monitor (MESH CONNECTIONS) ── linktest
├── voice (VOICE (PTT)) ── /voice soft-PTT handset
├── meshtastic (MESHTASTIC)
│   ├── mc_chats ── mc_chat ── mc_pick ── mc_react
│   │                       └─ mc_node (DMs)
│   ├── mc_nodes ── mc_node ── mc_chat
│   ├── mc_positions ── mc_node
│   ├── mt_radio (RADIO CONFIGURATION)
│   ├── mt_channel ── mt_ch_share / mt_ch_apply / mt_ch_join
│   ├── mt_heartbeat
│   └── mt_txrate
├── radios (RADIOS AND INTERFACES)
├── reticulum (RETICULUM)
│   ├── rns_chat ── rns_contact
│   ├── rns_add
│   ├── rns_heard (NETWORK)
│   └── rns_node ── rns_rnode / rns_modem73
├── tailscale (TAILSCALE (VPN))
├── config (RADIO CONFIGURATION — node config)
├── halow (HALOW)                      — only if status.radios.halow.present
├── tak (TAK SERVER / OPENTAKSERVER)   — only if tak/status.installed
├── update (SYSTEM UPDATE)
└── node (NODE SETTINGS)
```

34 pages in `PAGES`, plus the separate `/voice` handset page (3.35).
Refresh interval shown in brackets where the page is dynamic.

---

## 3. Pages in detail

### 3.1 `home` — Main Menu [5 s] (help `README`)
Calls: `GET /api/v1/status`, `GET /api/v1/tak/status`, unread checks.

Menu, in order: MESH CONNECTIONS, VOICE (PTT), `●`MESHTASTIC, RADIOS AND
INTERFACES, `●`RETICULUM, TAILSCALE (VPN), RADIO CONFIGURATION (→ `config`),
HALOW *(if `radios.halow.present`)*, TAK SERVER / OPENTAKSERVER *(if
`tak.installed`; label from `tak.variant`)*, SYSTEM UPDATE, NODE SETTINGS.

Unread rules:
- Meshtastic: `GET /api/v1/meshtastic/client` → any `chats[].unread > 0`.
- Reticulum: `GET /api/v1/messaging/rns/latest` → any entry with
  `direction == "in"` and `ts` > the locally stored read mark for that peer
  (web keeps marks in `localStorage["nucleus-rns-read"]`; app stores locally).

### 3.2 `monitor` — Monitor [5 s] (help `monitor`)
Calls: `GET /api/v1/status`, `GET /api/v1/meshtastic/nodes`.

1. **Radio-off alerts** from `status.radios`, then nav "» OPEN RADIOS AND INTERFACES":
   - `mesh.on == false` → Wi-Fi mesh radio is OFF
   - else `mesh.rf_mismatch == true` → enabled but wlan1 still switched off
   - `meshtastic.receive_only == true` → receive-only
   - `halow.present && halow.enabled == false` → HaLow plugged in but off
2. **Wifi mesh peers** (`status.wifi_peers`), or "turned off" warning:
   Node (`ipv4|ipv6|mac`), Link (`link_pct`%), Signal (`signal_avg_dbm` dBm),
   Seen (from `inactive_ms`).
3. **HaLow mesh peers** (same table, `status.halow_peers`) — only if present.
4. **Mesh routes** (`status.mesh_nodes`): Node, Via (`direct` / `via` / — if
   unreachable), Iface, Cost (`metric/256`, 1 dp), Seen (next hop's peer
   `inactive_ms`; if unreachable, `last_seen` in warn colour).
5. **Meshtastic Nodes** (`meshtastic/nodes`): Node (`long_name|short_name|id`),
   Heard (ago; ok if < 300 s), SNR, Hops. Warn if `!bridge_running`.
   Receive-only hint.
6. nav "» LINK TEST (ping / throughput)" → `linktest`.

### 3.3 `linktest` — Link Test [5 s] (help `monitor#Link test`)
Calls: `GET /api/v1/status`, `GET /api/v1/meshtastic/client/nodes`, `GET /api/v1/messaging/rns/contacts`.

- `Link` select: `wifi`, `halow`, `lora`, `reticulum` (+ description per link).
- wifi/halow: `Peer` select — node ids ("0047" → 47) from `mesh_nodes`,
  `neighbour_nodes`, `wifi_peers`, `halow_peers` where IP is `10.20.1.<id>`.
  - PING → `POST /api/v1/linktest/ping {link, peer_id, count:5}`
  - THROUGHPUT SEND → `POST /api/v1/linktest/iperf {link, peer_id, secs:5, reverse:false}`
  - THROUGHPUT RECEIVE → same with `reverse:true`
- lora: `Node` select; TRACEROUTE → `POST /api/v1/meshtastic/client/nodes/{id}/traceroute`;
  shows the node's `traceroute` (towards/back hops with SNR, hop count, `rtt_s`).
- reticulum: `Contact` select; PROBE → `POST /api/v1/linktest/rnprobe {dest}`.
- One test at a time ("test running…"). "Last result": ping (dev → ip,
  received/sent, loss %, RTT min/avg/max), iperf (Mbit/s, bytes, seconds,
  retransmits), rnprobe (received/sent, RTT avg, hops, interface, RSSI/SNR/quality).

### 3.4 `tak` — TAK Server [5 s] (help `takserver`)
Calls: `GET /api/v1/tak/status` (`installed`, `variant`, `service`, `certs[]`).

- Not installed → message.
- `variant == "opentakserver"`: status, web UI `https://<host>:8444` (open
  button), truststore downloads (certs starting `truststore`).
- Official TAK Server: status, web admin `https://<host>:8443`, notes, one
  download per cert.
- Download = `GET /api/v1/tak/certs/{name}` (`.p12`) → Android download/share.

### 3.5 `radios` — Radios and Interfaces [5 s] (help `radios`)
Calls: `GET /api/v1/status` (`radios`, `interfaces`).

| Row | State | Action |
|---|---|---|
| Wi-Fi mesh | `radios.mesh.on` | config `mesh.enabled = !on` → save + apply. **Confirm** when turning OFF |
| Meshtastic | `radios.meshtastic.on` | config `meshtastic.tx_enabled = receive_only` (toggles TX) → save + apply |
| Access point | `radios.ap.on` | `POST /api/v1/rf/ap {on}` (live; resets ON at boot). **Confirm** when OFF — the phone is on this AP |
| eth0 DHCP server | `radios.eth0_dhcp.on` | config `eth0.mode = lan|wan` → save + apply. **Confirm** both ways |

Switch shows ON / OFF / — (unknown when `on == null`).

"save + apply" (`rfSaveAndApply`): `GET /api/v1/config`, drop `_derived`, set
the key, `PUT /api/v1/config`, then `POST /api/v1/apply?dry_run=false`; report
`units_restarted`.

Interfaces table: Iface, State (`oper_state|state`; ok if UP, off if absent),
Addr (`addrs` joined).

### 3.6 `halow` — HaLow [5 s] (help `halow`) — only when present
Calls: `GET /api/v1/status`, `GET /api/v1/config`.

- Status: Interface present/absent, IP (`_derived.halow_ip`), Channel
  (+ `freq_mhz`), Bandwidth, Service.
- Settings (working copy): Enabled on/off; Bandwidth (keys of
  `_derived.halow_channels`); Channel (list for that bandwidth; reset to the
  first valid one when bandwidth changes).
- Readout: centre = `902 + 0.5 × ch` MHz, band = centre ± bw/2.
- Collapsible US channel reference (all ch × bw).
- Read-only: `_derived.halow_ssid`, `mesh.country`.
- DEPLOY → read config, set `halow.{enabled,bandwidth_mhz,channel}`, PUT,
  `POST /api/v1/apply?dry_run=false`.

### 3.7 `tailscale` — Tailscale [5 s] (help `tailscale`)
Calls: `GET /api/v1/tailscale/status` (`installed`, `running`, `logged_in`,
`tailnet`, `self_ip`, `peers`), `GET /api/v1/tailscale/accounts`.

- Status connected / disconnected / logged out (+ tailnet, IP, peers).
- Connect / Connect (browser login) → `POST /api/v1/tailscale/up {}`;
  Disconnect → `POST /api/v1/tailscale/down`.
- Auth key field + "Join with auth key" → `POST /api/v1/tailscale/up {authkey}`.
- Response `auth_url` → show link (app: open in browser / copy).
- Log out (**confirm**) → `POST /api/v1/tailscale/logout`.
- If > 1 account: Tailnet select (`"<tailnet> — <account>"`, `*` = active) +
  Switch → `POST /api/v1/tailscale/switch {account: <id>}`.

### 3.8 `reticulum` — Reticulum [5 s + messaging WS] (help `reticulum`)
Calls: `GET /api/v1/reticulum/status`, `GET /api/v1/messaging/rns/status`,
`.../rns/contacts`, `.../rns/latest`, `.../rns/contacts/{hash}/path` (per
contact; read-only, no RF), `.../rns/heard`. Opens `WS /api/v1/messaging/ws`
while on the page.

- Warnings: rnsd not running; messaging disabled (then only "NODE STATUS & INTERFACES").
- "me: <name> · rename" → prompt → `PUT /api/v1/messaging/name {name}`;
  inline "announce" → `POST /api/v1/messaging/rns/announce`.
- Address line (`address`, `announce_mode`).
- "ANNOUNCE OVER RNODE / MODEM73" — only if that rnsd interface exists
  (short_name `RNode LoRa` / `MODEM73 Soundmodem`) →
  `POST /api/v1/messaging/rns/announce/{rnode|modem73}`.
- Contacts, newest activity first: `●` unread, name (nickname → announced
  name → hash[0:10]), path (`<iface type>:<name> <hops>h <age>`, "no path",
  or "no key yet"). Tap → `rns_chat`; inline "req path" →
  `POST .../rns/contacts/{hash}/path`.
- nav: ADD CONTACT, NETWORK (N heard), NODE STATUS & INTERFACES.

### 3.9 `rns_node` — Reticulum Node [5 s]
`GET /api/v1/reticulum/status`: rnsd up, uptime, path count; interfaces table
(hide `Shared Instance*` and `NucleusCtlInterface[*`): Interface, Mode, State,
RX, TX, Clients. nav: CONFIGURE RNODE → `rns_rnode`, MODEM73 → `rns_modem73`.

### 3.10 `rns_rnode` — RNode LoRa
Calls: `GET /api/v1/config/schema` (`$defs.ReticulumConfig.properties`),
`GET /api/v1/config` (`reticulum.rnode_*`).

Fields: RNode on/off; Frequency (MHz text, stored as Hz); Bandwidth (schema
enum, shown in kHz); spreading factor / coding rate / TX power (schema
min/max, titles). Buttons: Save (read-modify-write PUT of `rnode_*` only),
Apply (`POST /api/v1/apply?dry_run=false`), Reload.

### 3.11 `rns_modem73` — modem73 [3 s + `WS /api/v1/modem73/ws`] (help `modem73`)
`GET /api/v1/modem73/status` when the WS is down.

- Top warnings: offline (`error`), sound card disconnected.
- Receive: last sender, mode, last-10 OK/FAIL; level dBFS / SNR / BER coloured
  (level ok if −6…−40 and ≠ 0; SNR ≥ 15 ok, ≥ 10 warn; BER < 1 ok, < 3 warn).
  RX gain 0–35 → live `PUT /api/v1/modem73/mixer {rx_gain}` (debounce 300 ms).
- Transmit: Mode (`modes`, label "key (x.xx kbps)"); TX level 5–100 → live
  `PUT /api/v1/modem73/tx_level`; TX gain 0–37 → live `PUT .../mixer`;
  SEND TEST FRAME → `POST /api/v1/modem73/test`.
- Setup: modem73 on/off; Callsign (≤ 9; blank = node id); SAVE + APPLY →
  `POST /api/v1/modem73/save {mode, tx_level, rx_gain, tx_gain, enabled, callsign}`.
- Frames heard (When, From, Mode, SNR, Result) + CLEAR → `POST /api/v1/modem73/clear`.

### 3.12 `meshtastic` — Meshtastic Radio [5 s] (help `meshtastic`)
`GET /api/v1/meshtastic/status`: radio detected/not, bridge running/stopped
(enabled/disabled). nav: `●`CHATS, NODES, POSITIONS, RADIO CONFIGURATION
(`mt_radio`), SET CHANNEL, PRESENCE HEARTBEAT, CoT TX RATE LIMIT.

### 3.13 `mc_chats` — Chats [5 s]
`GET /api/v1/meshtastic/client`. Status line: `my_name my_id · online N ·
ch util % · air tx %`; receive-only / bridge-down warnings. Rows:
`● <unread>` `#channel` or `@DM` title · ago(`last_ts`) → `mc_chat {chat, title}`.

### 3.14 `mc_chat` — Chat [3 s, sticks to bottom]
`GET /api/v1/meshtastic/client/messages?chat=<key>` (marks read).

- Table: When, From (own messages highlighted), Message (with "↪ from: quote"
  if `reply_id` matches, reactions "emoji from"), State (DMs only; `failed` warn).
- "✕ replying to …" row cancels a pending reply.
- nav REPLY / REACT → `mc_pick`; NODE INFO (DMs) → `mc_node`.
- Compose (≤ 200) → `POST /api/v1/meshtastic/client/messages {chat, text, reply_id}`.

### 3.15 `mc_pick` — Reply / React
Last 30 messages with `pkt_id`, newest first. Tap = set reply target + back;
inline "react" → `mc_react`.

### 3.16 `mc_react` — React
👍 ❤️ 😂 😮 😢 ✅ → `POST /api/v1/meshtastic/client/react {chat, reply_id, emoji}` → back.

### 3.17 `mc_nodes` — Nodes [10 s]
`GET /api/v1/meshtastic/client/nodes`. Filter (name/short/id, ≤ 40); Sort
(`heard`, `name`, `hops`, `snr`, `distance`; favorites first); Show (`all` =
not ignored, `favorites`, `ignored`); "X of Y nodes". Rows: `★` name · ago ·
hops h · snr dB · battery % · distance → `mc_node {id}`.

### 3.18 `mc_node` — Node [5 s]
`GET /api/v1/meshtastic/client/nodes` (find by id). Name (long/short), ID,
Hardware, Role, Last heard, Hops/SNR, Battery (+ voltage), Ch util / air TX,
Uptime, Position (lat/lon 5 dp, alt), Distance · bearing, Traceroute
(pending / failed / hops with SNR).

Actions: DIRECT MESSAGE → `mc_chat {chat: id}`; TRACEROUTE / REQUEST POSITION
/ REQUEST TELEMETRY → `POST .../client/nodes/{id}/{traceroute|request_position|request_telemetry}`;
(UN)FAVORITE, (UN)IGNORE → `PUT .../client/nodes/{id}/{favorite|ignored} {on}`.

### 3.19 `mc_positions` — Positions [10 s]
`GET /api/v1/meshtastic/client/nodes`. "me: lat, lon" or "no position"
warning. Nodes with position, not ignored, nearest first: name · distance ·
bearing° · ago(`position.time|last_heard`) → `mc_node`.

### 3.20 `mt_radio` — Radio Configuration (Meshtastic radio)
Calls: `GET /api/v1/meshtastic/config` (cached), `GET /api/v1/meshtastic/freq?region&preset&name&slot`.

- "Read config from radio" → **radioOp**: `POST .../config/read`, then poll
  `GET .../config/op-status` every 2 s (max 90×) until `done` / `error`.
- Fields: Long name (≤ 39), Short name (≤ 4), Modem preset (8), Freq slot
  0..`num_slots` (0 = auto), **live frequency readout** (slot · low–high MHz;
  recompute locally for slot-only changes, refetch `/freq` when
  region/preset/name change), Channel name (≤ 11), Encryption key
  (`keep`/`random`/`default`/`none`), Region (15), Hop limit 1–7, TX power
  0–30, Role (11).
- "Apply to radio (reboots, ~30–120 s)" → `POST .../config/apply {changes}`
  with only non-empty fields; `psk` only if not `keep`; drop region/slot if
  unchanged; **confirm** if `psk` changes; then poll op-status as above.

Option lists (from `app.js`):
- Presets: LONG_FAST, LONG_SLOW, LONG_MODERATE, MEDIUM_FAST, MEDIUM_SLOW, SHORT_FAST, SHORT_SLOW, SHORT_TURBO
- Regions: US, EU_433, EU_868, ANZ, CN, JP, KR, TW, RU, IN, NZ_865, TH, UA_433, UA_868, LORA_24
- Roles: CLIENT, CLIENT_MUTE, CLIENT_HIDDEN, TRACKER, TAK, TAK_TRACKER, SENSOR, ROUTER, ROUTER_CLIENT, ROUTER_LATE, REPEATER

### 3.21 `mt_channel` — Set Channel
nav: SHARE CHANNEL, APPLY CHANNEL URL, JOIN PEER CHANNEL.

### 3.22 `mt_ch_share` — Share Channel
`channel_url` from the cached config (or "read config first") + QR from
`GET /api/v1/meshtastic/config/qr` (**SVG**, not JSON). URL must be copyable.

### 3.23 `mt_ch_apply` — Apply Channel URL
Text field + Apply → radioOp with `POST .../config/channel-url {url}`. Hint: radio reboots.

### 3.24 `mt_ch_join` — Join Peer Channel
"Query Nucleus peers" → `GET /api/v1/meshtastic/peers` (`peers[]`, `local`).
Comparison table: Nucleus IP, Channel, Key (fingerprint), Region, Preset,
Slot, Match (cells green when equal to local; unreachable rows marked).
One "Join <ip> (…)" button per differing peer with `has_channel_url` →
**confirm** → radioOp `POST .../config/join-peer {host}` → re-query peers.

### 3.25 `mt_heartbeat` — Presence Heartbeat
Heartbeat on/off, Interval 60–3600 step 60 (`config.meshtastic.heartbeat`).
Save → read-modify-write PUT config. "Send heartbeat now" → `POST /api/v1/meshtastic/heartbeat`.

### 3.26 `mt_txrate` — CoT TX Rate Limit (help `meshtastic#TX rate limit`)
TX rate limit 0–3600 s (`config.meshtastic.tx_min_interval_secs`, default 2).
Save → read-modify-write PUT config.

### 3.27 `config` — Config (node config form) (help `config`)
`GET /api/v1/config` on each build. Section headers show derived values.

| Section | Derived in header | Fields |
|---|---|---|
| Node | hostname, mesh IP | `node.id` 1–254 (blank = hostname), `node.name` |
| Wifi Mesh | subnet | `mesh.ssid`, `channel` 1–13, `password` (≥ 8), `subnet_prefix`, `country`, `mcast_ttl` 0–64, `mesh_802_ttl` 0–31, `rts_threshold` 0–2347 |
| Access Point | AP SSID | `ap.channel` 1–165, `password`, `name` (SSID override) |
| br-lan | IP | `br_lan.subnet_prefix` (blank = auto), `dhcp_pool_offset` 0–254, `dhcp_pool_size` 1–254, `dns` |
| eth0 | — | `eth0.mode` wan/lan, `dhcp_pool_offset`, `dhcp_pool_size`, `babel` on/off, `mcast_mode` off/br_lan/mesh_relay, `mcast_source_node_ids` (comma list) |
| Meshtastic Radio | — | `meshtastic.enabled`, `region`, `hat` (rak6421-slot1/slot2/auto), `gps` off/uart/i2c, `gps_serial_path`, `i2c_device`, `cot_bridge` |
| Web UI | — | `web.password` (blank = keep), `web.eth0_access` on/off |

Buttons: Save (not applied) → `PUT /api/v1/config` (drop `_derived`; omit
empty `node.id`, `node.name`, `br_lan.subnet_prefix`, `ap.name`);
Dry-run apply → `POST /api/v1/apply?dry_run=true`; Apply → `?dry_run=false`;
Reload. Report `changed` count + `units_restarted`, or validation `detail`.

### 3.28 `update` — Update (help `update`)
`GET /api/v1/update/check`. Status: error / offline / `install_pending`
(installed ≠ checkout) / up to date / N commits behind / ahead-diverged;
installed (`local_head`) → available (`remote_head`); `dirty` blocks update.
"Update now" (**confirm**) → `POST /api/v1/update/start`, then poll
`GET /api/v1/update/progress` every 2 s (≤ 10 min), show `log` lines; done when
`status == "finished"` (`rc` 0 or 1 = good). Tolerate the API dropping while
nucleusd restarts. Refresh button.

### 3.29 `node` — Node Settings (help `power`)
- Display theme select (5 themes, stored on the phone).
- Power: Reboot / Power off (**confirm**) → `POST /api/v1/power/{reboot|poweroff}`.

### 3.30 `rns_heard` — Network [5 s]
`GET /api/v1/messaging/rns/heard`, newest first: "+ name · hash[0:10] · no key
· N×, ago". Tap → `POST .../rns/heard/{hash}/add`; inline "ignore" →
`DELETE .../rns/heard/{hash}`.

### 3.31 `rns_add` — Add Contact
- Disabled message if `rns/status.enabled` is false.
- By address: Address (≤ 64; 32 hex), Nickname (≤ 40) →
  `POST .../rns/contacts {dest, name, source: "hash"}`.
- On the WiFi mesh: `GET .../rns/mesh-peers` minus known contacts →
  "+ name (ip)" → `POST .../rns/contacts {card, source: "mesh"}`.

### 3.32 `rns_chat` — DM [3 s, sticks to bottom, + messaging WS]
`GET .../rns/messages?peer=<hash>`, `GET .../rns/contacts/{hash}/path`.
Last 100: When, From (me / peer), Message, State. Marks read locally.
"Clear chat log" (**confirm**) → `DELETE .../rns/messages?peer=<hash>`.
Contact bar "name · path · contact »" → `rns_contact`; inline "req path".
Compose (≤ 200) → `POST .../rns/messages {dest, text}`.
WS frames `{event: "rns_message", message}` merged in live (others ignored).

### 3.33 `rns_contact` — Contact [5 s]
Address, nickname, announced name, key known/not, path, added via + age, last
heard. Buttons: Message; Rename (prompt) → `PATCH .../rns/contacts/{hash} {name}`;
Request path; Remove (**confirm**) → `DELETE .../rns/contacts/{hash}` → back.

### 3.34 `voice` — Voice [5 s] (help `voice`)
`GET /api/v1/voice/status`: PTT TX/idle, Channel (n + label), Talkers
(`sources.length`), Handset (`hardware` → "OpenVLM card <card>" / "none (phone
only)"), Transport, LoRa STT (if `lora.enabled`). "Set channel" select
(`channels[].n`) + Switch → `POST /api/v1/voice/channel {n}`.
"Open soft-PTT handset (/voice)".

### 3.35 Soft-PTT handset (`/voice` → `voice.html`)
Separate page: WebSocket `/voice-ws` (binary audio frames + JSON control
`hello`, `transport`, `channel`, `ptt {down: true|false}`), mic capture and
playback. Protocol (from `voice.html`):

- Audio: **16 kHz mono S16_LE, 20 ms frames = 320 samples = 640 bytes**, binary
  WS messages both ways; web uses a ~4-frame (80 ms) playback jitter buffer.
- Client → server JSON: `{"type":"hello"}` on open, `{"type":"ptt","down":true|false}`,
  `{"type":"channel","n":N}`, `{"type":"transport","mode":"ip"|"stream"}`
  (`stream` only if `stream.enabled && stream.ready`).
- Server → client JSON status: `node_id`, `hardware`, `wrong_ptt`, `channels`,
  `channel`, `transport`, `stream`, `sources` (talkers: node id, `lora`, `lora-<name>`).
- Reconnect 1.5 s after close. Web forces HTTPS only for browser mic access;
  nginx proxies `/voice-ws` on :80 and :443 to the daemon (127.0.0.1:5557).

**In the app** (page `voice_ptt` "Voice Handset", opened from the Voice page's
"» Open soft-PTT handset (/voice)"):
- `net/VoiceLink.kt`: `ws://<gateway>/voice-ws` (plain HTTP :80 — no HTTPS
  needed in an app); `hello` on open; reconnect 1.5 s after a drop; status
  pushes update node / headset / link / PTT warning / channels / transport /
  stream / talkers (messages with a `type` other than `status`, e.g. `texts`,
  are ignored).
- TX: `AudioRecord` 16 kHz mono PCM16, source `VOICE_COMMUNICATION` plus
  AEC / NS / AGC effects where available, 640-byte frames. `ptt down:true` is
  sent only once the mic is recording and TALK is still held (release during
  setup never latches); `ptt down:false` on release, page leave or app pause.
- RX: `AudioTrack` 16 kHz (media / loudspeaker), 4-frame (80 ms) prime, queue
  capped at 8 frames (drop oldest), re-prime after an underrun.
- `RECORD_AUDIO` declared; asked on the first TALK press.
- UI (`ui/shell/HandsetView.kt`, item `Item.Handset`): node · headset · link,
  warn boxes, round press-and-hold TALK (red while talking), Transport picks
  (IP Mesh / LoRa (streaming) — LoRa only if `stream.enabled && ready`;
  locked while talking), Channel picks, Receiving tags.
- The link only runs while the page is on screen (`onEnter`/`onResume` open,
  `onLeave`/`onPause` close — new `PageDef.onPause/onResume` hooks). No
  background talk/listen (would need a foreground service). No Spacebar /
  volume-key PTT.

---

## 4. Endpoint inventory used by the dashboard

| Area | Endpoints |
|---|---|
| Core | `GET /api/v1/status`, `GET/PUT /api/v1/config`, `GET /api/v1/config/schema`, `POST /api/v1/apply?dry_run=`, `GET /api/v1/manual/{page}` |
| RF / power / update | `POST /api/v1/rf/ap`, `POST /api/v1/power/{reboot,poweroff}`, `GET /api/v1/update/check`, `POST /api/v1/update/start`, `GET /api/v1/update/progress` |
| TAK | `GET /api/v1/tak/status`, `GET /api/v1/tak/certs/{name}` |
| Tailscale (`/api/v1/tailscale`) | `GET /status`, `GET /accounts`, `POST /up`, `POST /down`, `POST /logout`, `POST /switch` |
| Meshtastic radio (`/api/v1/meshtastic`) | `GET /status`, `GET /nodes`, `GET /config`, `GET /freq`, `POST /config/read`, `POST /config/apply`, `GET /config/op-status`, `POST /config/channel-url`, `GET /config/qr` (SVG), `GET /peers`, `POST /config/join-peer`, `POST /heartbeat` |
| Meshtastic client (`/api/v1/meshtastic`) | `GET /client`, `GET/POST /client/messages`, `POST /client/react`, `GET /client/nodes`, `POST /client/nodes/{id}/{traceroute,request_position,request_telemetry}`, `PUT /client/nodes/{id}/{favorite,ignored}` |
| Reticulum | `GET /api/v1/reticulum/status` |
| RNS messaging (`/api/v1/messaging`) | `GET /rns/status`, `GET/POST /rns/contacts`, `PATCH/DELETE /rns/contacts/{h}`, `GET/POST /rns/contacts/{h}/path`, `GET /rns/latest`, `GET/POST/DELETE /rns/messages`, `GET /rns/heard`, `POST /rns/heard/{h}/add`, `DELETE /rns/heard/{h}`, `GET /rns/mesh-peers`, `POST /rns/announce[/{iface}]`, `PUT /name`, `WS /ws` |
| Link test (`/api/v1/linktest`) | `POST /ping`, `POST /iperf`, `POST /rnprobe` |
| modem73 (`/api/v1/modem73`) | `GET /status`, `WS /ws`, `PUT /tx_level`, `PUT /mixer`, `POST /test`, `POST /clear`, `POST /save` |
| Voice | `GET /api/v1/voice/status`, `POST /api/v1/voice/channel`, `WS /voice-ws` |

Cross-checked against the V3_OS 0.26.3 backend (`api.py` + routers): all present.

---

## 5. App-specific requirements (needed to run as an app, not new features)

1. **Node address**: default to the Wi-Fi gateway (the node, on its AP);
   allow manual override (e.g. `0042.local` or an IP). Check with
   `GET /api/v1/version`.
2. **Cleartext HTTP** to the node: network security config allowing HTTP
   (HTTPS with the node's self-signed cert is not needed on the AP).
3. **Bind to Wi-Fi**: send app traffic over the Wi-Fi network even though it
   has no internet (`ConnectivityManager.bindProcessToNetwork` or a
   per-network socket factory).
4. **Local storage** for what the web UI keeps in `localStorage`: theme,
   Reticulum read marks.
5. **Confirm / prompt dialogs** for the same actions as the web UI.
6. **Downloads** (TAK certs) via Android download / share.
7. **Local network permission** (Android 17 / API 37): `ACCESS_LOCAL_NETWORK`
   declared in the manifest and requested at launch ("Nearby devices" prompt).
   Done.
8. **LineageOS per-app Network access** must be switched ON by hand on every
   phone (phone setting, not app code). See
   [04-install-on-a-phone.md](04-install-on-a-phone.md).

## 6. Decisions (settled 2026-12-06, session 2)

| # | Decision | Answer |
|---|---|---|
| 1 | UI toolkit | **Jetpack Compose** (Kotlin) |
| 2 | Look | **Native Material**, showing the same pages / values / actions as the web UI |
| 3 | Navigation | **Touch only**: tap = ENTER, system Back = BACK (no on-screen ▲ ▼ ENTER BACK) |
| 4 | Voice handset (`/voice`) | ~~Placeholder for now~~ → **Built** (branch `ptt`, 2026-12-19): app page `voice_ptt`, see §3.35 |
| 5 | Build order | shell + header + home → monitor → radios → meshtastic → reticulum → config / update / node → rest |
| 6 | Package / app name | **`org.natak.nucleus`** / **"Nucleus"** |
| 7 | Min SDK | **29** (Android 10+); compileSdk / targetSdk 37 |
| 8 | Signing | **Debug-signed**, installed with `adb install` (for now) |

Note on themes (decision 2): the web UI's `node` page has a theme select
(classic / htop / day / dark / night). With native Material the app keeps the
same select and maps each to a Material colour scheme using the `cli.css`
colours.

## Log

| Date | Action | Result |
|---|---|---|
| 2026-12-06 | Read V3_OS 0.26.3 web UI (`index.html`, `app.js`, `cli.js`, `cli.css`, `portal.html`, `voice.html` outline) | 34 `PAGES` + `/voice` mapped; spec written |
| 2026-12-06 | Checked doc sections against `PAGES` keys in `app.js` | All 34 covered, none extra |
| 2026-12-06 | Cross-checked dashboard endpoints against backend routes | All present |
| 2026-12-06 | Settled the 8 open decisions (§6) | Compose, Material, touch-only, voice placeholder, `org.natak.nucleus`, minSdk 29, debug-signed |
| 2026-12-06 | `android create empty-activity` → copied to repo root | Gradle 9.1.0 wrapper, AGP 9.0.1, Kotlin 2.3.20, Compose BOM 2026.03.01. Changes: `compileSdk { version = release(37) { minorApiLevel = 0 } }` (SDK has `android-37.0`, not `android-37`); removed `jvmToolchain(17)` to use the installed JDK 21. `./gradlew assembleDebug` succeeded (AGP warns it is older than compileSdk 37.0; 9.5.3 is available) |
| 2026-12-06 | Installed scaffold on the phone | Runs; shows template "Hello Android" |
| 2026-12-06 | Group 1 code: shell + header + home | AGP 9.5.3 + Gradle 9.6.0 wrapper; added OkHttp 5.5.1, kotlinx-serialization-json 1.10.0; removed template sample code and Navigation 3. Cleartext HTTP allowed (`network_security_config.xml`); process bound to Wi-Fi (`NodeLink`, request Wi-Fi without INTERNET capability); node = Wi-Fi gateway. Header (node/ip/mesh, 5 s), `?` help (manual markdown), page stack + system Back, `dynamic` refresh, home menu with ● markers and HALOW/TAK conditions. Other 33 pages show "not built yet". Built OK after fixing `--` in an XML comment |
| 2026-12-06 | First run on phone | "failed to connect to 10.20.42.1:80": Android 17 (targetSdk 37) blocks LAN traffic without runtime permission `ACCESS_LOCAL_NETWORK`. Fix: declared in manifest + requested at launch in `MainActivity` |
| 2026-12-06 | After granting Nearby devices: same error | LineageOS firewall had the app blocked (`dumpsys netpolicy`: `UID=10201 policy=262144 (REJECT_ALL)`). Fix on phone: Settings → Apps → Nucleus → Mobile data & Wi-Fi → Network access ON. Documented in `04-install-on-a-phone.md` |
| 2026-12-06 | **Group 1 tested on Pixel 4 XL vs node 42** | Works: header `node 0042-nucleus`, `ip 10.20.1.42`, `mesh 1 node` (green); Main Menu matches web order, TAK SERVER shown, HALOW hidden (radio not present). Not yet checked by Nathan: `?` help, ● markers, Back from placeholder pages |
| 2026-12-07 | **Monitor page: app-only mesh view (approved deviation from the web layout)** | Web's Wifi / HaLow peers + Mesh routes tables replaced by one card per direct peer (`ui/shell/MeshModel.kt`, `MeshView.kt`, built in `MonitorPage.kt`). Each card: a row per radio the peer is linked on (WiFi and/or HaLow at the same time) with Link % bar + %, signal dBm (coloured text), Seen; route summary (direct / next hop · radio · cost). Multi-hop routes nested under the radio link of their next hop (`via` + `iface`) with cost (their seen = the radio row above, not repeated). Unreachable nodes: "LOST — node · lost <age>" only (no last route). Reachable route whose next hop is not in that radio's peer list: "UNMATCHED ROUTES" (warn). Peer without a route: "no route yet". Meshtastic Nodes stays the plain web table. Link % bar is the only graphic (signal bars / SNR bars / heard dot dropped as visually inconsistent). Thresholds (app-only): link ≥80 ok / ≥50 warn / else off; signal ≥−60 ok / ≥−80 warn / else off. Same endpoints, alerts, empty messages, 5 s refresh |
| 2026-12-19 | Chat: keyboard shoved the message box to the top, over the log | `windowSoftInputMode="adjustResize"` was on `<application>` (ignored), so the window ran `adjust=pan` on top of Compose's `safeDrawingPadding` IME inset. Fix: moved to `<activity .MainActivity>`; `StickBottom` re-pins to the newest line when the list viewport shrinks |
