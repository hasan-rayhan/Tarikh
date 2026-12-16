# তারিখ (Tarikh)

ইংরেজি, বাংলা (বঙ্গাব্দ) ও হিজরি — তিন ক্যালেন্ডার একসাথে, হোম স্ক্রিন উইজেটসহ। Notion Studio-র একটি অ্যাপ।

- **আজ:** ক্যালেন্ডারে আজকের তারিখ, ঋতু, আরবিতে হিজরি তারিখ, সামনের দিবস ও ইভেন্ট
- **মাস:** ইংরেজি / বাংলা / হিজরি — যেকোনোটিকে মূল ধরে মাসের পাতা, প্রতিটি ঘরে বাকি দুই তারিখ
- **রূপান্তর:** যেকোনো ক্যালেন্ডারের তারিখ থেকে বাকি দুটিতে, আর দুই তারিখের ব্যবধান
- **ইভেন্ট:** যেকোনো ক্যালেন্ডারের তারিখে ইভেন্ট (একবার / প্রতি বছর / প্রতি মাস)
- **উইজেট:** আজকের তারিখ, মাসের পাতা, এক লাইন — রং, স্বচ্ছতা, কোণ, মূল ক্যালেন্ডার নিজের মতো সাজানো যায়

Calendar rules: Bangla dates follow Bangladesh's revised calendar (2019): 1 Boishakh = 14 April, Boishakh–Ashwin 31 days, Falgun 30 days in leap years. Hijri dates use Umm al-Qura with an adjustable offset (default −1 day for Bangladesh).

## Build
Push to `main` and GitHub Actions builds a debug APK (Actions → Build APK → artifact `tarikh-debug`).
Locally: `npm ci && npm run build:apk` (needs Node 24 and the Android SDK).

Code: `www/cal.js` (calendar maths), `www/widget.js` (widget preview), `android/.../tarikh/` (CalMath, WidgetRenderer and the widget providers mirror the JS).

## Internet update (v1.2)
With internet the app checks the correct time (from the server's clock) and finds Bangladesh's Hijri month announcements by itself:
it reads Google News headlines about the National Moon Sighting Committee and accepts a month only when at least two outlets give the
same start date and it is within two days of the Umm al-Qura calendar (`NewsHijri.java`). Without internet everything runs from the phone.
`www/data/hijri-bd.json` holds verified months built into the app; it is optional to update.

## Holidays (v1.3)
Government holiday list from the Ministry of Public Administration notice (`www/data/holidays-bd.json`; 2027: 15 public + 14 executive-order days, plus optional holidays).
Holidays tied to the Hijri calendar move with Bangladesh's moon sighting. For a year whose list is not out yet, the app shows likely holidays by the usual rules.
New years are added automatically: when a year is missing from this file, the app reads Google's public "Holidays in Bangladesh" calendar
(`GoogleHolidays.java`) and uses that year once it looks complete (12+ public holidays incl. 26 March and 16 December).
The app also reads the newest copy of this file from this repo.

## v1.6
- Morning reminders for events and holidays (optional day-before reminder), notification permission asked on Android 13+
- Backup/restore events (copy/paste), copy a date in all three calendars from the day sheet
- See-through widget style (text with shadow), weekly day off setting (Friday, or Friday and Saturday)
- Widget tap opens the matching tab; today widget shows the next government holiday when there is no event
- Repeating events on a day a month lacks (29 Feb, 31st, Hijri 30) fall on the month's last day
- Smoother UI: tab and month transitions, press feedback
- Tests: `node tests/logic.test.js`
