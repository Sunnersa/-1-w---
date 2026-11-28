package dev.you.aura;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * HUD: ป้ายชื่อ aura + เพลงที่เปิดอยู่
 * หมายเหตุ: ส่วนวาดข้อความ (GuiGraphics) เป็นจุดที่ API เปลี่ยนบ่อยใน snapshot 26.x
 * ถ้า compile ไม่ผ่าน ให้แก้เฉพาะเมธอด render นี้
 */
public class AuraHud {
    public static void render(GuiGraphics g, DeltaTracker delta) {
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

    private static void center(GuiGraphics g, Minecraft mc, String s, int cx, int y, int color) {
        g.drawString(mc.font, s, cx - mc.font.width(s) / 2, y, color, true);
    }
}
