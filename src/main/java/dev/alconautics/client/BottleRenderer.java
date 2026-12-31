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

    private static final String[] BOTTLES = {
        "moonshine_display_bottle", "dandelion_tincture_bottle", "berry_tincture_bottle", "herbal_tincture_bottle"
    };
    private static final ModelResourceLocation[][] PARTIAL = new ModelResourceLocation[BOTTLES.length][3];
    static {
        for (int kind = 0; kind < BOTTLES.length; kind++)
            for (int fill = 1; fill <= 3; fill++) PARTIAL[kind][fill - 1] = model(BOTTLES[kind] + "_partial_" + fill);
    }

    static float inventoryFill(net.minecraft.world.item.ItemStack opened) {
        int kind = bottleKind(PouredDrinks.source(opened).getItem());
        return kind < 0 ? 0 : (kind * 3 + PouredDrinks.remaining(opened)) / 16f;
    }

    private static int bottleKind(net.minecraft.world.item.Item item) {
        if (item instanceof MoonshineItem) return 0;
        if (item instanceof TinctureItem tincture) return tincture.kind.ordinal() + 1;
        return -1;
    }

    static void registerBottleLevels(net.neoforged.neoforge.client.event.ModelEvent.RegisterAdditional event) {
        for (var models : PARTIAL) for (var model : models) event.register(model);
    }

    static ModelResourceLocation displayModel(net.minecraft.world.item.ItemStack stack) {
        var item = PouredDrinks.bottleSource(stack).getItem();
        int kind = bottleKind(item);
        if (stack.is(Content.OPENED_DRINK.get()) && kind >= 0) return PARTIAL[kind][PouredDrinks.remaining(stack) - 1];
        return displayModel(item);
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
            var model=mc.getModelManager().getModel(displayModel(inventory.get(slot)));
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
