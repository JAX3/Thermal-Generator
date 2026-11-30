package com.jax3.overhaulgenerators.client;

import com.jax3.overhaulgenerators.OverhaulGenerators;
import com.jax3.overhaulgenerators.block.SteamTurbineBlock;
import com.jax3.overhaulgenerators.blockentity.SteamTurbineBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.jspecify.annotations.Nullable;

/**
 * Draws the Steam Turbine's rotor ({@code models/block/steam_turbine_rotor.json}, eight blades on a copper hub) turning
 * about the turbine's facing axis, centred where its two halves meet, at the angle the block entity keeps from the
 * synced rotor speed. The casing's grille is see-through, so the rotor shows behind it.
 */
public class SteamTurbineRenderer implements BlockEntityRenderer<SteamTurbineBlockEntity, SteamTurbineRenderer.State> {
    public static final StandaloneModelKey<BlockStateModelPart> ROTOR = new StandaloneModelKey<>(() -> OverhaulGenerators.MOD_ID + ":steam_turbine_rotor");

    /** What the renderer needs from the block entity each frame. */
    public static class State extends BlockEntityRenderState {
        float angle;
        Direction facing = Direction.NORTH;
    }

    public static void registerModel(ModelEvent.RegisterStandalone event) {
        event.register(ROTOR, SimpleUnbakedStandaloneModel.simpleModelWrapper(OverhaulGenerators.id("block/steam_turbine_rotor")));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(SteamTurbineBlockEntity turbine, State state, float partialTick, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
        BlockEntityRenderer.super.extractRenderState(turbine, state, partialTick, camera, crumbling);
        state.angle = turbine.rotorAngle(partialTick);
        state.facing = turbine.getBlockState().getValue(SteamTurbineBlock.FACING);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        BlockStateModelPart rotor = Minecraft.getInstance().getModelManager().getStandaloneModel(ROTOR);
        if (rotor == null) return;
        pose.pushPose();
        // Turn the model to face the way the turbine does (as its blockstate does), about the block's centre.
        pose.translate(0.5F, 0F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-state.facing.toYRot() + 180F));
        pose.translate(-0.5F, 0F, -0.5F);
        // Spin the rotor about its axle: (8, 16, 5) in the model, pointing out of the front.
        pose.translate(0.5F, 1F, 5F / 16F);
        pose.mulPose(Axis.ZP.rotationDegrees(state.angle));
        pose.translate(-0.5F, -1F, -5F / 16F);
        collector.submitBlockModel(pose, RenderTypes.solidMovingBlock(), List.of(rotor), new int[0], state.lightCoords, OverlayTexture.NO_OVERLAY, 0);
        pose.popPose();
    }

    /** The rotor reaches into the upper half. */
    @Override
    public AABB getRenderBoundingBox(SteamTurbineBlockEntity turbine) {
        return new AABB(turbine.getBlockPos()).expandTowards(0, 1, 0);
    }
}
