package dev.gursky.bike.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.gursky.bike.GurskyBike;
import dev.gursky.bike.sound.BikeSounds;
import dev.gursky.bike.entity.BikeEntity;
import dev.gursky.bike.entity.BikeEntityTypes;
import dev.gursky.bike.item.BikeItems;
import dev.gursky.bike.physics.BikePart;
import dev.gursky.bike.physics.BikePartTier;
import dev.gursky.bike.client.model.BikeAnimationState;
import dev.gursky.bike.client.render.BikeEntityRenderer;
import dev.gursky.bike.network.BikeControlPayload;
import dev.gursky.bike.network.BikeJumpPayload;
import dev.gursky.bike.network.BikeSpinPayload;
import dev.gursky.bike.network.BikeStatusPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.CameraType;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Registry;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.sounds.SoundSource;
import net.minecraft.resources.Identifier;

/**
 * Client-side rider controls. The server remains authoritative over movement.
 */
public final class GurskyBikeClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(GurskyBike.MOD_ID, "riding")
    );

    private static KeyMapping throttle;
    private static KeyMapping reverse;
    private static KeyMapping steerLeft;
    private static KeyMapping steerRight;
    private static KeyMapping brake;
    private static KeyMapping bunnyHop;
    private static KeyMapping manual;
    private static KeyMapping wheelie;
    private static KeyMapping spin180;
    private static KeyMapping spin360;
    private static KeyMapping hudPosition;

    private static boolean wasRidingBike;
    private static boolean smokeJumpInputInjected;
    private static boolean smokeMountQueued;
    private static boolean smokeBikeReady;
    private static boolean smokeMountDone;
    private static boolean smokeWorkshopDone;
    private static int smokeControlLogCooldown;
    private static int smokeSteeringDelayTicks = -1;
    private static int smokeSteeringTicksRemaining;
    private static BikeAnimationState previousAnimationState = BikeAnimationState.REST;
    private static BikeAnimationState animationState = BikeAnimationState.REST;
    private static boolean cameraHeadingInitialized;
    private static float smoothedCameraHeading;
    private static boolean riderBodyHeadingInitialized;

    /** Returns the rider animation interpolated for the current render frame. */
    public static BikeAnimationState getInterpolatedAnimationState(float partialTick) {
        return BikeAnimationState.interpolate(previousAnimationState, animationState, partialTick);
    }

    @Override
    public void onInitializeClient() {
        throttle = register("key.gursky_bike.throttle", InputConstants.KEY_W);
        reverse = register("key.gursky_bike.reverse", InputConstants.KEY_S);
        steerLeft = register("key.gursky_bike.steer_left", InputConstants.KEY_A);
        steerRight = register("key.gursky_bike.steer_right", InputConstants.KEY_D);
        brake = register("key.gursky_bike.brake_v2", InputConstants.KEY_LCONTROL);
        bunnyHop = register("key.gursky_bike.bunny_hop_v2", InputConstants.KEY_G);
        manual = register("key.gursky_bike.manual", InputConstants.KEY_C);
        wheelie = register("key.gursky_bike.wheelie", InputConstants.KEY_V);
        spin180 = register("key.gursky_bike.spin_180", InputConstants.KEY_R);
        spin360 = register("key.gursky_bike.spin_360", InputConstants.KEY_T);
        hudPosition = register("key.gursky_bike.hud_position", InputConstants.KEY_F7);

        registerBikeRenderers();
        BikeHud.register();
        ClientPlayNetworking.registerGlobalReceiver(BikeStatusPayload.TYPE, (payload, context) ->
                context.client().execute(() -> BikeHud.update(
                        payload.totalScore(),
                        payload.lastScore(),
                        payload.comboCount(),
                        payload.comboMultiplier(),
                        payload.balance(),
                        payload.bikeCondition(),
                        payload.partsCondition()
                ))
        );

        ClientTickEvents.START_CLIENT_TICK.register(GurskyBikeClient::lockRiderCamera);
        ClientTickEvents.END_CLIENT_TICK.register(GurskyBikeClient::tickSmokeMount);
        ClientTickEvents.END_CLIENT_TICK.register(GurskyBikeClient::tickControls);
        GurskyBike.LOGGER.info("GURSKY_BIKE rider key mappings registered.");
    }

    private static void registerBikeRenderers() {
        // Registry values must be unique. Do not reuse one provider instance for
        // both entity types, even though both types share the same renderer class.
        EntityRendererProvider<BikeEntity> bmxRenderer = context -> new BikeEntityRenderer(context);
        EntityRendererProvider<BikeEntity> dirtJumpRenderer = context -> new BikeEntityRenderer(context);

        // Minecraft 26.4 resolves entity renderers by the entity type's identifier.
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, GurskyBike.id("bmx"), bmxRenderer);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER, GurskyBike.id("dirt_jump"), dirtJumpRenderer);
    }

    /**
     * Handles the physical jump key at the keyboard event boundary. This avoids
     * relying on vanilla's jump click counter, which can be consumed by vehicle input.
     */
    public static void handleJumpKey(int key, int action) {
        if (action != InputConstants.PRESS || bunnyHop == null) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        // Space is vanilla jump; G is the dedicated conflict-free bike hop key.
        if (key != InputConstants.KEY_SPACE && key != InputConstants.KEY_G) {
            return;
        }
        if (client.player == null || !(client.player.getVehicle() instanceof BikeEntity)) {
            return;
        }
        ClientPlayNetworking.send(new BikeJumpPayload());
        if (Boolean.getBoolean("gursky_bike.smokeTest")) {
            GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_JUMP_INPUT_SENT key={}", key);
        }
    }

    private static KeyMapping register(String translationKey, int defaultKey) {
        return KeyMappingHelper.registerKeyMapping(new KeyMapping(
                translationKey,
                InputConstants.Type.KEYBOARD,
                defaultKey,
                CATEGORY
        ));
    }

    /**
     * Short, spatialized drivetrain and rolling cues. Sounds are deliberately
     * rate-limited and depend on motion so they do not become a constant loop.
     */
    private static void tickBikeAudio(Minecraft client, BikeEntity bike) {
        double speed = Math.sqrt(bike.getDeltaMovement().x * bike.getDeltaMovement().x
                + bike.getDeltaMovement().z * bike.getDeltaMovement().z);
        boolean pedaling = throttle.isDown() && speed > 0.025D;
        boolean coasting = !throttle.isDown() && !reverse.isDown() && !brake.isDown()
                && speed > 0.045D;
        long tick = client.level.getGameTime();

        if (pedaling && tick % 12L == 0L) {
            float volume = (float) Math.min(0.42D, 0.16D + speed * 0.55D);
            float pitch = 0.88F + (float) Math.min(0.35D, speed * 0.55D);
            client.level.playLocalSound(bike.getX(), bike.getY(), bike.getZ(),
                    BikeSounds.CHAIN, SoundSource.PLAYERS, volume, pitch, false);
        } else if (coasting && tick % 18L == 0L) {
            float volume = (float) Math.min(0.30D, 0.12D + speed * 0.35D);
            client.level.playLocalSound(bike.getX(), bike.getY(), bike.getZ(),
                    BikeSounds.FREEHUB, SoundSource.PLAYERS, volume, 0.92F, false);
        }

        // Tire noise is a contact sound: never play rolling gravel/road noise
        // while the bike is airborne or after it has come to a stop.
        if (bike.onGround() && speed > 0.035D && tick % 16L == 0L) {
            float volume = (float) Math.min(0.22D, 0.06D + speed * 0.30D);
            float pitch = 0.82F + (float) Math.min(0.38D, speed * 0.65D);
            client.level.playLocalSound(bike.getX(), bike.getY(), bike.getZ(),
                    BikeSounds.TIRE_ROLL, SoundSource.PLAYERS, volume, pitch, false);
        }
    }

    private static void resetAnimationState() {
        previousAnimationState = BikeAnimationState.REST;
        animationState = BikeAnimationState.REST;
        cameraHeadingInitialized = false;
        riderBodyHeadingInitialized = false;
    }

    /**
     * Clamp the view before input processing as well as after the control tick.
     * The end-of-tick assignment below remains as a final correction if the
     * vehicle yaw changed during server/client entity interpolation.
     */
    private static void lockRiderCamera(Minecraft client) {
        if (client.player == null || !(client.player.getVehicle() instanceof BikeEntity bike)) {
            return;
        }
        if (client.options.getCameraType() == CameraType.FIRST_PERSON) {
            applyRiderCameraHeading(client, bike);
        }
    }

    /**
     * Keep the view aligned with the front wheel as well as the chassis.
     * The visual steering angle is already smoothed by BikeAnimationState;
     * subtracting it follows the actual left/right handlebar direction in
     * Minecraft's yaw convention without allowing raw mouse-look to drift.
     */
    /**
     * Keep the rider's torso yaw aligned with the bicycle while leaving the
     * player's view/head yaw free for third-person camera orbit. Without this,
     * the chassis can turn underneath a stationary body, so IK targets appear
     * reachable in model space while the rendered arms/legs point away from
     * the actual grips and pedals.
     */
    private static void alignRiderBodyToBike(Minecraft client, BikeEntity bike) {
        float targetHeading = bike.getYRot();
        if (!riderBodyHeadingInitialized) {
            client.player.yBodyRotO = targetHeading;
            client.player.yBodyRot = targetHeading;
            riderBodyHeadingInitialized = true;
            return;
        }
        float currentHeading = client.player.yBodyRot;
        float nextHeading = BikeAnimationState.smoothHeading(currentHeading, targetHeading, 0.42F);
        client.player.yBodyRotO = currentHeading;
        client.player.yBodyRot = nextHeading;
    }

    private static void applyRiderCameraHeading(Minecraft client, BikeEntity bike) {
        if (client.options.getCameraType() != CameraType.FIRST_PERSON) {
            return;
        }
        float actualForkAngle = BikeAnimationState.fromRemoteBike(bike, 0.5F).steeringAngle();
        float targetHeading = BikeAnimationState.cameraYaw(bike.getYRot(), actualForkAngle);
        if (!cameraHeadingInitialized) {
            smoothedCameraHeading = targetHeading;
            cameraHeadingInitialized = true;
        } else {
            // Smooth the first-person view across discrete server rotation
            // updates. Setting raw entity yaw here bypassed renderer
            // interpolation and was a direct source of camera snapping.
            smoothedCameraHeading = BikeAnimationState.smoothHeading(
                    smoothedCameraHeading, targetHeading, 0.42F);
        }
        client.player.setYRot(smoothedCameraHeading);
        client.player.setXRot(0.0F);
    }

    /**
     * Test-only integrated-server harness. The datapack can create the bike,
     * but vanilla /ride does not exercise the same forced mount handshake used
     * by BikeEntity.interact. This path calls that exact startRiding overload
     * only when the smoke-test JVM property is explicitly enabled.
     */
    private static void tickSmokeMount(Minecraft client) {
        if (!Boolean.getBoolean("gursky_bike.smokeTest") || smokeMountDone || smokeMountQueued) {
            return;
        }
        // Force a real third-person render in CI; F5 key events are unreliable
        // in headless X11 and first-person never invokes PlayerModel.setupAnim.
        client.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        var server = client.getSingleplayerServer();
        if (server == null) {
            return;
        }
        smokeMountQueued = true;
        server.execute(() -> {
            try {
                for (var serverPlayer : server.getPlayerList().getPlayers()) {
                    if (serverPlayer.getVehicle() instanceof BikeEntity mountedBike) {
                        smokeMountDone = true;
                        smokeSteeringDelayTicks = 100;
                        runSmokeWorkshopChecks(serverPlayer, mountedBike);
                        return;
                    }
                    if (serverPlayer.getVehicle() != null) {
                        continue;
                    }
                    var level = serverPlayer.level();
                    BikeEntity bike = level.getEntitiesOfClass(
                                    BikeEntity.class, serverPlayer.getBoundingBox().inflate(5.0D))
                            .stream()
                            .filter(candidate -> candidate.getPassengers().isEmpty())
                            .findFirst()
                            .orElse(null);
                    if (bike == null) {
                        bike = BikeEntityTypes.BMX.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
                        if (bike == null) {
                            continue;
                        }
                        bike.setPos(serverPlayer.getX() + 2.0D, serverPlayer.getY(), serverPlayer.getZ());
                        bike.setYRot(serverPlayer.getYRot());
                        if (!level.addFreshEntity(bike)) {
                            continue;
                        }
                        smokeBikeReady = true;
                        // The next server tick gives the entity tracker time to
                        // publish the spawn packet before passenger attachment.
                        continue;
                    }
                    if (!smokeBikeReady) {
                        smokeBikeReady = true;
                        continue;
                    }
                    if (serverPlayer.startRiding(bike, true, true)) {
                        smokeMountDone = true;
                        smokeSteeringDelayTicks = 100;
                        GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_SERVER_MOUNTED");
                        runSmokeWorkshopChecks(serverPlayer, bike);
                        return;
                    }
                }
            } finally {
                smokeMountQueued = false;
            }
        });
    }

    private static void runSmokeWorkshopChecks(
            net.minecraft.server.level.ServerPlayer player, BikeEntity bike) {
        if (smokeWorkshopDone) {
            return;
        }
        smokeWorkshopDone = true;
        InteractionHand hand = InteractionHand.MAIN_HAND;
        verifySmokeSpawnItemIds();

        boolean upgradesOk = true;
        for (BikePart part : BikePart.values()) {
            for (BikePartTier tier : new BikePartTier[]{BikePartTier.SPORT, BikePartTier.PRO}) {
                if (tier.id() <= bike.getPartTier(part).id()) {
                    continue;
                }
                ItemStack upgrade = smokeUpgradeStack(part, tier);
                player.setItemInHand(hand, upgrade);
                InteractionResult result = bike.interact(player, hand, bike.position());
                if (result != InteractionResult.SUCCESS
                        || bike.getPartTier(part) != tier || !upgrade.isEmpty()) {
                    upgradesOk = false;
                    GurskyBike.LOGGER.error(
                            "GURSKY_BIKE_SMOKE_UPGRADE_FAILED part={} tier={} result={} installed={} consumed={}",
                            part, tier, result, bike.getPartTier(part), upgrade.isEmpty());
                }
            }
        }
        if (upgradesOk) {
            GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_UPGRADE_INTERACTION_OK");
        }

        boolean partRepairsOk = true;
        for (BikePart part : BikePart.values()) {
            if (!bike.damagePart(part, 60.0F)) {
                partRepairsOk = false;
                GurskyBike.LOGGER.error("GURSKY_BIKE_SMOKE_PART_DAMAGE_SETUP_FAILED part={}", part);
                continue;
            }
            float before = bike.getPartCondition(part);
            ItemStack repairKit = smokeRepairKitStack(part);
            player.setItemInHand(hand, repairKit);
            InteractionResult result = bike.interact(player, hand, bike.position());
            float after = bike.getPartCondition(part);
            if (result != InteractionResult.SUCCESS
                    || Math.abs(after - Math.min(part.maximumCondition(), before + 40.0F)) > 0.01F
                    || !repairKit.isEmpty()) {
                partRepairsOk = false;
                GurskyBike.LOGGER.error(
                        "GURSKY_BIKE_SMOKE_PART_REPAIR_FAILED part={} result={} before={} after={} consumed={}",
                        part, result, before, after, repairKit.isEmpty());
            }
        }
        if (partRepairsOk) {
            GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_PART_REPAIRS_OK");
        }

        boolean replacementsOk = true;
        for (BikePart part : BikePart.values()) {
            if (!bike.damagePart(part, 10.0F)) {
                replacementsOk = false;
                GurskyBike.LOGGER.error("GURSKY_BIKE_SMOKE_REPLACEMENT_DAMAGE_SETUP_FAILED part={}", part);
                continue;
            }
            ItemStack replacement = smokeReplacementStack(part);
            player.setItemInHand(hand, replacement);
            InteractionResult result = bike.interact(player, hand, bike.position());
            if (result != InteractionResult.SUCCESS
                    || bike.getPartCondition(part) < part.maximumCondition()
                    || !replacement.isEmpty()) {
                replacementsOk = false;
                GurskyBike.LOGGER.error(
                        "GURSKY_BIKE_SMOKE_PART_REPLACEMENT_FAILED part={} result={} condition={} consumed={}",
                        part, result, bike.getPartCondition(part), replacement.isEmpty());
            }
        }
        if (replacementsOk) {
            GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_PART_REPLACEMENTS_OK");
        }

        ItemStack repairKit = new ItemStack(BikeItems.REPAIR_KIT);
        player.setItemInHand(hand, repairKit);
        if (player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            bike.hurtServer(serverLevel, serverLevel.damageSources().generic(), 25.0F);
        } else {
            GurskyBike.LOGGER.error("GURSKY_BIKE_SMOKE_REPAIR_INTERACTION_FAILED: expected server level");
            player.setItemInHand(hand, ItemStack.EMPTY);
            return;
        }
        InteractionResult repairResult = bike.interact(player, hand, bike.position());
        if (repairResult == InteractionResult.SUCCESS
                && bike.getCondition() >= 99.999F
                && repairKit.isEmpty()) {
            GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_REPAIR_INTERACTION_OK");
        } else {
            GurskyBike.LOGGER.error("GURSKY_BIKE_SMOKE_REPAIR_INTERACTION_FAILED");
        }
        player.setItemInHand(hand, ItemStack.EMPTY);

        BikeEntity dirtJump = BikeEntityTypes.DIRT_JUMP.create(
                player.level(), net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (dirtJump != null) {
            double smokeYaw = Math.toRadians(bike.getYRot());
            dirtJump.setPos(bike.getX() - Math.sin(smokeYaw) * 2.4D,
                    bike.getY(), bike.getZ() + Math.cos(smokeYaw) * 2.4D);
            dirtJump.setYRot(bike.getYRot());
            if (player.level().addFreshEntity(dirtJump)) {
                GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_DIRT_JUMP_SPAWNED");
            } else {
                GurskyBike.LOGGER.error("GURSKY_BIKE_SMOKE_DIRT_JUMP_SPAWN_FAILED");
            }
        } else {
            GurskyBike.LOGGER.error("GURSKY_BIKE_SMOKE_DIRT_JUMP_CREATE_FAILED");
        }
    }

    private static void verifySmokeSpawnItemIds() {
        var items = net.minecraft.core.registries.BuiltInRegistries.ITEM;
        boolean valid = GurskyBike.id("bmx_bike").equals(items.getKey(BikeItems.BMX_SPAWN))
                && GurskyBike.id("dirt_jump_bike").equals(items.getKey(BikeItems.DIRT_JUMP_SPAWN))
                && GurskyBike.id("bmx").equals(items.getKey(BikeItems.BMX_SPAWN_LEGACY))
                && GurskyBike.id("dirt_jump").equals(items.getKey(BikeItems.DIRT_JUMP_SPAWN_LEGACY));
        if (valid) {
            GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_GIVE_IDS_OK");
        } else {
            GurskyBike.LOGGER.error(
                    "GURSKY_BIKE_SMOKE_GIVE_IDS_FAILED bmx={} dirtJump={} legacyBmx={} legacyDirtJump={}",
                    items.getKey(BikeItems.BMX_SPAWN), items.getKey(BikeItems.DIRT_JUMP_SPAWN),
                    items.getKey(BikeItems.BMX_SPAWN_LEGACY), items.getKey(BikeItems.DIRT_JUMP_SPAWN_LEGACY));
        }
    }

    private static ItemStack smokeUpgradeStack(BikePart part, BikePartTier tier) {
        return new ItemStack(switch (part) {
            case FRAME -> tier == BikePartTier.SPORT ? BikeItems.FRAME_SPORT_UPGRADE : BikeItems.FRAME_PRO_UPGRADE;
            case FORK -> tier == BikePartTier.SPORT ? BikeItems.FORK_SPORT_UPGRADE : BikeItems.FORK_PRO_UPGRADE;
            case WHEELS -> tier == BikePartTier.SPORT ? BikeItems.WHEELS_SPORT_UPGRADE : BikeItems.WHEELS_PRO_UPGRADE;
            case BRAKES -> tier == BikePartTier.SPORT ? BikeItems.BRAKES_SPORT_UPGRADE : BikeItems.BRAKES_PRO_UPGRADE;
            case DRIVETRAIN -> tier == BikePartTier.SPORT
                    ? BikeItems.DRIVETRAIN_SPORT_UPGRADE : BikeItems.DRIVETRAIN_PRO_UPGRADE;
        });
    }

    private static ItemStack smokeRepairKitStack(BikePart part) {
        return new ItemStack(switch (part) {
            case FRAME -> BikeItems.FRAME_REPAIR_KIT;
            case FORK -> BikeItems.FORK_REPAIR_KIT;
            case WHEELS -> BikeItems.WHEELS_REPAIR_KIT;
            case BRAKES -> BikeItems.BRAKES_REPAIR_KIT;
            case DRIVETRAIN -> BikeItems.DRIVETRAIN_REPAIR_KIT;
        });
    }

    private static ItemStack smokeReplacementStack(BikePart part) {
        return new ItemStack(switch (part) {
            case FRAME -> BikeItems.FRAME_REPLACEMENT;
            case FORK -> BikeItems.FORK_REPLACEMENT;
            case WHEELS -> BikeItems.WHEELS_REPLACEMENT;
            case BRAKES -> BikeItems.BRAKES_REPLACEMENT;
            case DRIVETRAIN -> BikeItems.DRIVETRAIN_REPLACEMENT;
        });
    }

    private static void tickControls(Minecraft client) {
        if (client.player == null || client.level == null || client.getConnection() == null) {
            wasRidingBike = false;
            BikeHud.reset();
            resetAnimationState();
            return;
        }

        boolean ridingBike = client.player.getVehicle() instanceof BikeEntity;
        if (!ridingBike) {
            while (bunnyHop.consumeClick()) {
                // Discard buffered presses made while not riding.
            }
            while (hudPosition.consumeClick()) {
                // HUD placement is only changed while riding a bike.
            }
            if (wasRidingBike) {
                ClientPlayNetworking.send(new BikeControlPayload(0.0F, 0.0F, false, false, false));
            }
            wasRidingBike = false;
            BikeHud.reset();
            resetAnimationState();
            return;
        }

        wasRidingBike = true;
        BikeEntity bike = (BikeEntity) client.player.getVehicle();
        alignRiderBodyToBike(client, bike);

        while (hudPosition.consumeClick()) {
            BikeHud.cyclePosition();
        }
        tickBikeAudio(client, bike);
        // Signed speed along the bike's forward axis: negative values mean reversing.
        // Minecraft yaw 0 faces +Z, so forward is (-sin(yaw), cos(yaw)).
        double yawRadians = Math.toRadians(bike.getYRot());
        double forwardX = -Math.sin(yawRadians);
        double forwardZ = Math.cos(yawRadians);
        double signedSpeed = bike.getDeltaMovement().x * forwardX
                + bike.getDeltaMovement().z * forwardZ;
        float animationSteering = (steerLeft.isDown() ? 1.0F : 0.0F)
                - (steerRight.isDown() ? 1.0F : 0.0F);
        previousAnimationState = animationState;
        float wheelRadius = bike.getType() == dev.gursky.bike.entity.BikeEntityTypes.DIRT_JUMP
                ? 0.330F : 0.255F;
        animationState = BikeAnimationState.advance(animationState, signedSpeed,
                animationSteering, manual.isDown(), wheelie.isDown(),
                throttle.isDown(), bike.onGround(), wheelRadius);
        // Smoke mode invokes the same physical-key handler once the bike is grounded.
        // Normal gameplay sends only from KeyboardHandlerMixin above.
        if (Boolean.getBoolean("gursky_bike.smokeTest")
                && !smokeJumpInputInjected && bike.onGround()) {
            smokeJumpInputInjected = true;
            handleJumpKey(InputConstants.KEY_SPACE, InputConstants.PRESS);
        }
        int spinDirection = steerLeft.isDown() && !steerRight.isDown() ? -1 : 1;
        while (spin180.consumeClick()) {
            ClientPlayNetworking.send(new BikeSpinPayload(180, spinDirection));
        }
        while (spin360.consumeClick()) {
            ClientPlayNetworking.send(new BikeSpinPayload(360, spinDirection));
        }
        // Send the held control state every client tick (20 Hz). The previous
        // 2-tick throttle fed the server only 10 Hz input, so acceleration and
        // steering were applied in visible steps instead of continuously.
        float throttleAxis = (throttle.isDown() ? 1.0F : 0.0F)
                - (reverse.isDown() ? 1.0F : 0.0F);
        float steeringAxis = (steerLeft.isDown() ? 1.0F : 0.0F)
                - (steerRight.isDown() ? 1.0F : 0.0F);
        // Deterministic CI-only input: exercise the exact normal control payload
        // and authoritative server simulation without relying on X11 key focus.
        if (Boolean.getBoolean("gursky_bike.smokeTest") && smokeSteeringDelayTicks >= 0) {
            if (smokeSteeringDelayTicks > 0) {
                smokeSteeringDelayTicks--;
            } else if (smokeSteeringTicksRemaining < 40) {
                smokeSteeringTicksRemaining++;
                throttleAxis = 1.0F;
                steeringAxis = 1.0F;
                if (smokeSteeringTicksRemaining == 40) {
                    GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_LIVE_STEERING_INPUT_COMPLETE");
                    smokeSteeringDelayTicks = -1;
                }
            }
        }

        if (Boolean.getBoolean("gursky_bike.smokeTest")
                && (throttleAxis != 0.0F || steeringAxis != 0.0F)
                && smokeControlLogCooldown-- <= 0) {
            smokeControlLogCooldown = 10;
            GurskyBike.LOGGER.info(
                    "GURSKY_BIKE_SMOKE_CLIENT_CONTROL throttle={} steering={} riding={}",
                    throttleAxis, steeringAxis, ridingBike);
        }
        BikeControlPayload controlPayload = new BikeControlPayload(
                throttleAxis,
                steeringAxis,
                brake.isDown(),
                manual.isDown(),
                wheelie.isDown()
        );
        ClientPlayNetworking.send(controlPayload);
        if (Boolean.getBoolean("gursky_bike.smokeTest")
                && (throttleAxis != 0.0F || steeringAxis != 0.0F)
                && client.level.getGameTime() % 5L == 0L) {
            GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_CONTROL_SEND throttle={} steering={}",
                    controlPayload.throttle(), controlPayload.steering());
        }
        applyRiderCameraHeading(client, bike);
    }
}
