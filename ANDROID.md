# YJ-SCAN v0.2
Graphical demo cluster; BLE and logging deferred. Celsius, km/h, MAP absolute PSI. TPS 0.86–4.12 V provisional calibration. Speed raw mph assumption unverified. Narrowband crossover is not AFR or verified closed-loop. IAC steps are commanded, gauge scales visual only. PCM voltage raw/16, no offset. IAT unverified. Debug signing may require uninstall of previous version.

## v0.2.1
Compact dark cluster, numbered primary dials, temperature columns, battery-shaped voltage indicator, ignition dial, compact cam/crank strip, persistent selection/order, drive view hides app navigation and keeps screen awake. Primary instruments stay in their own row. No calibration notes on dashboard; amber question marks identify provisional values. Existing calibration record retained in repository. O2 is narrowband indication, not AFR. Scales are illustrative, not warning thresholds. BLE remains unimplemented.

## v0.2.2 Heritage
Factory-inspired charcoal panels, orange needles, cream markings, circular primary dials and semicircular auxiliary gauges. Adaptive heights, immersive Drive View, reordered default auxiliary gauges. No warning zones are claimed. Existing sensor decoding retained. Demo only. Layout requires device validation.

## v0.2.3
Final Heritage layout adjustments: tighter height budget, larger dial faces within available space, RPM x1000 label, amber navigation selection, matching intake temperature dial. Device validation pending. No decoder or BLE changes.

## v0.3
BLE scan filtered by protocol service UUID; subscribe to live and status characteristics sequentially; automatic reconnect while live mode is active; stale per-PID readings cleared after 5 seconds; no valid PCM values shown when disconnected. Android runtime permissions required. Demo remains default. Live fault codes and logging deferred. Firmware advertisement and real notification cadence require hardware validation. O2 qualitative voltage indication is not AFR or confirmed closed-loop operation. Cam/crank remains unavailable.

## v0.3.1
Setup Bluetooth diagnostics: connected RSSI queried approximately every 2 seconds after subscriptions, advertisement RSSI, min/max and last signal, signal history with gaps, live packet rate/count/age, malformed count, connection and reconnection counters, Android GATT status and explicit app timeout reasons. Session-only history; no firmware or decoding changes. Existing 15-second live-packet timeout retained for comparison. Hardware testing pending.
