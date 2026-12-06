# Step 2 — LineageOS (no GApps) on the Pixel 4 XL

Status: **Done** (2026-12-06). LineageOS 24.0 installed and verified; phone
on the Nucleus AP in airplane mode and reaching the node API. See the log at
the bottom.

Device: Google **Pixel 4 XL**, LineageOS codename **`coral`**.
(The Pixel 4 is `flame` — its files are different. Never mix them.)

Sources (checked 2026-12-06):

- Device page: <https://wiki.lineageos.org/devices/coral/>
- Install guide: <https://wiki.lineageos.org/devices/coral/install/>
- Downloads: <https://download.lineageos.org/devices/coral/builds>
- Google factory images: <https://developers.google.com/android/images#coral>

## Facts

| Item | Value |
|---|---|
| Support | Official. Maintainers: mikeioannina, npjohnson |
| LineageOS version | 24.0 (Android 17), kernel 4.14 |
| Required stock firmware before install | **Android 13**, latest build |
| Latest Android 13 build for coral | **TP1A.221005.002.B2** (Feb 2023) |
| Factory image | `coral-tp1a.221005.002.b2-factory-db99b1f8.zip` |
| Factory image SHA-256 | `db99b1f89e2fea16cbf48c876809c78d6dc46279e7311ab52d00d8125ef3a5d9` |
| Google apps | **Not installed** (add-ons section skipped) |

LineageOS warns: do **not** uninstall system apps afterwards — it already ships
a minimal set, and removing apps can break the system. Disable only.

## A. Phone checks (no changes made)

Record results here before going further.

| Check | Where | Result |
|---|---|---|
| Model is Pixel 4 XL | Settings → About phone | Pixel 4 XL (confirmed by user) |
| Android version | Settings → About phone → Android version | 13 ✅ |
| Build number | Settings → About phone → Build number | TP1A.221005.002.B2 ✅ (exactly the required build → **skip section D**) |
| OEM unlocking toggle | Settings → System → Developer options | Enabled ✅ (`sys.oem_unlock_allowed = 1`) |
| USB connection | `lsusb` on laptop | Seen as `18d1:4ee1` (MTP) ✅ |
| `adb devices` sees phone | Laptop | ✅ `18CACS00001BTX device product:coral model:Pixel_4_XL` |

Verified over adb on 2026-12-06:

```
ro.product.device          = coral
ro.product.model           = Pixel 4 XL
ro.build.version.release   = 13
ro.build.id                = TP1A.221005.002.B2
ro.boot.flash.locked       = 1        (bootloader still locked)
ro.boot.verifiedbootstate  = green    (stock, unmodified)
sys.oem_unlock_allowed     = 1
Google accounts            = 0        (no FRP risk)
battery                    = 64 %, USB powered
```

**All pre-checks pass.** Next destructive action is section C (unlock).

How:

1. Settings → About phone → tap **Build number** 7 times (enables Developer options).
2. Settings → System → Developer options:
   - **OEM unlocking**: must be switchable **on**. If greyed out (typical of
     Verizon-sold units) the bootloader cannot be unlocked → **stop**.
   - **USB debugging**: on.
3. Plug into the laptop, accept the "Allow USB debugging" prompt, then:

   ```bash
   adb devices                                   # serial + "device"
   adb shell getprop ro.product.device           # must print: coral
   adb shell getprop ro.build.version.release    # want: 13
   adb shell getprop ro.build.id                 # want: TP1A.221005.002.B2
   ```

## B. Before anything destructive

- Back up anything wanted from the phone — **unlocking erases everything**.
- Remove all Google accounts (Settings → Passwords & accounts) to avoid
  Factory Reset Protection lock-out.
- Battery charged above 50 %; use a known-good USB cable directly into the laptop.

## C. Unlock the bootloader (ERASES THE PHONE)

```bash
adb -d reboot bootloader
fastboot devices          # must list the phone
fastboot flashing unlock  # confirm on the phone with volume keys + power
```

The phone resets. Re-enable Developer options + USB debugging afterwards
if the phone boots back to stock.

## D. Get onto the required firmware (only if needed)

Skip if the checks in A already show Android 13 / `TP1A.221005.002.B2`.
Otherwise flash Google's final Android 13 factory image (needs the unlocked
bootloader from C):

```bash
cd ~/Downloads
wget https://dl.google.com/dl/android/aosp/coral-tp1a.221005.002.b2-factory-db99b1f8.zip
echo "db99b1f89e2fea16cbf48c876809c78d6dc46279e7311ab52d00d8125ef3a5d9  coral-tp1a.221005.002.b2-factory-db99b1f8.zip" | sha256sum -c
unzip coral-tp1a.221005.002.b2-factory-db99b1f8.zip
cd coral-tp1a.221005.002.b2
adb -d reboot bootloader     # or Volume Down + Power from off
./flash-all.sh
```

Let it boot once into stock Android 13 to confirm it works.

## E. Flash LineageOS

Download from <https://download.lineageos.org/devices/coral/builds>, latest
24.0 build — all three files must come from the **same build**:

- `dtbo.img`
- `boot.img` (this is Lineage Recovery)
- `lineage-24.0-<date>-nightly-coral-signed.zip`

Verify each file against the SHA-256 shown on the downloads page
(`sha256sum <file>`).

Build used: **lineage-24.0-20261204-nightly** (from
`https://download.lineageos.org/api/v2/devices/coral/builds`), downloaded to
`~/Downloads/lineage-coral-20261204/` (outside the repo):

| File | SHA-256 |
|---|---|
| `dtbo.img` | `3350d11c8ff7a0a45ef454d6235ccc76e54be5c20532a57755f64ba0db3b2a64` |
| `boot.img` | `97c3687e8fe13166c2216d6fe0c2a344be0ebf7dc8d79d75ff753d1ec24614c6` |
| `lineage-24.0-20261204-nightly-coral-signed.zip` | `8ffe00a6afedf8eac2fdcc39295b265f1552101a68e708f950eba9140ddadb74` |

```bash
cd ~/Downloads/lineage-coral-20261204
B=https://mirrorbits.lineageos.org/full/coral/20261204
wget -c $B/dtbo.img $B/boot.img $B/lineage-24.0-20261204-nightly-coral-signed.zip
sha256sum -c SHA256SUMS
```

The build page also lists `super_empty.img`, `vbmeta.img` and
`build-manifest.xml` — not used by the install guide; ignore.

1. Flash dtbo (phone in bootloader mode — Volume Down + Power from off):

   ```bash
   fastboot flash dtbo dtbo.img
   fastboot reboot bootloader
   ```

2. Flash Lineage Recovery:

   ```bash
   fastboot flash boot boot.img
   ```

   Then use the volume keys to select **Recovery Mode**, power to confirm.
   The recovery must show the LineageOS logo — if not, redo E.1–E.2.

3. In recovery: **Factory Reset → Format data / factory reset**, then back
   to the main menu.

4. In recovery: **Apply update → Apply from ADB**, then on the laptop:

   ```bash
   adb -d sideload lineage-24.0-<date>-nightly-coral-signed.zip
   ```

   Output stopping at ~47 % with `adb: failed to read command: Success` is
   normal per the LineageOS guide.

5. When asked "reboot to recovery to install add-ons?" → **No**
   (no GApps).

6. **Reboot system now**. First boot can take up to ~15 minutes.

## F. After first boot

- Connect to the Nucleus AP Wi-Fi; choose to stay connected when Android
  reports no internet.
- Settings → Network & internet → Airplane mode **on**, Wi-Fi **on**.
- A "bootloader unlocked" warning shows on every boot — expected, ignore.
- Re-enable Developer options + USB debugging (needed to install the app in
  step 3).

## Log

| Date | Action | Result |
|---|---|---|
| 2026-12-06 | Model confirmed as Pixel 4 XL (`coral`) | Plan written |
| 2026-12-06 | Firmware check: Android 13, TP1A.221005.002.B2 | Matches requirement; section D not needed |
| 2026-12-06 | Phone plugged in | Visible on USB (MTP); not yet visible to adb |
| 2026-12-06 | OEM unlocking + USB debugging enabled, adb authorised | All pre-checks pass (see section A) |
| 2026-12-06 | Downloaded lineage-24.0-20261204 dtbo/boot/zip | `sha256sum -c`: all 3 OK |
| 2026-12-06 | `adb -d reboot bootloader`; `fastboot getvar` | In fastboot, `product: coral`, `unlocked: no` |
| 2026-12-06 | `fastboot flashing unlock` | `OKAY` — awaiting on-phone confirmation |
| 2026-12-06 | Unlock confirmed on phone | `unlocked: yes`, `current-slot: b` |
| 2026-12-06 | `fastboot flash dtbo dtbo.img`; `fastboot reboot bootloader` | `dtbo_b` OKAY |
| 2026-12-06 | `fastboot flash boot boot.img` (Lineage Recovery) | `boot_b` OKAY |
| 2026-12-06 | Recovery: Format data / factory reset; Apply from ADB | Phone in `sideload` mode (`product:coral`) |
| 2026-12-06 | `adb -d sideload lineage-24.0-20261204-nightly-coral-signed.zip` | Host counter stalled at ~47% (normal per guide); phone reported install complete after ~5 min. Host final output: `Total xfer: 1.00x`, exit 0 ✅ |
| 2026-12-06 | "Reboot to recovery to install add-ons?" | **No** (no GApps) → Reboot system now |
| 2026-12-06 | First boot, setup (no accounts), USB debugging re-enabled | adb sees `device product:coral` ✅ |
| 2026-12-06 | Joined `0042-nucleus-ap`; airplane mode on, Wi-Fi on | Rejoined `SETUP-B8AD` at first; switched back by hand. Node API reachable ✅ |

### Result (verified over adb, 2026-12-06)

```
ro.product.device               = coral
ro.product.model                = Pixel 4 XL
ro.build.version.release        = 17
ro.build.version.sdk            = 37
ro.lineage.version              = 24.0-20261204-NIGHTLY-coral
ro.build.version.security_patch = 2026-11-01
ro.boot.verifiedbootstate       = orange   (expected: bootloader unlocked)
installed packages              = 242
com.google.android.gms          = absent   (no Google Play services)
com.android.vending             = absent   (no Play Store)
Wi-Fi                           = on, connected to "SETUP-B8AD"
airplane mode                   = off
```

The remaining `com.google.*` packages are Pixel hardware/vendor components
shipped by LineageOS for this device (camera services, IMS/RIL, eSIM, carrier
config, etc.), not Google apps. Per LineageOS: do not uninstall them.

### Section F result (verified over adb, 2026-12-06)

Airplane mode turned on from the laptop, then Wi-Fi turned back on:

```bash
adb shell cmd connectivity airplane-mode enable
adb shell cmd wifi set-wifi-enabled enabled
```

```
airplane_mode_on        = 1
Wi-Fi                   = connected to "0042-nucleus-ap", 5 GHz, RSSI -42 dBm
phone IP                = 10.20.42.25/24 (DHCP from node)
gateway / DNS           = 10.20.42.1 (the node's br-lan)
"no internet" network   = kept (acceptUnvalidated)
GET http://10.20.42.1/api/v1/version  -> {"version":"0.26.3"}
GET http://0042.local/api/v1/version  -> {"version":"0.26.3"}   (mDNS name works)
GET http://10.20.42.1/openapi.json    -> full API spec served
```

The node API answers from the phone without a password (AP clients are
trusted by nginx).

**Gotcha:** two Wi-Fi networks are saved on the phone (`SETUP-B8AD`, which has
internet, and `0042-nucleus-ap`). After airplane mode + Wi-Fi on, Android
rejoined `SETUP-B8AD` because it prefers networks with internet; it was switched
back to `0042-nucleus-ap` by hand. To stop it happening, forget the other network
(Settings → Network & internet → Internet → SETUP-B8AD → Forget, or
`adb shell cmd wifi forget-network 0`).

Note for step 3: the node runs V3 OS **0.26.3**; the local `V3_OS` checkout is
0.26.1. Pull `V3_OS` before mirroring the dashboard so the app matches the
node.

Note: fastboot 37.0.3 prints `Fetching super ... FAILED (... Invalid command
fetch:super ...)` before each flash. The Pixel 4 XL bootloader doesn't support
the `fetch` command; fastboot falls back and the flash itself reports `OKAY`.
Harmless.
