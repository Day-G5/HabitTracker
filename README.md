# Habit Tracker & Water Reminder (working name)

Android habit tracker with built-in water reminders. Kotlin + Jetpack Compose + Room, minSdk 26, target/compile SDK 37.
Free with an AdMob banner and up to 5 habits; **Premium** (monthly / yearly subscription or lifetime purchase) unlocks
unlimited habits, accent themes, advanced stats and removes ads. Android only, offline-first, no account.

The name and package `com.dextral.habits` are placeholders (change `namespace`/`applicationId` in `app/build.gradle.kts`
and move the source folders).

## Features

- **Habits**: name, icon, colour; schedule = every day / chosen weekdays / X times per week; target = yes/no or a count ("8 glasses").
- **Today**: tap to check off or +/-, streak per habit, animated completion ring for the day.
- **Water**: built-in habit (cannot be deleted) with a daily goal in ml (shown as glasses too), configurable glass size,
  quick-add buttons and an animated cup.
- **Reminders**: per habit at fixed times; water every N hours inside a waking window. Notification buttons **Done** / **+1 glass** work
  without opening the app. Rescheduled on boot, app update, clock and time-zone changes. A WorkManager job every 30 minutes is the safety net.
- **"Reminders not arriving?"** help screen (Settings): notification status, battery-optimisation list, OEM autostart shortcuts
  (ColorOS/Oppo, MIUI, Huawei, Vivo), per-brand instructions, test notification, "last reminder delivered" time.
- **Stats**: calendar heatmap, 7-day completion %, current/best streak; Premium adds 30-day %, full-year heatmap, weekday breakdown.
- **Backup**: JSON export/import through the system file picker (import replaces all data, after confirmation).
- **Monetization**: banner on every screen for free users; **no interstitials anywhere** (so none on Today).

Free limit: 5 habits, not counting the built-in Water habit.

## Monetization setup (placeholders)

Debug builds always use Google's public **test** ad units. Release builds use test IDs unless real ones are supplied (see below).

| What | Placeholder | Where to change |
|---|---|---|
| AdMob app / banner | Google test IDs | `ADMOB_APP_ID`, `ADMOB_BANNER_ID` |
| Subscription product | `premium_sub` | `IAP_SUB_ID` |
| Base plan, monthly | `monthly` | `IAP_MONTHLY_PLAN` |
| Base plan, yearly | `yearly` | `IAP_YEARLY_PLAN` |
| One-time product (lifetime) | `premium_lifetime` | `IAP_LIFETIME_ID` |
| Privacy policy URL | `https://example.com/habits/privacy` | `PRIVACY_POLICY_URL` |

Play Console: create ONE subscription `premium_sub` with two auto-renewing base plans `monthly` and `yearly`, and ONE managed
in-app product `premium_lifetime`. Suggested prices are in `store/LISTING.md`. Purchases are acknowledged in-app; the entitlement is cached
locally and only revoked when Play reports no active purchase. Set `IAP_*`, `ADMOB_*` and `PRIVACY_POLICY_URL` in `~/.gradle/gradle.properties` or with `-P`.
`-PSTRICT_RELEASE=true` makes missing real IDs a build error.

## Build

Windows (Git Bash). JDK and SDK are not on PATH; set them per shell:

```bash
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
export ANDROID_HOME="$LOCALAPPDATA/Android/Sdk"
./gradlew testDebugUnitTest   # JVM unit tests
./gradlew assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
```

PowerShell: `$env:JAVA_HOME="C:\Program Files\Android\Android Studio\jbr"; .\gradlew.bat assembleDebug`.
`local.properties` (git-ignored) holds `sdk.dir`.

## Testing

### Automated

| Suite | Covers |
|---|---|
| `StreakTest` | daily/weekday/X-per-week streaks, missed days, today-pending, completion %, heatmap day status, local-date and DST (spring/fall) behaviour |
| `ReminderCalcTest` | interval slots in a waking window, next trigger, weekday skipping, DST gap/overlap and wall-clock stability, time-zone change, catch-up window, backup JSON round-trip and validation |

### On a device (needs-device checklist)

```bash
"$ANDROID_HOME/platform-tools/adb" install -r app/build/outputs/apk/debug/app-debug.apk
```

1. Add habits (yes/no and count); check off, +/-; ring and streak update. 6th habit opens the Premium screen.
2. Water: quick-add buttons, cup animates; edit goal/glass size in Settings.
3. Reminders: set a habit reminder 2-3 minutes ahead; notification arrives; **Done** completes it and dismisses. Water: **+1 glass** adds the glass size and refreshes the text.
4. Android 13+: permission prompt on enabling reminders. Reboot the phone: reminders still arrive. Change the time zone: next reminder follows local time.
5. Oppo A12 (ColorOS, Android 9): swipe the app away, wait for a reminder; follow Settings > Reminders not arriving? if it does not show; confirm the autostart shortcut opens.
6. Export, delete a habit, import: habit and history come back.
7. Ads: test banner shows for free users, never on a premium account; EU consent form via UMP.
8. Billing (license tester on an internal track): buy monthly/yearly/lifetime, restore, cancel; entitlement unlocks and re-locks.

## Reminder reliability

Alarms are inexact (`setAndAllowWhileIdle`) so **no exact-alarm permission** is needed; reminders can be a few minutes late. Phones that kill
background apps (ColorOS, MIUI...) may still drop them; hence the help screen and the 30-minute WorkManager catch-up. See `docs/ARCHITECTURE.md`.

## Signed release AAB

Never commit a keystore. Create one outside the repo:

```bash
"$JAVA_HOME/bin/keytool" -genkeypair -v -keystore ~/keys/habits-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

`keystore.properties` (git-ignored, repo root): `storeFile`, `storePassword`, `keyAlias`, `keyPassword`. Then `./gradlew bundleRelease`
(`app/build/outputs/bundle/release/app-release.aab`). Without it the AAB is unsigned. Bump `versionCode` per upload.

## Play Console notes

- Permissions: `INTERNET`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED` (plus ads/billing libraries' normal ones). No exact-alarm or battery-optimisation-exemption permission.
- Ads declaration: yes. Subscriptions need the in-app disclosures listed in `store/LISTING.md`. Data safety, listing, design briefs: `store/`; policy: `PRIVACY_POLICY.md` (fill placeholders, host publicly).

Architecture: `docs/ARCHITECTURE.md`.
