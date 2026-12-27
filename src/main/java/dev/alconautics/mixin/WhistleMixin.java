package dev.alconautics.mixin;

import dev.alconautics.HeadBE;
import dev.alconautics.TowerBE;
import com.simibubi.create.content.decoration.steamWhistle.WhistleBlock;
import com.simibubi.create.content.decoration.steamWhistle.WhistleBlockEntity;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WhistleBlockEntity.class)
public abstract class WhistleMixin {
    @Shadow public abstract FluidTankBlockEntity getTank();
    @Inject(method="isPowered",at=@At("RETURN"),cancellable=true)
    private void alconautics$power(CallbackInfoReturnable<Boolean> ci) {
        if(ci.getReturnValueZ()) return;
        var part=alconautics$tower((WhistleBlockEntity)(Object)this);
        var head=part==null?HeadBE.find(getTank()):part;
        if(head!=null && head.isWhistling()) ci.setReturnValue(true);
    }

    @Redirect(method="tick",at=@At(value="INVOKE",target="Lcom/simibubi/create/content/decoration/steamWhistle/WhistleBlockEntity;isVirtual()Z"))
    private boolean alconautics$towerCanPlay(WhistleBlockEntity whistle) {
        var tower=alconautics$tower(whistle);
        return whistle.isVirtual() || tower!=null && tower.heat>0;
    }

    @Unique private static TowerBE alconautics$tower(WhistleBlockEntity whistle) {
        var level=whistle.getLevel();
        if (level==null || !(whistle.getBlockState().getBlock() instanceof WhistleBlock)) return null;
        var attached=whistle.getBlockPos().relative(WhistleBlock.getAttachedDirection(whistle.getBlockState()));
        return level.getBlockEntity(attached) instanceof TowerBE part?part.controller():null;
    }
}
