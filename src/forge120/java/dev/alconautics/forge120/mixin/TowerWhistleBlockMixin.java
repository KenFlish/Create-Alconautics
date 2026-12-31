package dev.alconautics.forge120.mixin;

import dev.alconautics.forge120.Alconautics;

import com.simibubi.create.content.decoration.steamWhistle.WhistleBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = WhistleBlock.class, remap = false)
abstract class TowerWhistleBlockMixin {
    @Inject(method = {"canSurvive", "m_7898_"}, at = @At("HEAD"), cancellable = true)
    private void alconautics$mountOnTower(BlockState state, LevelReader level, BlockPos pos, CallbackInfoReturnable<Boolean> ci) {
        if (level.getBlockState(pos.relative(WhistleBlock.getAttachedDirection(state))).is(Alconautics.TOWER.get()))
            ci.setReturnValue(true);
    }
}
