package dev.alconautics.forge120;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.registries.ForgeRegistries;

final class ControllerItem extends Item {
    static final int MAX_HEIGHT = 8;
    private static final ResourceLocation CREATE_TANK = new ResourceLocation("create", "fluid_tank");

    ControllerItem(Properties properties) {
        super(properties);
    }

    static Block createTank() {
        return ForgeRegistries.BLOCKS.getValue(CREATE_TANK);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos clicked = context.getClickedPos();
        if (!level.getBlockState(clicked).is(createTank())) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!assemble(level, clicked)) {
            if (context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(
                    Component.translatable("message.alconautics.tower_requirements"), true);
            }
            return InteractionResult.FAIL;
        }
        if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) {
            context.getItemInHand().shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    static boolean assemble(Level level, BlockPos clicked) {
        BlockPos base = clicked;
        while (level.getBlockState(base.below()).is(createTank())) {
            if (clicked.getY() - base.getY() >= MAX_HEIGHT) {
                return false;
            }
            base = base.below();
        }
        List<BlockPos> positions = new ArrayList<>();
        for (BlockPos pos = base; level.getBlockState(pos).is(createTank()); pos = pos.above()) {
            if (positions.size() == MAX_HEIGHT || !isolated(level, pos)) {
                return false;
            }
            var entity = level.getBlockEntity(pos);
            if (entity == null) {
                return false;
            }
            var handler = entity.getCapability(ForgeCapabilities.FLUID_HANDLER).resolve();
            if (handler.isEmpty()) {
                return false;
            }
            for (int tank = 0; tank < handler.get().getTanks(); tank++) {
                if (!handler.get().getFluidInTank(tank).isEmpty()) {
                    return false;
                }
            }
            positions.add(pos);
        }
        if (positions.size() < 2) {
            return false;
        }
        for (int i = 0; i < positions.size(); i++) {
            BlockPos pos = positions.get(i);
            MachineBlock.Segment segment = i == 0 ? MachineBlock.Segment.BASE
                : i == positions.size() - 1 ? MachineBlock.Segment.TOP : MachineBlock.Segment.MIDDLE;
            level.setBlock(pos, Alconautics.TOWER.get().defaultBlockState().setValue(MachineBlock.SEGMENT, segment),
                Block.UPDATE_CLIENTS);
            if (level.getBlockEntity(pos) instanceof Distillery machine) {
                machine.link(base, positions.size());
            }
        }
        for (BlockPos pos : positions) {
            level.updateNeighborsAt(pos, Alconautics.TOWER.get());
        }
        return true;
    }

    private static boolean isolated(Level level, BlockPos pos) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos neighbor = pos.relative(direction);
            if (!level.hasChunkAt(neighbor) || level.getBlockState(neighbor).is(createTank())) {
                return false;
            }
        }
        return true;
    }
}
