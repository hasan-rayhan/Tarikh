package com.notionstudio.tarikh;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;
import java.util.Calendar;

/** Renders and pushes every widget; keeps a midnight alarm so the date turns over. */
public final class WidgetUpdater {
    static final String ACTION_MIDNIGHT = "com.notionstudio.tarikh.MIDNIGHT";
    static final String ACTION_NAV = "com.notionstudio.tarikh.NAV";
    static final String EXTRA_ID = "id", EXTRA_DELTA = "delta";

    private WidgetUpdater() {}

    static String typeOf(Class<?> c) { return c == MonthWidget.class ? "month" : c == StripWidget.class ? "strip" : "today"; }
    static final Class<?>[] PROVIDERS = {TodayWidget.class, MonthWidget.class, StripWidget.class};

    public static void updateAll(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        Store store = Store.load(ctx);
        for (Class<?> c : PROVIDERS) {
            int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, c));
            for (int id : ids) update(ctx, mgr, store, typeOf(c), id);
        }
        scheduleMidnight(ctx);
    }

    public static void update(Context ctx, AppWidgetManager mgr, Store store, String type, int id) {
        Bundle o = mgr.getAppWidgetOptions(id);
        int wDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0);
        int hDp = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        if (wDp <= 0 || hDp <= 0) {
            wDp = "month".equals(type) ? 250 : 250;
            hDp = "month".equals(type) ? 260 : "strip".equals(type) ? 56 : 115;
        }
        float density = ctx.getResources().getDisplayMetrics().density;
        float k = Math.min(density, 3f);
        float maxPx = 1_400_000f; // keep the bitmap a sensible size
        if (wDp * hDp * k * k > maxPx) k = (float) Math.sqrt(maxPx / (wDp * hDp));

        long anchor = CalMath.todayNum();
        int off = 0;
        if ("month".equals(type)) {
            off = prefs(ctx).getInt("off_" + id, 0);
            for (int i = 0; i < Math.abs(off) && i < 2400; i++) {
                long[] sp = CalMath.monthSpan(store.style("month").primary, anchor);
                anchor = off > 0 ? sp[0] + sp[1] : sp[0] - 1;
            }
        }
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                Bitmap bmp = WidgetRenderer.render(ctx, store, type, wDp, hDp, k, anchor);
                RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_frame);
                rv.setImageViewBitmap(R.id.widget_img, bmp);
                rv.setContentDescription(R.id.widget_img, describe(store));
                PendingIntent open = openApp(ctx, id, "month".equals(type) ? "month" : "today");
                rv.setOnClickPendingIntent(R.id.widget_img, open);
                boolean month = "month".equals(type);
                int vis = month ? View.VISIBLE : View.GONE;
                rv.setViewVisibility(R.id.nav_prev, vis); rv.setViewVisibility(R.id.nav_next, vis); rv.setViewVisibility(R.id.nav_title, vis);
                if (month) {
                    rv.setOnClickPendingIntent(R.id.nav_prev, nav(ctx, id, -1));
                    rv.setOnClickPendingIntent(R.id.nav_next, nav(ctx, id, 1));
                    rv.setOnClickPendingIntent(R.id.nav_title, off != 0 ? nav(ctx, id, 0) : open);
                }
                mgr.updateAppWidget(id, rv);
                return;
            } catch (RuntimeException e) {
                k *= 0.7f; // too large for this launcher: try a smaller bitmap
            }
        }
    }

    static String describe(Store s) {
        long n = CalMath.todayNum(); String l = s.lang;
        return CalMath.week(CalMath.weekday(n), l, false) + ", " + CalMath.format("en", CalMath.fromDayNum(n), l, true) + ", "
            + CalMath.format("bn", CalMath.toBangla(n), l, true) + ", " + CalMath.format("hj", CalMath.toHijri(n), l, true);
    }

    static SharedPreferences prefs(Context ctx) { return ctx.getSharedPreferences(Store.PREFS, Context.MODE_PRIVATE); }

    /** opens the app on a tab: the month widget opens the month page */
    static PendingIntent openApp(Context ctx, int id, String tab) {
        Intent i = new Intent(ctx, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(MainActivity.EXTRA_TAB, tab);
        return PendingIntent.getActivity(ctx, id * 4, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    static PendingIntent nav(Context ctx, int id, int delta) {
        Intent i = new Intent(ctx, WidgetReceiver.class).setAction(ACTION_NAV).putExtra(EXTRA_ID, id).putExtra(EXTRA_DELTA, delta);
        return PendingIntent.getBroadcast(ctx, id * 4 + 2 + delta, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Month page arrows: move by delta months (0 = back to this month). */
    static void navigate(Context ctx, int id, int delta) {
        SharedPreferences p = prefs(ctx);
        int off = delta == 0 ? 0 : p.getInt("off_" + id, 0) + delta;
        p.edit().putInt("off_" + id, off).apply();
        update(ctx, AppWidgetManager.getInstance(ctx), Store.load(ctx), "month", id);
    }

    /** New day: month pages go back to the current month. */
    static void newDay(Context ctx) {
        SharedPreferences p = prefs(ctx); SharedPreferences.Editor e = p.edit();
        for (String key : p.getAll().keySet()) if (key.startsWith("off_")) e.remove(key);
        e.apply();
        updateAll(ctx);
    }

    static void scheduleMidnight(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, 1);
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 5); c.set(Calendar.MILLISECOND, 0);
        Intent i = new Intent(ctx, WidgetReceiver.class).setAction(ACTION_MIDNIGHT);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 1, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.getTimeInMillis(), pi);
    }

    static boolean anyWidgets(Context ctx) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        for (Class<?> c : PROVIDERS) if (mgr.getAppWidgetIds(new ComponentName(ctx, c)).length > 0) return true;
        return false;
    }
}
