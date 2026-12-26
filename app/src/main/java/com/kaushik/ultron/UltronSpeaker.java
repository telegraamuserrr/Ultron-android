package com.kaushik.ultron;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.speech.tts.TextToSpeech;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

public class UltronSpeaker {

    private final Context context;
    private TextToSpeech systemTts;
    private boolean ttsReady = false;
    private MediaPlayer currentPlayer;

    public UltronSpeaker(Context context) {
        this.context = context.getApplicationContext();
        this.systemTts = new TextToSpeech(this.context, status -> {
            if (status == TextToSpeech.SUCCESS) {
                systemTts.setLanguage(Locale.US);
                ttsReady = true;
            }
        });
    }

    public void speak(String text, String elevenApiKey, String voiceId) {
        if (text == null || text.trim().isEmpty()) return;

        if (elevenApiKey != null && !elevenApiKey.trim().isEmpty()
                && voiceId != null && !voiceId.trim().isEmpty()) {
            new Thread(() -> {
                boolean ok = playElevenLabs(text.trim(), elevenApiKey.trim(), voiceId.trim());
                if (!ok) {
                    speakSystem(text);
                }
            }).start();
        } else {
            speakSystem(text);
        }
    }

    private boolean playElevenLabs(String text, String apiKey, String voiceId) {
        HttpURLConnection conn = null;
        try {
            String endpoint = "https://api.elevenlabs.io/v1/text-to-speech/" + voiceId;
            URL url = new URL(endpoint);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setDoOutput(true);
            conn.setRequestProperty("xi-api-key", apiKey);
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Accept", "audio/mpeg");

            JSONObject bodyJson = new JSONObject();
            bodyJson.put("text", text);
            bodyJson.put("model_id", "eleven_multilingual_v2");

            byte[] bytes = bodyJson.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bytes);
            }

            if (conn.getResponseCode() < 200 || conn.getResponseCode() >= 300) {
                return false;
            }

            File outFile = new File(context.getCacheDir(), "ultron_reply.mp3");
            try (InputStream is = conn.getInputStream();
                 FileOutputStream fos = new FileOutputStream(outFile)) {
                byte[] buf = new byte[4096];
                int read;
                while ((read = is.read(buf)) != -1) {
                    fos.write(buf, 0, read);
                }
            }

            stopPlayer();
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .build());
            mp.setDataSource(outFile.getAbsolutePath());
            mp.setOnCompletionListener(player -> {
                player.release();
                if (currentPlayer == player) currentPlayer = null;
            });
            mp.prepare();
            mp.start();
            currentPlayer = mp;
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private void speakSystem(String text) {
        if (ttsReady && systemTts != null) {
            systemTts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "ultron_utterance");
        }
    }

    private void stopPlayer() {
        if (currentPlayer != null) {
            try {
                currentPlayer.stop();
                currentPlayer.release();
            } catch (Exception ignored) {}
            currentPlayer = null;
        }
    }

    public void shutdown() {
        stopPlayer();
        if (systemTts != null) {
            systemTts.stop();
            systemTts.shutdown();
        }
    }
}
