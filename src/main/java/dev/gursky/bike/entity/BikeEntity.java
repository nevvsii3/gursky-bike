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

/**
 * First server-safe bike entity prototype.
 *
 * <p>This initial implementation deliberately contains only a conservative
 * ground/air motion baseline. Rider input, mounting, trick state, custom
 * collision response and presentation will be introduced in later stages.</p>
 */
public final class BikeEntity extends Entity {
    private static final double GRAVITY = 0.08D;
    private static final double AIR_DRAG = 0.99D;
    private static final double GROUND_DRAG = 0.60D;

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
        if (!onGround()) {
            velocity = velocity.add(0.0D, -GRAVITY, 0.0D);
        } else if (velocity.y < 0.0D) {
            velocity = new Vec3(velocity.x, 0.0D, velocity.z);
        }

        move(MoverType.SELF, velocity);

        double drag = onGround() ? GROUND_DRAG : AIR_DRAG;
        Vec3 afterMove = getDeltaMovement();
        setDeltaMovement(afterMove.x * drag, afterMove.y * 0.98D, afterMove.z * drag);
    }
}
