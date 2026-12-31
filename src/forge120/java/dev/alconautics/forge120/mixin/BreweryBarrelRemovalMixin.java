package dev.alconautics.forge120.mixin;

import dev.alconautics.forge120.BreweryAging;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = {
    "net.satisfy.brewery.core.block.BigBarrelMainBlock",
    "net.satisfy.brewery.core.block.BigBarrelMainHeadBlock",
    "net.satisfy.brewery.core.block.BigBarrelRightBlock",
    "net.satisfy.brewery.core.block.BigBarrelRightHeadBlock"
}, remap = false)
abstract class BreweryBarrelRemovalMixin {
    @Inject(method = {"onRemove", "m_6810_"}, at = @At("HEAD"), require = 0)
    private void alconautics$dropContents(BlockState state, Level level, BlockPos pos, BlockState replacement,
                                         boolean moving, CallbackInfo callback) {
        if (level instanceof ServerLevel server && !state.is(replacement.getBlock()))
            BreweryAging.detach(server, pos, state);
    }
}
