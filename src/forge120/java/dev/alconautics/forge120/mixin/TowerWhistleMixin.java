package dev.alconautics.forge120.mixin;

import dev.alconautics.forge120.Alconautics;
import dev.alconautics.forge120.Distillery;

import com.simibubi.create.content.decoration.steamWhistle.WhistleBlock;
import com.simibubi.create.content.decoration.steamWhistle.WhistleBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = WhistleBlockEntity.class, remap = false)
abstract class TowerWhistleMixin {
    @Inject(method = "isPowered", at = @At("RETURN"), cancellable = true)
    private void alconautics$powerFromTower(CallbackInfoReturnable<Boolean> ci) {
        var tower = alconautics$tower((BlockEntity)(Object)this);
        if (tower != null && tower.isVenting()) ci.setReturnValue(true);
    }

    @Redirect(method = "tick", at = @At(value = "INVOKE",
        target = "Lcom/simibubi/create/content/decoration/steamWhistle/WhistleBlockEntity;isVirtual()Z"))
    private boolean alconautics$canPlay(WhistleBlockEntity whistle) {
        var tower = alconautics$tower(whistle);
        return whistle.isVirtual() || tower != null && tower.isVenting();
    }

    @Unique
    private static Distillery alconautics$tower(BlockEntity entity) {
        var level = entity.getLevel();
        if (level == null) return null;
        var attached = entity.getBlockPos().relative(WhistleBlock.getAttachedDirection(entity.getBlockState()));
        return level.getBlockEntity(attached) instanceof Distillery tower
            && level.getBlockState(attached).is(Alconautics.TOWER.get()) ? tower : null;
    }
}
