package com.notionstudio.tarikh;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Settings and events saved by the app (as JSON from the web side), read by the widgets. */
public final class Store {
    static final String PREFS = "tarikh";

    public static final class Style {
        public int bg, fg, sub, accent, onAccent, opacity, radius;
        public String primary = "en";
        public boolean showEn = true, showBn = true, showHj = true, hijriAr = false, events = true, shadow = false;
        boolean shows(String cal) { return cal.equals(primary) || ("en".equals(cal) ? showEn : "bn".equals(cal) ? showBn : showHj); }
    }
    public static final class Ev { public final String title; public final int color; public final boolean holiday;
        Ev(String t, int c) { this(t, c, false); } Ev(String t, int c, boolean h) { title = t; color = c; holiday = h; } }

    private static final class UserEv { String title, cal, repeat; int y, m, d, color; }
    private static final class Hol { final String cal, bn, en; final int m, d; Hol(String cal, int m, int d, String bn, String en) { this.cal = cal; this.m = m; this.d = d; this.bn = bn; this.en = en; } }
    private static final Hol[] HOL = {
        new Hol("en", 1, 1, "ইংরেজি নববর্ষ", "New Year's Day"),
        new Hol("en", 2, 21, "শহীদ দিবস ও আন্তর্জাতিক মাতৃভাষা দিবস", "Language Martyrs' Day"),
        new Hol("en", 3, 26, "স্বাধীনতা দিবস", "Independence Day"),
        new Hol("en", 5, 1, "মে দিবস", "May Day"),
        new Hol("en", 12, 16, "বিজয় দিবস", "Victory Day"),
        new Hol("en", 12, 25, "বড়দিন", "Christmas Day"),
        new Hol("bn", 1, 1, "পহেলা বৈশাখ (বাংলা নববর্ষ)", "Pohela Boishakh (Bangla New Year)"),
        new Hol("bn", 11, 1, "পহেলা ফাল্গুন (বসন্ত উৎসব)", "Pohela Falgun (spring festival)"),
        new Hol("hj", 1, 1, "হিজরি নববর্ষ", "Islamic New Year"),
        new Hol("hj", 1, 10, "আশুরা", "Ashura"),
        new Hol("hj", 3, 12, "ঈদে মিলাদুন্নবী (সা.)", "Eid-e-Miladunnabi"),
        new Hol("hj", 7, 27, "শবে মেরাজ", "Shab-e-Me'raj"),
        new Hol("hj", 8, 15, "শবে বরাত", "Shab-e-Barat"),
        new Hol("hj", 9, 1, "রমজান শুরু", "Ramadan begins"),
        new Hol("hj", 9, 27, "শবে কদর", "Shab-e-Qadr"),
        new Hol("hj", 10, 1, "ঈদুল ফিতর", "Eid-ul-Fitr"),
        new Hol("hj", 12, 10, "ঈদুল আজহা", "Eid-ul-Azha")
    };
    static final int HOL_COLOR = 0xFFE5484D;

    public String lang = "bn";
    public int weekStart = 6;
    public boolean holidays = true, showOptional = false, satWeekend = false;
    public HolidayStore gov = new HolidayStore();
    private JSONObject widgets = new JSONObject();
    private final List<UserEv> events = new ArrayList<>();

    public static Store load(Context ctx) {
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Store s = new Store();
        int adj = -1;
        try {
            JSONObject o = new JSONObject(p.getString("settings", "{}"));
            s.lang = "en".equals(o.optString("lang")) ? "en" : "bn";
            s.weekStart = o.optInt("weekStart", 6);
            s.holidays = o.optBoolean("holidays", true);
            s.showOptional = o.optBoolean("showOptional", false);
            s.satWeekend = "frisat".equals(o.optString("weekend"));
            adj = o.optInt("hijriAdj", -1);
            CalMath.setUseBd(o.optBoolean("hijriAuto", true));
            JSONObject w = o.optJSONObject("widgets");
            if (w != null) s.widgets = w;
        } catch (Exception ignored) {}
        CalMath.setHijriAdj(adj);
        try {
            JSONArray ms = new JSONObject(bdJson(ctx)).getJSONArray("months");
            List<int[]> rows = new ArrayList<>();
            for (int i = 0; i < ms.length(); i++) {
                JSONObject m = ms.getJSONObject(i);
                String[] d = m.optString("start").split("-");
                if (d.length != 3) continue;
                rows.add(new int[]{m.optInt("y"), m.optInt("m"), Integer.parseInt(d[0]), Integer.parseInt(d[1]), Integer.parseInt(d[2])});
            }
            CalMath.setBdMonths(rows);
        } catch (Exception ignored) { CalMath.setBdMonths(new ArrayList<>()); }
        s.gov = HolidayStore.parse(holidaysJson(ctx));
        long off = Sync.validOffset(ctx);
        CalMath.setClockOffset(off == Long.MIN_VALUE ? 0 : off);
        try {
            JSONArray a = new JSONArray(p.getString("events", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject e = a.getJSONObject(i);
                UserEv u = new UserEv();
                u.title = e.optString("title"); u.cal = e.optString("cal", "en"); u.repeat = e.optString("repeat", "none");
                u.y = e.optInt("y"); u.m = e.optInt("m"); u.d = e.optInt("d"); u.color = color(e.optString("color"), 0xFF3E63DD);
                s.events.add(u);
            }
        } catch (Exception ignored) {}
        return s;
    }

    /** Bangladesh Hijri data: the file (downloaded copy or the one built into the app, whichever is newer),
     *  plus any months the app learned from the news that the file does not have yet. */
    static String bdJson(Context ctx) {
        String bundled = "{}";
        try (InputStream in = ctx.getAssets().open("public/data/hijri-bd.json")) { bundled = Sync.read(in); } catch (Exception ignored) {}
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String saved = p.getString("bdHijri", null), file = bundled;
        if (saved != null) {
            try {
                String a = new JSONObject(saved).optString("updated", ""), b = new JSONObject(bundled).optString("updated", "");
                if (a.compareTo(b) >= 0) file = saved;
            } catch (Exception ignored) {}
        }
        try {
            JSONObject o = new JSONObject(file);
            JSONArray months = o.optJSONArray("months");
            if (months == null) { months = new JSONArray(); o.put("months", months); }
            java.util.HashSet<String> have = new java.util.HashSet<>();
            for (int i = 0; i < months.length(); i++) { JSONObject m = months.getJSONObject(i); have.add(m.optInt("y") + "-" + m.optInt("m")); }
            JSONArray learned = new JSONArray(p.getString("bdLearned", "[]"));
            for (int i = 0; i < learned.length(); i++) {
                JSONObject m = learned.getJSONObject(i);
                if (have.add(m.optInt("y") + "-" + m.optInt("m"))) months.put(m);
            }
            return o.toString();
        } catch (Exception e) { return file; }
    }

    /** government holiday list: downloaded copy or the one built in (whichever is newer), plus years
     *  the app found in Google's Bangladesh holiday calendar that the list does not have yet */
    static String holidaysJson(Context ctx) {
        String bundled = "{}";
        try (InputStream in = ctx.getAssets().open("public/data/holidays-bd.json")) { bundled = Sync.read(in); } catch (Exception ignored) {}
        SharedPreferences p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String saved = p.getString("holidaysJson", null), base = bundled;
        if (saved != null) {
            try {
                String a = new JSONObject(saved).optString("updated", ""), b = new JSONObject(bundled).optString("updated", "");
                if (a.compareTo(b) >= 0) base = saved;
            } catch (Exception ignored) {}
        }
        try {
            JSONObject o = new JSONObject(base);
            JSONObject years = o.optJSONObject("years");
            if (years == null) { years = new JSONObject(); o.put("years", years); }
            JSONObject g = new JSONObject(p.getString("holidaysGoogle", "{}"));
            JSONObject sources = new JSONObject();
            for (java.util.Iterator<String> it = g.keys(); it.hasNext(); ) {
                String y = it.next();
                if (years.optJSONArray(y) == null) { years.put(y, g.getJSONArray(y)); sources.put(y, "google"); }
            }
            o.put("sources", sources);
            return o.toString();
        } catch (Exception e) { return base; }
    }

    /** weekly days off: Friday, and Saturday too if chosen in settings */
    public boolean isWeekend(int w) { return w == 5 || (satWeekend && w == 6); }

    /** true if day n is a government holiday (public or executive order) */
    public boolean isHoliday(long n) {
        for (HolidayStore.H h : gov.on(n)) if (h.isPublic()) return true;
        return false;
    }

    static int color(String hex, int def) { try { return Color.parseColor(hex); } catch (Exception e) { return def; } }

    public Style style(String type) {
        Style st = new Style();
        JSONObject o = widgets.optJSONObject(type);
        if (o == null) o = new JSONObject();
        st.bg = color(o.optString("bg"), 0xFF0F1B2D);
        st.fg = color(o.optString("fg"), 0xFFFFFFFF);
        st.sub = color(o.optString("sub"), 0xFF9FB0C8);
        st.accent = color(o.optString("accent"), 0xFFF5A524);
        st.opacity = o.optInt("opacity", 92);
        st.radius = o.optInt("radius", "strip".equals(type) ? 18 : 22);
        st.primary = o.optString("primary", "en");
        JSONObject sh = o.optJSONObject("show");
        if (sh != null) { st.showEn = sh.optBoolean("en", true); st.showBn = sh.optBoolean("bn", true); st.showHj = sh.optBoolean("hj", true); }
        st.hijriAr = o.optBoolean("hijriAr", false);
        st.events = o.optBoolean("events", true);
        st.shadow = "clear".equals(o.optString("theme"));
        int r = Color.red(st.accent), g = Color.green(st.accent), b = Color.blue(st.accent);
        st.onAccent = (0.299 * r + 0.587 * g + 0.114 * b) / 255 > 0.62 ? 0xFF1B2430 : 0xFFFFFFFF;
        return st;
    }

    /** same day, or the month's last day when the event's day doesn't exist this month (as in index.html) */
    private static boolean dayMatches(UserEv e, CalMath.D c, long n) {
        if (c.d == e.d) return true;
        if (c.d < 28 || e.d <= c.d) return false;
        return CalMath.toCal(e.cal, n + 1).m != c.m;
    }

    public List<Ev> eventsOn(long n) {
        List<Ev> out = new ArrayList<>();
        for (UserEv e : events) {
            CalMath.D c = CalMath.toCal(e.cal, n);
            boolean hit;
            if ("yearly".equals(e.repeat)) hit = c.m == e.m && c.y >= e.y && (c.y == e.y ? c.d == e.d : dayMatches(e, c, n));
            else if ("monthly".equals(e.repeat)) hit = (c.y > e.y || (c.y == e.y && c.m >= e.m)) && ((c.y == e.y && c.m == e.m) ? c.d == e.d : dayMatches(e, c, n));
            else hit = c.y == e.y && c.m == e.m && c.d == e.d;
            if (hit) out.add(new Ev(e.title, e.color));
        }
        boolean pub = false;
        for (HolidayStore.H h : gov.on(n)) {
            if (!h.isPublic() && !showOptional) continue;
            pub |= h.isPublic();
            out.add(new Ev("en".equals(lang) ? h.nameEn : h.name, h.isPublic() ? HOL_COLOR : 0xFF8E4EC6, true));
        }
        if (holidays && !pub) for (Hol h : HOL) {
            CalMath.D c = CalMath.toCal(h.cal, n);
            if (c.m == h.m && c.d == h.d) out.add(new Ev("en".equals(lang) ? h.en : h.bn, HOL_COLOR, true));
        }
        return out;
    }
}
