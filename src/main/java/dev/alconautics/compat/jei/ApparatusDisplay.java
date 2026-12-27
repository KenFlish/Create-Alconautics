package dev.alconautics.compat.jei;

import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.compat.jei.category.animations.AnimatedBlazeBurner;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import dev.alconautics.client.ClientSetup;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.client.gui.GuiGraphics;

/** The distillery uses the camera and scale of Create's heated mixer preview. */
final class ApparatusDisplay extends AnimatedBlazeBurner {
    private static final int SCALE = 23;
    // The burner cage is rendered at 1.65, with its support rim 14 model pixels up.
    private static final double TANK_Y = 1.65 - 14.0 / 16;

    ApparatusDisplay() {
        withHeat(HeatCondition.HEATED.visualizeAsBlazeBurner());
    }

    @Override
    public void draw(GuiGraphics graphics, int x, int y) {
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0);
        super.draw(graphics, 0, 0);
        pose.translate(0, 0, 200);
        pose.mulPose(Axis.XP.rotationDegrees(-15.5f));
        pose.mulPose(Axis.YP.rotationDegrees(22.5f));

        blockElement(ClientSetup.JEI_TOWER_BOTTOM).atLocal(0,TANK_Y,0).scale(SCALE).render(graphics);
        blockElement(ClientSetup.JEI_TOWER_TOP).atLocal(0,TANK_Y-1,0).scale(SCALE).render(graphics);
        for (int turn=0;turn<4;turn++) {
            int yaw=-90*turn;
            double xOffset=Math.cos(Math.toRadians(yaw))*.06;
            double zOffset=-Math.sin(Math.toRadians(yaw))*.06;
            drawGauge(graphics,AllPartialModels.BOILER_GAUGE,yaw,xOffset,zOffset);
            drawGauge(graphics,AllPartialModels.BOILER_GAUGE_DIAL,yaw,xOffset,zOffset);
        }

        graphics.flush();
        pose.popPose();
    }

    private void drawGauge(GuiGraphics graphics,PartialModel gauge,int yaw,double x,double z) {
        blockElement(gauge).rotateBlock(0,yaw,0).atLocal(x,TANK_Y,z).scale(SCALE).render(graphics);
    }
}
