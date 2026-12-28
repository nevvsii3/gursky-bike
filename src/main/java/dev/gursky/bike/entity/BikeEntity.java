package dev.gursky.bike.entity;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import dev.gursky.bike.physics.BikeControlInput;
import dev.gursky.bike.physics.BikeHandlingProfile;
import dev.gursky.bike.physics.BikePhysics;

/**
 * Server-simulated bicycle entity shared by BMX and Dirt Jump variants.
 */
public final class BikeEntity extends Entity {
    private BikeControlInput controlInput = BikeControlInput.NEUTRAL;

    public BikeEntity(EntityType<? extends BikeEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        // No custom synchronized fields in the first prototype.
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        // Transient rider input is intentionally not persisted.
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        // Transient rider input is intentionally not persisted.
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        // Damage and durability will be handled by the bike condition system.
        return false;
    }

    /**
     * Supplies the latest validated server-side rider input.
     * Network handlers must validate rider ownership before calling this.
     */
    public void updateControlInput(BikeControlInput input) {
        this.controlInput = input == null ? BikeControlInput.NEUTRAL : input;
    }

    public BikeHandlingProfile getHandlingProfile() {
        return getType() == BikeEntityTypes.DIRT_JUMP
                ? BikeHandlingProfile.DIRT_JUMP
                : BikeHandlingProfile.BMX;
    }

    @Override
    public void tick() {
        super.tick();

        if (isNoGravity() || isPassenger()) {
            return;
        }

        BikeHandlingProfile profile = getHandlingProfile();
        Vec3 velocity = getDeltaMovement();

        if (!getPassengers().isEmpty()) {
            velocity = BikePhysics.applyRiderInput(
                    velocity,
                    getYRot(),
                    controlInput,
                    onGround(),
                    profile
            );
        } else {
            controlInput = BikeControlInput.NEUTRAL;
        }

        move(MoverType.SELF, velocity);
        setDeltaMovement(BikePhysics.applyEnvironmentalForces(
                getDeltaMovement(),
                onGround(),
                profile
        ));
    }
}
