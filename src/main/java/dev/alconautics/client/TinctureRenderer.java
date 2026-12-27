package dev.alconautics.client;

import dev.alconautics.*;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.*;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;

final class TinctureRenderer {
    private static final java.util.Map<Tincture,ModelResourceLocation> MODELS=new java.util.EnumMap<>(Tincture.class);
    static {
        for (var kind:Tincture.values()) {
            MODELS.put(kind,ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(Alconautics.ID,"block/"+kind.id()+"_bottle")));
        }
    }

    static ModelResourceLocation model(Tincture kind) { return MODELS.get(kind); }

    static void registerModels(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event) {
        MODELS.values().forEach(event::register);
    }
    static void render(BottleBE bottles,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        var items=bottles.getInventory();if(items.getFirst().isEmpty()) return;
        int layout=TinctureGeometry.layout(items);var state=bottles.getBlockState();
        float angle=switch(state.getValue(BottleBlock.FACING)) {case EAST -> 90;case SOUTH -> 180;case WEST -> 270;default -> 0;};
        pose.pushPose();pose.translate(0,.002,0);pose.translate(.5,0,.5);pose.mulPose(Axis.YP.rotationDegrees(-angle));pose.translate(-.5,0,-.5);
        var mc=Minecraft.getInstance();
        var vertices=buffers.getBuffer(RenderType.cutout());
        
        var centers=TinctureGeometry.CENTERS[layout];
        for (int part=0;part<centers.length;part++) {
            var center=centers[part];
            int slot=TinctureGeometry.slot(items,layout,part);
            var item=items.get(slot).getItem();
            pose.pushPose();
            pose.translate(center[0]-.5,0,center[1]-.5);
            BottleWobble.apply(pose,bottles,slot,partial);
            var baked=mc.getModelManager().getModel(BottleRenderer.displayModel(item));
            mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(),vertices,state,baked,1,1,1,light,overlay);
            pose.popPose();
        }
        pose.popPose();
    }
}
