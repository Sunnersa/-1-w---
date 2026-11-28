package dev.you.aura;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * HUD: ป้ายชื่อ aura + เพลงที่เปิดอยู่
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
        }
    }

    private static void center(GuiGraphicsExtractor g, Minecraft mc, String s, int cx, int y, int color) {
        g.text(mc.font, s, cx - mc.font.width(s) / 2, y, color, true);
    }
}
