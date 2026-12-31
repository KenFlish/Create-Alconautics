package dev.alconautics.forge120;

import java.util.ArrayList;
import java.util.List;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

final class ControllerItem extends Item {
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
        if (context.getPlayer() instanceof net.minecraft.server.level.ServerPlayer player) {
            var advancement = player.server.getAdvancements().getAdvancement(Alconautics.id("brewery/still_built"));
            if (advancement != null) player.getAdvancements().award(advancement, "complete");
        }
        if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) {
            context.getItemInHand().shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    static boolean assemble(Level level, BlockPos clicked) {
        if (!(level.getBlockEntity(clicked) instanceof FluidTankBlockEntity part)) return false;
        var tank = part.getControllerBE();
        if (tank == null || tank.getHeight() < 2) return false;
        BlockPos base = tank.getController();
        int width = tank.getWidth();
        int height = tank.getHeight();
        int capacity = tank.getTankInventory().getCapacity();
        FluidStack mash = tank.getTankInventory().getFluid().copy();
        if (!mash.isEmpty() && mash.getFluid() != Alconautics.MASH.source.get()) return false;
        List<BlockPos> positions = new ArrayList<>(width * width * height);
        for (BlockPos pos : BlockPos.betweenClosed(base, base.offset(width - 1, height - 1, width - 1))) {
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(createTank())
                || !(level.getBlockEntity(pos) instanceof FluidTankBlockEntity member)
                || member.getControllerBE() != tank) return false;
            positions.add(pos.immutable());
        }
        for (BlockPos pos : positions) {
            int layer = pos.getY() - base.getY();
            var segment = layer == 0 ? MachineBlock.Segment.BASE
                : layer == height - 1 ? MachineBlock.Segment.TOP : MachineBlock.Segment.MIDDLE;
            level.setBlock(pos, Alconautics.TOWER.get().defaultBlockState()
                .setValue(MachineBlock.SEGMENT, segment).setValue(MachineBlock.WIDE, width > 1), Block.UPDATE_CLIENTS);
            if (level.getBlockEntity(pos) instanceof Distillery machine) {
                machine.link(base, width, height, capacity, mash);
            }
        }
        for (BlockPos pos : positions) {
            level.updateNeighborsAt(pos, Alconautics.TOWER.get());
        }
        return true;
    }
}
