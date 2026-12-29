package dev.gursky.bike.client.mixin;

import dev.gursky.bike.entity.BikeEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies a local rider pose after vanilla passenger animation has been set up.
 * The player skin and normal model layers remain intact; only limb rotations
 * are changed while the local player is mounted on a GURSKY_BIKE bicycle.
 */
@Mixin(HumanoidModel.class)
public abstract class PlayerModelMixin {
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;
    @Shadow @Final public ModelPart body;

    @Inject(method = "setupAnim", at = @At("TAIL"))
    private void gurskyBike$applyRidingPose(HumanoidRenderState renderState, CallbackInfo callback) {
        if (!((Object) this instanceof net.minecraft.client.model.player.PlayerModel)
                || !(renderState instanceof AvatarRenderState state)) {
            return;
        }
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || state.id != client.player.getId()
                || !(client.player.getVehicle() instanceof BikeEntity)) {
            return;
        }

        // Bring both hands forward to the grips, keep the elbows slightly
        // relaxed, and angle the torso into a compact BMX/DJ riding stance.
        body.xRot = 0.12F;
        rightArm.xRot = -1.28F;
        leftArm.xRot = -1.28F;
        rightArm.yRot = -0.12F;
        leftArm.yRot = 0.12F;
        rightArm.zRot = -0.08F;
        leftArm.zRot = 0.08F;

        // Vanilla passenger legs hang too vertically for a bicycle. Rotate
        // them forward toward the crank; the animated crank/pedals remain
        // independently driven by bike speed.
        rightLeg.xRot = -1.08F;
        leftLeg.xRot = -1.08F;
        rightLeg.yRot = -0.10F;
        leftLeg.yRot = 0.10F;
        rightLeg.zRot = 0.015F;
        leftLeg.zRot = -0.015F;
    }
}
