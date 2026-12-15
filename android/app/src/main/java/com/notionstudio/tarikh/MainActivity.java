package com.notionstudio.tarikh;

import android.os.Bundle;
import android.webkit.WebView;
import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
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
