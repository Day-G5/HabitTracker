# Google Play Data Safety and Declarations (draft)

Use this as a worksheet when filling in the Play Console forms. Google's definitions take precedence. Recheck the form against the current Play Console help pages before submitting.

Key Play definitions used below:
- "Collected" means data is transmitted off the device to the developer or a third party. Data that stays on the device is not "collected."
- "Shared" means transferred to a third party.

## 1. Data collected and shared

Habit Tracker & Water Reminder stores habits, completions, water logs, settings and reminders only on the device, in a local database. The developer collects no personal data. The Google AdMob SDK (free tier only) and Google Play Billing collect some data. Answer as follows, following Google's AdMob data-disclosure guidance:

| Data type (Play category) | Collected | Shared | Purpose | Notes |
|---|---|---|---|---|
| Device or other IDs (advertising ID) | Yes | Yes | Advertising or marketing | Collected and shared by AdMob for ads and measurement. Resettable by the user in Android settings. |
| Approximate location | Yes (AdMob, derived from IP address) | Yes | Advertising or marketing | Ad SDK only. The app itself does not use location. |
| App interactions | Yes | Yes | Advertising or marketing | Ad interactions as reported by AdMob. |
| Purchase history | Verify | Verify | App functionality | Play Billing handles purchases. If the app sends purchase tokens to any server the developer runs, declare it as collected. If purchase checks stay on the device, declare nothing here. |

Data NOT collected by the developer:
- Habits, completions, streaks, water logs, stats and reminder times (stored only on the device).
- Backup files. These are created by the user through the system file picker and saved where the user chooses. The developer does not receive them.
- Contacts, messages, photos, files, installed apps, location (app-side).
- Personal info, account info, financial info, health and fitness info. Habit and water tracking is user-entered on the device and is not sent to the developer. Confirm that no health-related data type is sent off-device before answering "No" to health and fitness.
- Analytics and crash reporting: the app has no analytics. Confirm that no crash SDK is included. If one is added, declare its data types here.

Declare "No" for the developer collecting personal info. Declare the ad SDK data above, because it is collected by a third-party SDK integrated in the app.

## 2. Data encrypted in transit

Answer for the data the app transmits off the device: "Yes, all data is encrypted in transit." Confirm that AdMob and Play Billing endpoints are called over HTTPS. The app should make no other network calls. If any endpoint is plain HTTP, change the answer.

## 3. Data deletion

- Users can delete individual habits, clear water logs, or reset all data in the app at any time. Confirm the reset-all option exists before answering.
- Uninstalling the app removes its local database and reminders on the device. Backup files the user exported stay where the user saved them and must be deleted by the user.
- Developer-side deletion: not applicable, because the developer does not store user data. Advertising data is handled by Google under its own policies, and users can reset or delete their advertising ID in Android settings.

## 4. Account

- Does the app allow account creation? No.
- Does the app provide a way to request account deletion? Not applicable. No accounts exist.

## 5. Play Console declarations

### Ads declaration

- Does the app contain ads? Yes.
- Ads are shown through Google AdMob: a banner on the free tier only. No interstitial or full-screen ads.
- Google UMP consent is used where required. Premium removes ads.

### Target audience and content

- Suggested target age group: 13 and over (general audience).
- Do not designate the app as primarily directed at children. Do not opt into the Designed for Families program.
- Keep AdMob child-directed treatment set to "no" (not child-directed).

### In-app purchases and subscriptions

- Contains in-app purchases: Yes.
- Products: `premium_sub` (subscription, base plans `monthly` and `yearly`) and `premium_lifetime` (one-time). See LISTING.md for setup.

### Permissions declarations

Declared and used:
- POST_NOTIFICATIONS (habit and water reminders; requested at runtime on Android 13+).
- RECEIVE_BOOT_COMPLETED (re-schedule reminders after a device restart).
- INTERNET (ads and billing).
- ACCESS_NETWORK_STATE: not in the planned list, but AdMob and Play Billing usually add it through the merged manifest. Confirm it is present and declare it as used for ads and billing if so.
- Added by libraries in the merged manifest (verify in the release build): com.google.android.gms.permission.AD_ID and ACCESS_ADSERVICES_AD_ID / ATTRIBUTION / TOPICS (AdMob; declare the Advertising ID in Play Console's Ads ID question as used for advertising).
- com.android.vending.BILLING (Play Billing).

Not used, and must not be declared:
- SCHEDULE_EXACT_ALARM and USE_EXACT_ALARM. The app uses inexact scheduling, so no exact-alarm permission is requested or needed.
- Camera, location, contacts, microphone, storage and media permissions.
- MANAGE_EXTERNAL_STORAGE ("All files access") and QUERY_ALL_PACKAGES.

Check the merged manifest before submission. If any "not used" permission is present, remove it or justify it.

## 6. Permissions rationale (for the Play Console and reviewers)

- Notifications: show habit and water reminders, including Done and +1 glass buttons.
- Boot completed: restore reminder schedules after a restart. Nothing runs at boot except rescheduling.
- Internet and network state: load ads and process purchases. The core app works offline.
- Billing: Premium subscriptions and the lifetime purchase.
- No location, contacts, camera, microphone or storage permissions. Backup uses the system file picker, which needs no storage permission.

## 7. Store listing requirements

- Privacy policy URL: the published version of PRIVACY_POLICY.md. Fill in [CONTACT EMAIL] and [DATE] first.
- App access: no login needed; all features are available without an account.
- Ads: declared (see above).
- Contact details: use the placeholder contact address (support@example.com) until the real one is set.
