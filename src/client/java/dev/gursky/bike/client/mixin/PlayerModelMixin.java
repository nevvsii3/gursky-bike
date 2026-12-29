package dev.gursky.bike.client.mixin;

import dev.gursky.bike.GurskyBike;
import dev.gursky.bike.entity.BikeEntity;
import dev.gursky.bike.entity.BikeEntityTypes;
import dev.gursky.bike.physics.BikePart;
import dev.gursky.bike.physics.BikePartTier;
import dev.gursky.bike.client.GurskyBikeClient;
import dev.gursky.bike.client.model.BikeAnimationState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies a bicycle rider pose after vanilla passenger animation has been set up.
 * The player skin and normal model layers remain intact; only limb rotations
 * are changed for tracked players mounted on a GURSKY_BIKE bicycle.
 */
@Mixin(net.minecraft.client.model.player.PlayerModel.class)
public abstract class PlayerModelMixin {
    @Unique private static boolean gurskyBike$smokePoseLogged;
    @Unique private static boolean gurskyBike$setupAnimSmokeLogged;
    @Unique private static boolean gurskyBike$syncStateSmokeLogged;

    @Inject(method = "setupAnim", at = @At("TAIL"))
    private void gurskyBike$applyRidingPose(AvatarRenderState state, CallbackInfo callback) {
        if (Boolean.getBoolean("gursky_bike.smokeTest") && !gurskyBike$setupAnimSmokeLogged) {
            gurskyBike$setupAnimSmokeLogged = true;
            GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_PLAYER_MODEL_SETUP_ANIM");
        }
        Minecraft client = Minecraft.getInstance();
        if (client.level == null
                || !(client.level.getEntity(state.id) instanceof Player rider)
                || !(rider.getVehicle() instanceof BikeEntity bike)) {
            return;
        }
        if (Boolean.getBoolean("gursky_bike.smokeTest") && !gurskyBike$smokePoseLogged) {
            gurskyBike$smokePoseLogged = true;
            GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_RIDER_POSE_APPLIED");
        }
        if (Boolean.getBoolean("gursky_bike.smokeTest") && rider == client.player
                && !gurskyBike$syncStateSmokeLogged
                && bike.getPartTier(BikePart.WHEELS) == BikePartTier.PRO
                && bike.getCondition() >= 99.0F) {
            gurskyBike$syncStateSmokeLogged = true;
            GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_WORKSHOP_STATE_SYNCED");
        }
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        BikeAnimationState animation = rider == client.player
                ? GurskyBikeClient.getInterpolatedAnimationState(0.5F)
                : BikeAnimationState.fromRemoteBike(bike, 0.5F);
        float steering = animation.steeringAngle();
        float lean = animation.leanAngle();
        float pedalPhase = animation.crankRotation();
        float pedalSwing = (float) Math.sin(pedalPhase) * 0.24F;
        float armPitch = bike.getType() == BikeEntityTypes.DIRT_JUMP ? -0.98F : -0.90F;
        float torsoPitch = bike.getType() == BikeEntityTypes.DIRT_JUMP ? 0.34F : 0.28F;

        // Both hands reach the grips. The wrists subtly follow the handlebar
        // angle while the torso leans with the bicycle instead of staying rigid.
        model.body.xRot = torsoPitch + animation.pitchAngle() * 0.28F;
        model.body.zRot = -lean * 0.32F;
        model.rightArm.xRot = armPitch;
        model.leftArm.xRot = armPitch;
        model.rightArm.yRot = -0.12F + steering * 0.22F;
        model.leftArm.yRot = 0.12F + steering * 0.22F;
        model.rightArm.zRot = -0.08F;
        model.leftArm.zRot = 0.08F;

        // The vanilla player model has no knee joint, so use a compact
        // alternating pedal stroke rather than leaving the legs dangling.
        model.rightLeg.xRot = -0.76F + pedalSwing;
        model.leftLeg.xRot = -0.76F - pedalSwing;
        model.rightLeg.yRot = -0.10F;
        model.leftLeg.yRot = 0.10F;
        model.rightLeg.zRot = 0.015F;
        model.leftLeg.zRot = -0.015F;
    }
}
