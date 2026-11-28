package dev.you.aura;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.player.Player;

/** Chromatic : Genesis — วงแหวนบนพื้น + เกลียว + ลำแสงพุ่งขึ้น */
public class AuraEffect {
    public static boolean enabled = true;
    private static int t = 0;

    public static void tick(Minecraft mc) {
        Player p = mc.player;
        if (!enabled || p == null || mc.level == null || mc.isPaused()) return;
        t++;

        var track = SpotifyClient.current.get();
        boolean playing = track != null && track.playing();
        double speed = playing ? 0.12 : 0.04;
        double x = p.getX(), y = p.getY(), z = p.getZ();

        // วงแหวนขยายเป็นคลื่น
        double radius = 1.0 + (t % 40) * 0.08;
        for (int i = 0; i < 24; i++) {
            double a = i * (Math.PI * 2 / 24) + t * speed;
            mc.level.addParticle(ParticleTypes.END_ROD,
                x + Math.cos(a) * radius, y + 0.05, z + Math.sin(a) * radius, 0, 0.01, 0);
        }
        // เกลียวรอบตัว
        for (int k = 0; k < 3; k++) {
            double a = t * speed * 2 + k * (Math.PI * 2 / 3);
            double h = (t * 0.05 + k) % 2.5;
            mc.level.addParticle(ParticleTypes.ELECTRIC_SPARK,
                x + Math.cos(a) * 0.9, y + h, z + Math.sin(a) * 0.9, 0, 0.02, 0);
        }
        // ลำแสงพุ่งขึ้น
        if (t % 2 == 0) mc.level.addParticle(ParticleTypes.END_ROD, x, y + 2.2, z, 0, 0.15, 0);
        // จังหวะเพลงเล่นอยู่: ประกายเพิ่ม
        if (playing && t % 5 == 0)
            mc.level.addParticle(ParticleTypes.GLOW, x, y + 1.0, z, 0, 0.1, 0);
    }
}
