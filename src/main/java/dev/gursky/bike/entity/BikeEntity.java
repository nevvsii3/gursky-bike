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

import dev.gursky.bike.physics.BikeHandlingProfile;
import dev.gursky.bike.physics.BikePhysics;

/**
 * First server-safe bike entity prototype.
 *
 * <p>This initial implementation deliberately contains only a conservative
 * ground/air motion baseline. Rider input, mounting, trick state, custom
 * collision response and presentation will be introduced in later stages.</p>
 */
public final class BikeEntity extends Entity {

    public BikeEntity(EntityType<? extends BikeEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        // No custom synchronized fields in the first prototype.
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        // No bike-specific persistent fields yet.
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        // No bike-specific persistent fields yet.
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        // Damage and durability will be handled by the bike condition system.
        return false;
    }

    @Override
    public void tick() {
        super.tick();

        if (isNoGravity() || isPassenger()) {
            return;
        }

        Vec3 velocity = getDeltaMovement();
        move(MoverType.SELF, velocity);
        setDeltaMovement(BikePhysics.applyEnvironmentalForces(
                getDeltaMovement(),
                onGround(),
                BikeHandlingProfile.BMX
        ));
    }
}
