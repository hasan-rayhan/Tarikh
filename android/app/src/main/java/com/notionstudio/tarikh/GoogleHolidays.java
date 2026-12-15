package com.notionstudio.tarikh;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Reads Google Calendar's public "Holidays in Bangladesh" calendar (iCalendar), so a new year's
 * government holidays reach the app by themselves once they are announced. Used only for years
 * the app's own list does not have. A year is accepted only if it looks complete
 * (at least 12 public holidays, including Independence Day and Victory Day).
 */
public final class GoogleHolidays {
    private GoogleHolidays() {}

    public static final String ICS_EN = "https://calendar.google.com/calendar/ical/en.bd%23holiday%40group.v.calendar.google.com/public/basic.ics";
    public static final String ICS_BN = "https://calendar.google.com/calendar/ical/bn.bd%23holiday%40group.v.calendar.google.com/public/basic.ics";

    static final class Ev { long day; String summary = "", desc = ""; int len = 1; }

    static List<Ev> parse(String ics) {
        List<Ev> out = new ArrayList<>();
        if (ics == null) return out;
        String unfolded = ics.replace("\r\n", "\n").replace("\n ", "").replace("\n\t", "");
        Ev cur = null; long end = 0;
        for (String line : unfolded.split("\n")) {
            if (line.equals("BEGIN:VEVENT")) { cur = new Ev(); end = 0; continue; }
            if (cur == null) continue;
            if (line.equals("END:VEVENT")) {
                if (cur.day != 0) { if (end > cur.day) cur.len = (int) Math.min(10, end - cur.day); out.add(cur); }
                cur = null; continue;
            }
            int c = line.indexOf(':'); if (c < 0) continue;
            String key = line.substring(0, c), val = line.substring(c + 1);
            String name = key.split(";")[0];
            if (name.equals("DTSTART")) cur.day = day(val);
            else if (name.equals("DTEND")) end = day(val);
            else if (name.equals("SUMMARY")) cur.summary = unesc(val);
            else if (name.equals("DESCRIPTION")) cur.desc = unesc(val);
        }
        return out;
    }
    static long day(String v) {
        try { String d = v.trim().substring(0, 8); return CalMath.dayNum(Integer.parseInt(d.substring(0, 4)), Integer.parseInt(d.substring(4, 6)), Integer.parseInt(d.substring(6, 8))); }
        catch (Exception e) { return 0; }
    }
    static String unesc(String s) { return s.replace("\\n", " ").replace("\\,", ",").replace("\\;", ";").replace("\\\\", "\\").trim(); }
    static boolean isPublic(Ev e) {
        String d = e.desc.toLowerCase(java.util.Locale.ROOT);
        return d.contains("public holiday") || d.contains("bank holiday") || d.contains("সরকারি ছুটি") || d.contains("সাধারণ ছুটি");
    }
    private static final String[] ISLAMIC = {"eid", "shab", "ashura", "jumatul", "jamatul", "milad", "ramadan", "muharram", "ঈদ", "শব", "আশুরা", "জুমাতুল", "মিলাদ"};
    static boolean islamic(String s) { String l = s.toLowerCase(java.util.Locale.ROOT); for (String k : ISLAMIC) if (l.contains(k)) return true; return false; }

    static String q(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) { if (c == '"' || c == '\\') b.append('\\'); if (c >= ' ') b.append(c); }
        return b.append('"').toString();
    }

    /**
     * Builds {"y2028":[...], ...} style JSON fragment: returns a map year → JSON array text in the app's
     * holiday format ({"d","n","en","t":"p","hj":[m,d]}) for every complete year found.
     */
    public static Map<Integer, String> build(String icsEn, String icsBn, int fromYear) {
        Map<Long, String> bnByDay = new HashMap<>();
        for (Ev e : parse(icsBn)) for (int i = 0; i < e.len; i++) bnByDay.merge(e.day + i, e.summary, (a, b) -> a); // first name per day
        TreeMap<Integer, List<String>> years = new TreeMap<>();
        TreeMap<Integer, Integer> marks = new TreeMap<>();
        for (Ev e : parse(icsEn)) {
            if (!isPublic(e)) continue;
            for (int i = 0; i < e.len; i++) {
                long n = e.day + i;
                CalMath.D g = CalMath.fromDayNum(n);
                if (g.y < fromYear) continue;
                String bn = bnByDay.getOrDefault(n, e.summary);
                StringBuilder o = new StringBuilder("{\"d\":").append(q(String.format(java.util.Locale.ROOT, "%04d-%02d-%02d", g.y, g.m, g.d)))
                    .append(",\"n\":").append(q(bn)).append(",\"en\":").append(q(e.summary)).append(",\"t\":\"p\"");
                String lo = (e.summary + " " + bn).toLowerCase(java.util.Locale.ROOT);
                if (lo.contains("jumatul") || lo.contains("jamatul") || lo.contains("জুমাতুল")) o.append(",\"rule\":\"lastFriRamadan\"");
                else if (islamic(e.summary) || islamic(bn)) { CalMath.D h = CalMath.toHijri(n); o.append(",\"hj\":[").append(h.m).append(',').append(h.d).append(']'); }
                years.computeIfAbsent(g.y, k -> new ArrayList<>()).add(o.append('}').toString());
                if ((g.m == 3 && g.d == 26) || (g.m == 12 && g.d == 16)) marks.merge(g.y, 1, Integer::sum);
            }
        }
        Map<Integer, String> out = new TreeMap<>();
        for (Map.Entry<Integer, List<String>> y : years.entrySet())
            if (y.getValue().size() >= 12 && marks.getOrDefault(y.getKey(), 0) >= 2) out.put(y.getKey(), "[" + String.join(",", y.getValue()) + "]");
        return out;
    }
}
