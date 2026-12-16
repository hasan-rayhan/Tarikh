package com.notionstudio.tarikh;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Midnight alarm, morning reminder, clock/time-zone changes, reboot, and the month page's arrows. */
public class WidgetReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        final Context ctx = context.getApplicationContext();
        final String action = intent.getAction() == null ? "" : intent.getAction();
        final PendingResult pending = goAsync();
        new Thread(() -> {
            try {
                if (Reminder.ACTION.equals(action)) {
                    Reminder.fire(ctx);
                } else if (WidgetUpdater.ACTION_NAV.equals(action)) {
                    WidgetUpdater.navigate(ctx, intent.getIntExtra(WidgetUpdater.EXTRA_ID, 0), intent.getIntExtra(WidgetUpdater.EXTRA_DELTA, 0));
                } else {
                    Reminder.schedule(ctx); // after reboot, clock or time-zone change
                }
                if (!Reminder.ACTION.equals(action) && !WidgetUpdater.ACTION_NAV.equals(action) && WidgetUpdater.anyWidgets(ctx)) {
                    Sync.run(ctx, false); // internet time + Hijri data, if online (5 s timeout)
                    if (WidgetUpdater.ACTION_MIDNIGHT.equals(action) || Intent.ACTION_DATE_CHANGED.equals(action)) WidgetUpdater.newDay(ctx);
                    else WidgetUpdater.updateAll(ctx);
                }
            } finally { pending.finish(); }
        }).start();
    }
}
