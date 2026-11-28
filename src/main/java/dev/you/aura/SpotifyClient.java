package dev.you.aura;

import com.google.gson.*;
import com.sun.net.httpserver.HttpServer;
import net.fabricmc.loader.api.FabricLoader;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

/** Spotify OAuth (PKCE) + now-playing poller. ไม่ใช้ client secret. */
public class SpotifyClient {
    public record Track(String title, String artist, boolean playing, long progressMs, long durationMs) {}

    // ใส่ Client ID จาก https://developer.spotify.com/dashboard
    // Redirect URI ที่ต้องตั้งในแอป: http://127.0.0.1:8888/callback
    private static final String CLIENT_ID = "PUT_YOUR_CLIENT_ID_HERE";
    private static final String REDIRECT = "http://127.0.0.1:8888/callback";
    private static final String SCOPE = "user-read-currently-playing user-read-playback-state";

    public static final AtomicReference<Track> current = new AtomicReference<>();
    private static final HttpClient HTTP = HttpClient.newHttpClient();
    private static final Path TOKEN_FILE = FabricLoader.getInstance().getConfigDir().resolve("chromaticaura-spotify.json");

    private static volatile String accessToken;
    private static volatile String refreshToken;
    private static volatile long expiresAt;
    private static String verifier;

    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    public static void loadSaved() {
        try {
            if (Files.exists(TOKEN_FILE)) {
                JsonObject o = JsonParser.parseString(Files.readString(TOKEN_FILE)).getAsJsonObject();
                refreshToken = o.get("refresh_token").getAsString();
            }
        } catch (Exception e) { AuraMod.LOG.warn("Cannot read saved Spotify token", e); }
    }

    /** สร้าง URL ล็อกอิน + เปิด server รอ callback ที่ 127.0.0.1:8888 */
    public static String startLogin() throws Exception {
        byte[] r = new byte[48];
        new SecureRandom().nextBytes(r);
        verifier = Base64.getUrlEncoder().withoutPadding().encodeToString(r);
        byte[] h = MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII));
        String challenge = Base64.getUrlEncoder().withoutPadding().encodeToString(h);

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 8888), 0);
        server.createContext("/callback", ex -> {
            String q = ex.getRequestURI().getQuery();
            String code = null;
            if (q != null) for (String kv : q.split("&")) if (kv.startsWith("code=")) code = kv.substring(5);
            byte[] page = (code != null
                ? "<h2>Connected! กลับไปที่ Minecraft ได้เลย</h2>"
                : "<h2>Login failed</h2>").getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
            ex.sendResponseHeaders(200, page.length);
            ex.getResponseBody().write(page);
            ex.close();
            if (code != null) {
                final String c = code;
                new Thread(() -> { try { exchange(c); } catch (Exception e) { AuraMod.LOG.error("Spotify exchange failed", e); } }).start();
            }
            server.stop(1);
        });
        server.start();

        return "https://accounts.spotify.com/authorize?response_type=code"
            + "&client_id=" + enc(CLIENT_ID)
            + "&scope=" + enc(SCOPE)
            + "&redirect_uri=" + enc(REDIRECT)
            + "&code_challenge_method=S256&code_challenge=" + challenge;
    }

    private static void exchange(String code) throws Exception {
        tokenRequest("grant_type=authorization_code&code=" + enc(code)
            + "&redirect_uri=" + enc(REDIRECT)
            + "&client_id=" + enc(CLIENT_ID)
            + "&code_verifier=" + enc(verifier));
    }

    private static void refresh() throws Exception {
        tokenRequest("grant_type=refresh_token&refresh_token=" + enc(refreshToken)
            + "&client_id=" + enc(CLIENT_ID));
    }

    private static void tokenRequest(String body) throws Exception {
        var req = HttpRequest.newBuilder(URI.create("https://accounts.spotify.com/api/token"))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        var res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) throw new IllegalStateException("Spotify token error: " + res.body());
        JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
        accessToken = o.get("access_token").getAsString();
        expiresAt = System.currentTimeMillis() + (o.get("expires_in").getAsLong() - 60) * 1000;
        if (o.has("refresh_token")) {
            refreshToken = o.get("refresh_token").getAsString();
            JsonObject save = new JsonObject();
            save.addProperty("refresh_token", refreshToken);
            Files.writeString(TOKEN_FILE, save.toString());
        }
    }

    public static void logout() {
        accessToken = null; refreshToken = null; current.set(null);
        try { Files.deleteIfExists(TOKEN_FILE); } catch (Exception ignored) {}
    }

    /** เรียกจาก thread แยกทุก ~4 วิ */
    public static void poll() {
        try {
            if (refreshToken == null) return;
            if (accessToken == null || System.currentTimeMillis() > expiresAt) refresh();

            var req = HttpRequest.newBuilder(URI.create("https://api.spotify.com/v1/me/player/currently-playing"))
                .header("Authorization", "Bearer " + accessToken).GET().build();
            var res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200 || res.body().isBlank()) { current.set(null); return; }

            JsonObject o = JsonParser.parseString(res.body()).getAsJsonObject();
            if (!o.has("item") || o.get("item").isJsonNull()) { current.set(null); return; }
            JsonObject item = o.getAsJsonObject("item");
            String artist = item.has("artists")
                ? item.getAsJsonArray("artists").get(0).getAsJsonObject().get("name").getAsString() : "";
            current.set(new Track(item.get("name").getAsString(), artist,
                o.get("is_playing").getAsBoolean(),
                o.get("progress_ms").getAsLong(), item.get("duration_ms").getAsLong()));
        } catch (Exception e) {
            AuraMod.LOG.warn("Spotify poll failed: {}", e.toString());
        }
    }
}
