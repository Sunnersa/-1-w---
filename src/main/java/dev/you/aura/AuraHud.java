package dev.you.aura;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * HUD: ป้ายชื่อ aura + เพลงที่เปิดอยู่ + เนื้อเพลง
 */
public class AuraHud {
    public static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        if (!AuraEffect.enabled) return;
        Minecraft mc = Minecraft.getInstance();
        int cx = mc.getWindow().getGuiScaledWidth() / 2;
        int y = 18;

        center(g, mc, "1 in 99,999,999", cx, y, 0xFFCFC4FF);
        center(g, mc, "CHROMATIC : GENESIS", cx, y + 11, 0xFFFFFFFF);

        var t = SpotifyClient.current.get();
        if (t != null) {
            String icon = t.playing() ? "\u266B " : "|| ";
            center(g, mc, icon + t.title() + " - " + t.artist(), cx, y + 26, 0xFF9DF5C0);
            drawLyrics(g, mc, t, cx, y + 44);
        }
    }

    private static void drawLyrics(GuiGraphicsExtractor g, Minecraft mc, SpotifyClient.Track t, int cx, int y) {
        LyricsClient.update(t);
        var ly = LyricsClient.current();
        if (ly.isEmpty()) return;

        int i = ly.indexAt(LyricsClient.positionMs(t));
        int n = ly.lines().length;
        int maxW = mc.getWindow().getGuiScaledWidth() * 8 / 10;

        if (i - 1 >= 0) center(g, mc, fit(mc, ly.lines()[i - 1], maxW), cx, y, 0xFF8A8A9A);
        if (i >= 0)     center(g, mc, fit(mc, ly.lines()[i], maxW), cx, y + 11, 0xFFFFE680);
        if (i + 1 < n)  center(g, mc, fit(mc, ly.lines()[i + 1], maxW), cx, y + 22, 0xFF8A8A9A);
    }

    /** ตัดบรรทัดที่ยาวเกินจอ */
    private static String fit(Minecraft mc, String s, int maxW) {
        if (mc.font.width(s) <= maxW) return s;
        while (s.length() > 1 && mc.font.width(s + "...") > maxW) s = s.substring(0, s.length() - 1);
        return s + "...";
    }

    private static void center(GuiGraphicsExtractor g, Minecraft mc, String s, int cx, int y, int color) {
        if (s.isEmpty()) return;
        g.text(mc.font, s, cx - mc.font.width(s) / 2, y, color, true);
    }
}
