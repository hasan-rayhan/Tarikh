/* Calendar math: English (Gregorian), Bangla (Bangladesh revised, 2019), Hijri (Umm al-Qura).
   Dates are handled as "day numbers" = days since 1970-01-01 (UTC), so time zones and DST never shift a date. */
(function (root) {
  'use strict';
  var DAY = 86400000;

  function dayNum(y, m, d) { return Math.round(Date.UTC(y, m - 1, d) / DAY); }
  function fromDayNum(n) { var t = new Date(n * DAY); return { y: t.getUTCFullYear(), m: t.getUTCMonth() + 1, d: t.getUTCDate(), w: t.getUTCDay() }; }
  function todayNum() { var t = new Date(); return dayNum(t.getFullYear(), t.getMonth() + 1, t.getDate()); }
  function isLeap(y) { return (y % 4 === 0 && y % 100 !== 0) || y % 400 === 0; }

  /* ---- Bangla (Bangladesh revised calendar, revised 2019) ----
     1 Boishakh = 14 April. Boishakh..Ashwin 31 days, Kartik..Magh 30, Falgun 29 (30 in a Gregorian leap year), Chaitra 30. */
  function banglaLengths(by) {
    var gFeb = by + 594; // Falgun of Bangla year `by` falls in February of this Gregorian year
    return [31, 31, 31, 31, 31, 31, 30, 30, 30, 30, isLeap(gFeb) ? 30 : 29, 30];
  }
  function toBangla(n) {
    var g = fromDayNum(n);
    var by = g.y - 593, start = dayNum(g.y, 4, 14);
    if (n < start) { by = g.y - 594; start = dayNum(g.y - 1, 4, 14); }
    var off = n - start, L = banglaLengths(by), m = 0;
    while (off >= L[m]) { off -= L[m]; m++; }
    return { y: by, m: m + 1, d: off + 1 };
  }
  function fromBangla(y, m, d) {
    var n = dayNum(y + 593, 4, 14), L = banglaLengths(y);
    for (var i = 0; i < m - 1; i++) n += L[i];
    return n + d - 1;
  }

  /* ---- Hijri (Umm al-Qura via the device's ICU data; tabular fallback) ---- */
  var hijriFmt = null;
  try {
    hijriFmt = new Intl.DateTimeFormat('en-u-ca-islamic-umalqura-nu-latn', { timeZone: 'UTC', day: 'numeric', month: 'numeric', year: 'numeric' });
    var test = hijriFmt.formatToParts(new Date(Date.UTC(2026, 0, 1)));
    if (!test.some(function (p) { return p.type === 'month'; })) hijriFmt = null;
  } catch (e) { hijriFmt = null; }

  function tabularHijri(n) { // civil (Kuwaiti) algorithm, used only if Intl has no Umm al-Qura
    var jd = n + 2440588, l = jd - 1948440 + 10632, k = Math.floor((l - 1) / 10631);
    l = l - 10631 * k + 354;
    var j = Math.floor((10985 - l) / 5316) * Math.floor((50 * l) / 17719) + Math.floor(l / 5670) * Math.floor((43 * l) / 15238);
    l = l - Math.floor((30 - j) / 15) * Math.floor((17719 * j) / 50) - Math.floor(j / 16) * Math.floor((15238 * j) / 43) + 29;
    var m = Math.floor((24 * l) / 709), d = l - Math.floor((709 * m) / 24), y = 30 * k + j - 30;
    return { y: y, m: m, d: d };
  }
  var hijriCache = {};
  function toHijriRaw(n) {
    if (hijriCache[n]) return hijriCache[n];
    var r;
    if (hijriFmt) {
      var parts = hijriFmt.formatToParts(new Date(n * DAY)), o = {};
      parts.forEach(function (p) { o[p.type] = p.value; });
      r = { y: parseInt(o.relatedYear || o.year, 10), m: parseInt(o.month, 10), d: parseInt(o.day, 10) };
      if (!r.y || !r.m || !r.d) r = tabularHijri(n);
    } else r = tabularHijri(n);
    hijriCache[n] = r;
    return r;
  }
  var hijriAdj = 0; // days; Bangladesh often runs one day behind Saudi Arabia
  function toHijri(n) { return toHijriRaw(n + hijriAdj); }
  function fromHijri(y, m, d) {
    var est = Math.round((y - 1) * 354.36707 + (m - 1) * 29.530589 + d) - 492148 - 1; // rough day number
    for (var k = -45; k <= 45; k++) {
      var h = toHijri(est + k);
      if (h.y === y && h.m === m && h.d === d) return est + k;
    }
    return null;
  }

  function toCal(cal, n) { return cal === 'bn' ? toBangla(n) : cal === 'hj' ? toHijri(n) : fromDayNum(n); }
  function fromCal(cal, y, m, d) { return cal === 'bn' ? fromBangla(y, m, d) : cal === 'hj' ? fromHijri(y, m, d) : dayNum(y, m, d); }
  /* first day number and length of the month (in calendar `cal`) that contains day n */
  function monthSpan(cal, n) {
    var c = toCal(cal, n), start = n - (c.d - 1), len = 0;
    while (len < 32) { var x = toCal(cal, start + len); if (x.m !== c.m) break; len++; }
    return { start: start, len: len, y: c.y, m: c.m };
  }

  /* ---- names ---- */
  var N = {
    en: { bn: ['জানুয়ারি', 'ফেব্রুয়ারি', 'মার্চ', 'এপ্রিল', 'মে', 'জুন', 'জুলাই', 'আগস্ট', 'সেপ্টেম্বর', 'অক্টোবর', 'নভেম্বর', 'ডিসেম্বর'],
          en: ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'] },
    bn: { bn: ['বৈশাখ', 'জ্যৈষ্ঠ', 'আষাঢ়', 'শ্রাবণ', 'ভাদ্র', 'আশ্বিন', 'কার্তিক', 'অগ্রহায়ণ', 'পৌষ', 'মাঘ', 'ফাল্গুন', 'চৈত্র'],
          en: ['Boishakh', 'Joishtho', 'Asharh', 'Srabon', 'Bhadro', 'Ashwin', 'Kartik', 'Ogrohayon', 'Poush', 'Magh', 'Falgun', 'Choitro'] },
    hj: { bn: ['মুহাররম', 'সফর', 'রবিউল আউয়াল', 'রবিউস সানি', 'জমাদিউল আউয়াল', 'জমাদিউস সানি', 'রজব', 'শাবান', 'রমজান', 'শাওয়াল', 'জিলকদ', 'জিলহজ'],
          en: ['Muharram', 'Safar', 'Rabi al-Awwal', 'Rabi al-Thani', 'Jumada al-Ula', 'Jumada al-Akhirah', 'Rajab', "Sha'ban", 'Ramadan', 'Shawwal', "Dhu al-Qa'dah", 'Dhu al-Hijjah'],
          ar: ['محرم', 'صفر', 'ربيع الأول', 'ربيع الآخر', 'جمادى الأولى', 'جمادى الآخرة', 'رجب', 'شعبان', 'رمضان', 'شوال', 'ذو القعدة', 'ذو الحجة'] }
  };
  var ERA = { en: { bn: 'খ্রিস্টাব্দ', en: 'AD' }, bn: { bn: 'বঙ্গাব্দ', en: 'BS' }, hj: { bn: 'হিজরি', en: 'AH', ar: 'هـ' } };
  var WEEK = { bn: ['রবিবার', 'সোমবার', 'মঙ্গলবার', 'বুধবার', 'বৃহস্পতিবার', 'শুক্রবার', 'শনিবার'], en: ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'] };
  var WEEK_S = { bn: ['রবি', 'সোম', 'মঙ্গল', 'বুধ', 'বৃহ', 'শুক্র', 'শনি'], en: ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'] };
  var SEASON = { bn: ['গ্রীষ্ম', 'বর্ষা', 'শরৎ', 'হেমন্ত', 'শীত', 'বসন্ত'], en: ['Summer', 'Monsoon', 'Autumn', 'Late autumn', 'Winter', 'Spring'] };

  function digits(s, script) {
    s = String(s);
    if (script === 'bn') return s.replace(/[0-9]/g, function (c) { return '০১২৩৪৫৬৭৮৯'[c]; });
    if (script === 'ar') return s.replace(/[0-9]/g, function (c) { return '٠١٢٣٤٥٦٧٨٩'[c]; });
    return s;
  }
  function monthName(cal, m, lang) { var t = N[cal]; return (t[lang] || t.bn)[m - 1]; }
  /* lang: 'bn' | 'en' | 'ar' (ar only for hijri) */
  function format(cal, c, lang, opts) {
    opts = opts || {};
    var dg = lang === 'en' ? 'en' : lang;
    var s = digits(c.d, dg) + ' ' + monthName(cal, c.m, lang);
    if (!opts.noYear) s += ' ' + digits(c.y, dg);
    if (opts.era) s += ' ' + (ERA[cal][lang] || ERA[cal].bn);
    return s;
  }

  var api = {
    DAY: DAY, dayNum: dayNum, fromDayNum: fromDayNum, todayNum: todayNum, isLeap: isLeap,
    toBangla: toBangla, fromBangla: fromBangla, toHijri: toHijri, fromHijri: fromHijri,
    toCal: toCal, fromCal: fromCal, monthSpan: monthSpan, banglaLengths: banglaLengths,
    setHijriAdj: function (a) { hijriAdj = a | 0; }, getHijriAdj: function () { return hijriAdj; },
    hasUmmAlQura: !!hijriFmt,
    N: N, ERA: ERA, WEEK: WEEK, WEEK_S: WEEK_S, SEASON: SEASON,
    digits: digits, monthName: monthName, format: format,
    season: function (bm) { return Math.floor((bm - 1) / 2); }
  };
  root.Cal = api;
  if (typeof module !== 'undefined') module.exports = api;
})(typeof window !== 'undefined' ? window : globalThis);
