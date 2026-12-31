package dev.alconautics.forge120;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.decoration.steamWhistle.WhistleBlock;
import com.simibubi.create.content.kinetics.steamEngine.SteamJetParticleData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

final class TowerPressure {
    static final int LIMIT = 1200;

    private TowerPressure() {}

    static boolean hasWhistle(ServerLevel level, BlockPos base, int width, int height) {
        if (height < 2) return false;
        var end = base.offset(width - 1, height - 1, width - 1);
        for (BlockPos part : BlockPos.betweenClosed(base, end)) {
            for (Direction side : Direction.values()) {
                if (side == Direction.DOWN) continue;
                var pos = part.relative(side);
                if (pos.getX() >= base.getX() && pos.getX() <= end.getX() &&
                    pos.getY() <= end.getY() && pos.getZ() >= base.getZ() && pos.getZ() <= end.getZ()) continue;
                if (!level.hasChunkAt(pos)) continue;
                var state = level.getBlockState(pos);
                if (state.is(AllBlocks.STEAM_WHISTLE.get()) &&
                    WhistleBlock.getAttachedDirection(state) == side.getOpposite()) return true;
            }
        }
        return false;
    }

    static void rupture(ServerLevel level, BlockPos base, int width, int height) {
        double x = base.getX() + width / 2.0;
        double y = base.getY() + height / 2.0;
        double z = base.getZ() + width / 2.0;
        level.explode(null, x, y, z, 2.45f, Level.ExplosionInteraction.NONE);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 24, width * .33, height * .24, width * .33, .09);
        level.sendParticles(ParticleTypes.POOF, x, base.getY() + height, z, 28, .6, .25, .6, .17);
        level.sendParticles(new SteamJetParticleData(.45f), x, base.getY() + height, z, 4, .18, .12, .18, .08);
        for (BlockPos part : BlockPos.betweenClosed(base, base.offset(width - 1, height - 1, width - 1))) {
            if (level.hasChunkAt(part) && level.getBlockState(part).is(Alconautics.TOWER.get()))
                level.destroyBlock(part, true);
        }
        net.minecraft.world.level.block.Block.popResource(level, base,
            new net.minecraft.world.item.ItemStack(Alconautics.CONTROLLER.get()));
    }
}
