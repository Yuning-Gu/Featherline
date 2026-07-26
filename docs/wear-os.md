# Wear OS companion

The `:wear` module is a paired companion, not a second medication database. It
shows the phone's widget-derived schedule, exposes a next-dose Tile, and sends
explicit quick-log requests back to the phone.

## Trust boundary

- Room + SQLCipher on the phone remains the only source of truth.
- The phone sends only display-ready scheduled-dose rows: group and schedule
  identifiers, scheduled time, completion status, and localized display text.
- If “Hide medication details” is enabled, medicine, route, and dose text are
  blanked before the payload leaves the phone.
- The watch stores the latest snapshot with AES-256-GCM under a key generated
  in its own Android Keystore. Watch backup is disabled.
- The watch never receives PK curves, blood tests, journal notes, stock levels,
  database keys, or backup passwords.

## Transport

`wear-protocol` owns the bounded binary codec and the three Data Layer paths:

- `/featherline/dose-snapshot` — phone-to-watch cached display snapshot.
- `/featherline/request-dose-snapshot` — watch-to-phone refresh request.
- `/featherline/log-dose` — watch-to-phone scheduled-slot quick log.

Only the phone's `play` flavor registers `GooglePlayWearListenerService` and
binds `GooglePlayWearSnapshotSink`. The other distribution flavors inject an
empty sink set and contain no Play Services Wearable dependency.

## Quick-log validation

The watch command contains a group UUID, optional schedule-time UUID, and ISO
local scheduled time. The phone parses each field strictly, then calls
`MedicationReminderActionHandler.logNow`. That existing path reloads current
groups and logs, computes only missing entries, deducts stock, clears snoozes,
reschedules reminders, and rebuilds snapshots. A stale or repeated Tile tap
therefore cannot bypass the normal slot-level deduplication.

## Surfaces

- `MainActivity` shows today's grouped schedule and enables logging only for
  due-soon or overdue slots.
- `FeatherlineTileService` shows the next actionable slot. Upcoming slots are
  informational; the Tile only exposes its action for due-soon or overdue
  entries.

## Development validation

```bash
./gradlew \
  :wear-protocol:test \
  :wear:testDebugUnitTest \
  :wear:lintDebug \
  :wear:assembleDebug \
  :app:testPlayDebugUnitTest \
  :app:assemblePlayDebug
```

End-to-end Data Layer behavior must also be verified on a paired Wear OS
emulator/phone emulator pair or physical devices signed with the same key.
