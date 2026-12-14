package com.notionstudio.tincalendar;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Settings and events saved by the app (as JSON from the web side), read by the widgets. */
public final class Store {
    static final String PREFS = "tin_calendar";

    public static final class Style {
        public int bg, fg, sub, accent, onAccent, opacity, radius;
        public String primary = "en";
        public boolean showEn = true, showBn = true, showHj = true, hijriAr = false, events = true;
        boolean shows(String cal) { return cal.equals(primary) || ("en".equals(cal) ? showEn : "bn".equals(cal) ? showBn : showHj); }
    }
    public static final class Ev { public final String title; public final int color; Ev(String t, int c) { title = t; color = c; } }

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
    public boolean holidays = true;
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
            adj = o.optInt("hijriAdj", -1);
            JSONObject w = o.optJSONObject("widgets");
            if (w != null) s.widgets = w;
        } catch (Exception ignored) {}
        CalMath.setHijriAdj(adj);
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
        int r = Color.red(st.accent), g = Color.green(st.accent), b = Color.blue(st.accent);
        st.onAccent = (0.299 * r + 0.587 * g + 0.114 * b) / 255 > 0.62 ? 0xFF1B2430 : 0xFFFFFFFF;
        return st;
    }

    public List<Ev> eventsOn(long n) {
        List<Ev> out = new ArrayList<>();
        for (UserEv e : events) {
            CalMath.D c = CalMath.toCal(e.cal, n);
            boolean hit;
            if ("yearly".equals(e.repeat)) hit = c.m == e.m && c.d == e.d && c.y >= e.y;
            else if ("monthly".equals(e.repeat)) hit = c.d == e.d && (c.y > e.y || (c.y == e.y && c.m >= e.m));
            else hit = c.y == e.y && c.m == e.m && c.d == e.d;
            if (hit) out.add(new Ev(e.title, e.color));
        }
        if (holidays) for (Hol h : HOL) {
            CalMath.D c = CalMath.toCal(h.cal, n);
            if (c.m == h.m && c.d == h.d) out.add(new Ev("en".equals(lang) ? h.en : h.bn, HOL_COLOR));
        }
        return out;
    }
}
