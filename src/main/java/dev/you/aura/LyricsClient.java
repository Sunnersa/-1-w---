package dev.you.aura;

import com.google.gson.*;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.regex.*;

/** ดึงเนื้อเพลง synced (LRC) จาก LRCLIB แล้วหาบรรทัดที่ตรงกับตำแหน่งเพลงตอนนี้ */
public class LyricsClient {
    public record Lyrics(long[] times, String[] lines) {
        public boolean isEmpty() { return times.length == 0; }

        /** index ของบรรทัดล่าสุดที่เวลา <= ms (หรือ -1 ถ้ายังไม่ถึงบรรทัดแรก) */
        public int indexAt(long ms) {
            int lo = 0, hi = times.length - 1, ans = -1;
            while (lo <= hi) {
                int mid = (lo + hi) >>> 1;
                if (times[mid] <= ms) { ans = mid; lo = mid + 1; } else hi = mid - 1;
            }
            return ans;
        }
    }

    private static final Lyrics NONE = new Lyrics(new long[0], new String[0]);
    private static final HttpClient HTTP = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5)).build();
    private static final Pattern TS = Pattern.compile("\\[(\\d+):(\\d+)(?:[.:](\\d+))?]");

    /** ปรับถ้าเนื้อเพลงช้า/เร็วกว่าเสียง (หน่วย ms, ค่าบวก = เนื้อเพลงมาเร็วขึ้น) */
    private static final long LATENCY_MS = 400;

    private static volatile String requestedKey = "";
    private static volatile Lyrics lyrics = NONE;

    // ใช้จาก render thread เท่านั้น
    private static SpotifyClient.Track lastRef;
    private static long lastRefNanos;

    public static Lyrics current() { return lyrics; }

    /** เรียกทุกเฟรมจาก HUD: ถ้าเพลงเปลี่ยนจะเริ่มโหลดเนื้อเพลงใหม่ใน thread แยก */
    public static void update(SpotifyClient.Track t) {
        String key = t.title() + "|" + t.artist();
        if (key.equals(requestedKey)) return;
        requestedKey = key;
        lyrics = NONE;
        Thread th = new Thread(() -> {
            Lyrics result = NONE;
            try { result = fetch(t); }
            catch (Exception e) { AuraMod.LOG.warn("Lyrics fetch failed: {}", e.toString()); }
            if (key.equals(requestedKey)) lyrics = result; // ทิ้งผลถ้าเปลี่ยนเพลงไปแล้ว
        }, "chromaticaura-lyrics");
        th.setDaemon(true);
        th.start();
    }

    /** ตำแหน่งเพลงปัจจุบัน (ประมาณค่าระหว่างรอบ poll ของ Spotify ที่ห่างกัน ~4 วิ) */
    public static long positionMs(SpotifyClient.Track t) {
        if (t != lastRef) { lastRef = t; lastRefNanos = System.nanoTime(); }
        long pos = t.progressMs();
        if (t.playing()) pos += (System.nanoTime() - lastRefNanos) / 1_000_000;
        return Math.min(pos + LATENCY_MS, t.durationMs());
    }

    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    private static Lyrics fetch(SpotifyClient.Track t) throws Exception {
        String base = "https://lrclib.net/api/";
        String q = "artist_name=" + enc(t.artist()) + "&track_name=" + enc(t.title());

        // 1) หาแบบตรงตัว (ใช้ความยาวเพลงช่วยจับคู่)
        JsonElement e = get(base + "get?" + q + "&duration=" + (t.durationMs() / 1000));
        if (e != null && e.isJsonObject()) {
            Lyrics l = parse(e.getAsJsonObject());
            if (!l.isEmpty()) return l;
        }
        // 2) ไม่เจอ → ค้นหาแบบกว้าง เอาอันแรกที่มี synced lyrics
        e = get(base + "search?" + q);
        if (e != null && e.isJsonArray()) {
            for (JsonElement el : e.getAsJsonArray()) {
                if (!el.isJsonObject()) continue;
                Lyrics l = parse(el.getAsJsonObject());
                if (!l.isEmpty()) return l;
            }
        }
        return NONE;
    }

    private static JsonElement get(String url) throws Exception {
        var req = HttpRequest.newBuilder(URI.create(url))
            .header("User-Agent", "ChromaticAura/1.0 (Fabric mod)")
            .timeout(Duration.ofSeconds(8)).GET().build();
        var res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() != 200) return null;
        return JsonParser.parseString(res.body());
    }

    private static Lyrics parse(JsonObject o) {
        if (!o.has("syncedLyrics") || o.get("syncedLyrics").isJsonNull()) return NONE;
        String lrc = o.get("syncedLyrics").getAsString();

        List<long[]> stamps = new ArrayList<>(); // {time, index ของข้อความ}
        List<String> texts = new ArrayList<>();
        for (String raw : lrc.split("\\R")) {
            Matcher m = TS.matcher(raw);
            List<Long> times = new ArrayList<>();
            int end = 0;
            while (m.find()) {
                long min = Long.parseLong(m.group(1));
                long sec = Long.parseLong(m.group(2));
                long ms = 0;
                if (m.group(3) != null) {
                    String f = m.group(3);
                    ms = Long.parseLong(f) * (f.length() == 1 ? 100 : f.length() == 2 ? 10 : 1);
                }
                times.add(min * 60_000 + sec * 1000 + ms);
                end = m.end();
            }
            if (times.isEmpty()) continue;
            String text = raw.substring(end).trim();
            for (long tm : times) { stamps.add(new long[]{tm, texts.size()}); }
            texts.add(text);
        }
        if (stamps.isEmpty()) return NONE;
        stamps.sort(Comparator.comparingLong(a -> a[0]));

        long[] ts = new long[stamps.size()];
        String[] ls = new String[stamps.size()];
        for (int i = 0; i < ts.length; i++) {
            ts[i] = stamps.get(i)[0];
            ls[i] = texts.get((int) stamps.get(i)[1]);
        }
        return new Lyrics(ts, ls);
    }
}
