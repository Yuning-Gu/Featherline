# Wear OS companion

The `:wear` module is a paired companion, not a second medication database. It
shows the phone's widget-derived schedule and estimated estradiol projection,
exposes a next-dose Tile, and sends explicit quick-log requests back to the
phone.

## Trust boundary

- Room + SQLCipher on the phone remains the only source of truth.
- The phone sends only display-ready scheduled-dose rows and a bounded
  estradiol projection: group and schedule identifiers, scheduled time,
  completion status, localized display text, the current estimated value, and
  25 curve samples at two-hour intervals covering the previous 48 hours.
- If “Hide medication details” is enabled, medicine, route, and dose text are
  blanked before the payload leaves the phone.
- The watch stores the latest snapshot with AES-256-GCM under a key generated
  in its own Android Keystore. Watch backup is disabled.
- The watch never receives the phone's full PK projection, blood tests, journal
  notes, stock levels, database keys, or backup passwords.
- The displayed concentration is a pharmacokinetic estimate derived from
  logged doses, not a laboratory measurement or medical advice.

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
reschedules reminders, and rebuilds snapshots. Due, overdue, and the displayed
next upcoming slot can be logged. A stale or repeated Tile tap therefore
cannot bypass the normal slot-level deduplication.

## Surfaces

- `MainActivity` shows the current estimated estradiol value, a 48-hour curve,
  today's grouped schedule and completion state, and the next actionable dose
  with a quick-log button.
- `FeatherlineTileService` shows the current estimated estradiol value and the
  next actionable slot, with a one-tap quick-log action for due, overdue, or
  upcoming entries.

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
