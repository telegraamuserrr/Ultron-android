package com.kaushik.ultron;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONObject;

public class MainActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "ultron_keys";
    private WebView webView;
    private UltronSpeaker speaker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        speaker = new UltronSpeaker(this);
        webView = new WebView(this);
        setContentView(webView);

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);

        webView.setWebViewClient(new WebViewClient());
        webView.addJavascriptInterface(new UltronBridge(), "UltronBridge");
        webView.loadUrl("file:///android_asset/index.html");
    }

    private class UltronBridge {

        @JavascriptInterface
        public String getKeysJson() {
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
            try {
                JSONObject json = new JSONObject();
                json.put("geminiKey", prefs.getString("geminiKey", ""));
                json.put("elevenKey", prefs.getString("elevenKey", ""));
                json.put("voiceId", prefs.getString("voiceId", ""));
                return json.toString();
            } catch (Exception e) {
                return "{}";
            }
        }

        @JavascriptInterface
        public void saveKeysJson(String rawJson) {
            try {
                JSONObject json = new JSONObject(rawJson);
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                        .edit()
                        .putString("geminiKey", json.optString("geminiKey", ""))
                        .putString("elevenKey", json.optString("elevenKey", ""))
                        .putString("voiceId", json.optString("voiceId", ""))
                        .apply();
            } catch (Exception ignored) {}
        }

        @JavascriptInterface
        public void sendCommand(String text) {
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
            String geminiKey = prefs.getString("geminiKey", "");
            String elevenKey = prefs.getString("elevenKey", "");
            String voiceId = prefs.getString("voiceId", "");

            new Thread(() -> {
                String reply = UltronBrain.askGemini(geminiKey, text);
                String safeReply = JSONObject.quote(reply);
                runOnUiThread(() -> {
                    webView.evaluateJavascript("window.onUltronReply(" + safeReply + ");", null);
                    speaker.speak(reply, elevenKey, voiceId);
                });
            }).start();
        }
    }

    @Override
    protected void onDestroy() {
        if (speaker != null) {
            speaker.shutdown();
        }
        if (webView != null) {
            webView.destroy();
        }
        super.onDestroy();
    }
}
