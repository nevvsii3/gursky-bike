package dev.gursky.bike.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.gursky.bike.client.GurskyBikeClient;
import dev.gursky.bike.client.model.BikeAnimationState;
import dev.gursky.bike.client.model.BikeMeshBuilder;
import dev.gursky.bike.client.model.BikeModelGeometry;
import dev.gursky.bike.entity.BikeEntity;
import dev.gursky.bike.entity.BikeEntityTypes;
import dev.gursky.bike.physics.BikePart;
import dev.gursky.bike.physics.BikeDamageVisualProfile;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.joml.Quaternionf;

/**
 * First in-world renderer for the procedural bicycle meshes.
 *
 * Geometry is submitted through Minecraft's 26.4 render-state pipeline.
 * The white texture lets per-vertex colors define the frame and component
 * finishes while keeping the mesh independent from texture atlases.
 */
public final class BikeEntityRenderer extends EntityRenderer<BikeEntity, BikeEntityRenderer.State> {
    private static final Identifier WHITE_TEXTURE =
            Identifier.fromNamespaceAndPath("gursky_bike", "textures/entity/bike_white.png");
    // Frame paint is supplied by dedicated opaque textures, not vertex tinting.
    // This makes the black BMX / blue Dirt Jump finish independent of shader
    // vertex-colour channel conventions used by different Minecraft pipelines.
    private static final RenderType RENDER_TYPE = RenderTypes.entitySolid(WHITE_TEXTURE);
    private static final RenderType BMX_FRAME_RENDER_TYPE = RenderTypes.entitySolid(
            Identifier.fromNamespaceAndPath("gursky_bike", "textures/entity/frame_bmx_black.png"));
    private static final RenderType DJ_FRAME_RENDER_TYPE = RenderTypes.entitySolid(
            Identifier.fromNamespaceAndPath("gursky_bike", "textures/entity/frame_dirt_jump_blue.png"));
    private static final RenderType TIRE_RENDER_TYPE = RenderTypes.entitySolid(
            Identifier.fromNamespaceAndPath("gursky_bike", "textures/entity/tire_black.png"));
    private static final RenderType SADDLE_RENDER_TYPE = RenderTypes.entitySolid(
            Identifier.fromNamespaceAndPath("gursky_bike", "textures/entity/saddle_black.png"));
    private static final RenderType GRIP_RENDER_TYPE = RenderTypes.entitySolid(
            Identifier.fromNamespaceAndPath("gursky_bike", "textures/entity/grip_black.png"));
    private static final RenderType METAL_RENDER_TYPE = RenderTypes.entitySolid(
            Identifier.fromNamespaceAndPath("gursky_bike", "textures/entity/brushed_metal.png"));
    private static boolean smokeBmxRenderLogged;
    private static boolean smokeDirtJumpRenderLogged;
    private static boolean smokeMaterialResourcesLogged;

    private static final BikeModelGeometry BMX = BikeModelGeometry.bmx();
    private static final BikeModelGeometry DIRT_JUMP = BikeModelGeometry.dirtJump();

    private static final BikeMeshBuilder.Mesh BMX_FRAME = BikeMeshBuilder.buildFrame(BMX);
    private static final BikeMeshBuilder.Mesh BMX_FRAME_DETAILS = BikeMeshBuilder.buildFrameDetails(BMX);
    private static final BikeMeshBuilder.Mesh BMX_BRAKE_CABLES = BikeMeshBuilder.buildBrakeCables(BMX);
    private static final BikeMeshBuilder.Mesh BMX_SADDLE = BikeMeshBuilder.buildSaddle(BMX);
    private static final BikeMeshBuilder.Mesh BMX_SADDLE_RAILS = BikeMeshBuilder.buildSaddleRails(BMX);
    private static final BikeMeshBuilder.Mesh BMX_FORK = BikeMeshBuilder.buildFork(BMX);
    private static final BikeMeshBuilder.Mesh BMX_PEGS = BikeMeshBuilder.buildPegs(BMX);
    private static final BikeMeshBuilder.Mesh BMX_COCKPIT = BikeMeshBuilder.buildCockpit(BMX);
    private static final BikeMeshBuilder.Mesh BMX_GRIPS = BikeMeshBuilder.buildGrips(BMX);
    private static final BikeMeshBuilder.Mesh BMX_DRIVETRAIN = BikeMeshBuilder.buildDrivetrain(BMX);
    private static final BikeMeshBuilder.Mesh BMX_PEDALS = BikeMeshBuilder.buildPedals(BMX);
    private static final BikeMeshBuilder.Mesh BMX_CHAIN = BikeMeshBuilder.buildChain(BMX);
    private static final BikeMeshBuilder.Mesh BMX_FRONT_WHEEL = BikeMeshBuilder.buildWheel(BMX.frontWheel());
    private static final BikeMeshBuilder.Mesh BMX_FRONT_SPOKES = BikeMeshBuilder.buildWheelStructure(BMX.frontWheel());
    private static final BikeMeshBuilder.Mesh BMX_REAR_SPOKES = BikeMeshBuilder.buildWheelStructure(BMX.rearWheel());
    private static final BikeMeshBuilder.Mesh BMX_REAR_WHEEL = BikeMeshBuilder.buildWheel(BMX.rearWheel());
    private static final BikeMeshBuilder.Mesh BMX_FRONT_RIM = BikeMeshBuilder.buildWheelRims(BMX.frontWheel());
    private static final BikeMeshBuilder.Mesh BMX_REAR_RIM = BikeMeshBuilder.buildWheelRims(BMX.rearWheel());
    private static final BikeMeshBuilder.Mesh BMX_FRONT_ROTOR = BikeMeshBuilder.buildBrakeRotor(BMX.frontWheel());
    private static final BikeMeshBuilder.Mesh BMX_REAR_ROTOR = BikeMeshBuilder.buildBrakeRotor(BMX.rearWheel());
    private static final BikeMeshBuilder.Mesh BMX_FRONT_CALIPER = BikeMeshBuilder.buildBrakeCaliper(BMX.frontWheel());
    private static final BikeMeshBuilder.Mesh BMX_REAR_CALIPER = BikeMeshBuilder.buildBrakeCaliper(BMX.rearWheel());

    private static final BikeMeshBuilder.Mesh DJ_FRAME = BikeMeshBuilder.buildFrame(DIRT_JUMP);
    private static final BikeMeshBuilder.Mesh DJ_FRAME_DETAILS = BikeMeshBuilder.buildFrameDetails(DIRT_JUMP);
    private static final BikeMeshBuilder.Mesh DJ_BRAKE_CABLES = BikeMeshBuilder.buildBrakeCables(DIRT_JUMP);
    private static final BikeMeshBuilder.Mesh DJ_SADDLE = BikeMeshBuilder.buildSaddle(DIRT_JUMP);
    private static final BikeMeshBuilder.Mesh DJ_SADDLE_RAILS = BikeMeshBuilder.buildSaddleRails(DIRT_JUMP);
    private static final BikeMeshBuilder.Mesh DJ_FORK = BikeMeshBuilder.buildFork(DIRT_JUMP);
    private static final BikeMeshBuilder.Mesh DJ_FORK_STANCHIONS = BikeMeshBuilder.buildForkStanchions(DIRT_JUMP);
    private static final BikeMeshBuilder.Mesh DJ_COCKPIT = BikeMeshBuilder.buildCockpit(DIRT_JUMP);
    private static final BikeMeshBuilder.Mesh DJ_GRIPS = BikeMeshBuilder.buildGrips(DIRT_JUMP);
    private static final BikeMeshBuilder.Mesh DJ_DRIVETRAIN = BikeMeshBuilder.buildDrivetrain(DIRT_JUMP);
    private static final BikeMeshBuilder.Mesh DJ_PEDALS = BikeMeshBuilder.buildPedals(DIRT_JUMP);
    private static final BikeMeshBuilder.Mesh DJ_CHAIN = BikeMeshBuilder.buildChain(DIRT_JUMP);
    private static final BikeMeshBuilder.Mesh DJ_FRONT_WHEEL = BikeMeshBuilder.buildWheel(DIRT_JUMP.frontWheel());
    private static final BikeMeshBuilder.Mesh DJ_FRONT_SPOKES = BikeMeshBuilder.buildWheelStructure(DIRT_JUMP.frontWheel());
    private static final BikeMeshBuilder.Mesh DJ_REAR_SPOKES = BikeMeshBuilder.buildWheelStructure(DIRT_JUMP.rearWheel());
    private static final BikeMeshBuilder.Mesh DJ_REAR_WHEEL = BikeMeshBuilder.buildWheel(DIRT_JUMP.rearWheel());
    private static final BikeMeshBuilder.Mesh DJ_FRONT_RIM = BikeMeshBuilder.buildWheelRims(DIRT_JUMP.frontWheel());
    private static final BikeMeshBuilder.Mesh DJ_REAR_RIM = BikeMeshBuilder.buildWheelRims(DIRT_JUMP.rearWheel());
    private static final BikeMeshBuilder.Mesh DJ_FRONT_ROTOR = BikeMeshBuilder.buildBrakeRotor(DIRT_JUMP.frontWheel());
    private static final BikeMeshBuilder.Mesh DJ_REAR_ROTOR = BikeMeshBuilder.buildBrakeRotor(DIRT_JUMP.rearWheel());
    private static final BikeMeshBuilder.Mesh DJ_FRONT_CALIPER = BikeMeshBuilder.buildBrakeCaliper(DIRT_JUMP.frontWheel());
    private static final BikeMeshBuilder.Mesh DJ_REAR_CALIPER = BikeMeshBuilder.buildBrakeCaliper(DIRT_JUMP.rearWheel());

    // Reuse immutable mesh groups instead of allocating mesh arrays for every
    // bike on every render frame. This also reduces custom-geometry submissions.
    private static final BikeMeshBuilder.Mesh[] BMX_STATIC_FRAME_GROUP =
            {BMX_CHAIN, BMX_REAR_CALIPER};
    private static final BikeMeshBuilder.Mesh[] DJ_STATIC_FRAME_GROUP =
            {DJ_CHAIN, DJ_REAR_CALIPER};
    private static final BikeMeshBuilder.Mesh[] BMX_STEERING_GROUP =
            {BMX_COCKPIT, BMX_FRONT_CALIPER};
    private static final BikeMeshBuilder.Mesh[] DJ_STEERING_GROUP =
            {DJ_COCKPIT, DJ_FRONT_CALIPER};
    private static final BikeMeshBuilder.Mesh[] BMX_DRIVETRAIN_GROUP = {BMX_DRIVETRAIN, BMX_PEDALS};
    private static final BikeMeshBuilder.Mesh[] DJ_DRIVETRAIN_GROUP = {DJ_DRIVETRAIN, DJ_PEDALS};
    private static final BikeMeshBuilder.Mesh[] BMX_GRIP_GROUP = {BMX_GRIPS};
    private static final BikeMeshBuilder.Mesh[] DJ_GRIP_GROUP = {DJ_GRIPS};
    private static final BikeMeshBuilder.Mesh[] BMX_FRONT_WHEEL_GROUP =
            {BMX_FRONT_SPOKES, BMX_FRONT_RIM, BMX_FRONT_ROTOR};
    private static final BikeMeshBuilder.Mesh[] DJ_FRONT_WHEEL_GROUP =
            {DJ_FRONT_SPOKES, DJ_FRONT_RIM, DJ_FRONT_ROTOR};
    private static final BikeMeshBuilder.Mesh[] BMX_REAR_WHEEL_GROUP =
            {BMX_REAR_SPOKES, BMX_REAR_RIM, BMX_REAR_ROTOR};
    private static final BikeMeshBuilder.Mesh[] DJ_REAR_WHEEL_GROUP =
            {DJ_REAR_SPOKES, DJ_REAR_RIM, DJ_REAR_ROTOR};

    private static final int BMX_FRAME_COLOR = 0xFF080A0F;
    private static final int BMX_ACCENT_COLOR = 0xFF394554;
    private static final int DIRT_JUMP_FRAME_COLOR = 0xFF0756D8;
    private static final int DIRT_JUMP_ACCENT_COLOR = 0xFF59B7FF;
    private static final int METAL_COLOR = 0xFFD8E0E8;
    private static final int ROTOR_COLOR = 0xFF69727B;
    private static final int CALIPER_COLOR = 0xFF30343A;
    private static final int TIRE_COLOR = 0xFF111318;

    /** True after the smoke scene has submitted both bike variants to the render pipeline. */
    public static boolean smokeVisualReady() {
        return smokeBmxRenderLogged && smokeDirtJumpRenderLogged;
    }

    public BikeEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.45F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(BikeEntity entity, State state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        boolean dirtJump = entity.getType() == BikeEntityTypes.DIRT_JUMP;
        BikeModelGeometry geometry = dirtJump ? DIRT_JUMP : BMX;
        state.dirtJump = dirtJump;
        // Entity tracking updates arrive in discrete server ticks. Interpolate
        // yaw here instead of rendering the newest raw angle, otherwise turns
        // visibly snap even while position interpolation is active.
        float yawDeltaForRender = entity.getYRot() - entity.yRotO;
        yawDeltaForRender %= 360.0F;
        if (yawDeltaForRender > 180.0F) yawDeltaForRender -= 360.0F;
        if (yawDeltaForRender < -180.0F) yawDeltaForRender += 360.0F;
        float renderAlpha = clamp(partialTicks, 0.0F, 1.0F);
        state.yaw = entity.yRotO + yawDeltaForRender * renderAlpha;
        state.wheelbase = geometry.wheelbase();
        state.wheelRadius = geometry.wheelRadius();
        BikeModelGeometry.Tube headTube = findTube(geometry, "head_tube");
        BikeModelGeometry.Tube crankSpindle = findTube(geometry, "crank_spindle");
        state.steeringPivotY = geometry.steeringPivotY();
        state.steeringPivotZ = geometry.steeringPivotZ();
        float axisX = headTube.end().x() - headTube.start().x();
        float axisY = headTube.end().y() - headTube.start().y();
        float axisZ = headTube.end().z() - headTube.start().z();
        float axisLength = (float) Math.sqrt(axisX * axisX + axisY * axisY + axisZ * axisZ);
        state.steeringAxisX = axisX / axisLength;
        state.steeringAxisY = axisY / axisLength;
        state.steeringAxisZ = axisZ / axisLength;
        state.crankPivotY = geometry.crankPivotY();
        state.crankPivotZ = geometry.crankPivotZ();
        state.frontWheelZ = geometry.frontWheelPivotZ();
        state.rearWheelZ = geometry.rearWheelPivotZ();
        state.frontWheelY = geometry.frontWheel().center().y();
        state.rearWheelY = geometry.rearWheel().center().y();

        BikeAnimationState animation = BikeAnimationState.REST;
        if (net.minecraft.client.Minecraft.getInstance().player != null
                && net.minecraft.client.Minecraft.getInstance().player.getVehicle() == entity) {
            BikeAnimationState localAnimation = GurskyBikeClient.getInterpolatedAnimationState(partialTicks);
            // Pitch is server-authoritative because it also moves the passenger
            // anchor. Render that same interpolated pitch so the chassis and
            // seated rider never use two different manual/wheelie angles.
            float interpolatedPitch = entity.xRotO
                    + (entity.getXRot() - entity.xRotO) * renderAlpha;
            animation = new BikeAnimationState(
                    localAnimation.frontWheelRotation(), localAnimation.rearWheelRotation(),
                    localAnimation.crankRotation(), localAnimation.steeringAngle(),
                    localAnimation.leanAngle(), (float) Math.toRadians(interpolatedPitch)
            );
        } else {
            animation = BikeAnimationState.fromRemoteBike(entity, renderAlpha);
        }

        state.frontWheelRotation = animation.frontWheelRotation();
        state.rearWheelRotation = animation.rearWheelRotation();
        state.crankRotation = animation.crankRotation();
        state.steeringAngle = animation.steeringAngle();
        state.leanAngle = animation.leanAngle();
        state.pitchAngle = animation.pitchAngle();

        BikeDamageVisualProfile frameDamage = entity.getPartDamageVisualProfile(BikePart.FRAME);
        BikeDamageVisualProfile wheelDamage = entity.getPartDamageVisualProfile(BikePart.WHEELS);
        BikeDamageVisualProfile forkDamage = entity.getPartDamageVisualProfile(BikePart.FORK);
        state.frameWear = Math.max(frameDamage.surfaceWear(), frameDamage.grime());
        state.wheelWear = wheelDamage.surfaceWear();
        state.wheelWobble = wheelDamage.wheelWobble();
        state.forkDeformation = forkDamage.deformation();
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector,
                       net.minecraft.client.renderer.state.level.CameraRenderState camera) {
        super.submit(state, poseStack, collector, camera);
        if (Boolean.getBoolean("gursky_bike.smokeTest") && !smokeMaterialResourcesLogged) {
            smokeMaterialResourcesLogged = true;
            var resources = net.minecraft.client.Minecraft.getInstance().getResourceManager();
            String[] texturePaths = {
                    "textures/entity/bike_white.png",
                    "textures/entity/frame_bmx_black.png",
                    "textures/entity/frame_dirt_jump_blue.png",
                    "textures/entity/tire_black.png",
                    "textures/entity/saddle_black.png",
                    "textures/entity/grip_black.png",
                    "textures/entity/brushed_metal.png",
                    "textures/item/bike_icon.png",
                    "textures/item/dirt_jump_icon.png"
            };
            boolean allLoaded = true;
            for (String texturePath : texturePaths) {
                Identifier textureId = Identifier.fromNamespaceAndPath("gursky_bike", texturePath);
                boolean loaded = resources.getResource(textureId).isPresent();
                allLoaded &= loaded;
                if (!loaded) {
                    dev.gursky.bike.GurskyBike.LOGGER.error(
                            "GURSKY_BIKE_SMOKE_MATERIAL_TEXTURE_MISSING {}", textureId);
                }
            }
            if (allLoaded) {
                dev.gursky.bike.GurskyBike.LOGGER.info(
                        "GURSKY_BIKE_SMOKE_ALL_NINE_MATERIAL_TEXTURES_LOADED");
            }
        }
        if (Boolean.getBoolean("gursky_bike.smokeTest")) {
            if (state.dirtJump && !smokeDirtJumpRenderLogged) {
                smokeDirtJumpRenderLogged = true;
                dev.gursky.bike.GurskyBike.LOGGER.info(
                        "GURSKY_BIKE_SMOKE_DIRT_JUMP_RENDERED_BLUE frameColor={}",
                        String.format("0x%08X", DIRT_JUMP_FRAME_COLOR));
            } else if (!state.dirtJump && !smokeBmxRenderLogged) {
                smokeBmxRenderLogged = true;
                dev.gursky.bike.GurskyBike.LOGGER.info(
                        "GURSKY_BIKE_SMOKE_BMX_RENDERED_BLACK frameColor={}",
                        String.format("0x%08X", BMX_FRAME_COLOR));
            }
        }

        int frameColor = state.dirtJump ? DIRT_JUMP_FRAME_COLOR : BMX_FRAME_COLOR;

        poseStack.pushPose();
        // Rotate the complete bicycle around the entity's center first, then
        // apply the rear-axle model-origin offset in bike-local space. Applying
        // the Z offset before yaw leaves the wheelbase center behind during turns.
        poseStack.translate(0.0F, state.wheelRadius, 0.0F);
        poseStack.rotateDegrees(Axis.YP, -state.yaw);
        poseStack.translate(0.0F, 0.0F, -state.wheelbase * 0.5F);
        poseStack.rotate(Axis.ZP, state.leanAngle);
        poseStack.rotate(Axis.XP, state.pitchAngle);

        // Paint the main frame from a dedicated opaque texture. This is the
        // actual in-world frame material; vertex tinting is used only for details.
        // Apply the material colour as a vertex tint as well as a texture.
        // This is intentional redundancy: if a resource-pack/shader path ever
        // substitutes the paint map, the frame still cannot become red/white.
        submitMesh(state.dirtJump ? DJ_FRAME : BMX_FRAME,
                poseStack, collector, state.lightCoords, frameColor,
                state.dirtJump ? DJ_FRAME_RENDER_TYPE : BMX_FRAME_RENDER_TYPE);
        // Chain, rear caliper and saddle retain independent metal/rubber finishes.
        submitMeshes(state.dirtJump ? DJ_STATIC_FRAME_GROUP : BMX_STATIC_FRAME_GROUP,
                0xFF858D96, CALIPER_COLOR, 0, 0,
                poseStack, collector, state.lightCoords);
        submitMesh(state.dirtJump ? DJ_SADDLE : BMX_SADDLE,
                poseStack, collector, state.lightCoords, 0xFFFFFFFF, SADDLE_RENDER_TYPE);
        submitMesh(state.dirtJump ? DJ_SADDLE_RAILS : BMX_SADDLE_RAILS,
                poseStack, collector, state.lightCoords, 0xFF9AA3AD, METAL_RENDER_TYPE);
        if (!state.dirtJump) {
            submitMesh(BMX_PEGS, poseStack, collector, state.lightCoords, METAL_COLOR, METAL_RENDER_TYPE);
        }
        // Headset cups, seat clamp and subtle painted tube pinstripes use
        // their own finish so the frame reads as a complete assembled bike.
        submitMesh(state.dirtJump ? DJ_FRAME_DETAILS : BMX_FRAME_DETAILS,
                poseStack, collector, state.lightCoords,
                weatherColor(state.dirtJump ? DIRT_JUMP_ACCENT_COLOR : BMX_ACCENT_COLOR,
                        state.frameWear * 0.35F));
        submitMesh(state.dirtJump ? DJ_BRAKE_CABLES : BMX_BRAKE_CABLES,
                poseStack, collector, state.lightCoords, 0xFF101317);

        // Build the steering quaternion once and reuse it for both the
        // cockpit and front wheel. This avoids per-bike per-frame matrix churn.
        Quaternionf steeringRotation = new Quaternionf().rotationAxis(
                state.steeringAngle, state.steeringAxisX, state.steeringAxisY, state.steeringAxisZ);
        // The fork and cockpit pivot together around the steering axis.
        poseStack.pushPose();
        poseStack.translate(0.0F, state.steeringPivotY, state.steeringPivotZ);
        poseStack.rotate(steeringRotation);
        poseStack.translate(0.0F, -state.steeringPivotY, -state.steeringPivotZ);
        poseStack.translate(0.0F, 0.0F, -state.forkDeformation * 0.018F);
        // Fork, cockpit, and front caliper move together as one assembly.
        // The Dirt Jump gets a blue fork to carry its paint identity through
        // the complete front triangle; BMX hardware stays black/graphite.
        int forkColor = state.dirtJump ? 0xFF0756D8 : 0xFF090B10;
        int cockpitColor = 0xFF252B33;
        submitMesh(state.dirtJump ? DJ_FORK : BMX_FORK,
                poseStack, collector, state.lightCoords,
                weatherColor(forkColor, state.forkDeformation * 0.18F),
                state.dirtJump ? DJ_FRAME_RENDER_TYPE : BMX_FRAME_RENDER_TYPE);
        submitMeshes(state.dirtJump ? DJ_STEERING_GROUP : BMX_STEERING_GROUP,
                cockpitColor, CALIPER_COLOR, 0, 0,
                poseStack, collector, state.lightCoords);
        if (state.dirtJump) {
            submitMesh(DJ_FORK_STANCHIONS, poseStack, collector, state.lightCoords,
                    METAL_COLOR, METAL_RENDER_TYPE);
        }
        // Textured rubber sleeves stay separate from the painted cockpit.
        submitMesh(state.dirtJump ? DJ_GRIPS : BMX_GRIPS,
                poseStack, collector, state.lightCoords, 0xFFFFFFFF, GRIP_RENDER_TYPE);
        poseStack.popPose();

        // Crank arms rotate around the bottom bracket (model-space pivot).
        poseStack.pushPose();
        poseStack.translate(0.0F, state.crankPivotY, state.crankPivotZ);
        poseStack.rotate(Axis.XP, state.crankRotation);
        poseStack.translate(0.0F, -state.crankPivotY, -state.crankPivotZ);
        submitMeshes(state.dirtJump ? DJ_DRIVETRAIN_GROUP : BMX_DRIVETRAIN_GROUP,
                METAL_COLOR, 0xFF17191D, 0, 0, poseStack, collector, state.lightCoords);
        poseStack.popPose();

        // Wheels spin around their X-axis hubs; the front assembly also follows fork steering.
        poseStack.pushPose();
        // Use the exact same inclined steering-axis quaternion as the fork and cockpit.
        // Rotating only the wheel around its own hub leaves it detached from the
        // fork as the handlebar turns, creating a visible gap at larger angles.
        poseStack.translate(0.0F, state.steeringPivotY, state.steeringPivotZ);
        poseStack.rotate(steeringRotation);
        poseStack.translate(0.0F, -state.steeringPivotY, -state.steeringPivotZ);
        poseStack.translate(0.0F, 0.0F, -state.forkDeformation * 0.018F);
        poseStack.translate(wheelWobbleOffset(state.frontWheelRotation, state.wheelWobble),
                state.frontWheelY, state.frontWheelZ);
        poseStack.rotate(Axis.XP, state.frontWheelRotation);
        poseStack.translate(0.0F, -state.frontWheelY, -state.frontWheelZ);
        submitMesh(state.dirtJump ? DJ_FRONT_WHEEL : BMX_FRONT_WHEEL,
                poseStack, collector, state.lightCoords,
                weatherColor(0xFFFFFFFF, state.wheelWear), TIRE_RENDER_TYPE);
        submitMeshes(state.dirtJump ? DJ_FRONT_WHEEL_GROUP : BMX_FRONT_WHEEL_GROUP,
                METAL_COLOR, METAL_COLOR, ROTOR_COLOR, 0,
                poseStack, collector, state.lightCoords, METAL_RENDER_TYPE);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.translate(wheelWobbleOffset(state.rearWheelRotation, state.wheelWobble), state.rearWheelY, state.rearWheelZ);
        poseStack.rotate(Axis.XP, state.rearWheelRotation);
        poseStack.translate(0.0F, -state.rearWheelY, -state.rearWheelZ);
        submitMesh(state.dirtJump ? DJ_REAR_WHEEL : BMX_REAR_WHEEL,
                poseStack, collector, state.lightCoords,
                weatherColor(0xFFFFFFFF, state.wheelWear), TIRE_RENDER_TYPE);
        submitMeshes(state.dirtJump ? DJ_REAR_WHEEL_GROUP : BMX_REAR_WHEEL_GROUP,
                METAL_COLOR, METAL_COLOR, ROTOR_COLOR, 0,
                poseStack, collector, state.lightCoords, METAL_RENDER_TYPE);
        poseStack.popPose();

        poseStack.popPose();
    }

    private static BikeModelGeometry.Tube findTube(BikeModelGeometry geometry, String partId) {
        for (BikeModelGeometry.Tube tube : geometry.frame()) {
            if (tube.partId().equals(partId)) return tube;
        }
        for (BikeModelGeometry.Tube tube : geometry.drivetrain()) {
            if (tube.partId().equals(partId)) return tube;
        }
        throw new IllegalArgumentException("Bike geometry is missing part: " + partId);
    }

    private static float midpointY(BikeModelGeometry.Tube tube) {
        return (tube.start().y() + tube.end().y()) * 0.5F;
    }

    private static float midpointZ(BikeModelGeometry.Tube tube) {
        return (tube.start().z() + tube.end().z()) * 0.5F;
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static float wheelWobbleOffset(float rotation, float intensity) {
        return (float) Math.sin(rotation * 2.0F) * intensity * 0.018F;
    }

    private static int weatherColor(int color, float wear) {
        float amount = Math.max(0.0F, Math.min(1.0F, wear)) * 0.38F;
        int red = (color >> 16) & 0xFF;
        int green = (color >> 8) & 0xFF;
        int blue = color & 0xFF;
        red = Math.round(red * (1.0F - amount));
        green = Math.round(green * (1.0F - amount));
        blue = Math.round(blue * (1.0F - amount));
        return (color & 0xFF000000) | (red << 16) | (green << 8) | blue;
    }

    private static void submitMesh(BikeMeshBuilder.Mesh mesh, PoseStack poseStack,
                                   SubmitNodeCollector collector, int light, int color) {
        submitMesh(mesh, poseStack, collector, light, color, RENDER_TYPE);
    }

    private static void submitMesh(BikeMeshBuilder.Mesh mesh, PoseStack poseStack,
                                   SubmitNodeCollector collector, int light, int color,
                                   RenderType renderType) {
        collector.submitCustomGeometry(poseStack, renderType, (ignoredPose, buffer) -> {
            for (BikeMeshBuilder.Triangle triangle : mesh.triangles()) {
                putVertex(buffer, ignoredPose, triangle.a(), light, color);
                putVertex(buffer, ignoredPose, triangle.b(), light, color);
                putVertex(buffer, ignoredPose, triangle.c(), light, color);
            }
        });
    }

    /**
     * Submit several material groups in one custom-geometry node. This keeps
     * per-part colors while avoiding five collector submissions for each wheel.
     */
    private static void submitMeshes(BikeMeshBuilder.Mesh[] meshes,
                                     int color0, int color1, int color2, int color3,
                                     PoseStack poseStack, SubmitNodeCollector collector, int light) {
        submitMeshes(meshes, color0, color1, color2, color3,
                poseStack, collector, light, RENDER_TYPE);
    }

    private static void submitMeshes(BikeMeshBuilder.Mesh[] meshes,
                                     int color0, int color1, int color2, int color3,
                                     PoseStack poseStack, SubmitNodeCollector collector, int light,
                                     RenderType renderType) {
        if (meshes.length > 4) {
            throw new IllegalArgumentException("Bike render groups support at most four materials");
        }
        collector.submitCustomGeometry(poseStack, renderType, (ignoredPose, buffer) -> {
            for (int i = 0; i < meshes.length; i++) {
                int color = switch (i) {
                    case 0 -> color0;
                    case 1 -> color1;
                    case 2 -> color2;
                    case 3 -> color3;
                    default -> throw new IllegalStateException("Unexpected bike material index " + i);
                };
                for (BikeMeshBuilder.Triangle triangle : meshes[i].triangles()) {
                    putVertex(buffer, ignoredPose, triangle.a(), light, color);
                    putVertex(buffer, ignoredPose, triangle.b(), light, color);
                    putVertex(buffer, ignoredPose, triangle.c(), light, color);
                }
            }
        });
    }

    private static void putVertex(VertexConsumer buffer, PoseStack.Pose pose,
                                  BikeMeshBuilder.Vertex vertex, int light, int color) {
        // Pass explicit RGBA channels. Packed integer overloads differ in
        // channel conventions across render APIs and can turn a blue frame red.
        buffer.addVertex(pose, vertex.x(), vertex.y(), vertex.z())
                .setColor((color >>> 16) & 0xFF, (color >>> 8) & 0xFF,
                        color & 0xFF, (color >>> 24) & 0xFF)
                .setUv(clamp((vertex.z() + 0.95F) / 1.90F, 0.0F, 1.0F),
                        clamp((vertex.y() + 0.40F) / 1.55F, 0.0F, 1.0F))
                .setOverlay(0)
                .setLight(light)
                .setNormal(pose, vertex.normalX(), vertex.normalY(), vertex.normalZ());
    }

    public static final class State extends EntityRenderState {
        private boolean dirtJump;
        private float yaw;
        private float wheelbase;
        private float wheelRadius;
        private float steeringPivotY;
        private float steeringPivotZ;
        private float steeringAxisX;
        private float steeringAxisY;
        private float steeringAxisZ;
        private float crankPivotY;
        private float crankPivotZ;
        private float frontWheelZ;
        private float rearWheelZ;
        private float frontWheelY;
        private float rearWheelY;
        private float frontWheelRotation;
        private float rearWheelRotation;
        private float crankRotation;
        private float steeringAngle;
        private float leanAngle;
        private float pitchAngle;
        private float frameWear;
        private float wheelWear;
        private float wheelWobble;
        private float forkDeformation;
    }
}
