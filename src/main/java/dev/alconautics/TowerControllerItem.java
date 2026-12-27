package dev.alconautics;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.ArrayList;

public final class TowerControllerItem extends Item {
    public TowerControllerItem(Properties props) { super(props); }

    @Override public InteractionResult useOn(UseOnContext context) {
        var level=context.getLevel();
        var clicked=context.getClickedPos();
        if (!level.getBlockState(clicked).is(AllBlocks.FLUID_TANK.get())) return InteractionResult.PASS;
        var facing=context.getClickedFace();
        if (!facing.getAxis().isHorizontal()) facing=context.getHorizontalDirection().getOpposite();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!convert(level,clicked,facing)) {
            if (context.getPlayer()!=null) context.getPlayer().displayClientMessage(Component.translatable("status.alconautics.tower_shape"),true);
            return InteractionResult.FAIL;
        }
        if (context.getPlayer() instanceof net.minecraft.server.level.ServerPlayer player)
            net.minecraft.advancements.CriteriaTriggers.ITEM_USED_ON_BLOCK.trigger(player,clicked,context.getItemInHand());
        if (context.getPlayer()==null || !context.getPlayer().isCreative()) context.getItemInHand().shrink(1);
        level.playSound(null,clicked,SoundEvents.COPPER_PLACE,SoundSource.BLOCKS,1,1);
        return InteractionResult.CONSUME;
    }

    public static boolean convert(Level level,BlockPos clicked,Direction facing) {
        if (!(level.getBlockEntity(clicked) instanceof FluidTankBlockEntity part)) return false;
        var tank=part.getControllerBE();
        if (tank==null || tank.getHeight()<2 || HeadBE.find(tank)!=null || !facing.getAxis().isHorizontal()) return false;
        var mash=tank.getTankInventory();
        if (!mash.isEmpty() && Content.mashKind(mash.getFluid().getFluid())==null) return false;
        var base=tank.getBlockPos();
        int width=tank.getWidth(),height=tank.getHeight(),capacity=mash.getCapacity();
        var positions=new ArrayList<BlockPos>(width*width*height);
        for (int y=0;y<height;y++) for (int x=0;x<width;x++) for (int z=0;z<width;z++) {
            var pos=base.offset(x,y,z);
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(AllBlocks.FLUID_TANK.get())
                || !(level.getBlockEntity(pos) instanceof FluidTankBlockEntity member) || member.getControllerBE()!=tank) return false;
            positions.add(pos);
        }
        int x=clicked.getX()-base.getX(), z=clicked.getZ()-base.getZ();
        switch (facing) {
            case EAST -> x=width-1;
            case WEST -> x=0;
            case SOUTH -> z=width-1;
            case NORTH -> z=0;
            default -> throw new IllegalArgumentException("Tower controller must face horizontally");
        }
        var controller=base.offset(x,height-1,z);
        var fluid=mash.getFluid().copy();
        // Create splits a tank as blocks are removed. Snapshot the original volume once.
        for (BlockPos pos:positions) {
            var state=Content.TOWER.get().defaultBlockState()
                .setValue(FluidTankBlock.TOP,pos.getY()==base.getY()+height-1)
                .setValue(FluidTankBlock.BOTTOM,pos.getY()==base.getY())
                .setValue(TowerBlock.WIDTH,width).setValue(MachineBlock.FACING,facing).setValue(TowerBlock.CONTROLLER,pos.equals(controller));
            level.setBlock(pos,state,net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
            if (level.getBlockEntity(pos) instanceof TowerBE member)
                member.assemble(controller,base,width,height,capacity,fluid);
        }
        for (BlockPos pos:positions) level.updateNeighborsAt(pos,Content.TOWER.get());
        return true;
    }
}
