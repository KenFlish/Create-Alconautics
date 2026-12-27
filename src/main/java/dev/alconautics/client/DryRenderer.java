package dev.alconautics.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.alconautics.DryBE;
import dev.alconautics.DryChamberBlock;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.ItemDisplayContext;

/** The synchronized inventory is visible through the supplied glass jar model. */
public final class DryRenderer implements BlockEntityRenderer<DryBE> {
    private final ItemRenderer items;
    public DryRenderer(BlockEntityRendererProvider.Context context) { items=context.getItemRenderer(); }
    @Override public void render(DryBE jar,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        var stack=jar.displayedHerb();
        if (stack.isEmpty()) return;
        pose.pushPose();
        boolean inline=jar.getBlockState().getValue(DryChamberBlock.INLINE);
        pose.translate(.5,inline?.5:.38,.5);
        if (jar.getBlockState().getValue(dev.alconautics.MachineBlock.FACING).getAxis()==net.minecraft.core.Direction.Axis.Z)
            pose.mulPose(Axis.YP.rotationDegrees(90));
        float size=inline?.44f:.48f;
        pose.scale(size,size,.025f);
        items.renderStatic(stack,ItemDisplayContext.FIXED,light,overlay,pose,buffers,jar.getLevel(),0);
        pose.popPose();
    }
}
