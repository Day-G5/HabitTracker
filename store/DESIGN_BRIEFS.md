# Design Briefs

Visual identity: original. Primary colour deep green-teal. Keep the look simple, flat, and recognizable at small sizes. Do not imitate the logos, icons, colour schemes, or layouts of any other habit, productivity, or water app. Use only original shapes and the app name.

Suggested palette:
- Primary: #1E6F5C (green-teal)
- Dark for contrast: #123F35
- Light surface: #F3F8F5
- Water accent (use for water features only): #2A8FD6 (blue)
- Highlight accent (sparingly): #F5B942 (amber, used for completed or streak marks)
- Text on light: #132420

## 1. Adaptive app icon

Deliverables:
- Store icon: 512 x 512 px PNG, 32-bit, no transparency, no rounded corners (Play applies its own mask).
- Adaptive icon layers for Android: foreground and background, each 432 x 432 px canvas, with the artwork inside the 288 x 288 px safe zone at the centre.
- Monochrome layer for themed icons (Android 13+): single-colour silhouette of the foreground, 432 x 432 px.

Concept:
- Background layer: solid #1E6F5C, or a very subtle flat gradient to #123F35.
- Foreground layer: a simple original mark, such as a ring with one segment filled in amber, with a single water drop in blue at its centre. Keep it to 2 or 3 shapes.
- Avoid: check-mark-in-circle icons used by many to-do apps, generic droplet-plus-tick combinations that look like other trackers, calendar grids, and any shape close to a known habit or water app icon.

Checks:
- Readable at 48 px.
- Works as a single-colour monochrome silhouette.
- Passes a test in circle, squircle, and square masks.

## 2. Feature graphic

- Size: 1024 x 500 px, PNG or JPG, no transparency.
- Text: "Habit Tracker & Water Reminder" and a short line: "Build daily habits. Stay hydrated. Offline."
- Layout: green-teal background, the icon mark at left, a stylised row of seven day circles at right with some filled in amber and a blue drop.
- Keep important content away from the edges (at least 40 px margin).
- Do not include Play badges, price text, or health claims such as "lose weight", "cure" or "100% effective".

## 3. Phone screenshots (8 required, 1080 x 1920 px or 1080 x 2400 px)

Each screenshot uses the real app UI with a caption bar at the top. Captions are short, plain, and accurate. Use sample habits only (for example: Read 10 pages, Walk, Stretch).

1. Caption: "Today: habits, streaks and your ring." Screen: Today screen with the completion ring, a few habits ticked and their streak counts.
2. Caption: "Schedule habits your way." Screen: new-habit form with the daily, weekdays and X-times-per-week options visible.
3. Caption: "Count or tick off. Your choice." Screen: a count-target habit with a +/- stepper next to a yes/no habit.
4. Caption: "Drink water, one tap at a time." Screen: the Water habit with the cup animation partly full and the +1 glass and bottle buttons.
5. Caption: "Reminders with Done and +1 glass." Screen: a phone notification shade showing a water reminder with its two action buttons.
6. Caption: "See your progress on a calendar." Screen: stats screen with the calendar heatmap and weekly completion.
7. Caption: "Back up your habits to a file." Screen: backup screen with the export action and the system file picker open.
8. Caption: "Unlimited habits with Premium." Screen: the paywall showing monthly, yearly and lifetime options with prices and the "no ads" line.

Style rules:
- Caption text: dark text on a light surface (#F3F8F5) or white text on green-teal (#1E6F5C). Minimum 48 px font on the 1080 px wide canvas.
- Use the same caption position and device frame on all screenshots.
- Use sample values only. Do not show real names, personal habits, or any real financial data.
- Show the paywall screenshot with prices in the local currency, and the subscription terms visible on the screen.
- Do not show ads in screenshots. Screenshot 8 must not imply that ads are shown in Premium.
- Do not show third-party app names, logos, product brands, or competitor comparisons.

## Accessibility notes for all assets

- Text contrast must meet WCAG AA (4.5:1 for body text, 3:1 for large text). Check white on #1E6F5C and dark text on #F5B942.
- Do not rely on colour alone to communicate state. For example, completed days and the water goal must use an icon, a tick or words as well as colour.
- Provide content descriptions for the cup animation and the completion ring in the app, so screen readers can announce progress (for example, "4 of 8 glasses").
