package com.notionstudio.tarikh;

import android.content.Intent;
import android.os.Bundle;
import android.webkit.WebView;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    static final String EXTRA_TAB = "tarikh_tab";
    /** tab asked for by a widget tap, read once by the page (WidgetBridge.launchTab) */
    static volatile String pendingTab = null;

    private static void takeTab(Intent i) {
        if (i != null && i.getStringExtra(EXTRA_TAB) != null) { pendingTab = i.getStringExtra(EXTRA_TAB); i.removeExtra(EXTRA_TAB); }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        takeTab(intent);
        WebView wv = getBridge() == null ? null : getBridge().getWebView();
        if (wv != null) wv.evaluateJavascript("window.__tarikhLaunch && window.__tarikhLaunch()", null);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        takeTab(getIntent());
        registerPlugin(WidgetBridgePlugin.class);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        // Back button: the page closes an open sheet or returns to the Today tab first;
        // only on the Today tab does the app go to the background.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                WebView wv = getBridge() == null ? null : getBridge().getWebView();
                if (wv == null) { moveTaskToBack(true); return; }
                wv.evaluateJavascript("(window.__tarikhBack && window.__tarikhBack()) ? 'y' : 'n'", value -> {
                    if (value == null || !value.contains("y")) moveTaskToBack(true);
                });
            }
        });
    }
}
