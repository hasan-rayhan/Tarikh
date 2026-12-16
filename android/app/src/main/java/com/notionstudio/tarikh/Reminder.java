package com.notionstudio.tarikh;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import org.json.JSONObject;

/** Morning reminders: today's events (and holidays), and optionally tomorrow's events. */
public final class Reminder {
    private Reminder() {}
    static final String ACTION = "com.notionstudio.tarikh.REMIND";
    static final String CHANNEL = "reminders";

    static final class Prefs { boolean on, before, holidays; int hour = 8; }

    static Prefs prefs(Context ctx) {
        Prefs r = new Prefs();
        try {
            JSONObject o = new JSONObject(WidgetUpdater.prefs(ctx).getString("settings", "{}"));
            r.on = o.optBoolean("notify", false);
            r.before = o.optBoolean("notifyBefore", true);
            r.holidays = o.optBoolean("notifyHol", true);
            r.hour = Math.max(0, Math.min(23, o.optInt("notifyHour", 8)));
        } catch (Exception ignored) {}
        return r;
    }

    private static PendingIntent alarmIntent(Context ctx) {
        Intent i = new Intent(ctx, WidgetReceiver.class).setAction(ACTION);
        return PendingIntent.getBroadcast(ctx, 7, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** sets (or clears) the next reminder alarm */
    public static void schedule(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Prefs pr = prefs(ctx);
        PendingIntent pi = alarmIntent(ctx);
        if (!pr.on) { am.cancel(pi); return; }
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, pr.hour); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0);
        long today = CalMath.todayNum();
        boolean doneToday = WidgetUpdater.prefs(ctx).getLong("remindedDay", -1) == today;
        if (c.getTimeInMillis() <= System.currentTimeMillis() && (doneToday || System.currentTimeMillis() - c.getTimeInMillis() > 3 * 3600_000L))
            c.add(Calendar.DAY_OF_YEAR, 1);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.getTimeInMillis(), pi);
    }

    /** posts today's reminder (once per day), then sets the next one */
    public static void fire(Context ctx) {
        Prefs pr = prefs(ctx);
        SharedPreferences p = WidgetUpdater.prefs(ctx);
        long today = CalMath.todayNum();
        if (pr.on && p.getLong("remindedDay", -1) != today) {
            p.edit().putLong("remindedDay", today).apply();
            Store s = Store.load(ctx);
            boolean en = "en".equals(s.lang);
            List<String> lines = new ArrayList<>();
            for (Store.Ev e : s.eventsOn(today)) if (!e.holiday || pr.holidays) lines.add(e.title);
            if (pr.before) for (Store.Ev e : s.eventsOn(today + 1)) if (!e.holiday) lines.add((en ? "Tomorrow: " : "আগামীকাল: ") + e.title);
            if (!lines.isEmpty()) post(ctx, s, lines, en);
        }
        schedule(ctx);
    }

    static void post(Context ctx, Store s, List<String> lines, boolean en) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, en ? "Reminders" : "রিমাইন্ডার", NotificationManager.IMPORTANCE_DEFAULT));
        long n = CalMath.todayNum();
        String title = CalMath.week(CalMath.weekday(n), s.lang, false) + ", " + CalMath.format("en", CalMath.fromDayNum(n), s.lang, false)
            + " · " + CalMath.format("bn", CalMath.toBangla(n), s.lang, false);
        Notification.InboxStyle inbox = new Notification.InboxStyle();
        for (String l : lines) inbox.addLine(l);
        Notification notif = new Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_tarikh)
            .setContentTitle(title)
            .setContentText(String.join(" · ", lines))
            .setStyle(inbox)
            .setAutoCancel(true)
            .setContentIntent(WidgetUpdater.openApp(ctx, 0, "today"))
            .build();
        try { nm.notify(1, notif); } catch (SecurityException ignored) {} // notifications not allowed
    }
}
