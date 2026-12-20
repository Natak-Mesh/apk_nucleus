# Feature plan (app-only features)

New features beyond duplicating the web dashboard. All use the existing node
API (`docs/03-dashboard-app.md` §4) unless marked otherwise.

Status: `todo` · `in progress` · `done`

## Keep

### 1. Chat notifications (app closed) — todo
- **Goal:** Android notification for new Meshtastic / Reticulum messages
  while the app is closed.
- **Data:** `GET /api/v1/meshtastic/client` (`chats[].unread`),
  `GET /api/v1/messaging/rns/latest` (same as `data/Unread.kt`).
- **Open questions:**
  - Background polling (foreground service / WorkManager) vs. holding
    `WS /api/v1/messaging/ws` open.
  - Poll interval / battery cost.
  - Behaviour when off the Nucleus AP.

### 2. Link history graphs — todo
- **Goal:** graph link quality and signal per peer over time.
- **Data:** `GET /api/v1/status` → `wifi_peers[]` / `halow_peers[]`
  (`link_pct`, `signal_avg_dbm`); `GET /api/v1/meshtastic/nodes` (`snr`).
- **Open questions:**
  - Record only while the app is open, or in the background?
  - Storage on the phone and retention period.
  - Where the graph lives (Monitor page / per-peer page).

### 3. Walk-test coverage map — todo
- **Goal:** record phone GPS with link quality while walking; show a
  coverage map and/or export it.
- **Data:** phone GPS + the same fields as #2.
- **Open questions:**
  - Map source offline (no internet on the AP).
  - Export format (CSV / GPX / KML).
  - Location permission.

### 7. Home-screen widget — todo
- **Goal:** quick status without opening the app.
- **Data:** peer count (`wifi_peers`, `halow_peers`), LoRa nodes heard
  (`GET /api/v1/meshtastic/nodes`), unread messages (#1).
- **Open questions:**
  - Which fields to show.
  - Refresh interval.
  - Tap actions (open app / specific page).

## Discuss

### 4. Link-loss alerts — todo
- **Idea:** vibrate / sound when a peer goes lost, a radio turns off, or
  Meshtastic goes receive-only.
- **Data:** `GET /api/v1/status` (`mesh_nodes[].reachable`, `radios`).

## Low priority

### 5. QR scan to join channel — todo
- **Idea:** scan a channel QR with the camera → `POST /api/v1/meshtastic/config/channel-url`.
- Needs a camera / QR library.

## Dropped

- 6. Multi-node switching — not a reasonable use case.

## Needs API work (not planned)

- Live traffic feed (Wi-Fi + Meshtastic, filterable).
- Phone GPS as the node's Meshtastic position.
- Sending photos / files over Reticulum.
