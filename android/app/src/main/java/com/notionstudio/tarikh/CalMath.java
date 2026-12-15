package com.notionstudio.tarikh;

import android.icu.util.IslamicCalendar;
import android.icu.util.TimeZone;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.HashMap;

/** Same calendar maths as www/cal.js. A date is a "day number": days since 1970-01-01. */
public final class CalMath {
    private CalMath() {}

    public static final class D { public final int y, m, d; D(int y, int m, int d) { this.y = y; this.m = m; this.d = d; } }

    public static long dayNum(int y, int m, int d) { return LocalDate.of(y, m, d).toEpochDay(); }
    private static volatile long clockOffset = 0; // ms added to the phone clock (internet time)
    public static void setClockOffset(long ms) { clockOffset = ms; }
    public static long nowMillis() { return System.currentTimeMillis() + clockOffset; }
    public static long todayNum() { return Instant.ofEpochMilli(nowMillis()).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay(); }
    public static D fromDayNum(long n) { LocalDate t = LocalDate.ofEpochDay(n); return new D(t.getYear(), t.getMonthValue(), t.getDayOfMonth()); }
    /** 0 = Sunday ... 6 = Saturday, as in JavaScript */
    public static int weekday(long n) { return LocalDate.ofEpochDay(n).getDayOfWeek().getValue() % 7; }
    static boolean isLeap(int y) { return (y % 4 == 0 && y % 100 != 0) || y % 400 == 0; }

    /* ---- Bangla (Bangladesh revised calendar, 2019) ---- */
    static int[] banglaLengths(int by) {
        return new int[]{31, 31, 31, 31, 31, 31, 30, 30, 30, 30, isLeap(by + 594) ? 30 : 29, 30};
    }
    public static D toBangla(long n) {
        D g = fromDayNum(n);
        int by = g.y - 593; long start = dayNum(g.y, 4, 14);
        if (n < start) { by = g.y - 594; start = dayNum(g.y - 1, 4, 14); }
        long off = n - start; int[] L = banglaLengths(by); int m = 0;
        while (off >= L[m]) { off -= L[m]; m++; }
        return new D(by, m + 1, (int) off + 1);
    }

    /* ---- Hijri (Umm al-Qura) ---- */
    private static int hijriAdj = 0;
    private static final HashMap<Long, D> cache = new HashMap<>();
    public static synchronized void setHijriAdj(int a) { if (a != hijriAdj) { hijriAdj = a; } }
    /* Bangladesh moon-sighting data (same rules as cal.js) */
    private static final class Bd { int y, m, adj; long start; }
    private static final List<Bd> bd = new ArrayList<>();
    private static boolean useBd = true;
    public static synchronized void setUseBd(boolean v) { useBd = v; }
    public static synchronized boolean usingBd() { return useBd && !bd.isEmpty(); }
    /** months: {y, m, startYear, startMonth, startDay} rows */
    public static synchronized void setBdMonths(List<int[]> months) {
        bd.clear();
        for (int[] r : months) {
            try {
                Bd e = new Bd(); e.y = r[0]; e.m = r[1]; e.start = dayNum(r[2], r[3], r[4]);
                Integer a = rawAdjFor(e);
                if (a != null) { e.adj = a; bd.add(e); }
            } catch (Exception ignored) {}
        }
        Collections.sort(bd, (a, b) -> Long.compare(a.start, b.start));
    }
    private static Integer rawAdjFor(Bd e) {
        int[] order = {0, 1, -1, 2, -2, 3, -3};
        for (int a : order) { D h = toHijriRaw(e.start + a); if (h.y == e.y && h.m == e.m && h.d == 1) return a; }
        return null;
    }
    public static synchronized D toHijri(long n) {
        if (useBd && !bd.isEmpty()) {
            int i = bd.size() - 1;
            while (i >= 0 && bd.get(i).start > n) i--;
            Bd e = bd.get(Math.max(i, 0));
            if (i >= 0 && i + 1 < bd.size()) {
                Bd nx = bd.get(i + 1);
                int wy = e.m == 12 ? e.y + 1 : e.y, wm = e.m == 12 ? 1 : e.m + 1;
                if (nx.y == wy && nx.m == wm && n < nx.start) return new D(e.y, e.m, (int) (n - e.start + 1));
            }
            return toHijriRaw(n + e.adj);
        }
        return toHijriRaw(n + hijriAdj);
    }
    /** Umm al-Qura with no adjustment */
    public static D toHijriPlain(long n) { return toHijriRaw(n); }
    private static synchronized D toHijriRaw(long x) {
        D c = cache.get(x);
        if (c != null) return c;
        IslamicCalendar cal = new IslamicCalendar(TimeZone.GMT_ZONE);
        cal.setCalculationType(IslamicCalendar.CalculationType.ISLAMIC_UMALQURA);
        cal.setTimeInMillis(x * 86400000L + 43200000L);
        c = new D(cal.get(IslamicCalendar.YEAR), cal.get(IslamicCalendar.MONTH) + 1, cal.get(IslamicCalendar.DAY_OF_MONTH));
        if (cache.size() > 2000) cache.clear();
        cache.put(x, c);
        return c;
    }

    public static D toCal(String cal, long n) {
        if ("bn".equals(cal)) return toBangla(n);
        if ("hj".equals(cal)) return toHijri(n);
        return fromDayNum(n);
    }
    /** {start day number, length, y, m} of the month in `cal` that contains day n */
    public static long[] monthSpan(String cal, long n) {
        D c = toCal(cal, n); long start = n - (c.d - 1); int len = 0;
        while (len < 32) { if (toCal(cal, start + len).m != c.m) break; len++; }
        return new long[]{start, len, c.y, c.m};
    }

    /* ---- names ---- */
    static final String[] EN_BN = {"জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন", "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"};
    static final String[] EN_EN = {"January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"};
    static final String[] BN_BN = {"বৈশাখ", "জ্যৈষ্ঠ", "আষাঢ়", "শ্রাবণ", "ভাদ্র", "আশ্বিন", "কার্তিক", "অগ্রহায়ণ", "পৌষ", "মাঘ", "ফাল্গুন", "চৈত্র"};
    static final String[] BN_EN = {"Boishakh", "Joishtho", "Asharh", "Srabon", "Bhadro", "Ashwin", "Kartik", "Ogrohayon", "Poush", "Magh", "Falgun", "Choitro"};
    static final String[] HJ_BN = {"মুহাররম", "সফর", "রবিউল আউয়াল", "রবিউস সানি", "জমাদিউল আউয়াল", "জমাদিউস সানি", "রজব", "শাবান", "রমজান", "শাওয়াল", "জিলকদ", "জিলহজ"};
    static final String[] HJ_EN = {"Muharram", "Safar", "Rabi al-Awwal", "Rabi al-Thani", "Jumada al-Ula", "Jumada al-Akhirah", "Rajab", "Sha'ban", "Ramadan", "Shawwal", "Dhu al-Qa'dah", "Dhu al-Hijjah"};
    static final String[] HJ_AR = {"محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة"};
    static final String[] WEEK_BN = {"রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার"};
    static final String[] WEEK_EN = {"Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"};
    static final String[] WEEKS_BN = {"রবি", "সোম", "মঙ্গল", "বুধ", "বৃহ", "শুক্র", "শনি"};
    static final String[] WEEKS_EN = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};
    static final String[] SEASON_BN = {"গ্রীষ্ম", "বর্ষা", "শরৎ", "হেমন্ত", "শীত", "বসন্ত"};
    static final String[] SEASON_EN = {"Summer", "Monsoon", "Autumn", "Late autumn", "Winter", "Spring"};

    public static String monthName(String cal, int m, String lang) {
        String[] a;
        if ("bn".equals(cal)) a = "en".equals(lang) ? BN_EN : BN_BN;
        else if ("hj".equals(cal)) a = "ar".equals(lang) ? HJ_AR : "en".equals(lang) ? HJ_EN : HJ_BN;
        else a = "en".equals(lang) ? EN_EN : EN_BN;
        return a[m - 1];
    }
    public static String era(String cal, String lang) {
        boolean en = "en".equals(lang);
        if ("bn".equals(cal)) return en ? "BS" : "বঙ্গাব্দ";
        if ("hj".equals(cal)) return en ? "AH" : "হিজরি";
        return en ? "AD" : "খ্রিস্টাব্দ";
    }
    public static String week(int w, String lang, boolean shortName) {
        boolean en = "en".equals(lang);
        return (shortName ? (en ? WEEKS_EN : WEEKS_BN) : (en ? WEEK_EN : WEEK_BN))[w];
    }
    public static String season(int bm, String lang) { return ("en".equals(lang) ? SEASON_EN : SEASON_BN)[(bm - 1) / 2]; }

    public static String digits(long v, String script) {
        String s = String.valueOf(v);
        if (!"bn".equals(script) && !"ar".equals(script)) return s;
        char zero = "bn".equals(script) ? '০' : '٠';
        StringBuilder b = new StringBuilder(s.length());
        for (char c : s.toCharArray()) b.append(c >= '0' && c <= '9' ? (char) (zero + (c - '0')) : c);
        return b.toString();
    }
    /** "30 Ogrohayon 1433" in lang bn / en / ar (ar only for hijri) */
    public static String format(String cal, D c, String lang, boolean withYear) {
        String dg = "en".equals(lang) ? "en" : lang;
        String s = digits(c.d, dg) + " " + monthName(cal, c.m, lang);
        if (withYear) s += " " + digits(c.y, dg);
        return s;
    }
}
