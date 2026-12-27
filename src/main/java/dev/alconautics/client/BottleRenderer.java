package dev.alconautics.client;

import dev.alconautics.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.*;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;

public final class BottleRenderer implements BlockEntityRenderer<BottleBE> {
    public static final ModelResourceLocation SINGLE=model("moonshine_display_bottle");
    private static ModelResourceLocation model(String name) { return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Alconautics.ID,"block/"+name)); }
    public static ModelResourceLocation displayModel(net.minecraft.world.item.Item item) {
        return item instanceof TinctureItem tincture?TinctureRenderer.model(tincture.kind):SINGLE;
    }

    public BottleRenderer(BlockEntityRendererProvider.Context context) {}
    @Override public void render(BottleBE bottles,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        if(bottles.getBlockState().getBlock() instanceof TinctureBlock) { TinctureRenderer.render(bottles,partial,pose,buffers,light,overlay);return; }
        var inventory=bottles.getInventory();
        int count=inventory.get(0).isEmpty()?0:inventory.get(1).isEmpty()?1:2;
        if(count==0) return;
        var mc=Minecraft.getInstance();var state=bottles.getBlockState();
        float angle=switch(state.getValue(BottleBlock.FACING)) {case EAST -> 90;case SOUTH -> 180;case WEST -> 270;default -> 0;};
        pose.pushPose();pose.translate(0,.002,0);pose.translate(.5,0,.5);pose.mulPose(Axis.YP.rotationDegrees(-angle));pose.translate(-.5,0,-.5);
        var vertices=buffers.getBuffer(RenderType.cutout());
        
        for (int slot=0;slot<count;slot++) {
            var model=mc.getModelManager().getModel(displayModel(inventory.get(slot).getItem()));
            var center=BottleShapes.CENTERS[count-1][slot];
            pose.pushPose();
            pose.translate(center[0]-.5,0,center[1]-.5);
            BottleWobble.apply(pose,bottles,slot,partial);
            mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),vertices,state,model,1,1,1,light,overlay);
            pose.popPose();
        }
        pose.popPose();
    }
}
