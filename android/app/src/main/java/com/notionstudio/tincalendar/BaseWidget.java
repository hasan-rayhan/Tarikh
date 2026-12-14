package com.notionstudio.tincalendar;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

/** Shared behaviour of the three widget kinds. */
public abstract class BaseWidget extends AppWidgetProvider {
    abstract String type();

    @Override
    public void onUpdate(Context ctx, AppWidgetManager mgr, int[] ids) {
        Store s = Store.load(ctx);
        for (int id : ids) WidgetUpdater.update(ctx, mgr, s, type(), id);
        WidgetUpdater.scheduleMidnight(ctx);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context ctx, AppWidgetManager mgr, int id, Bundle newOptions) {
        WidgetUpdater.update(ctx, mgr, Store.load(ctx), type(), id);
    }

    @Override
    public void onDeleted(Context ctx, int[] ids) {
        android.content.SharedPreferences.Editor e = WidgetUpdater.prefs(ctx).edit();
        for (int id : ids) e.remove("off_" + id);
        e.apply();
    }
}
