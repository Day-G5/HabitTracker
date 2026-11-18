# Architecture

Single-module Android app (Kotlin, Compose, Room, minSdk 26). Manual DI (`AppContainer` in `HabitsApp`), one
`HabitsViewModel`, and a tiny string-route back stack in `AppRoot` (no navigation library). The activity handles
configuration changes itself. All schedule/streak/reminder/backup logic is plain Kotlin in `core/` and is JVM-tested.

```
com.dextral.habits
├── HabitsApp / AppContainer      lazy singletons: Prefs, Room db, repository, BillingManager, AdsManager; arms alarms at start
├── MainActivity                  edge-to-edge, starts billing + UMP/ads, theme (accent only applies when premium)
├── core/   (pure JVM, tested)
│   ├── Schedule.kt               Schedule (daily / weekday mask / X per week), isScheduledOn, isDue, Monday-based weeks
│   ├── Streaks.kt                computeStreak, completionRate, dayStatus (heatmap), weekdayBreakdown
│   ├── Reminders.kt              ReminderSpec (fixed times + interval window), ReminderCalc.nextTrigger / triggersBetween
│   └── Backup.kt                 BackupCodec: JSON v1 encode + validating decode
├── data/
│   ├── Db.kt                     Room: HabitEntity, EntryEntity (habitId, epochDay, count), DAO, database "habits.db"
│   ├── HabitRepository.kt        flows, set/add counts, water seeding, export/import in one transaction
│   └── Prefs.kt                  settings.xml: theme, accent, glass size, last-reminder timestamp
├── reminders/Reminders.kt        ReminderEngine + ReminderReceiver, ActionReceiver, BootReceiver, ReminderWorker
├── ads/Ads.kt                    UMP consent, MobileAds init, adaptive BannerAd (no interstitials)
├── billing/BillingManager.kt     one subscription (2 base plans) + one lifetime in-app product, cached entitlement
└── ui/                           AppRoot, Today, Stats/Detail, Edit, Settings/Premium/Help, Components (ring, cup), Theme
```

## Data model

- A day is the user's **local calendar date** stored as `epochDay`. DST therefore never changes what a "day" is; a 23/25-hour day is one day.
- `entries(habitId, epochDay, count)`: count is the logged amount. A day is *complete* when `count >= target` (target 1 for yes/no, goal in ml for Water).
  Count 0 deletes the row. Deleting a habit cascades to its entries.
- Water is a normal habit row with `isWater = true` (seeded once, undeletable, not counted toward the 5-habit limit); its count is in ml and the glass size is a preference.
- Reminders live on the habit row: `reminderEnabled`, fixed `reminderTimes` (minutes of day CSV), or `reminderIntervalMin` + waking window (used by Water).

## Streak and completion rules

Daily/weekday: consecutive *scheduled* days completed; unscheduled days neither break nor extend (a completion on one still counts); today pending never breaks.
X-per-week: consecutive Monday-start weeks with >= X completions; the current week is pending until met. Completion % for X-per-week prorates the quota for partial weeks and caps at 100%.
Days before the habit's creation are excluded.

## Reminder pipeline (and why)

1. `ReminderEngine.schedule` computes the next trigger (`ReminderCalc.nextTrigger`, wall-clock in the current zone, DST-safe) and sets one
   `setAndAllowWhileIdle` alarm per habit. It is inexact and Doze-friendly and needs **no** `SCHEDULE_EXACT_ALARM`; delays of a few minutes are accepted.
2. `ReminderReceiver` -> `ReminderEngine.fire`: finds triggers since the last delivered one (look-back 90 min, so late alarms still fire once),
   skips the notification if the habit is already done / quota met, posts it, stores the delivery time, then arms the next alarm.
3. `ReminderWorker` (WorkManager, every 30 min, unique/KEEP) re-arms alarms and runs the same `fire` catch-up: the fallback when an OEM killed the app or dropped the alarm.
4. `BootReceiver` handles BOOT_COMPLETED, MY_PACKAGE_REPLACED, TIME_SET and TIMEZONE_CHANGED: re-arm + catch-up.
5. Notification actions go to `ActionReceiver` (goAsync + IO coroutine): Done sets the count to the target, +1 / +1 glass adds; the notification is dismissed when complete, otherwise refreshed.

Android 13+: `POST_NOTIFICATIONS` is requested when the user turns reminders on; Today shows a warning if reminders exist but notifications are blocked.
The app does not request battery-optimisation exemption (Play-restricted); the help screen opens the system list and OEM autostart screens (best-effort component intents, falling back to app details).

## Monetization

Free: <= 5 habits (enforced in `HabitsViewModel.save`), banner ads, free accent. Premium (any active subscription or the lifetime purchase): unlimited habits, accents,
30-day stats / year heatmap / weekday bars, no ads (banner hidden, consent form skipped). Entitlement is cached in `billing.xml` (not in Auto Backup) and refreshed from Play at start;
it is only downgraded when both Play queries succeed with no active purchase. Interstitials are deliberately not implemented.

## Backup

`BackupCodec` writes `{format, version, glassMl, habits[], entries[[habitId, epochDay, count]]}`. Decoding validates format/version/size/ids/ranges before the repository
replaces data inside a single Room transaction, so a bad file changes nothing. Premium state and prefs other than glass size are not exported.

## Review fixes worth knowing

- Android Auto Backup only carries `settings.xml`; the Room database is excluded (WAL files could restore inconsistently). The JSON export is the supported backup.
- `ReminderEngine.fire` is serialised with a mutex; refreshing a notification after an action is silent (`setOnlyAlertOnce`).
- Import enforces the free limit (5 habits unless Premium) and at most one Water habit; old alarms are cancelled before replacing data.
- Known limit: if an OEM force-stops the app, nothing runs until the app is opened or the phone reboots; the catch-up window is 90 minutes.
