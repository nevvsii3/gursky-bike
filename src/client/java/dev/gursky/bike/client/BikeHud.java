package dev.gursky.bike.client;

import dev.gursky.bike.GurskyBike;
import dev.gursky.bike.entity.BikeEntity;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Compact rider HUD driven by server-authoritative bike status snapshots. */
public final class BikeHud {
    private static int totalScore;
    private static int lastScore;
    private static int comboCount;
    private static float comboMultiplier = 1.0F;
    private static float balance = 1.0F;

    private BikeHud() {
    }

    public static void register() {
        HudElementRegistry.attachElementAfter(
                VanillaHudElements.HOTBAR,
                Identifier.fromNamespaceAndPath(GurskyBike.MOD_ID, "bike_hud"),
                BikeHud::render
        );
    }

    public static void update(int newTotalScore, int newLastScore, int newComboCount,
                              float newComboMultiplier, float newBalance) {
        totalScore = Math.max(0, newTotalScore);
        lastScore = Math.max(0, newLastScore);
        comboCount = Math.max(0, newComboCount);
        comboMultiplier = Float.isFinite(newComboMultiplier)
                ? Math.max(1.0F, Math.min(3.0F, newComboMultiplier)) : 1.0F;
        balance = Float.isFinite(newBalance)
                ? Math.max(0.0F, Math.min(1.0F, newBalance)) : 0.0F;
    }

    public static void reset() {
        totalScore = 0;
        lastScore = 0;
        comboCount = 0;
        comboMultiplier = 1.0F;
        balance = 1.0F;
    }

    private static void render(GuiGraphicsExtractor graphics) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || !(client.player.getVehicle() instanceof BikeEntity)) {
            return;
        }

        int x = 8;
        int y = 8;
        graphics.text(client.font, Component.translatable("hud.gursky_bike.title"), x, y, 0xFFFFFFFF, true);
        graphics.text(client.font, Component.translatable("hud.gursky_bike.score", totalScore), x, y + 12, 0xFFFFFFFF, true);
        if (lastScore > 0) {
            graphics.text(client.font, Component.translatable("hud.gursky_bike.landed", lastScore), x, y + 24, 0xFF80FF80, true);
        }
        if (comboCount > 0) {
            graphics.text(client.font,
                    Component.translatable("hud.gursky_bike.combo",
                            String.format(java.util.Locale.ROOT, "%.2f", comboMultiplier), comboCount),
                    x, y + 36, 0xFFFFD66B, true);
        }
        int percent = Math.round(balance * 100.0F);
        graphics.text(client.font, Component.translatable("hud.gursky_bike.balance", percent), x, y + 48,
                percent > 25 ? 0xFF8FE3FF : 0xFFFF7777, true);
        graphics.fill(x, y + 60, x + 102, y + 65, 0xAA202020);
        int fillWidth = Math.round(100.0F * balance);
        if (fillWidth > 0) {
            graphics.fill(x + 1, y + 61, x + 1 + fillWidth, y + 64,
                    balance > 0.25F ? 0xFF42C9A5 : 0xFFE45B5B);
        }
    }
}
