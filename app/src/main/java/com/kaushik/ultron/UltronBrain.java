package com.kaushik.ultron;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class UltronBrain {

    public static String askGemini(String apiKey, String prompt) {
        if (apiKey == null || apiKey.trim().isEmpty()) {
            return "Gemini API key is missing. Tap Keys to save it.";
        }

        HttpURLConnection conn = null;
        try {
            String endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key="
                    + apiKey.trim();
            URL url = new URL(endpoint);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

            JSONObject textPart = new JSONObject();
            textPart.put("text", "You are Ultron, a concise, sharp Android assistant. Answer directly.\n\nUser: " + prompt);

            JSONArray parts = new JSONArray();
            parts.put(textPart);

            JSONObject content = new JSONObject();
            content.put("parts", parts);

            JSONArray contents = new JSONArray();
            contents.put(content);

            JSONObject payload = new JSONObject();
            payload.put("contents", contents);

            byte[] body = payload.toString().getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body);
            }

            int code = conn.getResponseCode();
            InputStream stream = (code >= 200 && code < 300) ? conn.getInputStream() : conn.getErrorStream();
            String responseText = readStream(stream);

            if (code < 200 || code >= 300) {
                return "Gemini HTTP " + code + ": " + responseText;
            }

            JSONObject json = new JSONObject(responseText);
            JSONArray candidates = json.optJSONArray("candidates");
            if (candidates == null || candidates.length() == 0) {
                return "No response returned by Gemini.";
            }

            JSONObject first = candidates.getJSONObject(0);
            JSONObject contentObj = first.optJSONObject("content");
            if (contentObj == null) {
                return "Empty Gemini content.";
            }

            JSONArray respParts = contentObj.optJSONArray("parts");
            if (respParts == null || respParts.length() == 0) {
                return "No text part in Gemini response.";
            }

            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < respParts.length(); i++) {
                String t = respParts.getJSONObject(i).optString("text", "");
                if (!t.isEmpty()) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(t);
                }
            }
            return sb.length() > 0 ? sb.toString().trim() : "Empty Gemini reply.";
        } catch (Exception e) {
            return "Gemini error: " + e.getMessage();
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String readStream(InputStream stream) throws Exception {
        if (stream == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString().trim();
    }
}
