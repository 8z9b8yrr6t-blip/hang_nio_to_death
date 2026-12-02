package com.shuto.happyvalley.niopowerswapassist;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/** Android equivalent of the shared HTTP contract in VehicleBackend.swift. */
final class BackendClient {
    private final SharedPreferences settings;

    BackendClient(Context context) {
        settings = context.getSharedPreferences("backend", Context.MODE_PRIVATE);
    }

    String baseUrl() { return settings.getString("baseUrl", "http://10.0.2.2:8080"); }
    String apiKey() { return settings.getString("apiKey", ""); }
    String controlKey() { return settings.getString("controlKey", ""); }
    String selectedStation() { return settings.getString("stationId", ""); }
    void selectStation(String id) { settings.edit().putString("stationId", id).apply(); }

    void save(String base, String key, String control) {
        Uri uri = Uri.parse(base.trim());
        if (!("https".equals(uri.getScheme()) || "http".equals(uri.getScheme()))
                || uri.getHost() == null || uri.getHost().isEmpty()
                || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null) {
            throw new IllegalArgumentException("请输入有效的 HTTP/HTTPS 后端地址");
        }
        if (key.trim().length() < 32 || key.trim().length() > 512) {
            throw new IllegalArgumentException("API Key 长度应为 32–512 字符");
        }
        if (!control.trim().isEmpty() && (control.trim().length() < 32 || control.trim().length() > 512)) {
            throw new IllegalArgumentException("车控 Key 长度应为 32–512 字符");
        }
        settings.edit().putString("baseUrl", base.trim().replaceAll("/+$", ""))
                .putString("apiKey", key.trim()).putString("controlKey", control.trim()).apply();
    }

    JSONObject get(String path) throws Exception { return request("GET", path, null, false); }
    JSONObject post(String path, JSONObject body, boolean control) throws Exception {
        return request("POST", path, body, control);
    }

    private JSONObject request(String method, String path, JSONObject body, boolean control) throws Exception {
        if (apiKey().length() < 32) throw new IllegalStateException("请先配置后端地址和 API Key");
        if (control && controlKey().length() < 32) throw new IllegalStateException("请先配置车控 Key");
        URL url = new URL(baseUrl() + "/" + path);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(control ? 90000 : 25000);
        connection.setUseCaches(false);
        connection.setRequestProperty("Authorization", "Bearer " + apiKey());
        connection.setRequestProperty("Accept", "application/json");
        if (control) connection.setRequestProperty("X-Vehicle-Control-Key", controlKey());
        if (body != null) {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
            connection.getOutputStream().write(bytes);
        }
        try {
            int code = connection.getResponseCode();
            InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            if (stream != null) {
                byte[] buffer = new byte[8192];
                int read;
                while ((read = stream.read(buffer)) != -1) output.write(buffer, 0, read);
                stream.close();
            }
            JSONObject result = new JSONObject(output.toString(StandardCharsets.UTF_8.name()));
            if (code < 200 || code >= 300) {
                throw new IllegalStateException("HTTP " + code + " · " + result.optString("message", result.optString("error", "请求失败")));
            }
            return result;
        } finally { connection.disconnect(); }
    }
}
