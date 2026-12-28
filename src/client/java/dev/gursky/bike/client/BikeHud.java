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
    private static final Component TITLE = Component.translatable("hud.gursky_bike.title");
    private static int totalScore;
    private static int lastScore;
    private static int comboCount;
    private static float comboMultiplier = 1.0F;
    private static float balance = 1.0F;
    private static float bikeCondition = 100.0F;
    private static float partsCondition = 100.0F;
    private static Component scoreText = Component.translatable("hud.gursky_bike.score", 0);
    private static Component lastScoreText;
    private static Component comboText;
    private static Component balanceText = Component.translatable("hud.gursky_bike.balance", 100);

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
                              float newComboMultiplier, float newBalance,
                              float newBikeCondition, float newPartsCondition) {
        totalScore = Math.max(0, newTotalScore);
        lastScore = Math.max(0, newLastScore);
        comboCount = Math.max(0, newComboCount);
        comboMultiplier = Float.isFinite(newComboMultiplier)
                ? Math.max(1.0F, Math.min(3.0F, newComboMultiplier)) : 1.0F;
        balance = Float.isFinite(newBalance)
                ? Math.max(0.0F, Math.min(1.0F, newBalance)) : 0.0F;
        bikeCondition = Float.isFinite(newBikeCondition)
                ? Math.max(0.0F, Math.min(100.0F, newBikeCondition)) : 0.0F;
        partsCondition = Float.isFinite(newPartsCondition)
                ? Math.max(0.0F, Math.min(100.0F, newPartsCondition)) : 0.0F;
        scoreText = Component.translatable("hud.gursky_bike.score", totalScore);
        lastScoreText = lastScore > 0
                ? Component.translatable("hud.gursky_bike.landed", lastScore) : null;
        comboText = comboCount > 0
                ? Component.translatable("hud.gursky_bike.combo",
                        String.format(java.util.Locale.ROOT, "%.2f", comboMultiplier), comboCount)
                : null;
        balanceText = Component.translatable("hud.gursky_bike.balance",
                Math.round(balance * 100.0F));
    }

    public static void reset() {
        if (totalScore == 0 && lastScore == 0 && comboCount == 0 && balance == 1.0F
                && bikeCondition == 100.0F && partsCondition == 100.0F) {
            return;
        }
        totalScore = 0;
        lastScore = 0;
        comboCount = 0;
        comboMultiplier = 1.0F;
        balance = 1.0F;
        bikeCondition = 100.0F;
        partsCondition = 100.0F;
        scoreText = Component.translatable("hud.gursky_bike.score", 0);
        lastScoreText = null;
        comboText = null;
        balanceText = Component.translatable("hud.gursky_bike.balance", 100);
    }

    private static void render(GuiGraphicsExtractor graphics) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || !(client.player.getVehicle() instanceof BikeEntity)) {
            return;
        }

        BikeEntity bike = (BikeEntity) client.player.getVehicle();
        double horizontalSpeed = Math.sqrt(
                bike.getDeltaMovement().x * bike.getDeltaMovement().x
                        + bike.getDeltaMovement().z * bike.getDeltaMovement().z);
        float speedKmh = (float) (horizontalSpeed * 72.0D);
        double yawRadians = Math.toRadians(bike.getYRot());
        double forwardX = -Math.sin(yawRadians);
        double forwardZ = Math.cos(yawRadians);
        double signedForwardSpeed = bike.getDeltaMovement().x * forwardX
                + bike.getDeltaMovement().z * forwardZ;
        boolean reversing = signedForwardSpeed < -0.015D;
        float speedLimitKmh = bike.getType() == dev.gursky.bike.entity.BikeEntityTypes.DIRT_JUMP
                ? 25.0F : 20.0F;
        boolean nearSpeedLimit = speedKmh >= speedLimitKmh * 0.90F;

        int x = 8;
        int y = 8;
        graphics.text(client.font, TITLE, x, y, 0xFFFFFFFF, true);
        graphics.text(client.font,
                Component.literal(String.format(java.util.Locale.ROOT, "%s%.1f / %.0f km/h",
                        reversing ? "R " : "", speedKmh, speedLimitKmh)),
                x, y + 12, reversing ? 0xFFFFA06B
                        : (nearSpeedLimit ? 0xFFFFD66B : 0xFF8FE3FF), true);
        graphics.fill(x, y + 24, x + 102, y + 29, 0xAA202020);
        int speedWidth = Math.round(100.0F * Math.min(1.0F, speedKmh / speedLimitKmh));
        if (speedWidth > 0) {
            graphics.fill(x + 1, y + 25, x + 1 + speedWidth, y + 28,
                    nearSpeedLimit ? 0xFFFFB347 : 0xFF42C9A5);
        }

        graphics.text(client.font, scoreText, x, y + 36, 0xFFFFFFFF, true);
        if (lastScoreText != null) {
            graphics.text(client.font, lastScoreText, x, y + 48, 0xFF80FF80, true);
        }
        if (comboText != null) {
            graphics.text(client.font, comboText, x, y + 60, 0xFFFFD66B, true);
        }
        int percent = Math.round(balance * 100.0F);
        graphics.text(client.font, balanceText, x, y + 72,
                percent > 25 ? 0xFF8FE3FF : 0xFFFF7777, true);
        graphics.fill(x, y + 84, x + 102, y + 89, 0xAA202020);
        int fillWidth = Math.round(100.0F * balance);
        if (fillWidth > 0) {
            graphics.fill(x + 1, y + 85, x + 1 + fillWidth, y + 88,
                    balance > 0.25F ? 0xFF42C9A5 : 0xFFE45B5B);
        }
        graphics.text(client.font, Component.translatable("hud.gursky_bike.condition",
                Math.round(bikeCondition)), x, y + 96,
                bikeCondition > 30.0F ? 0xFFFFFFFF : 0xFFFF7777, true);
        graphics.text(client.font, Component.translatable("hud.gursky_bike.parts",
                Math.round(partsCondition)), x, y + 108,
                partsCondition > 30.0F ? 0xFFFFFFFF : 0xFFFF7777, true);
    }
}
