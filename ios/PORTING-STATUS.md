# Android → iOS feature parity

| Android feature | iOS implementation | Status |
|---|---|---|
| Study subjects and lessons | SwiftUI + local model | Partial |
| 10–360 minute sessions | Local session model | Partial |
| Persistent active session | Date-based recovery | Partial; background execution differs |
| Escape detection via Accessibility | No equivalent public API | Platform-limited |
| App blocking | FamilyControls + ManagedSettings | Not implemented; entitlement required |
| Debt rules | Domain model | Partial; rules need parity audit |
| Score and ranks | Domain model | Partial; exact Android Score rules not yet ported |
| Motivation (~90 messages, tones) | To be ported from Motivation.java | Not started |
| Before/after proof photos | PhotosPicker + file storage | Not started |
| Weekly challenge | To be ported | Not started |
| Statistics and usage | Charts + permitted Screen Time reports | Not started |
| DND | Focus/notification APIs are not equivalent | Platform-limited |
| ZIP backup/restore | ZIP-compatible export/import | Not started |
| Scheduled lock windows/exam mode | DeviceActivity where approved | Not started |

No feature in this table should be described as complete until implemented and tested.
