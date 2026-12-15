package com.notionstudio.tarikh;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Web side → widgets: stores settings/events and asks the launcher to add a widget. */
@CapacitorPlugin(name = "WidgetBridge")
public class WidgetBridgePlugin extends Plugin {

    @PluginMethod
    public void save(PluginCall call) {
        final Context ctx = getContext().getApplicationContext();
        WidgetUpdater.prefs(ctx).edit()
            .putString("settings", call.getString("settings", "{}"))
            .putString("events", call.getString("events", "[]"))
            .apply();
        new Thread(() -> WidgetUpdater.updateAll(ctx)).start();
        call.resolve();
    }

    /** Checks the internet for Bangladesh Hijri data and the correct time; falls back to the phone. */
    @PluginMethod
    public void sync(PluginCall call) {
        final Context ctx = getContext().getApplicationContext();
        final boolean force = Boolean.TRUE.equals(call.getBoolean("force", false));
        new Thread(() -> {
            Sync.Result r = Sync.run(ctx, force);
            JSObject o = new JSObject();
            o.put("ok", r.ok); o.put("timeOk", r.timeOk); o.put("offsetMs", r.offsetMs); o.put("at", r.at);
            o.put("hijri", Store.bdJson(ctx));
            o.put("holidays", Store.holidaysJson(ctx));
            call.resolve(o);
            WidgetUpdater.updateAll(ctx);
        }).start();
    }

    @PluginMethod
    public void pin(PluginCall call) {
        Context ctx = getContext();
        String type = call.getString("type", "today");
        Class<?> cls = "month".equals(type) ? MonthWidget.class : "strip".equals(type) ? StripWidget.class : TodayWidget.class;
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        boolean ok = false;
        try {
            if (mgr.isRequestPinAppWidgetSupported()) ok = mgr.requestPinAppWidget(new ComponentName(ctx, cls), null, null);
        } catch (Exception ignored) {}
        JSObject r = new JSObject();
        r.put("supported", ok);
        call.resolve(r);
    }

    @PluginMethod
    public void count(PluginCall call) {
        Context ctx = getContext();
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        JSObject r = new JSObject();
        r.put("today", mgr.getAppWidgetIds(new ComponentName(ctx, TodayWidget.class)).length);
        r.put("month", mgr.getAppWidgetIds(new ComponentName(ctx, MonthWidget.class)).length);
        r.put("strip", mgr.getAppWidgetIds(new ComponentName(ctx, StripWidget.class)).length);
        call.resolve(r);
    }
}
