package dev.alconautics.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.alconautics.BottleBE;

final class BottleWobble {
    static void apply(PoseStack pose,BottleBE bottles,int slot,float partial) {
        long start=bottles.getWobbleStart(slot);
        if (start==Long.MIN_VALUE || bottles.getLevel()==null) return;
        float age=bottles.getLevel().getGameTime()-start+partial;
        if (age<0 || age>=12) return;
        float tilt=(float)Math.sin(age*1.05)*(1-age/12)*8;
        pose.translate(.5,0,.5);
        pose.mulPose(Axis.ZP.rotationDegrees(tilt));
        pose.translate(-.5,0,-.5);
    }
}
