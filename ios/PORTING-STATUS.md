# iOS Port Status

Updated: 2026-11-30

## Implemented in source (not yet device-verified)

- [x] Native SwiftUI application shell and Arabic RTL layout
- [x] Local persistent state in Application Support
- [x] Study session lifecycle and recovery
- [x] Monotonic elapsed-time calculation with wall-clock jump detection
- [x] Debt: cap 60 minutes, consume up to 20 minutes on next session
- [x] Strict early-abandon rule: before halfway, register attempt + 3 debt minutes
- [x] Normal early abandon: failed record + 5 debt; strict after halfway + 10 debt
- [x] Background-return exit accounting as a best-effort approximation
- [x] Before/after proof photo data
- [x] Post-session self-review
- [x] Subject management and lesson labels
- [x] Android rank thresholds and aggregate score formula
- [x] History, daily stats, streaks, goal, challenge, motivation tone/dream
- [x] User-authorized local daily reminder notification (not device-verified)
- [x] Image downscaling/compression and reduced per-second disk writes
- [x] JSON backup/restore including photo data
- [x] XCTest coverage for scoring, debt, strict abandonment, proof backup, streak rules
- [x] CI workflow uses the runner's selected Xcode and dynamically finds an iPhone simulator

## Not implemented / platform-limited

- [ ] FamilyControls + ManagedSettings + DeviceActivity integration and Apple entitlement approval
- [ ] Reliable application-level blocking equivalent to Android AccessibilityService (iOS does not provide a general equivalent)
- [ ] Preventing force quit or guaranteeing violation detection when iOS terminates the app
- [ ] DND mode integration comparable to Android notification policy access
- [ ] Scheduled application-blocking windows and package selection
- [ ] Camera capture flow for before/after evidence (Photos library picker is implemented)
- [ ] Exact parity for Android reminders/alarms and background service behavior
- [ ] Real-device testing with a free Apple ID
- [ ] Signed IPA installation and refresh procedure validation

## Verification state

- The previous CI run was cancelled before a build result was produced.
- The expanded implementation is committed only on `ios-port`; the new CI run must pass before build success is claimed.
- No iPhone device is available in the current project context; simulator build/test is the attainable verification target here.
- Never merge this branch into `main` or replace the Android release as part of iOS development.
