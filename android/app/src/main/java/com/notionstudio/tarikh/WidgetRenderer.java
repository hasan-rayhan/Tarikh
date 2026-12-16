package com.notionstudio.tarikh;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import java.util.ArrayList;
import java.util.List;

/** Draws the widgets into a bitmap. Mirrors www/widget.js (the in-app preview); keep the two in step. */
public final class WidgetRenderer {
    static final int C_EN = 0xFF3D8BFD, C_BN = 0xFF1FA463, C_HJ = 0xFFD9932B, FRI = 0xFFE5484D;
    static final String[] ORDER = {"en", "bn", "hj"};

    private static Typeface hindR, hindS, hindB, tiro, amiri, amiriB;
    private static synchronized void loadFonts(Context ctx) {
        if (hindR != null) return;
        AssetManager a = ctx.getAssets();
        hindR = tf(a, "HindSiliguri-Regular.ttf", Typeface.DEFAULT);
        hindS = tf(a, "HindSiliguri-SemiBold.ttf", hindR);
        hindB = tf(a, "HindSiliguri-Bold.ttf", Typeface.DEFAULT_BOLD);
        tiro = tf(a, "TiroBangla-Regular.ttf", hindR);
        amiri = tf(a, "Amiri-Regular.ttf", Typeface.SERIF);
        amiriB = tf(a, "Amiri-Bold.ttf", amiri);
    }
    private static Typeface tf(AssetManager a, String f, Typeface def) {
        try { return Typeface.createFromAsset(a, "public/fonts/" + f); } catch (Exception e) { return def; }
    }

    static int calColor(String cal) { return "en".equals(cal) ? C_EN : "bn".equals(cal) ? C_BN : C_HJ; }
    static int alpha(int color, float a) { return Color.argb(Math.round(Color.alpha(color) * a), Color.red(color), Color.green(color), Color.blue(color)); }

    /* ---------- text kit: sizes in dp, scaled by k; Bangla digits in Tiro Bangla, Arabic in Amiri ---------- */
    private static final class Kit {
        final Canvas c; final float k; final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        boolean shadow; // see-through style: a soft shadow keeps text readable on any wallpaper
        Kit(Canvas c, float k) { this.c = c; this.k = k; }

        static int cls(char ch) {
            if (ch >= '০' && ch <= '৯') return 1;
            if ((ch >= '؀' && ch <= 'ۿ') || (ch >= 'ݐ' && ch <= 'ݿ') || (ch >= 'ﭐ' && ch <= '﷿') || (ch >= 'ﹰ' && ch <= '﻿')) return 2;
            if (ch == ' ' || ch == '\u00A0') return -1; // only spaces stay with the current run; Tiro Bangla has digits only
            return 0;
        }
        static List<int[]> runs(String s) {
            List<int[]> out = new ArrayList<>();
            int start = 0, cur = -2;
            for (int i = 0; i < s.length(); i++) {
                int c = cls(s.charAt(i));
                if (c == -1) continue;              // neutral: stays with the current run
                if (cur == -2) { cur = c; continue; }
                if (c != cur) { out.add(new int[]{start, i, cur}); start = i; cur = c; }
            }
            out.add(new int[]{start, s.length(), cur < 0 ? 0 : cur});
            return out;
        }
        void face(int cl, int weight) {
            p.setFakeBoldText(false);
            if (cl == 1) { p.setTypeface(tiro); p.setFakeBoldText(weight >= 600); }
            else if (cl == 2) p.setTypeface(weight >= 600 ? amiriB : amiri);
            else p.setTypeface(weight >= 700 ? hindB : weight >= 500 ? hindS : hindR);
        }
        float w(String s, float size, int weight) {
            p.setTextSize(size * k); float t = 0;
            for (int[] r : runs(s)) { face(r[2], weight); t += p.measureText(s, r[0], r[1]); }
            return t / k;
        }
        float text(String s, float x, float y, float size, int color, int weight, int align) { // align: 0 left, 1 centre, 2 right
            float wd = w(s, size, weight);
            float x0 = align == 1 ? x - wd / 2 : align == 2 ? x - wd : x;
            p.setTextSize(size * k); p.setColor(color); p.setStyle(Paint.Style.FILL);
            if (shadow) p.setShadowLayer(Math.max(1.5f, size * 0.18f) * k, 0, 0.8f * k, 0x99000000);
            float px = x0 * k;
            for (int[] r : runs(s)) {
                face(r[2], weight);
                c.drawText(s, r[0], r[1], px, y * k, p);
                px += p.measureText(s, r[0], r[1]);
            }
            if (shadow) p.clearShadowLayer();
            return wd;
        }
        float fit(String s, float size, int weight, float maxW) { float wd = w(s, size, weight); return wd <= maxW ? size : Math.max(6, size * maxW / wd); }
        String ellipsize(String s, float size, int weight, float maxW) {
            if (w(s, size, weight) <= maxW) return s;
            String t = s;
            while (t.length() > 1 && w(t + "…", size, weight) > maxW) t = t.substring(0, t.length() - 1);
            return t + "…";
        }
        void rrect(float x, float y, float wd, float h, float r, int color) {
            r = Math.min(r, Math.min(wd / 2, h / 2));
            p.setStyle(Paint.Style.FILL); p.setColor(color);
            c.drawRoundRect(new RectF(x * k, y * k, (x + wd) * k, (y + h) * k), r * k, r * k, p);
        }
        void dot(float x, float y, float r, int color) { p.setStyle(Paint.Style.FILL); p.setColor(color); c.drawCircle(x * k, y * k, r * k, p); }
        void line(float x1, float y1, float x2, float y2, int color, float wd) {
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(wd * k); p.setColor(color); c.drawLine(x1 * k, y1 * k, x2 * k, y2 * k, p); p.setStyle(Paint.Style.FILL);
        }
        void chevron(float cx, float cy, int dir, int color) {
            Path path = new Path();
            path.moveTo((cx - 2.5f * dir) * k, (cy - 5) * k); path.lineTo((cx + 2.5f * dir) * k, cy * k); path.lineTo((cx - 2.5f * dir) * k, (cy + 5) * k);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2 * k); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(color);
            c.drawPath(path, p); p.setStyle(Paint.Style.FILL);
        }
    }

    /* ---------- shared helpers ---------- */
    private final Store s; private final Store.Style st; private final String lang; private final long today;
    private WidgetRenderer(Store s, Store.Style st) { this.s = s; this.st = st; this.lang = s.lang; this.today = CalMath.todayNum(); }

    private String langFor(String cal) { return "hj".equals(cal) && st.hijriAr ? "ar" : lang; }
    private String num(long v, String cal) { String l = langFor(cal); return CalMath.digits(v, "en".equals(l) ? "en" : l); }
    private String dateText(String cal, CalMath.D c, boolean withYear) { return CalMath.format(cal, c, langFor(cal), withYear); }
    private String eraLine(String cal, CalMath.D c) {
        String e = CalMath.era(cal, lang);
        if ("bn".equals(cal)) e += " · " + CalMath.season(c.m, lang);
        return e;
    }
    private List<String> shown() {
        List<String> l = new ArrayList<>(); l.add(st.primary);
        for (String c : ORDER) if (!c.equals(st.primary) && st.shows(c)) l.add(c);
        return l;
    }
    /** "বিজয় দিবস · আগামীকাল" for the next government holiday within 60 days (as in widget.js) */
    private String nextHol() {
        if (!st.events) return null;
        for (long n = today + 1; n <= today + 60; n++) {
            for (HolidayStore.H h : s.gov.on(n)) if (h.isPublic()) {
                long d = n - today; boolean en = "en".equals(lang);
                String when = d == 1 ? (en ? "Tomorrow" : "আগামীকাল") : (en ? "In " + d + " days" : CalMath.digits(d, "bn") + " দিন পর");
                return shortName("en".equals(lang) ? h.nameEn : h.name) + " · " + when;
            }
        }
        return null;
    }

    /** "যিশু খ্রিষ্টের জন্মদিন (বড়দিন)" → "বড়দিন", "দুর্গাপূজা (বিজয়া দশমী)" → "দুর্গাপূজা" (as in widget.js) */
    static String shortName(String t) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^(.*?)\\s*\\(([^)]*)\\)\\s*$").matcher(t);
        if (!m.find()) return t;
        return m.group(1).length() > 14 && m.group(2).length() <= 12 ? m.group(2) : m.group(1);
    }

    private List<Store.Ev> evs(long n) { return st.events ? s.eventsOn(n) : new ArrayList<>(); }

    /* ---------- entry ---------- */
    public static Bitmap render(Context ctx, Store store, String type, float W, float H, float k, long monthAnchor) {
        loadFonts(ctx);
        Store.Style st = store.style(type);
        Bitmap bmp = Bitmap.createBitmap(Math.max(1, Math.round(W * k)), Math.max(1, Math.round(H * k)), Bitmap.Config.ARGB_8888);
        Kit kit = new Kit(new Canvas(bmp), k);
        if (st.opacity > 0) kit.rrect(0, 0, W, H, st.radius, alpha(st.bg, st.opacity / 100f));
        kit.shadow = st.shadow;
        WidgetRenderer r = new WidgetRenderer(store, st);
        if ("month".equals(type)) r.month(kit, W, H, monthAnchor);
        else if ("strip".equals(type)) r.strip(kit, W, H);
        else r.today(kit, W, H);
        return bmp;
    }

    /* ---------- Today ---------- */
    private static final class Row {
        String t; float size; int color, weight = 400; Integer dot; float gap = 4; boolean tight;
        Row(String t, float size, int color, int weight) { this.t = t; this.size = size; this.color = color; this.weight = weight; }
        Row dot(int c) { dot = c; return this; } Row gap(float g) { gap = g; return this; } Row tight() { tight = true; return this; }
        float h() { return tight ? size * 0.78f : size * 1.15f; }
    }
    private void column(Kit kit, List<Row> rows, float x, float w, float top, float bottom) {
        float total = 0;
        for (int i = 0; i < rows.size(); i++) total += rows.get(i).h() + (i < rows.size() - 1 ? rows.get(i).gap : 0);
        float sc = Math.min(1, (bottom - top) / total), y = top + ((bottom - top) - total * sc) / 2;
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            float size = r.size * sc, tx = x, tw = w;
            if (r.dot != null) { kit.dot(x + 3.5f * sc, y + r.h() * sc * 0.55f, 3.5f * sc, r.dot); tx = x + 12 * sc; tw = w - 12 * sc; }
            String t = r.weight > 0 && r.size <= 12 ? kit.ellipsize(r.t, size, r.weight, tw) : r.t;
            size = kit.fit(t, size, r.weight, tw);
            float base = y + (r.tight ? r.size * 0.78f : r.size * 0.88f) * sc;
            kit.text(t, tx, base, size, r.color, r.weight, 0);
            y += (r.h() + (i < rows.size() - 1 ? r.gap : 0)) * sc;
        }
    }
    private void today(Kit kit, float W, float H) {
        long n = today; int w = CalMath.weekday(n); float pad = 14;
        List<String> cals = shown(); String P = cals.get(0); CalMath.D pc = CalMath.toCal(P, n);
        List<Store.Ev> ev = evs(n);
        String wk = CalMath.week(w, lang, false); int wkColor = s.isWeekend(w) ? FRI : st.sub;
        String monthLine = CalMath.monthName(P, pc.m, langFor(P)) + " " + num(pc.y, P);
        boolean horiz = W >= 1.7f * H && W >= 200 && cals.size() > 1;
        if (horiz) {
            float leftW = Math.min(W * 0.38f, 140), colX = pad + leftW + 14, colW = W - colX - pad;
            float big = Math.min(64, Math.min(leftW * 0.6f, (H - 2 * pad) * 0.5f));
            float blockH = 13 + 4 + big * 0.78f + 8 + 15, sc = Math.min(1, (H - 2 * pad) / blockH);
            float y = (H - blockH * sc) / 2;
            kit.text(wk, pad, y + 12 * sc, kit.fit(wk, 13 * sc, 500, leftW), wkColor, 500, 0); y += 17 * sc;
            kit.text(num(pc.d, P), pad, y + big * 0.78f * sc, big * sc, st.accent, 700, 0); y += (big * 0.78f + 8) * sc;
            kit.text(monthLine, pad, y + 13 * sc, kit.fit(monthLine, 15 * sc, 600, leftW), st.fg, 600, 0);
            kit.line(pad + leftW + 6, pad + 4, pad + leftW + 6, H - pad - 4, alpha(st.sub, 0.35f), 1);
            List<Row> rows = new ArrayList<>();
            for (int i = 1; i < cals.size(); i++) {
                String cal = cals.get(i); CalMath.D c = CalMath.toCal(cal, n);
                rows.add(new Row(dateText(cal, c, true), 15, st.fg, 600).dot(calColor(cal)));
                rows.add(new Row(eraLine(cal, c), 11, st.sub, 400).gap(8));
            }
            if (!ev.isEmpty()) rows.add(new Row(ev.get(0).title + (ev.size() > 1 ? " +" + num(ev.size() - 1, "en") : ""), 12, ev.get(0).color, 500).dot(ev.get(0).color).gap(0));
            else { String nh = nextHol(); if (nh != null) rows.add(new Row(nh, 12, st.sub, 500).dot(FRI).gap(0)); }
            column(kit, rows, colX, colW, pad, H - pad);
        } else {
            List<Row> rows = new ArrayList<>();
            rows.add(new Row(wk, 12, wkColor, 500).gap(2));
            rows.add(new Row(num(pc.d, P), Math.min(52, W * 0.34f), st.accent, 700).gap(4).tight());
            rows.add(new Row(monthLine, 14, st.fg, 600).gap(8));
            for (int i = 1; i < cals.size(); i++) { String cal = cals.get(i); rows.add(new Row(dateText(cal, CalMath.toCal(cal, n), true), 12, st.fg, 500).dot(calColor(cal)).gap(3)); }
            if (!ev.isEmpty()) rows.add(new Row(ev.get(0).title, 11, ev.get(0).color, 500).dot(ev.get(0).color));
            else if (H >= 130) { String nh = nextHol(); if (nh != null) rows.add(new Row(nh, 11, st.sub, 500).dot(FRI)); }
            column(kit, rows, pad, W - 2 * pad, pad, H - pad);
        }
    }

    /* ---------- Month ---------- */
    private void month(Kit kit, float W, float H, long anchor) {
        String P = st.primary; float pad = 10;
        long[] sp = CalMath.monthSpan(P, anchor); long start = sp[0]; int len = (int) sp[1];
        String title = CalMath.monthName(P, (int) sp[3], langFor(P)) + " " + num(sp[2], P);
        kit.text(title, pad + 4, 23, kit.fit(title, 15, 700, W - pad - 90), st.fg, 700, 0);
        StringBuilder sub = new StringBuilder(); List<String> secs = new ArrayList<>();
        for (String cal : ORDER) {
            if (cal.equals(P) || !st.shows(cal)) continue;
            secs.add(cal);
            CalMath.D a = CalMath.toCal(cal, start), b = CalMath.toCal(cal, start + len - 1);
            String s = CalMath.monthName(cal, a.m, langFor(cal));
            if (b.m != a.m) s += "–" + CalMath.monthName(cal, b.m, langFor(cal));
            if (sub.length() > 0) sub.append("  ·  ");
            sub.append(s).append(' ').append(num(b.y, cal));
        }
        if (sub.length() > 0) kit.text(sub.toString(), pad + 4, 37, kit.fit(sub.toString(), 9.5f, 500, W - pad - 90), st.sub, 500, 0);
        kit.chevron(W - 60, 20, -1, st.sub); kit.chevron(W - 20, 20, 1, st.sub);

        float top = 46, wsY = top + 10, gridTop = top + 18;
        int lead = (CalMath.weekday(start) - s.weekStart + 7) % 7;
        int rows = (int) Math.ceil((lead + len) / 7.0);
        float cw = (W - 2 * pad) / 7, ch = (H - gridTop - pad) / rows;
        for (int i = 0; i < 7; i++) {
            int wd = (s.weekStart + i) % 7;
            kit.text(CalMath.week(wd, lang, true), pad + cw * i + cw / 2, wsY, Math.min(9.5f, cw * 0.3f), s.isWeekend(wd) ? FRI : st.sub, 600, 1);
        }
        boolean showSec = !secs.isEmpty() && ch >= 24 && cw >= 26;
        float mainSize = Math.min(15, Math.min(ch * (showSec ? 0.4f : 0.5f), cw * 0.42f));
        float secSize = Math.min(8.5f, Math.min(ch * 0.22f, cw * 0.24f));
        for (int d = 0; d < len; d++) {
            int idx = lead + d, r = idx / 7, col = idx % 7; long n = start + d;
            float x = pad + col * cw, y = gridTop + r * ch, cx = x + cw / 2; int wkd = CalMath.weekday(n);
            boolean isToday = n == today;
            if (isToday) kit.rrect(x + 1.5f, y + 1.5f, cw - 3, ch - 3, 7, st.accent);
            float mainY = showSec ? y + ch * 0.44f : y + ch * 0.62f;
            int mc = isToday ? st.onAccent : (s.isWeekend(wkd) || s.isHoliday(n) ? FRI : st.fg);
            kit.text(num(d + 1, P), cx, mainY, mainSize, mc, isToday ? 700 : 600, 1);
            if (showSec) {
                String[] ts = new String[secs.size()]; float tw = 0, gap = 4;
                for (int i = 0; i < ts.length; i++) { ts[i] = num(CalMath.toCal(secs.get(i), n).d, secs.get(i)); tw += kit.w(ts[i], secSize, 500); }
                tw += gap * (ts.length - 1);
                float sx = cx - tw / 2, sy = mainY + secSize + 3;
                for (int i = 0; i < ts.length; i++) sx += kit.text(ts[i], sx, sy, secSize, isToday ? alpha(st.onAccent, 0.85f) : calColor(secs.get(i)), 500, 0) + gap;
            }
            if (st.events) {
                List<Store.Ev> ev = s.eventsOn(n);
                if (!ev.isEmpty()) kit.dot(cx, y + ch - 3.2f, 1.8f, isToday ? st.onAccent : ev.get(0).color);
            }
        }
    }

    /* ---------- One line ---------- */
    private void strip(Kit kit, float W, float H) {
        long n = today; float pad = 14; List<String> cals = shown(); String P = cals.get(0);
        CalMath.D pc = CalMath.toCal(P, n);
        kit.rrect(pad - 4, H * 0.22f, 4, H * 0.56f, 2, st.accent);
        float x = pad + 8, maxW = W - x - pad;
        String l1 = CalMath.week(CalMath.weekday(n), lang, false) + ", " + dateText(P, pc, false);
        List<Store.Ev> ev = H >= 74 ? evs(n) : new ArrayList<>();
        float s1 = 17, s2 = 12, s3 = 11;
        float total = s1 * 1.15f + (cals.size() > 1 ? 5 + s2 * 1.15f : 0) + (!ev.isEmpty() ? 4 + s3 * 1.15f : 0);
        float sc = Math.min(1, (H - 12) / total), y = (H - total * sc) / 2;
        kit.text(l1, x, y + s1 * 0.9f * sc, kit.fit(l1, s1 * sc, 700, maxW), st.fg, 700, 0); y += (s1 * 1.15f + 5) * sc;
        if (cals.size() > 1) {
            String sep = "  ·  "; StringBuilder full = new StringBuilder(); List<String> texts = new ArrayList<>();
            for (int i = 1; i < cals.size(); i++) { String t = dateText(cals.get(i), CalMath.toCal(cals.get(i), n), true); texts.add(t); if (i > 1) full.append(sep); full.append(t); }
            float f2 = kit.fit(full.toString(), s2 * sc, 600, maxW), sx = x;
            for (int i = 0; i < texts.size(); i++) {
                if (i > 0) sx += kit.text(sep, sx, y + s2 * 0.9f * sc, f2, st.sub, 600, 0);
                sx += kit.text(texts.get(i), sx, y + s2 * 0.9f * sc, f2, calColor(cals.get(i + 1)), 600, 0);
            }
            y += (s2 * 1.15f + 4) * sc;
        }
        if (!ev.isEmpty()) {
            String et = kit.ellipsize("● " + ev.get(0).title, s3 * sc, 500, maxW);
            kit.text(et, x, y + s3 * 0.9f * sc, s3 * sc, ev.get(0).color, 500, 0);
        }
    }
}
