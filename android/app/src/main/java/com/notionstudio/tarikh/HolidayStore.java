package com.notionstudio.tarikh;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** Bangladesh government holidays for the widgets. Mirrors www/holidays.js; keep the two in step. */
public final class HolidayStore {
    public static final class H {
        public String name, nameEn, type, rel; public long day; int hm, hd, off; String rule; boolean est;
        public boolean isPublic() { return "g".equals(type) || "e".equals(type); }
    }
    private final Map<Integer, List<H>> years = new HashMap<>();
    private final Map<Integer, JSONArray> raw = new HashMap<>();

    static HolidayStore parse(String json) {
        HolidayStore s = new HolidayStore();
        try {
            JSONObject ys = new JSONObject(json).optJSONObject("years");
            if (ys != null) for (java.util.Iterator<String> it = ys.keys(); it.hasNext(); ) {
                String k = it.next();
                s.raw.put(Integer.parseInt(k), ys.getJSONArray(k));
            }
        } catch (Exception ignored) {}
        return s;
    }

    private static long parseDay(String d) { String[] p = d.split("-"); return CalMath.dayNum(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])); }

    static Long findHijri(int m, int d, long near, int range) {
        for (int k = 0; k <= range; k++) {
            long[] c = {near - k, near + k};
            for (long n : c) { CalMath.D h = CalMath.toHijri(n); if (h.m == m && h.d == d) return n; }
        }
        return null;
    }
    static Long lastWeekdayOf(int m, int w, long near) {
        for (int k = 0; k <= 20; k++) {
            long[] c = {near - k, near + k};
            for (long x : c) {
                if (CalMath.toHijri(x).m != m) continue;
                long[] sp = CalMath.monthSpan("hj", x);
                for (long n = sp[0] + sp[1] - 1; n >= sp[0]; n--) if (CalMath.weekday(n) == w) return n;
            }
        }
        return null;
    }
    private static long dayOf(H e, long listed) {
        if (!CalMath.usingBd() && !e.est) return listed;
        if (e.hm > 0) { Long b = findHijri(e.hm, e.hd, listed - e.off, 4); return b == null ? listed : b + e.off; }
        if ("lastFriRamadan".equals(e.rule)) { Long r = lastWeekdayOf(9, 5, listed); return r == null ? listed : r; }
        if ("lastWedSafar".equals(e.rule)) { Long r = lastWeekdayOf(2, 3, listed); return r == null ? listed : r; }
        return listed;
    }

    public synchronized List<H> list(int Y) {
        List<H> got = years.get(Y);
        if (got != null) return got;
        List<H> out = new ArrayList<>();
        JSONArray a = raw.get(Y);
        if (a != null) {
            for (int i = 0; i < a.length(); i++) {
                try {
                    JSONObject o = a.getJSONObject(i);
                    H h = new H(); h.name = o.optString("n"); h.nameEn = o.optString("en");
                    if (h.name.isEmpty() || GoogleHolidays.latin(h.name)) { String m = GoogleHolidays.bnName(h.nameEn.isEmpty() ? h.name : h.nameEn); if (m != null) h.name = m; } h.type = o.optString("t"); h.rel = o.optString("r", "");
                    JSONArray hj = o.optJSONArray("hj");
                    if (hj != null) { h.hm = hj.optInt(0); h.hd = hj.optInt(1); }
                    h.off = o.optInt("off", 0); h.rule = o.optString("rule", "");
                    h.day = dayOf(h, parseDay(o.optString("d")));
                    out.add(h);
                } catch (Exception ignored) {}
            }
        } else out.addAll(estimate(Y));
        years.put(Y, out);
        return out;
    }

    private static void add(List<H> out, long n, long start, long end, String name, String en, String t, int hm, int hd, int off, String rule) {
        if (n < start || n >= end) return;
        H h = new H(); h.day = n; h.name = name; h.nameEn = en; h.type = t; h.rel = ""; h.hm = hm; h.hd = hd; h.off = off; h.rule = rule; h.est = true;
        out.add(h);
    }
    static List<H> estimate(int Y) {
        List<H> out = new ArrayList<>();
        long start = CalMath.dayNum(Y, 1, 1), end = CalMath.dayNum(Y + 1, 1, 1);
        String[][] fixed = {{"2-21", "শহীদ দিবস ও আন্তর্জাতিক মাতৃভাষা দিবস", "Language Martyrs' Day", "g"}, {"3-26", "স্বাধীনতা ও জাতীয় দিবস", "Independence Day", "g"},
            {"4-14", "বাংলা নববর্ষ", "Bangla New Year", "e"}, {"5-1", "মে দিবস", "May Day", "g"}, {"8-5", "জুলাই গণঅভ্যুত্থান দিবস", "July Mass Uprising Day", "g"},
            {"11-7", "জাতীয় বিপ্লব ও সংহতি দিবস", "National Revolution and Solidarity Day", "g"}, {"12-16", "বিজয় দিবস", "Victory Day", "g"},
            {"12-25", "যিশু খ্রিষ্টের জন্মদিন (বড়দিন)", "Christmas Day", "g"}};
        for (String[] f : fixed) { String[] p = f[0].split("-"); add(out, CalMath.dayNum(Y, Integer.parseInt(p[0]), Integer.parseInt(p[1])), start, end, f[1], f[2], f[3], 0, 0, 0, ""); }
        for (long n = start - 40; n < end + 40; n++) {
            CalMath.D h = CalMath.toHijri(n);
            if (h.m == 10 && h.d == 1) {
                add(out, n, start, end, "ঈদুল ফিতর", "Eid-ul-Fitr", "g", 10, 1, 0, "");
                for (int off : new int[]{-2, -1, 1, 2}) add(out, n + off, start, end, "ঈদুল ফিতরের ছুটি", "Eid-ul-Fitr holiday", "e", 10, 1, off, "");
            }
            if (h.m == 12 && h.d == 10) {
                add(out, n, start, end, "ঈদুল আজহা", "Eid-ul-Azha", "g", 12, 10, 0, "");
                for (int off : new int[]{-2, -1, 1, 2, 3}) add(out, n + off, start, end, "ঈদুল আজহার ছুটি", "Eid-ul-Azha holiday", "e", 12, 10, off, "");
            }
            if (h.m == 3 && h.d == 12) add(out, n, start, end, "ঈদে মিলাদুন্নবী (সা.)", "Eid-e-Miladunnabi", "g", 3, 12, 0, "");
            if (h.m == 8 && h.d == 15) add(out, n, start, end, "শবে বরাত", "Shab-e-Barat", "e", 8, 15, 0, "");
            if (h.m == 9 && h.d == 27) add(out, n, start, end, "শবে কদর", "Shab-e-Qadr", "e", 9, 27, 0, "");
            if (h.m == 1 && h.d == 10) add(out, n, start, end, "আশুরা", "Ashura", "e", 1, 10, 0, "");
            if (h.m == 9 && h.d == 1) { Long f = lastWeekdayOf(9, 5, n + 15); if (f != null) add(out, f, start, end, "জুমাতুল বিদা", "Jumatul Bida", "g", 0, 0, 0, "lastFriRamadan"); }
        }
        return out;
    }

    public List<H> on(long n) {
        List<H> out = new ArrayList<>();
        for (H h : list(CalMath.fromDayNum(n).y)) if (h.day == n) out.add(h);
        return out;
    }
}
