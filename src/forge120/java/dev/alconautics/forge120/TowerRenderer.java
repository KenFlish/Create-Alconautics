package dev.alconautics.forge120;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import net.minecraft.core.Direction;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

public final class TowerRenderer implements BlockEntityRenderer<Distillery> {
    public TowerRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public void render(Distillery tower,float partialTick,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        var state = tower.getBlockState();
        if (!state.is(Alconautics.TOWER.get()) || tower.getLevel() == null) return;
        var root = tower.controller();
        var pos = tower.getBlockPos();
        var base = tower.origin();
        int size = tower.size();
        int x = pos.getX() - base.getX();
        int z = pos.getZ() - base.getZ();
        if (root == null || pos.getY() != base.getY() || !state.is(Alconautics.TOWER.get())) return;
        pose.pushPose();
        int center = (size - 1) / 2;
        double offset = size / 2.0 - center;
        float fraction = root.pressure();
        var buffer = buffers.getBuffer(RenderType.cutout());
        if (z == center && x == size - 1) gauge(tower, pose, buffer, light, fraction, Direction.EAST, .5, offset);
        if (z == center && x == 0) gauge(tower, pose, buffer, light, fraction, Direction.WEST, .5, offset);
        if (x == center && z == size - 1) gauge(tower, pose, buffer, light, fraction, Direction.SOUTH, offset, .5);
        if (x == center && z == 0) gauge(tower, pose, buffer, light, fraction, Direction.NORTH, offset, .5);
        pose.popPose();
    }

    private static void gauge(Distillery tower, PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer target,
            int light, float fraction, Direction facing, double x, double z) {
        float angle = switch (facing) {
            case NORTH -> 90;
            case WEST -> 180;
            case SOUTH -> 270;
            default -> 0;
        };
        pose.pushPose();
        pose.translate(x,.50,z);
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        // Create mounts the unscaled gauge three eighths of a block inward from the edge.
        pose.translate(.5 - .375,0,0);
        pose.translate(-.5,-.5,-.5);
        var state = tower.getBlockState();
        CachedBuffers.partial(AllPartialModels.BOILER_GAUGE,state).light(light).renderInto(pose,target);
        // The axle of Create's gauge is two model pixels below the block center.
        pose.translate(0,.375,.5);
        pose.mulPose(Axis.XP.rotationDegrees(90 - 145 * fraction));
        pose.translate(0,-.375,-.5);
        CachedBuffers.partial(AllPartialModels.BOILER_GAUGE_DIAL,state).light(light).renderInto(pose,target);
        pose.popPose();
    }
}
