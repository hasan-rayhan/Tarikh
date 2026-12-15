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

## Internet update (v1.1)
With internet the app checks the correct time (from the server's clock) and Bangladesh's announced Hijri months; without it everything runs from the phone.
Hijri data: `www/data/hijri-bd.json` (built into the app). Online, the app reads the same file from
`https://raw.githubusercontent.com/hasan-rayhan/Tarikh-data/main/hijri-bd.json` (a small public repo), or from this repo's `www/data/hijri-bd.json` if this repo is public.
After each National Moon Sighting Committee announcement, add one line: `{"y": 1448, "m": 8, "start": "2027-01-10"}` (the English date of day 1) and change `"updated"`.
