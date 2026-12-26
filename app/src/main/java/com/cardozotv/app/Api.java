package com.cardozotv.app;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.Charset;
import java.util.UUID;

/** Conexión con Supabase (sesión y datos). Todos los métodos son bloqueantes. */
final class Api {
    static final class ApiException extends IOException {
        final int code;
        ApiException(int code, String message) { super(message); this.code = code; }
    }

    private static final Charset UTF8 = Charset.forName("UTF-8");
    private static SharedPreferences prefs;

    static void init(Context c) { prefs = c.getSharedPreferences("cardozotv", Context.MODE_PRIVATE); }

    static SharedPreferences prefs() { return prefs; }

    static synchronized String deviceId() {
        String id = prefs.getString("device", null);
        if (id == null) {
            id = UUID.randomUUID().toString();
            prefs.edit().putString("device", id).apply();
        }
        return id;
    }

    static boolean hasSession() { return prefs.getString("refresh", null) != null; }

    static synchronized void logout() {
        prefs.edit().remove("refresh").remove("access").remove("expires").apply();
    }

    static void login(String email, String password) throws IOException, JSONException {
        JSONObject body = new JSONObject().put("email", email).put("password", password);
        store(new JSONObject(send("POST", "/auth/v1/token?grant_type=password", body.toString(), null, null)));
    }

    private static synchronized void store(JSONObject o) throws JSONException {
        prefs.edit()
                .putString("access", o.getString("access_token"))
                .putString("refresh", o.getString("refresh_token"))
                .putLong("expires", System.currentTimeMillis() + o.optLong("expires_in", 3600) * 1000L)
                .apply();
    }

    /** Devuelve un token vigente y lo renueva si hace falta. */
    private static synchronized String token(boolean force) throws IOException, JSONException {
        String refresh = prefs.getString("refresh", null);
        if (refresh == null) throw new ApiException(401, "Sin sesión");
        if (!force && System.currentTimeMillis() < prefs.getLong("expires", 0) - 60000) {
            return prefs.getString("access", "");
        }
        try {
            JSONObject body = new JSONObject().put("refresh_token", refresh);
            store(new JSONObject(send("POST", "/auth/v1/token?grant_type=refresh_token", body.toString(), null, null)));
        } catch (ApiException e) {
            if (e.code == 400 || e.code == 401 || e.code == 403) {
                logout();
                throw new ApiException(401, "La sesión venció");
            }
            throw e;
        }
        return prefs.getString("access", "");
    }

    private static String authed(String method, String path, String body, String prefer)
            throws IOException, JSONException {
        try {
            return send(method, path, body, token(false), prefer);
        } catch (ApiException e) {
            if (e.code != 401 || !hasSession()) throw e;
            return send(method, path, body, token(true), prefer);
        }
    }

    private static String send(String method, String path, String body, String bearer, String prefer)
            throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(Config.URL + path).openConnection();
        try {
            c.setConnectTimeout(12000);
            c.setReadTimeout(20000);
            c.setRequestMethod(method);
            c.setRequestProperty("apikey", Config.KEY);
            if (bearer != null) c.setRequestProperty("Authorization", "Bearer " + bearer);
            if (prefer != null) c.setRequestProperty("Prefer", prefer);
            if (body != null) {
                byte[] data = body.getBytes(UTF8);
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                OutputStream out = c.getOutputStream();
                out.write(data);
                out.close();
            }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            String text = in == null ? "" : read(in);
            if (code >= 400) throw new ApiException(code, text);
            return text;
        } finally {
            c.disconnect();
        }
    }

    private static String read(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return new String(out.toByteArray(), UTF8);
    }

    /** Lee filas de una tabla, de a 1000 para no perder ninguna. */
    static JSONArray select(String table, String query) throws IOException, JSONException {
        JSONArray all = new JSONArray();
        for (int offset = 0; ; offset += 1000) {
            JSONArray page = new JSONArray(authed("GET",
                    "/rest/v1/" + table + "?" + query + "&limit=1000&offset=" + offset, null, null));
            for (int i = 0; i < page.length(); i++) all.put(page.get(i));
            if (page.length() < 1000) return all;
        }
    }

    static String rpc(String name, JSONObject args) throws IOException, JSONException {
        String r = authed("POST", "/rest/v1/rpc/" + name, args.toString(), null).trim();
        if (r.length() >= 2 && r.startsWith("\"")) r = r.substring(1, r.length() - 1);
        return r;
    }

    static void upsert(String table, String conflict, JSONObject row) throws IOException, JSONException {
        authed("POST", "/rest/v1/" + table + "?on_conflict=" + conflict, row.toString(),
                "resolution=merge-duplicates,return=minimal");
    }

    static void delete(String table, String filter) throws IOException, JSONException {
        authed("DELETE", "/rest/v1/" + table + "?" + filter, null, "return=minimal");
    }

    static void patch(String table, String filter, JSONObject row) throws IOException, JSONException {
        authed("PATCH", "/rest/v1/" + table + "?" + filter, row.toString(), "return=minimal");
    }

    private Api() { }
}
