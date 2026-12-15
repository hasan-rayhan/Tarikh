package com.notionstudio.tarikh;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;

/** Internet update: Bangladesh Hijri months (a small public JSON file) and the correct time (the server's Date header).
 *  Without internet everything keeps working from the phone. */
public final class Sync {
    private Sync() {}

    static final String[] URLS = {
        "https://raw.githubusercontent.com/hasan-rayhan/Tarikh/main/www/data/hijri-bd.json",
        "https://cdn.jsdelivr.net/gh/hasan-rayhan/Tarikh@main/www/data/hijri-bd.json"
    };
    static final long MIN_GAP = 3 * 3600_000L;

    public static final class Result { public boolean ok, timeOk; public long offsetMs, at; }

    /** Runs on a background thread. Returns quickly from the cache if synced recently (unless forced). */
    public static synchronized Result run(Context ctx, boolean force) {
        SharedPreferences p = WidgetUpdater.prefs(ctx);
        long last = p.getLong("syncTry", 0);
        if (!force && System.currentTimeMillis() - last < MIN_GAP && System.currentTimeMillis() >= last) return cached(ctx);
        p.edit().putLong("syncTry", System.currentTimeMillis()).apply();

        boolean net = false, timeSet = false, gotData = false; long offset = 0;
        for (String u : URLS) {
            HttpURLConnection c = null;
            try {
                long t0 = System.currentTimeMillis();
                c = (HttpURLConnection) new URL(u).openConnection();
                c.setConnectTimeout(4000); c.setReadTimeout(4000); c.setUseCaches(false);
                c.setRequestProperty("Cache-Control", "no-cache");
                int code = c.getResponseCode();
                long t1 = System.currentTimeMillis();
                net = true;
                long server = c.getDate();
                if (!timeSet && server > 0) {
                    offset = server + 500 - (t0 + t1) / 2;           // Date header has 1 s resolution
                    if (Math.abs(offset) < 90_000) offset = 0;        // ignore tiny differences
                    timeSet = true;
                }
                if (code == 200) {
                    String body = read(c.getInputStream());
                    JSONObject o = new JSONObject(body);
                    if (o.optJSONArray("months") != null && o.optJSONArray("months").length() > 0) {
                        String cur = Store.bdJson(ctx);
                        String curUpd = "";
                        try { curUpd = new JSONObject(cur).optString("updated", ""); } catch (Exception ignored) {}
                        if (o.optString("updated", "").compareTo(curUpd) >= 0) p.edit().putString("bdHijri", body).apply();
                        gotData = true;
                    }
                }
            } catch (Exception ignored) {
            } finally { if (c != null) c.disconnect(); }
            if (gotData) break;
        }
        // government holiday list (a new year's list is added to the repo when it is published)
        for (String u : new String[]{
                "https://raw.githubusercontent.com/hasan-rayhan/Tarikh/main/www/data/holidays-bd.json",
                "https://cdn.jsdelivr.net/gh/hasan-rayhan/Tarikh@main/www/data/holidays-bd.json"}) {
            HttpURLConnection h = null;
            try {
                h = (HttpURLConnection) new URL(u).openConnection();
                h.setConnectTimeout(4000); h.setReadTimeout(4000);
                if (h.getResponseCode() == 200) {
                    net = true;
                    String body = read(h.getInputStream());
                    JSONObject o = new JSONObject(body);
                    if (o.optJSONObject("years") != null) {
                        String curUpd = "";
                        try { curUpd = new JSONObject(Store.holidaysJson(ctx)).optString("updated", ""); } catch (Exception ignored) {}
                        if (o.optString("updated", "").compareTo(curUpd) >= 0) p.edit().putString("holidaysJson", body).apply();
                        break;
                    }
                }
            } catch (Exception ignored) {
            } finally { if (h != null) h.disconnect(); }
        }

        // Google's Bangladesh holiday calendar: picks up a new year's list by itself (once a day)
        if (force || System.currentTimeMillis() - p.getLong("gcalAt", 0) > 20 * 3600_000L) {
            String en = get(GoogleHolidays.ICS_EN), bn = en == null ? null : get(GoogleHolidays.ICS_BN);
            if (en != null) {
                net = true;
                java.util.Map<Integer, String> ys = GoogleHolidays.build(en, bn, java.time.LocalDate.now().getYear());
                if (!ys.isEmpty()) {
                    StringBuilder b = new StringBuilder("{");
                    for (java.util.Map.Entry<Integer, String> y : ys.entrySet()) { if (b.length() > 1) b.append(','); b.append('"').append(y.getKey()).append("\":").append(y.getValue()); }
                    p.edit().putString("holidaysGoogle", b.append('}').toString()).apply();
                }
                p.edit().putLong("gcalAt", System.currentTimeMillis()).apply();
            }
        }

        // Bangladesh moon-sighting news (Google News): learn new month starts by ourselves
        HttpURLConnection n = null;
        try {
            n = (HttpURLConnection) new URL(NewsHijri.FEED).openConnection();
            n.setConnectTimeout(4000); n.setReadTimeout(5000);
            n.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) Tarikh");
            if (n.getResponseCode() == 200) {
                net = true;
                learn(ctx, NewsHijri.parse(read(n.getInputStream())));
            }
        } catch (Exception ignored) {
        } finally { if (n != null) n.disconnect(); }

        SharedPreferences.Editor e = p.edit();
        if (net) {
            e.putLong("syncAt", System.currentTimeMillis()).putBoolean("syncOk", true);
            if (timeSet) e.putBoolean("timeOk", true).putLong("clockOffset", offset)
                .putLong("clockWall", System.currentTimeMillis()).putLong("clockElapsed", SystemClock.elapsedRealtime());
        } else {
            e.putBoolean("syncOk", false);
        }
        e.apply();
        Result r = cached(ctx);
        r.ok = net;
        return r;
    }

    /** keeps learned months (newest 24) in prefs as a JSON array */
    static void learn(Context ctx, java.util.List<NewsHijri.Month> months) {
        if (months.isEmpty()) return;
        SharedPreferences p = WidgetUpdater.prefs(ctx);
        try {
            org.json.JSONArray old = new org.json.JSONArray(p.getString("bdLearned", "[]"));
            java.util.TreeMap<String, org.json.JSONObject> all = new java.util.TreeMap<>();
            for (int i = 0; i < old.length(); i++) { org.json.JSONObject o = old.getJSONObject(i); all.put(o.optString("start"), o); }
            for (NewsHijri.Month m : months) {
                String start = java.time.LocalDate.ofEpochDay(m.start).toString();
                java.util.Iterator<java.util.Map.Entry<String, org.json.JSONObject>> it = all.entrySet().iterator();
                while (it.hasNext()) { org.json.JSONObject o = it.next().getValue(); if (o.optInt("y") == m.y && o.optInt("m") == m.m) it.remove(); }
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("y", m.y); o.put("m", m.m); o.put("start", start); o.put("sources", m.sources);
                all.put(start, o);
            }
            org.json.JSONArray out = new org.json.JSONArray();
            java.util.List<org.json.JSONObject> list = new java.util.ArrayList<>(all.values());
            for (int i = Math.max(0, list.size() - 24); i < list.size(); i++) out.put(list.get(i));
            p.edit().putString("bdLearned", out.toString()).apply();
        } catch (Exception ignored) {}
    }

    static Result cached(Context ctx) {
        SharedPreferences p = WidgetUpdater.prefs(ctx);
        Result r = new Result();
        r.ok = p.getBoolean("syncOk", false);
        r.at = p.getLong("syncAt", 0);
        long off = validOffset(ctx);
        r.timeOk = off != Long.MIN_VALUE;
        r.offsetMs = r.timeOk ? off : 0;
        return r;
    }

    /** The internet-time correction, or Long.MIN_VALUE if unknown or no longer valid
     *  (phone restarted, or its clock was changed since we checked). */
    static long validOffset(Context ctx) {
        SharedPreferences p = WidgetUpdater.prefs(ctx);
        if (!p.getBoolean("timeOk", false)) return Long.MIN_VALUE;
        long el0 = p.getLong("clockElapsed", -1), wall0 = p.getLong("clockWall", 0);
        long el = SystemClock.elapsedRealtime(), wall = System.currentTimeMillis();
        if (el0 < 0 || el < el0) return Long.MIN_VALUE;                        // rebooted
        if (Math.abs((wall - wall0) - (el - el0)) > 120_000) return Long.MIN_VALUE; // clock changed by hand
        if (el - el0 > 14L * 86400_000L) return Long.MIN_VALUE;                // too old
        return p.getLong("clockOffset", 0);
    }

    /** GET a URL as text, or null */
    static String get(String u) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(u).openConnection();
            c.setConnectTimeout(4000); c.setReadTimeout(6000);
            return c.getResponseCode() == 200 ? read(c.getInputStream()) : null;
        } catch (Exception e) { return null; }
        finally { if (c != null) c.disconnect(); }
    }

    static String read(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = in.read(buf)) > 0) { b.write(buf, 0, n); if (b.size() > 1024 * 1024) break; }
        in.close();
        return b.toString("UTF-8");
    }
}
