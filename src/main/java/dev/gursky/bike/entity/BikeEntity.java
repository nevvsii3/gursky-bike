package dev.gursky.bike.entity;

import dev.gursky.bike.GurskyBike;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;

import dev.gursky.bike.physics.BikeControlInput;
import dev.gursky.bike.physics.BikeHandlingProfile;
import dev.gursky.bike.physics.BikePhysics;
import dev.gursky.bike.physics.BikeTrickScoring;
import dev.gursky.bike.physics.BikeBalanceModel;
import dev.gursky.bike.physics.BikeConditionModel;
import dev.gursky.bike.physics.BikePart;
import dev.gursky.bike.physics.BikeDamageStage;
import dev.gursky.bike.physics.BikeDamageVisualProfile;
import dev.gursky.bike.physics.BikePartConditionModel;
import dev.gursky.bike.physics.BikePartTier;
import dev.gursky.bike.physics.BikeBuildModel;
import java.util.EnumMap;
import java.util.Map;
import dev.gursky.bike.network.BikeNetworking;
import dev.gursky.bike.item.BikeItems;

/**
 * Server-simulated bicycle entity shared by BMX and Dirt Jump variants.
 */
public final class BikeEntity extends Entity {
    private static final EntityDataAccessor<Long> DATA_BIKE_STATE =
            SynchedEntityData.defineId(BikeEntity.class, EntityDataSerializers.LONG);
    private static final long INPUT_TIMEOUT_TICKS = 10L;
    private static final BikePart[] BIKE_PARTS = BikePart.values();

    private BikeControlInput controlInput = BikeControlInput.NEUTRAL;
    private long lastControlInputGameTime = Long.MIN_VALUE;
    private long lastBunnyHopGameTime = Long.MIN_VALUE;
    private long lastGroundedGameTime = Long.MIN_VALUE;
    private boolean bunnyHopPending;
    private int manualHoldTicks;
    private int wheelieHoldTicks;
    private boolean wasManualActive;
    private boolean wasWheelieActive;
    private static final long BUNNY_HOP_COOLDOWN_TICKS = 6L;
    private static final float MAX_TRICK_PITCH = 24.0F;
    private static final float TRICK_PITCH_STEP = 3.0F;
    private static final long SPIN_COOLDOWN_TICKS = 12L;
    private static final int SPIN_DURATION_TICKS = 12;
    private static final long COMBO_WINDOW_TICKS = 100L;
    private long lastSpinGameTime = Long.MIN_VALUE;
    private float remainingSpinDegrees;
    private int spinTicksRemaining;
    private float airborneSpinDegrees;
    private int lastTrickScore;
    private long lastTrickScoreGameTime = Long.MIN_VALUE;
    private int totalTrickScore;
    private int trickComboCount;
    private long lastComboEventGameTime = Long.MIN_VALUE;
    private float trickBalance = 1.0F;
    private static final int FALL_RECOVERY_TICKS = 40;
    private static final double HARD_LANDING_IMPACT = 1.55D;
    private static final double CRITICAL_LANDING_IMPACT = 2.65D;
    private static final double COLLISION_CRASH_SPEED = 1.80D;
    private int fallRecoveryTicks;
    private float condition = 100.0F;
    private final Map<BikePart, Float> partConditions = new EnumMap<>(BikePart.class);
    // Reused by the 20 Hz sync path to avoid per-tick array allocation.
    private final float[] syncPartConditions = new float[BIKE_PARTS.length];
    private final int[] syncPartTiers = new int[BIKE_PARTS.length];
    private final BikeBuildModel bikeBuild = new BikeBuildModel();
    private float passengerLeanAngle;
    private float smoothedSteeringInput;
    private long lastSmokeSteeringLogGameTime = Long.MIN_VALUE;
    private long lastSmokeControlPacketLogGameTime = Long.MIN_VALUE;

    public BikeEntity(EntityType<? extends BikeEntity> type, Level level) {
        super(type, level);
        for (BikePart part : BIKE_PARTS) {
            partConditions.put(part, part.maximumCondition());
        }
    }

    @Override
    protected void setRot(float yRot, float xRot) {
        super.setRot(yRot, xRot);
        // Rebuild the yaw-aware footprint whenever the steering angle changes.
        reapplyPosition();
    }

    /**
     * Use a narrow, yaw-aware collision box instead of a 1.65-block square.
     * The old square box was far wider than the actual bicycle and pushed the
     * rider away from walls before the visible frame reached them.
     */
    @Override
    protected AABB makeBoundingBox(Vec3 position) {
        boolean dirtJump = getType() == BikeEntityTypes.DIRT_JUMP;
        double wheelbase = dirtJump ? 1.34D : 1.18D;
        double wheelRadius = dirtJump ? 0.330D : 0.255D;
        double halfLength = wheelbase * 0.5D + wheelRadius + 0.06D;
        // Include the widest handlebar ends, not just the tire sidewalls.
        double halfWidth = dirtJump ? 0.425D : 0.38D;
        double yaw = Math.toRadians(getYRot());
        double halfX = Math.abs(Math.sin(yaw)) * halfLength
                + Math.abs(Math.cos(yaw)) * halfWidth;
        double halfZ = Math.abs(Math.cos(yaw)) * halfLength
                + Math.abs(Math.sin(yaw)) * halfWidth;
        return new AABB(
                position.x - halfX, position.y, position.z - halfZ,
                position.x + halfX, position.y + 1.48D, position.z + halfZ
        );
    }

    /** Place the rider above the frame, aligned with the saddle instead of inside the bike. */
    @Override
    public Vec3 getPassengerRidingPosition(Entity passenger) {
        return BikePassengerPose.calculate(position(), getYRot(), getXRot(),
                passengerLeanAngle, getType() == BikeEntityTypes.DIRT_JUMP);
    }

    /**
     * Smooth the rider's seat anchor with the same response used by the bike's
     * visual lean. Derive steering from authoritative yaw change so clients do
     * not need to trust or synchronize raw rider key presses.
     */
    private void updatePassengerLeanAngle() {
        if (getPassengers().isEmpty()) {
            passengerLeanAngle = 0.0F;
            return;
        }
        double bikeYaw = Math.toRadians(getYRot());
        double forwardX = -Math.sin(bikeYaw);
        double forwardZ = Math.cos(bikeYaw);
        Vec3 velocity = getDeltaMovement();
        double forwardSpeed = velocity.x * forwardX + velocity.z * forwardZ;
        double horizontalSpeed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        BikeHandlingProfile handling = getHandlingProfile();
        double speedFactorForTurn = Math.min(1.0D, horizontalSpeed / 0.24D);
        double turnRate = handling.steeringRate() * (0.22D + 0.78D * speedFactorForTurn)
                * (onGround() ? 1.0D : handling.airControl());
        float yawDelta = getYRot() - yRotO;
        yawDelta %= 360.0F;
        if (yawDelta > 180.0F) yawDelta -= 360.0F;
        if (yawDelta < -180.0F) yawDelta += 360.0F;

        double targetLean = 0.0D;
        if (onGround() && turnRate > 1.0E-4D && Math.abs(yawDelta) <= turnRate * 1.75D) {
            double travelSteering = Math.max(-1.0D, Math.min(1.0D, -yawDelta / turnRate));
            double leanSpeedFactor = Math.min(1.0D, Math.abs(forwardSpeed) / 0.42D);
            targetLean = -travelSteering * 0.32D * leanSpeedFactor;
        }
        passengerLeanAngle += (float) ((targetLean - passengerLeanAngle) * 0.16D);
    }

    /** Make the bike targetable by the player's crosshair so Entity.interact is called. */
    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    /**
     * A plain Entity does not accept passengers by default. Explicitly enable
     * passenger support so the bike can be mounted like a vehicle.
     */
    @Override
    protected boolean couldAcceptPassenger() {
        return true;
    }

    /** Bikes carry exactly one player and reject all other passengers. */
    @Override
    protected boolean canAddPassenger(Entity passenger) {
        // Do not delegate to Entity's generic capacity rules: this custom vehicle
        // owns its one-rider policy and must explicitly accept a player.
        return passenger instanceof Player
                && getPassengers().isEmpty()
                && !isRemoved()
                && !isBroken();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        // One packed value synchronizes durability and workshop grades to every
        // client tracking this bike, so remote damage and upgrades render too.
        builder.define(DATA_BIKE_STATE, BikeStateSync.pristine());
    }

    private void syncBikeState() {
        if (level().isClientSide()) {
            return;
        }
        for (BikePart part : BIKE_PARTS) {
            syncPartConditions[part.ordinal()] = partConditions.getOrDefault(part, part.maximumCondition());
            syncPartTiers[part.ordinal()] = bikeBuild.tier(part).id();
        }
        long packed = BikeStateSync.pack(condition, syncPartConditions, syncPartTiers);
        if (entityData.get(DATA_BIKE_STATE) != packed) {
            entityData.set(DATA_BIKE_STATE, packed);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        // Rider input and active trick state are transient; physical bike condition survives reloads.
        condition = BikeConditionModel.clampCondition(input.getFloatOr("Condition", 100.0F));
        for (BikePart part : BIKE_PARTS) {
            partConditions.put(part, BikePartConditionModel.clamp(
                    input.getFloatOr("Part" + part.name(), part.maximumCondition())));
            bikeBuild.install(part, BikePartTier.fromId(input.getIntOr("Tier" + part.name(), 0)));
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        // Persist only durable bike state, never a stale rider input or in-progress trick.
        output.putFloat("Condition", BikeConditionModel.clampCondition(condition));
        for (BikePart part : BIKE_PARTS) {
            output.putFloat("Part" + part.name(), getPartCondition(part));
            output.putInt("Tier" + part.name(), getPartTier(part).id());
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (!Float.isFinite(damage) || damage <= 0.0F || isBroken()) {
            return false;
        }
        condition = BikeConditionModel.applyDamage(condition, damage);
        return true;
    }

    /** Remaining bike condition, from 0 (broken) to 100 (pristine). */
    public float getCondition() {
        return level().isClientSide()
                ? BikeStateSync.overallCondition(entityData.get(DATA_BIKE_STATE))
                : condition;
    }

    /** A bike at zero condition cannot be mounted or controlled. */
    public boolean isBroken() {
        return condition <= 0.0F;
    }

    /**
     * Pickup items currently encode only the bicycle variant, not its workshop
     * state. Refuse pickup of worn or upgraded bikes rather than silently
     * deleting condition and installed component grades.
     */
    private boolean hasPristineStockBuild() {
        if (condition < 99.999F) return false;
        for (BikePart part : BIKE_PARTS) {
            if (getPartCondition(part) < part.maximumCondition() - 0.001F
                    || getPartTier(part) != BikePartTier.STOCK) {
                return false;
            }
        }
        return true;
    }

    /** Discrete overall damage band, derived from the current bike condition. */
    public BikeDamageStage getDamageStage() {
        return BikeDamageStage.fromCondition(condition);
    }

    /** Discrete damage band for one replaceable component. */
    public BikeDamageStage getPartDamageStage(BikePart part) {
        return BikeDamageStage.fromCondition(getPartCondition(part));
    }

    /** Renderer-facing visual damage channels for one replaceable component. */
    public BikeDamageVisualProfile getPartDamageVisualProfile(BikePart part) {
        return BikeDamageVisualProfile.fromCondition(part, getPartCondition(part));
    }

    /** Repairs the bike by one kit, capped at 100 condition. */
    public boolean repair() {
        if (level().isClientSide()) {
            return false;
        }
        boolean repaired = condition < 100.0F;
        condition = BikeConditionModel.repair(condition);
        // The general repair kit services the whole bicycle, not just its
        // global durability bar. Previously worn components could remain
        // damaged while the overall condition was already at 100%.
        for (BikePart part : BIKE_PARTS) {
            float current = getPartCondition(part);
            if (current < part.maximumCondition()) {
                float restored = BikePartConditionModel.repair(current, 40.0F);
                if (restored > current) {
                    partConditions.put(part, restored);
                    repaired = true;
                }
            }
        }
        return repaired;
    }

    private void applyCrashDamage(double verticalImpact, double horizontalSpeed) {
        float damage = BikeConditionModel.crashDamage(verticalImpact, horizontalSpeed);
        if (damage <= 0.0F) return;
        condition = BikeConditionModel.applyDamage(condition, damage);
        for (BikePart part : BIKE_PARTS) {
            float wear = (float) (BikePartConditionModel.crashWear(damage, part)
                    / bikeBuild.durabilityFactor(part));
            damagePart(part, wear);
        }
    }

    /**
     * Applies server-authoritative wear to one replaceable component.
     * Crash damage and future workshop/environment systems share this path.
     */
    public boolean damagePart(BikePart part, float amount) {
        if (level().isClientSide() || part == null || !Float.isFinite(amount) || amount <= 0.0F) {
            return false;
        }
        float current = getPartCondition(part);
        float damaged = BikePartConditionModel.applyWear(current, amount);
        if (damaged >= current) return false;
        partConditions.put(part, damaged);
        return true;
    }

    /** Mean condition across all replaceable components, normalized to 0..100. */
    public float getAveragePartCondition() {
        float total = 0.0F;
        for (BikePart part : BIKE_PARTS) total += getPartCondition(part);
        return total / BIKE_PARTS.length;
    }

    /** Returns the saved condition of one replaceable component. */
    public float getPartCondition(BikePart part) {
        if (part == null) return 0.0F;
        if (level().isClientSide()) {
            return BikeStateSync.partCondition(entityData.get(DATA_BIKE_STATE), part);
        }
        return BikePartConditionModel.clamp(partConditions.getOrDefault(part, part.maximumCondition()));
    }

    /** Returns the currently installed component grade. */
    public BikePartTier getPartTier(BikePart part) {
        if (part == null) return BikePartTier.STOCK;
        return level().isClientSide()
                ? BikeStateSync.partTier(entityData.get(DATA_BIKE_STATE), part)
                : bikeBuild.tier(part);
    }

    /** Installs a component grade on the server and persists it with the bike. */
    public boolean installPartTier(BikePart part, BikePartTier tier) {
        if (level().isClientSide() || part == null || tier == null || bikeBuild.tier(part) == tier) {
            return false;
        }
        bikeBuild.install(part, tier);
        return true;
    }

    /** Replaces one worn component with a pristine part on the server. */
    public boolean replacePart(BikePart part) {
        if (level().isClientSide() || part == null) {
            return false;
        }
        float current = getPartCondition(part);
        if (current >= part.maximumCondition()) {
            return false;
        }
        partConditions.put(part, part.maximumCondition());
        return true;
    }

    /** Repairs one component by the supplied amount without exceeding its maximum. */
    public boolean repairPart(BikePart part, float amount) {
        if (level().isClientSide() || part == null || !Float.isFinite(amount) || amount <= 0.0F) {
            return false;
        }
        float current = getPartCondition(part);
        float repaired = BikePartConditionModel.repair(current, amount);
        if (repaired <= current) return false;
        partConditions.put(part, repaired);
        return true;
    }

    /**
     * Supplies the latest validated server-side rider input.
     * Network handlers must validate rider ownership before calling this.
     */
    public void updateControlInput(BikeControlInput input) {
        this.controlInput = input == null ? BikeControlInput.NEUTRAL : input;
        long gameTime = level().getGameTime();
        this.lastControlInputGameTime = gameTime;
        if (Boolean.getBoolean("gursky_bike.smokeTest")
                && this.controlInput.steering() != 0.0F
                && (lastSmokeControlPacketLogGameTime == Long.MIN_VALUE
                || gameTime - lastSmokeControlPacketLogGameTime >= 5L)) {
            lastSmokeControlPacketLogGameTime = gameTime;
            GurskyBike.LOGGER.info(
                    "GURSKY_BIKE_SMOKE_SERVER_CONTROL_PACKET steering={} throttle={}",
                    this.controlInput.steering(), this.controlInput.throttle());
        }
    }

    /** Applies a one-shot, server-validated bunny hop request. */
    public boolean tryBunnyHop() {
        if (level().isClientSide() || isPassenger() || getPassengers().size() != 1) {
            return false;
        }
        long now = level().getGameTime();
        // A short coyote window prevents a one-tick ground-contact mismatch
        // between the rider's key press and the server's entity collision tick.
        if (!onGround() && (lastGroundedGameTime == Long.MIN_VALUE
                || now - lastGroundedGameTime > 8L)) {
            return false;
        }
        if (lastBunnyHopGameTime != Long.MIN_VALUE
                && now - lastBunnyHopGameTime < BUNNY_HOP_COOLDOWN_TICKS) {
            return false;
        }
        lastBunnyHopGameTime = now;
        bunnyHopPending = true;
        double impulse = getType() == BikeEntityTypes.DIRT_JUMP ? 0.52D : 0.46D;
        Vec3 velocity = getDeltaMovement();
        setDeltaMovement(velocity.x, Math.max(velocity.y, impulse), velocity.z);
        return true;
    }

    /**
     * Starts a server-owned airborne rotation. Only exact supported angles and
     * directions are accepted; the rider cannot submit arbitrary transforms.
     */
    public boolean tryStartSpin(int degrees, int direction) {
        if (level().isClientSide() || !isVehicle() || getPassengers().size() != 1
                || (degrees != 180 && degrees != 360)
                || (direction != -1 && direction != 1)) {
            return false;
        }

        Vec3 velocity = getDeltaMovement();
        double horizontalSpeedSquared = velocity.x * velocity.x + velocity.z * velocity.z;
        if (horizontalSpeedSquared < 0.0025D) {
            return false;
        }

        long now = level().getGameTime();
        if (lastSpinGameTime != Long.MIN_VALUE
                && now - lastSpinGameTime < SPIN_COOLDOWN_TICKS) {
            return false;
        }

        lastSpinGameTime = now;
        // Let R/T work from the ground too: add a small automatic pop so the
        // requested rotation is not immediately cancelled by grounded state.
        if (onGround()) {
            setDeltaMovement(new Vec3(velocity.x, Math.max(velocity.y, 0.18D), velocity.z));
            bunnyHopPending = true;
        }
        remainingSpinDegrees = degrees * direction;
        spinTicksRemaining = SPIN_DURATION_TICKS;
        return true;
    }

    private void tickSpinRotation() {
        if (spinTicksRemaining <= 0) {
            return;
        }
        if (onGround() || getPassengers().size() != 1) {
            spinTicksRemaining = 0;
            remainingSpinDegrees = 0.0F;
            return;
        }

        float step = remainingSpinDegrees / spinTicksRemaining;
        setYRot(getYRot() + step);
        remainingSpinDegrees -= step;
        airborneSpinDegrees += Math.abs(step);
        spinTicksRemaining--;
    }

    /** Ejects the rider after a server-detected hard landing or fast collision. */
    private void ejectRiderAfterCrash(Vec3 bikeVelocity, boolean hardLanding) {
        if (level().isClientSide() || getPassengers().size() != 1) {
            return;
        }

        Entity rider = getPassengers().get(0);
        rider.stopRiding();

        double yaw = Math.toRadians(getYRot());
        double sideX = Math.cos(yaw);
        double sideZ = Math.sin(yaw);
        double sideDirection = rider.getId() % 2 == 0 ? 1.0D : -1.0D;
        double horizontalKick = hardLanding ? 0.10D : 0.16D;
        rider.setDeltaMovement(
                bikeVelocity.x * 0.35D + sideX * horizontalKick * sideDirection,
                hardLanding ? 0.18D : 0.22D,
                bikeVelocity.z * 0.35D + sideZ * horizontalKick * sideDirection
        );

        controlInput = BikeControlInput.NEUTRAL;
        lastControlInputGameTime = Long.MIN_VALUE;
        fallRecoveryTicks = FALL_RECOVERY_TICKS;
        spinTicksRemaining = 0;
        remainingSpinDegrees = 0.0F;
        airborneSpinDegrees = 0.0F;
        bunnyHopPending = false;
        manualHoldTicks = 0;
        wheelieHoldTicks = 0;
        wasManualActive = false;
        wasWheelieActive = false;
        resetTrickCombo();
        lastTrickScore = 0;
    }

    private void awardTrickScore(int baseScore, long gameTime) {
        if (baseScore <= 0) {
            return;
        }
        if (lastComboEventGameTime != Long.MIN_VALUE
                && gameTime - lastComboEventGameTime <= COMBO_WINDOW_TICKS) {
            trickComboCount = Math.min(9, trickComboCount + 1);
        } else {
            trickComboCount = 1;
        }
        lastComboEventGameTime = gameTime;
        lastTrickScore = BikeTrickScoring.applyComboMultiplier(baseScore, trickComboCount);
        lastTrickScoreGameTime = gameTime;
        totalTrickScore += lastTrickScore;
    }

    private void resetTrickCombo() {
        trickComboCount = 0;
        lastComboEventGameTime = Long.MIN_VALUE;
    }

    /** Current manual/wheelie balance reserve, normalized to 0..1. */
    public float getTrickBalance() {
        return trickBalance;
    }

    /** Points awarded for the most recent completed trick. */
    public int getLastTrickScore() {
        return lastTrickScore;
    }

    /** Session score accumulated from all scored tricks, including combo bonuses. */
    public int getTotalTrickScore() {
        return totalTrickScore;
    }

    /** Number of consecutive scored tricks in the active combo chain. */
    public int getTrickComboCount() {
        return trickComboCount;
    }

    /** Current score multiplier for the trick combo chain. */
    public double getTrickComboMultiplier() {
        return BikeTrickScoring.comboMultiplier(trickComboCount);
    }

    public BikeHandlingProfile getHandlingProfile() {
        BikeHandlingProfile base = getType() == BikeEntityTypes.DIRT_JUMP
                ? BikeHandlingProfile.DIRT_JUMP
                : BikeHandlingProfile.BMX;
        double drivetrainTier = getPartTier(BikePart.DRIVETRAIN).performance();
        double wheelTier = getPartTier(BikePart.WHEELS).performance();
        double brakeTier = getPartTier(BikePart.BRAKES).performance();
        double forkTier = getPartTier(BikePart.FORK).performance();
        double frameTier = getPartTier(BikePart.FRAME).performance();
        // Read grades through the synchronized accessors so client-side
        // remote-bike steering reconstruction uses the installed build too.
        double drivetrain = BikePartConditionModel.handlingFactor(getPartCondition(BikePart.DRIVETRAIN))
                * drivetrainTier;
        double wheels = BikePartConditionModel.handlingFactor(getPartCondition(BikePart.WHEELS));
        double brakes = BikePartConditionModel.handlingFactor(getPartCondition(BikePart.BRAKES))
                * brakeTier;
        double fork = BikePartConditionModel.handlingFactor(getPartCondition(BikePart.FORK));
        double frame = BikePartConditionModel.handlingFactor(getPartCondition(BikePart.FRAME));
        double buildSpeed = wheelTier * drivetrainTier;
        double buildSteering = wheelTier * frameTier;
        double buildAirControl = forkTier * frameTier;
        return new BikeHandlingProfile(
                base.gravity(), base.airDrag(), base.groundDrag(),
                Math.min(base.maximumSpeed(),
                        base.maximumSpeed() * BikePartConditionModel.handlingFactor(getPartCondition(BikePart.DRIVETRAIN))
                                * BikePartConditionModel.handlingFactor(getPartCondition(BikePart.WHEELS)) * buildSpeed),
                base.acceleration() * drivetrain,
                base.braking() * brakes,
                base.steeringRate() * wheels * frame * buildSteering,
                base.airControl() * fork * frame * buildAirControl
        );
    }

    /**
     * Right-click to mount an empty bike; right-click again to dismount.
     * Only one rider is allowed, and spectator players cannot take control.
     */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (player.isSpectator()) {
            return InteractionResult.PASS;
        }

        if (player.getItemInHand(hand).getItem() instanceof dev.gursky.bike.item.BikeUpgradeItem upgrade) {
            BikePart part = upgrade.part();
            BikePartTier currentTier = getPartTier(part);
            if (upgrade.tier().id() <= currentTier.id()) {
                if (!level().isClientSide()) {
                    player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                            "message.gursky_bike.upgrade_not_needed"));
                }
                return InteractionResult.SUCCESS;
            }
            if (level().isClientSide()) {
                return InteractionResult.SUCCESS;
            }
            if (!installPartTier(part, upgrade.tier())) {
                return InteractionResult.SUCCESS;
            }
            if (!player.getAbilities().instabuild) {
                player.getItemInHand(hand).shrink(1);
            }
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                    "message.gursky_bike.upgrade_installed"));
            return InteractionResult.SUCCESS;
        }

        BikePart replacementPart = BikeItems.replacementPartFor(player.getItemInHand(hand).getItem());
        if (replacementPart != null) {
            if (getPartCondition(replacementPart) >= replacementPart.maximumCondition()) {
                if (!level().isClientSide()) {
                    player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                            "message.gursky_bike.part_not_damaged"));
                }
                return InteractionResult.SUCCESS;
            }
            if (level().isClientSide()) return InteractionResult.SUCCESS;
            if (!replacePart(replacementPart)) return InteractionResult.SUCCESS;
            if (!player.getAbilities().instabuild) player.getItemInHand(hand).shrink(1);
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                    "message.gursky_bike.part_replaced"));
            return InteractionResult.SUCCESS;
        }

        BikePart repairPart = BikeItems.repairPartFor(player.getItemInHand(hand).getItem());
        if (repairPart != null) {
            if (getPartCondition(repairPart) >= repairPart.maximumCondition()) {
                if (!level().isClientSide()) {
                    player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                            "message.gursky_bike.part_not_damaged"));
                }
                return InteractionResult.SUCCESS;
            }
            if (level().isClientSide()) return InteractionResult.SUCCESS;
            if (!repairPart(repairPart, 40.0F)) return InteractionResult.SUCCESS;
            if (!player.getAbilities().instabuild) player.getItemInHand(hand).shrink(1);
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                    "message.gursky_bike.part_repaired"));
            return InteractionResult.SUCCESS;
        }

        if (player.getItemInHand(hand).is(BikeItems.REPAIR_KIT)) {
            boolean needsRepair = condition < 100.0F;
            for (BikePart part : BIKE_PARTS) {
                needsRepair |= getPartCondition(part) < part.maximumCondition();
            }
            if (!needsRepair) {
                if (!level().isClientSide()) {
                    player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                            "message.gursky_bike.bike_not_damaged"));
                }
                return InteractionResult.SUCCESS;
            }
            if (level().isClientSide()) return InteractionResult.SUCCESS;
            if (!repair()) return InteractionResult.SUCCESS;
            if (!player.getAbilities().instabuild) player.getItemInHand(hand).shrink(1);
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                    "message.gursky_bike.bike_repaired"));
            return InteractionResult.SUCCESS;
        }

        // Crouch + right-click picks up a stationary, unoccupied bike.
        // The item is delivered before removing the entity to prevent item loss/duplication.
        if (player.isShiftKeyDown() && getPassengers().isEmpty()) {
            Vec3 pickupVelocity = getDeltaMovement();
            double pickupSpeedSquared = pickupVelocity.x * pickupVelocity.x
                    + pickupVelocity.z * pickupVelocity.z;
            if (!onGround() || pickupSpeedSquared > 0.0036D) {
                return InteractionResult.FAIL;
            }
            if (!hasPristineStockBuild()) {
                if (!level().isClientSide()) {
                    player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                            "message.gursky_bike.pickup_requires_stock_pristine"));
                }
                return InteractionResult.FAIL;
            }
            if (level().isClientSide()) {
                return InteractionResult.SUCCESS;
            }

            net.minecraft.world.item.Item bikeItem = getType() == BikeEntityTypes.DIRT_JUMP
                    ? BikeItems.DIRT_JUMP_SPAWN
                    : BikeItems.BMX_SPAWN;
            ItemStack pickupStack = new ItemStack(bikeItem);
            // Never remove the world entity unless the item was safely inserted.
            if (!player.getInventory().add(pickupStack)) {
                return InteractionResult.FAIL;
            }
            discard();
            return InteractionResult.SUCCESS;
        }

        if (isVehicle()) {
            if (getPassengers().contains(player)) {
                if (!level().isClientSide()) {
                    player.stopRiding();
                    controlInput = BikeControlInput.NEUTRAL;
                    lastControlInputGameTime = Long.MIN_VALUE;
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.FAIL;
        }

        if (player.isPassenger() || fallRecoveryTicks > 0 || isBroken()) {
            return InteractionResult.FAIL;
        }

        if (level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        // This is a custom non-living vehicle. Force the mount handshake so
        // vanilla's generic collision/capacity checks do not reject the rider.
        return player.startRiding(this, true, true)
                ? InteractionResult.SUCCESS
                : InteractionResult.FAIL;
    }

    @Override
    public void tick() {
        super.tick();
        updatePassengerLeanAngle();

        // The server owns physics. Clients render the tracked authoritative transform
        // and synchronized workshop state, but never run a second simulation.
        if (level().isClientSide()) {
            return;
        }
        if (onGround()) {
            lastGroundedGameTime = level().getGameTime();
        }
        if (isNoGravity() || isPassenger()) {
            syncBikeState();
            return;
        }

        if (fallRecoveryTicks > 0) {
            fallRecoveryTicks--;
        }

        BikeHandlingProfile profile = getHandlingProfile();
        Vec3 velocity = getDeltaMovement();

        if (!getPassengers().isEmpty()) {
            long gameTime = level().getGameTime();
            if (lastControlInputGameTime == Long.MIN_VALUE
                    || gameTime - lastControlInputGameTime > INPUT_TIMEOUT_TICKS) {
                controlInput = BikeControlInput.NEUTRAL;
            }
            if (isBroken()) {
                controlInput = BikeControlInput.NEUTRAL;
            }
            // Filter packet-level steering changes on the authoritative simulation.
            // This prevents one-tick left/right key edges from snapping the chassis.
            smoothedSteeringInput += (controlInput.steering() - smoothedSteeringInput) * 0.16F;
            if (Math.abs(smoothedSteeringInput) < 0.012F) smoothedSteeringInput = 0.0F;
            BikeControlInput smoothInput = new BikeControlInput(
                    controlInput.throttle(), smoothedSteeringInput, controlInput.braking(),
                    controlInput.manual(), controlInput.wheelie());
            float yawBeforeSteering = getYRot();
            float steeredYaw = BikePhysics.applySteeringYaw(
                    yawBeforeSteering, velocity, smoothInput, onGround(), profile);
            if (steeredYaw != yawBeforeSteering) {
                setYRot(steeredYaw);
            }
            // The headless client smoke test drives real W+A keyboard input.
            // Record the authoritative response at a low rate so CI can detect
            // a dead steering path or a one-tick yaw snap instead of only
            // validating the pure angle helper.
            long smokeGameTime = level().getGameTime();
            if (Boolean.getBoolean("gursky_bike.smokeTest")
                    && (lastSmokeSteeringLogGameTime == Long.MIN_VALUE
                    || smokeGameTime - lastSmokeSteeringLogGameTime >= 5L)) {
                lastSmokeSteeringLogGameTime = smokeGameTime;
                GurskyBike.LOGGER.info(
                        "GURSKY_BIKE_SMOKE_STEERING_TICK yawBefore={} yawAfter={} steering={} filtered={} speed={}",
                        yawBeforeSteering, steeredYaw, controlInput.steering(),
                        smoothedSteeringInput,
                        Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z));
            }

            velocity = BikePhysics.applyRiderInput(
                    velocity,
                    getYRot(),
                    controlInput,
                    onGround(),
                    profile
            );
        } else {
            controlInput = BikeControlInput.NEUTRAL;
            smoothedSteeringInput += (0.0F - smoothedSteeringInput) * 0.24F;
            lastControlInputGameTime = Long.MIN_VALUE;
        }

        boolean wasGrounded = onGround();
        double landingImpact = Math.max(0.0D, -velocity.y);
        double approachSpeedSquared = velocity.x * velocity.x + velocity.z * velocity.z;

        // Persist the newly accelerated/braked velocity before moving. Without
        // this, move() used the local velocity for displacement but the entity
        // kept its previous delta movement, discarding throttle acceleration.
        Vec3 positionBeforeMove = position();
        setDeltaMovement(velocity);
        move(MoverType.SELF, velocity);
        tickSpinRotation();

        boolean hardLanding = !wasGrounded && onGround() && landingImpact >= HARD_LANDING_IMPACT;
        boolean hardCollision = horizontalCollision
                && approachSpeedSquared >= COLLISION_CRASH_SPEED * COLLISION_CRASH_SPEED;
        if (isVehicle() && (hardLanding || hardCollision)) {
            double horizontalImpact = Math.sqrt(approachSpeedSquared);
            applyCrashDamage(landingImpact, horizontalImpact);

            // A sufficiently violent vertical impact destroys the bike outright.
            // Component condition is zeroed as well so replacement/repair reflects
            // the catastrophic failure rather than leaving pristine-looking parts.
            if (hardLanding && landingImpact >= CRITICAL_LANDING_IMPACT) {
                condition = 0.0F;
                for (BikePart part : BIKE_PARTS) {
                    partConditions.put(part, 0.0F);
                }
            }
            ejectRiderAfterCrash(velocity, hardLanding);
        }

        long gameTime = level().getGameTime();
        if (lastComboEventGameTime != Long.MIN_VALUE
                && gameTime - lastComboEventGameTime > COMBO_WINDOW_TICKS) {
            trickComboCount = 0;
            lastComboEventGameTime = Long.MIN_VALUE;
        }

        if (!wasGrounded && onGround()) {
            int baseScore = BikeTrickScoring.scoreSpinLanding(airborneSpinDegrees, landingImpact);
            if (bunnyHopPending) {
                baseScore += BikeTrickScoring.scoreBunnyHopLanding(landingImpact);
            }
            if (baseScore > 0) {
                awardTrickScore(baseScore, gameTime);
            } else {
                resetTrickCombo();
                lastTrickScore = 0;
            }
            airborneSpinDegrees = 0.0F;
            bunnyHopPending = false;
        } else if (wasGrounded) {
            airborneSpinDegrees = 0.0F;
        }

        if (lastTrickScoreGameTime != Long.MIN_VALUE
                && gameTime - lastTrickScoreGameTime > 40L) {
            lastTrickScore = 0;
            lastTrickScoreGameTime = Long.MIN_VALUE;
        }

        // Manuals and wheelies consume a server-owned balance reserve.
        // Steering acts as counter-steer; releasing the trick lets balance recover.
        double speedSquared = velocity.x * velocity.x + velocity.z * velocity.z;
        boolean movingOnGround = speedSquared > 0.0025D && onGround();
        boolean holdingBalanceTrick = movingOnGround
                && (controlInput.manual() || controlInput.wheelie());
        boolean balanceWasStable = BikeBalanceModel.canHoldTrick(trickBalance);
        trickBalance = BikeBalanceModel.tick(
                trickBalance,
                holdingBalanceTrick,
                smoothedSteeringInput,
                Math.sqrt(speedSquared)
        );

        boolean riderPresent = !getPassengers().isEmpty();
        boolean balanceStable = BikeBalanceModel.canHoldTrick(trickBalance);
        boolean manualActive = riderPresent && movingOnGround && controlInput.manual();
        boolean wheelieActive = riderPresent && movingOnGround && controlInput.wheelie();

        if (manualActive) {
            manualHoldTicks = Math.min(120, manualHoldTicks + 1);
        } else if (wasManualActive) {
            if (riderPresent && balanceWasStable && balanceStable) {
                awardTrickScore(BikeTrickScoring.scoreBalanceHold(manualHoldTicks), gameTime);
            }
            manualHoldTicks = 0;
        }

        if (wheelieActive) {
            wheelieHoldTicks = Math.min(120, wheelieHoldTicks + 1);
        } else if (wasWheelieActive) {
            if (riderPresent && balanceWasStable && balanceStable) {
                awardTrickScore(BikeTrickScoring.scoreBalanceHold(wheelieHoldTicks), gameTime);
            }
            wheelieHoldTicks = 0;
        }

        wasManualActive = manualActive;
        wasWheelieActive = wheelieActive;
        if (!riderPresent) {
            manualHoldTicks = 0;
            wheelieHoldTicks = 0;
            bunnyHopPending = false;
        }
        float targetPitch = 0.0F;
        if (movingOnGround && balanceStable) {
            if (controlInput.manual()) targetPitch = -MAX_TRICK_PITCH * 0.55F;
            else if (controlInput.wheelie()) targetPitch = -MAX_TRICK_PITCH;
        }
        float pitchDelta = targetPitch - getXRot();
        setXRot(getXRot() + Math.max(-TRICK_PITCH_STEP, Math.min(TRICK_PITCH_STEP, pitchDelta)));

        // Stop velocity into solid geometry instead of repeatedly pushing into it.
        Vec3 actualDisplacement = position().subtract(positionBeforeMove);
        Vec3 postMoveVelocity = BikePhysics.resolveCollisionVelocity(
                getDeltaMovement(), velocity, actualDisplacement,
                horizontalCollision, verticalCollision);

        setDeltaMovement(BikePhysics.applyEnvironmentalForces(
                postMoveVelocity,
                onGround(),
                profile
        ));

        // Keep the rider HUD current without flooding the connection every tick.
        if (!getPassengers().isEmpty() && level().getGameTime() % 5L == 0L) {
            BikeNetworking.sendStatus(this);
        }
        syncBikeState();
    }
}
