package dev.gursky.bike.client.mixin;

import dev.gursky.bike.GurskyBike;
import dev.gursky.bike.entity.BikeEntity;
import dev.gursky.bike.entity.BikeEntityTypes;
import dev.gursky.bike.client.GurskyBikeClient;
import dev.gursky.bike.client.model.BikeAnimationState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies a bicycle rider pose after vanilla passenger animation has been set up.
 * The player skin and normal model layers remain intact; only limb rotations
 * are changed for tracked players mounted on a GURSKY_BIKE bicycle.
 */
@Mixin(HumanoidModel.class)
public abstract class PlayerModelMixin {
    @Unique private static boolean gurskyBike$smokePoseLogged;
    @Unique private static boolean gurskyBike$setupAnimSmokeLogged;

    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;
    @Shadow @Final public ModelPart body;

    @Inject(method = "setupAnim", at = @At("TAIL"))
    private void gurskyBike$applyRidingPose(HumanoidRenderState renderState, CallbackInfo callback) {
        if (Boolean.getBoolean("gursky_bike.smokeTest") && !gurskyBike$setupAnimSmokeLogged) {
            gurskyBike$setupAnimSmokeLogged = true;
            GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_PLAYER_MODEL_SETUP_ANIM");
        }
        if (!((Object) this instanceof net.minecraft.client.model.player.PlayerModel)
                || !(renderState instanceof AvatarRenderState state)) {
            return;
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
        BikeAnimationState animation = rider == client.player
                ? GurskyBikeClient.getInterpolatedAnimationState(0.5F)
                : BikeAnimationState.REST;
        float steering = animation.steeringAngle();
        float lean = animation.leanAngle();
        float pedalPhase = animation.crankRotation();
        float pedalSwing = (float) Math.sin(pedalPhase) * 0.24F;
        float armPitch = bike.getType() == BikeEntityTypes.DIRT_JUMP ? -1.25F : -1.30F;

        // Both hands reach the grips. The wrists subtly follow the handlebar
        // angle while the torso leans with the bicycle instead of staying rigid.
        body.xRot = 0.12F + animation.pitchAngle() * 0.28F;
        body.zRot = -lean * 0.32F;
        rightArm.xRot = armPitch;
        leftArm.xRot = armPitch;
        rightArm.yRot = -0.12F + steering * 0.22F;
        leftArm.yRot = 0.12F + steering * 0.22F;
        rightArm.zRot = -0.08F;
        leftArm.zRot = 0.08F;

        // The vanilla player model has no knee joint, so use a compact
        // alternating pedal stroke rather than leaving the legs dangling.
        rightLeg.xRot = -1.08F + pedalSwing;
        leftLeg.xRot = -1.08F - pedalSwing;
        rightLeg.yRot = -0.10F;
        leftLeg.yRot = 0.10F;
        rightLeg.zRot = 0.015F;
        leftLeg.zRot = -0.015F;
    }
}
