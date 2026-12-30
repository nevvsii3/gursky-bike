package dev.gursky.bike.client.mixin;

import dev.gursky.bike.GurskyBike;
import dev.gursky.bike.client.GurskyBikeClient;
import dev.gursky.bike.client.model.BikeAnimationState;
import dev.gursky.bike.client.model.BikeModelGeometry;
import dev.gursky.bike.client.model.BikeRiderIK;
import dev.gursky.bike.entity.BikeEntity;
import dev.gursky.bike.entity.BikeEntityTypes;
import dev.gursky.bike.physics.BikePart;
import dev.gursky.bike.physics.BikePartTier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/**
 * Replaces the mounted rider's vanilla limbs with render-tree-attached,
 * skin-mapped six-pixel segments and solves them against grips and pedals.
 */
@Mixin(PlayerModel.class)
public abstract class PlayerModelMixin {
    @Shadow @Final @Mutable private List<ModelPart> bodyParts;

    @Unique private ModelPart gurskyBike$rightUpperArm;
    @Unique private ModelPart gurskyBike$leftUpperArm;
    @Unique private ModelPart gurskyBike$rightUpperLeg;
    @Unique private ModelPart gurskyBike$leftUpperLeg;
    @Unique private ModelPart gurskyBike$rightUpperSleeve;
    @Unique private ModelPart gurskyBike$leftUpperSleeve;
    @Unique private ModelPart gurskyBike$rightUpperPants;
    @Unique private ModelPart gurskyBike$leftUpperPants;
    @Unique private ModelPart gurskyBike$rightForearm;
    @Unique private ModelPart gurskyBike$leftForearm;
    @Unique private ModelPart gurskyBike$rightShin;
    @Unique private ModelPart gurskyBike$leftShin;
    @Unique private ModelPart gurskyBike$rightForearmSleeve;
    @Unique private ModelPart gurskyBike$leftForearmSleeve;
    @Unique private ModelPart gurskyBike$rightShinPants;
    @Unique private ModelPart gurskyBike$leftShinPants;

    @Unique private static boolean gurskyBike$smokePoseLogged;
    @Unique private static boolean gurskyBike$setupAnimSmokeLogged;
    @Unique private static boolean gurskyBike$syncStateSmokeLogged;
    @Unique private static boolean gurskyBike$ikReachSmokeLogged;
    @Unique private static boolean gurskyBike$forwardPoseSmokeLogged;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void gurskyBike$createArticulatedParts(ModelPart root, boolean slim, CallbackInfo callback) {
        float armWidth = slim ? 3.0F : 4.0F;
        // Split each 12px vanilla limb into two real 6px skinned segments.
        // The old 12px cube plus a 6px forearm/shin produced stretched 18px limbs.
        gurskyBike$rightUpperArm = createUpperSegment(40, 16, armWidth, 0.0F, false, 0.0F);
        gurskyBike$leftUpperArm = createUpperSegment(32, 48, armWidth, 0.0F, true, 0.0F);
        gurskyBike$rightUpperLeg = createUpperSegment(0, 16, 4.0F, 0.0F, false, 0.0F);
        gurskyBike$leftUpperLeg = createUpperSegment(16, 48, 4.0F, 0.0F, true, 0.0F);
        gurskyBike$rightUpperSleeve = createUpperSegment(40, 32, armWidth, 0.25F, false, 0.0F);
        gurskyBike$leftUpperSleeve = createUpperSegment(48, 48, armWidth, 0.25F, true, 0.0F);
        gurskyBike$rightUpperPants = createUpperSegment(0, 32, 4.0F, 0.25F, false, 0.0F);
        gurskyBike$leftUpperPants = createUpperSegment(0, 48, 4.0F, 0.25F, true, 0.0F);
        gurskyBike$rightForearm = createSegment(40, 22, armWidth, 0.0F, false);
        gurskyBike$leftForearm = createSegment(32, 54, armWidth, 0.0F, true);
        gurskyBike$rightShin = createSegment(0, 22, 4.0F, 0.0F, false);
        gurskyBike$leftShin = createSegment(16, 54, 4.0F, 0.0F, true);

        gurskyBike$rightForearmSleeve = createSegment(40, 38, armWidth, 0.25F, false);
        gurskyBike$leftForearmSleeve = createSegment(48, 54, armWidth, 0.25F, true);
        gurskyBike$rightShinPants = createSegment(0, 38, 4.0F, 0.25F, false);
        gurskyBike$leftShinPants = createSegment(0, 54, 4.0F, 0.25F, true);

        // PlayerModel.bodyParts is only consulted by getRandomBodyPart(); it is
        // NOT the render hierarchy. Attach every articulated mesh to the root's
        // children map so ModelPart.render() actually visits and draws it.
        Map<String, ModelPart> renderChildren =
                ((ModelPartAccessor) (Object) root).gurskyBike$getChildren();
        renderChildren.put("gursky_bike_right_upper_arm", gurskyBike$rightUpperArm);
        renderChildren.put("gursky_bike_left_upper_arm", gurskyBike$leftUpperArm);
        renderChildren.put("gursky_bike_right_upper_leg", gurskyBike$rightUpperLeg);
        renderChildren.put("gursky_bike_left_upper_leg", gurskyBike$leftUpperLeg);
        renderChildren.put("gursky_bike_right_upper_sleeve", gurskyBike$rightUpperSleeve);
        renderChildren.put("gursky_bike_left_upper_sleeve", gurskyBike$leftUpperSleeve);
        renderChildren.put("gursky_bike_right_upper_pants", gurskyBike$rightUpperPants);
        renderChildren.put("gursky_bike_left_upper_pants", gurskyBike$leftUpperPants);
        renderChildren.put("gursky_bike_right_forearm", gurskyBike$rightForearm);
        renderChildren.put("gursky_bike_left_forearm", gurskyBike$leftForearm);
        renderChildren.put("gursky_bike_right_shin", gurskyBike$rightShin);
        renderChildren.put("gursky_bike_left_shin", gurskyBike$leftShin);
        renderChildren.put("gursky_bike_right_forearm_sleeve", gurskyBike$rightForearmSleeve);
        renderChildren.put("gursky_bike_left_forearm_sleeve", gurskyBike$leftForearmSleeve);
        renderChildren.put("gursky_bike_right_shin_pants", gurskyBike$rightShinPants);
        renderChildren.put("gursky_bike_left_shin_pants", gurskyBike$leftShinPants);

        List<ModelPart> expandedParts = new ArrayList<>(bodyParts);
        expandedParts.add(gurskyBike$rightUpperArm);
        expandedParts.add(gurskyBike$leftUpperArm);
        expandedParts.add(gurskyBike$rightUpperLeg);
        expandedParts.add(gurskyBike$leftUpperLeg);
        expandedParts.add(gurskyBike$rightUpperSleeve);
        expandedParts.add(gurskyBike$leftUpperSleeve);
        expandedParts.add(gurskyBike$rightUpperPants);
        expandedParts.add(gurskyBike$leftUpperPants);
        expandedParts.add(gurskyBike$rightForearm);
        expandedParts.add(gurskyBike$leftForearm);
        expandedParts.add(gurskyBike$rightShin);
        expandedParts.add(gurskyBike$leftShin);
        expandedParts.add(gurskyBike$rightForearmSleeve);
        expandedParts.add(gurskyBike$leftForearmSleeve);
        expandedParts.add(gurskyBike$rightShinPants);
        expandedParts.add(gurskyBike$leftShinPants);
        bodyParts = expandedParts;
        gurskyBike$hideArticulatedParts();
    }

    @Unique
    private static ModelPart createUpperSegment(int textureX, int textureY, float width,
                                                float grow, boolean mirror, float yOffset) {
        ModelPart.Cube cube = new ModelPart.Cube(
                textureX, textureY,
                -width * 0.5F, yOffset, -2.0F,
                width, 6.0F, 4.0F,
                grow, grow, grow,
                mirror, 64.0F, 64.0F,
                EnumSet.allOf(Direction.class));
        ModelPart part = new ModelPart(List.of(cube), Map.of());
        part.setPos(0.0F, 0.0F, 0.0F);
        return part;
    }

    @Unique
    private static ModelPart createSegment(int textureX, int textureY, float width,
                                           float grow, boolean mirror) {
        ModelPart.Cube cube = new ModelPart.Cube(
                textureX, textureY,
                -width * 0.5F, 0.0F, -2.0F,
                width, 6.0F, 4.0F,
                grow, grow, grow,
                mirror, 64.0F, 64.0F,
                EnumSet.allOf(Direction.class));
        ModelPart part = new ModelPart(List.of(cube), Map.of());
        part.setPos(0.0F, 0.0F, 0.0F);
        return part;
    }

    @Unique
    private void gurskyBike$hideArticulatedParts() {
        gurskyBike$rightUpperArm.visible = false;
        gurskyBike$leftUpperArm.visible = false;
        gurskyBike$rightUpperLeg.visible = false;
        gurskyBike$leftUpperLeg.visible = false;
        gurskyBike$rightUpperSleeve.visible = false;
        gurskyBike$leftUpperSleeve.visible = false;
        gurskyBike$rightUpperPants.visible = false;
        gurskyBike$leftUpperPants.visible = false;
        gurskyBike$rightForearm.visible = false;
        gurskyBike$leftForearm.visible = false;
        gurskyBike$rightShin.visible = false;
        gurskyBike$leftShin.visible = false;
        gurskyBike$rightForearmSleeve.visible = false;
        gurskyBike$leftForearmSleeve.visible = false;
        gurskyBike$rightShinPants.visible = false;
        gurskyBike$leftShinPants.visible = false;
    }

    @Inject(method = "setupAnim", at = @At("TAIL"))
    private void gurskyBike$applyRidingPose(net.minecraft.client.renderer.entity.state.AvatarRenderState state,
                                            CallbackInfo callback) {
        if (Boolean.getBoolean("gursky_bike.smokeTest") && !gurskyBike$setupAnimSmokeLogged) {
            gurskyBike$setupAnimSmokeLogged = true;
            GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_PLAYER_MODEL_SETUP_ANIM");
        }
        PlayerModel model = (PlayerModel) (Object) this;
        Minecraft client = Minecraft.getInstance();
        if (client.level == null
                || !(client.level.getEntity(state.id) instanceof Player rider)
                || !(rider.getVehicle() instanceof BikeEntity bike)) {
            // The same PlayerModel instance is reused after dismounting. Restore
            // vanilla limbs here or a rider would keep invisible arms and legs.
            model.rightArm.visible = true;
            model.leftArm.visible = true;
            model.rightLeg.visible = true;
            model.leftLeg.visible = true;
            model.rightSleeve.visible = true;
            model.leftSleeve.visible = true;
            model.rightPants.visible = true;
            model.leftPants.visible = true;
            gurskyBike$resetVanillaLimbScale(model);
            model.body.setPos(0.0F, 0.0F, 0.0F);
            gurskyBike$hideArticulatedParts();
            return;
        }

        // A mounted rider must never inherit hidden part flags from a previous
        // render pass (armor/skin model reuse can leave visibility toggles behind).
        // Restore every vanilla skin part before applying the bicycle pose.
        model.head.visible = true;
        model.hat.visible = true;
        model.body.visible = true;
        model.jacket.visible = true;
        model.rightArm.visible = true;
        model.leftArm.visible = true;
        model.rightSleeve.visible = true;
        model.leftSleeve.visible = true;
        model.rightLeg.visible = true;
        model.leftLeg.visible = true;
        model.rightPants.visible = true;
        model.leftPants.visible = true;

        // Hide the original 12px limbs only after restoring vanilla visibility;
        // the replacement skinned halves are now the sole mounted limb meshes.
        model.rightArm.visible = false;
        model.leftArm.visible = false;
        model.rightLeg.visible = false;
        model.leftLeg.visible = false;
        model.rightSleeve.visible = false;
        model.leftSleeve.visible = false;
        model.rightPants.visible = false;
        model.leftPants.visible = false;
        gurskyBike$rightUpperArm.visible = true;
        gurskyBike$leftUpperArm.visible = true;
        gurskyBike$rightUpperLeg.visible = true;
        gurskyBike$leftUpperLeg.visible = true;
        gurskyBike$rightUpperSleeve.visible = true;
        gurskyBike$leftUpperSleeve.visible = true;
        gurskyBike$rightUpperPants.visible = true;
        gurskyBike$leftUpperPants.visible = true;

        if (Boolean.getBoolean("gursky_bike.smokeTest") && rider == client.player
                && !gurskyBike$syncStateSmokeLogged
                && bike.getPartTier(BikePart.WHEELS) == BikePartTier.PRO
                && bike.getCondition() >= 99.0F) {
            gurskyBike$syncStateSmokeLogged = true;
            GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_WORKSHOP_STATE_SYNCED");
        }

        float renderPartialTick = client.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float bikeRenderYaw = BikeAnimationState.smoothHeading(
                bike.yRotO, bike.getYRot(), renderPartialTick);
        float riderRenderBodyYaw = BikeAnimationState.smoothHeading(
                rider.yBodyRotO, rider.yBodyRot, renderPartialTick);
        BikeAnimationState animation = rider == client.player
                ? BikeAnimationState.alignSteeringToVehicle(
                        GurskyBikeClient.getInterpolatedAnimationState(renderPartialTick),
                        bike, renderPartialTick)
                : BikeAnimationState.fromRemoteBike(bike, renderPartialTick);
        BikeModelGeometry geometry = bike.getType() == BikeEntityTypes.DIRT_JUMP
                ? BikeModelGeometry.dirtJump() : BikeModelGeometry.bmx();

        // Bike +Z is forward, while the vanilla player model faces -Z.
        // With the torso pivoted at its lower edge, positive X rotation moves
        // the shoulders/head toward model -Z and over the stem. Negative X
        // rotation leaned the rider backward, away from the handlebar.
        model.body.xRot = BikeRiderIK.forwardRiderLean(
                bike.getType() == BikeEntityTypes.DIRT_JUMP) + animation.pitchAngle() * 0.20F;
        model.body.zRot = -animation.leanAngle() * 0.32F;
        gurskyBike$anchorBodyAtSaddle(model.body);

        // Head, hat, torso and jacket are independent root parts. Move the
        // head pivot with the torso, but do not pitch the whole head by the
        // full chest angle: that drove the face down into the handlebar and
        // hid the rider's expression in the reference-style front view.
        // A small 15% counter-hinge keeps the neck connected while the face
        // remains upright and readable, as on the supplied Mine BMX reference.
        gurskyBike$followBodyRotation(model.head, model.body, 0.0F, 0.0F, 0.0F);
        model.head.setRotation(
                model.head.xRot + model.body.xRot * 0.15F,
                model.head.yRot,
                model.head.zRot + model.body.zRot * 0.15F);
        copyPartPose(model.hat, model.head);
        copyPartPose(model.jacket, model.body);

        // With the passenger anchor compensated for vanilla's extra riding
        // offset, the grip and pedal targets sit within the natural 6px + 6px
        // reach of the un-stretched player limbs.
        final float segmentScale = 1.0F;
        model.rightArm.yScale = segmentScale;
        model.leftArm.yScale = segmentScale;
        model.rightLeg.yScale = segmentScale;
        model.leftLeg.yScale = segmentScale;
        model.rightSleeve.yScale = segmentScale;
        model.leftSleeve.yScale = segmentScale;
        model.rightPants.yScale = segmentScale;
        model.leftPants.yScale = segmentScale;

        // PlayerModel renders the torso as a separately rotated part. Move the
        // shoulder and hip pivots through that same transform before solving IK;
        // otherwise the limbs originate from the un-leaned vanilla skeleton.
        gurskyBike$followBodyRotation(model.rightArm, model.body, -5.0F, 2.0F, 0.0F);
        gurskyBike$followBodyRotation(model.leftArm, model.body, 5.0F, 2.0F, 0.0F);
        gurskyBike$followBodyRotation(model.rightLeg, model.body, -2.0F, 12.0F, 0.0F);
        gurskyBike$followBodyRotation(model.leftLeg, model.body, 2.0F, 12.0F, 0.0F);

        // The replacement upper segments must inherit the vanilla shoulder and
        // hip anchor positions before IK is solved. Their default constructor
        // origin is (0,0,0), which would otherwise attach all limbs to the torso.
        gurskyBike$rightUpperArm.setPos(model.rightArm.x, model.rightArm.y, model.rightArm.z);
        gurskyBike$leftUpperArm.setPos(model.leftArm.x, model.leftArm.y, model.leftArm.z);
        gurskyBike$rightUpperLeg.setPos(model.rightLeg.x, model.rightLeg.y, model.rightLeg.z);
        gurskyBike$leftUpperLeg.setPos(model.leftLeg.x, model.leftLeg.y, model.leftLeg.z);

        // Render states contain interpolated positions. Use the same positions
        // as EntityRenderDispatcher for both the rider origin and bike targets;
        // mixing current entity coordinates with interpolated model transforms
        // can leave the rendered player floating while the IK math still passes.
        Vec3 riderRenderPosition = new Vec3(state.x, state.y, state.z);
        Vec3 bikeRenderPosition = bike.getPosition(renderPartialTick);
        Vec3 rightGrip = worldToPlayerModel(riderRenderPosition, bikePointToWorld(
                bikeRenderPosition, geometry, bikeRenderYaw,
                rotateGrip(geometry, findTube(geometry.cockpit(), "grip_left"), animation), animation),
                riderRenderBodyYaw);
        Vec3 leftGrip = worldToPlayerModel(riderRenderPosition, bikePointToWorld(
                bikeRenderPosition, geometry, bikeRenderYaw,
                rotateGrip(geometry, findTube(geometry.cockpit(), "grip_right"), animation), animation),
                riderRenderBodyYaw);
        Vec3 rightPedal = worldToPlayerModel(riderRenderPosition, bikePointToWorld(
                bikeRenderPosition, geometry, bikeRenderYaw,
                rotateCrank(geometry, findTube(geometry.drivetrain(), "crank_left").end(),
                        animation.crankRotation()), animation), riderRenderBodyYaw);
        Vec3 leftPedal = worldToPlayerModel(riderRenderPosition, bikePointToWorld(
                bikeRenderPosition, geometry, bikeRenderYaw,
                rotateCrank(geometry, findTube(geometry.drivetrain(), "crank_right").end(),
                        animation.crankRotation()), animation), riderRenderBodyYaw);

        if (Boolean.getBoolean("gursky_bike.smokeTest") && rider == client.player
                && !gurskyBike$forwardPoseSmokeLogged) {
            gurskyBike$forwardPoseSmokeLogged = true;
            GurskyBike.LOGGER.info(
                    "GURSKY_BIKE_SMOKE_RIDER_COORDINATES bikePos={} bikeRenderPos={} riderPos={} riderRenderPos={} riderYaw={} riderBodyYawO={} riderBodyYaw={} riderHeadYaw={} riderRenderBodyYaw={} bikeYaw={} bikeRenderYaw={} bodyPivot=({}, {}, {}) armR=({}, {}, {}) armL=({}, {}, {}) gripR={} gripL={} pedalR={} pedalL={}",
                    bike.position(), bikeRenderPosition, rider.position(), riderRenderPosition,
                    rider.getYRot(), rider.yBodyRotO, rider.yBodyRot, rider.yHeadRot,
                    riderRenderBodyYaw, bike.getYRot(), bikeRenderYaw,
                    model.body.x, model.body.y, model.body.z,
                    model.rightArm.x, model.rightArm.y, model.rightArm.z,
                    model.leftArm.x, model.leftArm.y, model.leftArm.z,
                    rightGrip, leftGrip, rightPedal, leftPedal);
            boolean forwardPosture = model.body.xRot > 0.0F
                    && rightGrip.x < 0.0D && leftGrip.x > 0.0D
                    && rightGrip.z < 0.0D && leftGrip.z < 0.0D
                    && rightPedal.x < 0.0D && leftPedal.x > 0.0D;
            if (forwardPosture) {
                GurskyBike.LOGGER.info(
                        "GURSKY_BIKE_SMOKE_RIDER_FORWARD_POSE_OK torso={} rightGrip=({}, {}, {}) leftGrip=({}, {}, {}) rightPedal=({}, {}, {}) leftPedal=({}, {}, {})",
                        model.body.xRot, rightGrip.x, rightGrip.y, rightGrip.z,
                        leftGrip.x, leftGrip.y, leftGrip.z,
                        rightPedal.x, rightPedal.y, rightPedal.z,
                        leftPedal.x, leftPedal.y, leftPedal.z);
            } else {
                GurskyBike.LOGGER.error(
                        "GURSKY_BIKE_SMOKE_RIDER_FORWARD_POSE_FAILED torso={} rightGripX={} leftGripX={} rightPedalX={} leftPedalX={}",
                        model.body.xRot, rightGrip.x, leftGrip.x, rightPedal.x, leftPedal.x);
            }
        }

        double rightArmReachError = applyLimb(gurskyBike$rightUpperArm, gurskyBike$rightUpperSleeve,
                gurskyBike$rightForearm, gurskyBike$rightForearmSleeve, rightGrip,
                new Vec3(-0.65D, 0.0D, -0.75D), 6.0D);
        double leftArmReachError = applyLimb(gurskyBike$leftUpperArm, gurskyBike$leftUpperSleeve,
                gurskyBike$leftForearm, gurskyBike$leftForearmSleeve, leftGrip,
                new Vec3(0.65D, 0.0D, -0.75D), 6.0D);
        double rightLegReachError = applyLimb(gurskyBike$rightUpperLeg, gurskyBike$rightUpperPants,
                gurskyBike$rightShin, gurskyBike$rightShinPants, rightPedal,
                BikeRiderIK.forwardKneeBendHint(-0.25D), 6.0D);
        double leftLegReachError = applyLimb(gurskyBike$leftUpperLeg, gurskyBike$leftUpperPants,
                gurskyBike$leftShin, gurskyBike$leftShinPants, leftPedal,
                BikeRiderIK.forwardKneeBendHint(0.25D), 6.0D);

        if (Boolean.getBoolean("gursky_bike.smokeTest") && !gurskyBike$smokePoseLogged) {
            gurskyBike$smokePoseLogged = true;
            GurskyBike.LOGGER.info(
                    "GURSKY_BIKE_SMOKE_RIDER_POSE_APPLIED invisible={} invisibleToViewer={} spectator={} camera={} headVisible={} bodyVisible={} armSegmentsVisible={} legSegmentsVisible={} vanillaLimbsHidden={}",
                    rider.isInvisible(), rider.isInvisibleTo(client.player), rider.isSpectator(),
                    client.options.getCameraType(), model.head.visible, model.body.visible,
                    gurskyBike$rightUpperArm.visible && gurskyBike$leftUpperArm.visible
                            && gurskyBike$rightForearm.visible && gurskyBike$leftForearm.visible,
                    gurskyBike$rightUpperLeg.visible && gurskyBike$leftUpperLeg.visible
                            && gurskyBike$rightShin.visible && gurskyBike$leftShin.visible,
                    !model.rightArm.visible && !model.leftArm.visible
                            && !model.rightLeg.visible && !model.leftLeg.visible);
        }

        if (Boolean.getBoolean("gursky_bike.smokeTest") && !gurskyBike$ikReachSmokeLogged) {
            gurskyBike$ikReachSmokeLogged = true;
            double worstReachError = Math.max(Math.max(rightArmReachError, leftArmReachError),
                    Math.max(rightLegReachError, leftLegReachError));
            if (worstReachError <= 0.75D) {
                GurskyBike.LOGGER.info("GURSKY_BIKE_SMOKE_IK_REACH_OK armR={} armL={} legR={} legL={}",
                        rightArmReachError, leftArmReachError, rightLegReachError, leftLegReachError);
            } else {
                GurskyBike.LOGGER.error("GURSKY_BIKE_SMOKE_IK_REACH_FAILED armR={} armL={} legR={} legL={}",
                        rightArmReachError, leftArmReachError, rightLegReachError, leftLegReachError);
            }
        }
    }

    @Unique
    private static void gurskyBike$anchorBodyAtSaddle(ModelPart body) {
        // Pivot the torso around its actual lower edge (12px), not its center.
        // Without this compensation the torso rotates off the saddle even
        // though the passenger entity itself is correctly positioned.
        double pivotY = 12.0D;
        double cosX = Math.cos(body.xRot);
        double sinX = Math.sin(body.xRot);
        double cosZ = Math.cos(body.zRot);
        double sinZ = Math.sin(body.zRot);
        double rotatedX = -pivotY * cosX * sinZ;
        double rotatedY = pivotY * cosX * cosZ;
        double rotatedZ = pivotY * sinX;
        body.setPos((float) -rotatedX, (float) (pivotY - rotatedY), (float) -rotatedZ);
    }

    @Unique
    private static void gurskyBike$followBodyRotation(ModelPart limb, ModelPart body,
                                                       float baseX, float baseY, float baseZ) {
        // Keep independently rendered head/limb pivots on the exact same
        // pelvis-centered transform as the torso. Do not add body.x/y/z:
        // those coordinates already contain the torso's pivot compensation.
        Vec3 transformed = BikeRiderIK.rotateAroundPelvis(
                new Vec3(baseX, baseY, baseZ), body.xRot, body.yRot, body.zRot);
        limb.setPos((float) transformed.x, (float) transformed.y, (float) transformed.z);
    }

    @Unique
    private static double applyLimb(ModelPart upper, ModelPart upperOverlay,
                                    ModelPart lower, ModelPart lowerOverlay,
                                    Vec3 target, Vec3 bendHint, double segmentLength) {
        Vec3 origin = new Vec3(upper.x, upper.y, upper.z);
        BikeRiderIK.Solution solution = BikeRiderIK.solve(
                origin, target, segmentLength, segmentLength, bendHint);
        BikeRiderIK.Angles upperAngles = BikeRiderIK.angles(solution.upperDirection());
        upper.setRotation(upperAngles.pitch(), upperAngles.yaw(), 0.0F);
        copyPartPose(upperOverlay, upper);
        lower.yScale = upper.yScale;
        lowerOverlay.yScale = upper.yScale;
        setLowerPart(lower, solution.joint(), solution.lowerDirection());
        setLowerPart(lowerOverlay, solution.joint(), solution.lowerDirection());
        lower.visible = true;
        lowerOverlay.visible = true;
        return solution.reachableTarget().distanceTo(target);
    }

    @Unique
    private static void setLowerPart(ModelPart part, Vec3 position, Vec3 direction) {
        BikeRiderIK.Angles angles = BikeRiderIK.angles(direction);
        part.setPos((float) position.x, (float) position.y, (float) position.z);
        part.setRotation(angles.pitch(), angles.yaw(), 0.0F);
    }

    @Unique
    private static void copyPartPose(ModelPart target, ModelPart source) {
        target.setPos(source.x, source.y, source.z);
        target.setRotation(source.xRot, source.yRot, source.zRot);
        target.xScale = source.xScale;
        target.yScale = source.yScale;
        target.zScale = source.zScale;
    }

    @Unique
    private static void gurskyBike$resetVanillaLimbScale(PlayerModel model) {
        model.rightArm.yScale = 1.0F;
        model.leftArm.yScale = 1.0F;
        model.rightLeg.yScale = 1.0F;
        model.leftLeg.yScale = 1.0F;
        model.rightSleeve.yScale = 1.0F;
        model.leftSleeve.yScale = 1.0F;
        model.rightPants.yScale = 1.0F;
        model.leftPants.yScale = 1.0F;
    }

    @Unique
    private static BikeModelGeometry.Tube findTube(List<BikeModelGeometry.Tube> tubes, String id) {
        return tubes.stream().filter(tube -> tube.partId().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalStateException("Missing rider IK target: " + id));
    }

    @Unique
    private static Vec3 rotateGrip(BikeModelGeometry geometry, BikeModelGeometry.Tube grip,
                                   BikeAnimationState animation) {
        BikeModelGeometry.Tube headTube = findTube(geometry.frame(), "head_tube");
        BikeModelGeometry.Vec3 axisVector = new BikeModelGeometry.Vec3(
                headTube.end().x() - headTube.start().x(),
                headTube.end().y() - headTube.start().y(),
                headTube.end().z() - headTube.start().z());
        Vec3 axis = new Vec3(axisVector.x(), axisVector.y(), axisVector.z()).normalize();
        Vec3 pivot = new Vec3(0.0D, geometry.steeringPivotY(), geometry.steeringPivotZ());
        Vec3 point = midpoint(grip);
        Vec3 relative = point.subtract(pivot);
        Quaternionf rotation = new Quaternionf().rotationAxis(animation.steeringAngle(),
                (float) axis.x, (float) axis.y, (float) axis.z);
        Vector3f transformed = rotation.transform(new Vector3f(
                (float) relative.x, (float) relative.y, (float) relative.z));
        return pivot.add(transformed.x, transformed.y, transformed.z);
    }

    @Unique
    private static Vec3 rotateCrank(BikeModelGeometry geometry, BikeModelGeometry.Vec3 point,
                                    float crankRotation) {
        double dy = point.y() - geometry.crankPivotY();
        double dz = point.z() - geometry.crankPivotZ();
        double cosine = Math.cos(crankRotation);
        double sine = Math.sin(crankRotation);
        return new Vec3(point.x(),
                geometry.crankPivotY() + dy * cosine - dz * sine,
                geometry.crankPivotZ() + dy * sine + dz * cosine);
    }

    @Unique
    private static Vec3 midpoint(BikeModelGeometry.Tube tube) {
        return new Vec3(
                (tube.start().x() + tube.end().x()) * 0.5D,
                (tube.start().y() + tube.end().y()) * 0.5D,
                (tube.start().z() + tube.end().z()) * 0.5D);
    }

    @Unique
    private static Vec3 bikePointToWorld(Vec3 bikeRenderPosition,
                                         BikeModelGeometry geometry, float bikeRenderYaw,
                                         Vec3 point, BikeAnimationState animation) {
        double pitch = animation.pitchAngle();
        double pitchCos = Math.cos(pitch);
        double pitchSin = Math.sin(pitch);
        double pitchedY = point.y * pitchCos - point.z * pitchSin;
        double pitchedZ = point.y * pitchSin + point.z * pitchCos;

        double lean = animation.leanAngle();
        double leanCos = Math.cos(lean);
        double leanSin = Math.sin(lean);
        double leanedX = point.x * leanCos - pitchedY * leanSin;
        double leanedY = point.x * leanSin + pitchedY * leanCos;

        double centeredZ = pitchedZ - geometry.wheelbase() * 0.5D;
        double yaw = Math.toRadians(bikeRenderYaw);
        double yawCos = Math.cos(yaw);
        double yawSin = Math.sin(yaw);
        double worldX = leanedX * yawCos - centeredZ * yawSin;
        double worldZ = leanedX * yawSin + centeredZ * yawCos;
        return bikeRenderPosition.add(worldX, geometry.wheelRadius() + leanedY, worldZ);
    }

    @Unique
    private static Vec3 worldToPlayerModel(Vec3 riderRenderPosition,
                                           Vec3 worldPosition, float riderRenderBodyYaw) {
        Vec3 modelOrigin = riderRenderPosition.add(0.0D, 1.5D, 0.0D);
        Vec3 delta = worldPosition.subtract(modelOrigin);
        // Use the interpolated body yaw actually applied by PlayerRenderer,
        // not the free camera/head yaw. This keeps both targets and limbs in
        // the rendered rider's local coordinate frame while the bike steers.
        double yaw = Math.toRadians(riderRenderBodyYaw);
        double cosine = Math.cos(yaw);
        double sine = Math.sin(yaw);
        double localX = delta.x * cosine + delta.z * sine;
        double localZ = -delta.x * sine + delta.z * cosine;
        // Minecraft player-model +Z points toward the rider's back, while the bike's
        // model +Z points toward its front. The shared conversion keeps hands and
        // feet on the front side of the rider and is covered by logic verification.
        return BikeRiderIK.toPlayerModelCoordinates(
                localX * 16.0D, -delta.y * 16.0D, localZ * 16.0D);
    }
}
