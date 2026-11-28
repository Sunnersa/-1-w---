package dev.you.aura;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class AuraMod implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("chromaticaura");

    @Override
    public void onInitializeClient() {
        SpotifyClient.loadSaved();

        ClientTickEvents.END_CLIENT_TICK.register(AuraEffect::tick);

        HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT,
            Identifier.fromNamespaceAndPath("chromaticaura", "hud"), AuraHud::render);

        var pool = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread th = new Thread(r, "chromaticaura-spotify");
            th.setDaemon(true);
            return th;
        });
        pool.scheduleAtFixedRate(SpotifyClient::poll, 2, 4, TimeUnit.SECONDS);

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, ctx) ->
            dispatcher.register(ClientCommands.literal("spotify")
                .then(ClientCommands.literal("login").executes(c -> {
                    try {
                        String url = SpotifyClient.startLogin();
                        c.getSource().sendFeedback(Component.literal("[คลิกที่นี่เพื่อล็อกอิน Spotify]")
                            .withStyle(Style.EMPTY.withClickEvent(new ClickEvent.OpenUrl(URI.create(url)))
                                .withUnderlined(true)));
                    } catch (Exception e) {
                        c.getSource().sendFeedback(Component.literal("Login error: " + e.getMessage()));
                    }
                    return 1;
                }))
                .then(ClientCommands.literal("logout").executes(c -> {
                    SpotifyClient.logout();
                    c.getSource().sendFeedback(Component.literal("Spotify disconnected"));
                    return 1;
                }))
                .then(ClientCommands.literal("aura").executes(c -> {
                    AuraEffect.enabled = !AuraEffect.enabled;
                    c.getSource().sendFeedback(Component.literal("Aura: " + (AuraEffect.enabled ? "ON" : "OFF")));
                    return 1;
                }))));
    }
}
