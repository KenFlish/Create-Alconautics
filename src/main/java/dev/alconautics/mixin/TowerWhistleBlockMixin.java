package dev.alconautics.mixin;

import com.simibubi.create.content.decoration.steamWhistle.WhistleBlock;
import dev.alconautics.Content;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WhistleBlock.class)
public abstract class TowerWhistleBlockMixin {
    @Inject(method="canSurvive",at=@At("HEAD"),cancellable=true)
    private void alconautics$mountOnTower(BlockState state,LevelReader level,BlockPos pos,CallbackInfoReturnable<Boolean> ci) {
        if (level.getBlockState(pos.relative(WhistleBlock.getAttachedDirection(state))).is(Content.TOWER.get()))
            ci.setReturnValue(true);
    }
}
