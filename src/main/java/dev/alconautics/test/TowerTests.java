package dev.alconautics.test;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import dev.alconautics.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("alconautics")
@PrefixGameTestTemplate(false)
public final class TowerTests {
    @GameTest(template="empty",timeoutTicks=360)
    public static void dry_chamber_passes_vapour_with_one_pump(GameTestHelper h) {
        checkDryChamber(h,false);
    }

    @GameTest(template="empty",timeoutTicks=360)
    public static void dry_chamber_treats_vapour_with_one_pump(GameTestHelper h) {
        checkDryChamber(h,true);
    }

    private static void checkDryChamber(GameTestHelper h,boolean herbs) {
        var source=new BlockPos(1,3,1);
        var pump=source.east();
        var chamber=source.east(2);
        var coil=source.east(4).below();
        var cog=pump.south();
        h.setBlock(source,AllBlocks.FLUID_TANK.get());
        h.setBlock(cog,AllBlocks.COGWHEEL.getDefaultState()
            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS,Direction.Axis.X));
        h.setBlock(cog.east(),AllBlocks.CREATIVE_MOTOR.getDefaultState()
            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,Direction.WEST));
        h.setBlock(pump,AllBlocks.MECHANICAL_PUMP.getDefaultState()
            .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,Direction.EAST));
        h.setBlock(chamber,Content.DRY.get().defaultBlockState().setValue(DryChamberBlock.INLINE,true));
        h.setBlock(chamber.east(),AllBlocks.FLUID_PIPE.getDefaultState()
            .setValue(FluidPipeBlock.EAST,true).setValue(FluidPipeBlock.WEST,true));
        var section=Content.COIL.get().defaultBlockState().setValue(MachineBlock.FACING,Direction.WEST);
        h.setBlock(coil,section.setValue(FluidTankBlock.TOP,false));
        h.setBlock(coil.above(),section.setValue(FluidTankBlock.BOTTOM,false));
        if (herbs) {
            h.setBlock(chamber.above(),AllBlocks.CHUTE.get());
            h.setBlock(chamber.north(),AllBlocks.MECHANICAL_ARM.get());
            h.runAtTickTime(5,() -> {
                var chute=(com.simibubi.create.content.logistics.chute.ChuteBlockEntity)h.getBlockEntity(chamber.above());
                chute.setItem(new ItemStack(Herbs.nettle(),64));
            });
        }
        h.runAtTickTime(50,() -> {
            if (herbs) {
                DryBE dry=h.getBlockEntity(chamber);
                h.assertTrue(dry.items.getStackInSlot(1).getCount()==64,"Chute must load the full nettle stack");
                var point=com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint.create(
                    h.getLevel(),h.absolutePos(chamber),dry.getBlockState());
                h.assertTrue(point instanceof com.simibubi.create.content.kinetics.mechanicalArm.AllArmInteractionPointTypes.DepositOnlyArmInteractionPoint,
                    "The chamber must be selectable as a deposit target");
                var arm=(com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity)h.getBlockEntity(chamber.north());
                h.assertTrue(point.insert(arm,new ItemStack(Herbs.ribwort(),64),false).isEmpty()
                    && dry.items.getStackInSlot(0).getCount()==64,"The arm must be able to add ribwort alongside a full nettle stack");
            }
            var tank=(FluidTankBlockEntity)h.getBlockEntity(source);
            tank.getTankInventory().setFluid(Content.VAPOUR.get(Drink.of(Drink.Kind.GRAIN,Drink.Variant.NORMAL)).stack(500));
        });
        h.runAtTickTime(310,() -> {
            CoilBE condenser=h.getBlockEntity(coil);
            var expected=Drink.of(Drink.Kind.GRAIN,herbs ? Drink.Variant.LONG : Drink.Variant.NORMAL);
            h.assertTrue(condenser.output.getFluidAmount()==500 && expected.equals(Content.spirit(condenser.output.getFluid().getFluid())),
                "One pump must deliver all 500 mB through the chamber. Output: "+condenser.output.getFluid());
            if (herbs) {
                DryBE dry=h.getBlockEntity(chamber);
                h.assertTrue(dry.items.getStackInSlot(0).getCount()==63 && dry.items.getStackInSlot(1).getCount()==64,
                    "Only the successfully transferred batch should consume one herb");
            }
            h.succeed();
        });
    }

    @GameTest(template="empty",timeoutTicks=1000)
    public static void tower_and_passive_coil(GameTestHelper h) {
        var base=new BlockPos(1,2,1);
        var coil=new BlockPos(4,2,1);
        var wideCoil=coil.above(4);
        h.setBlock(base.below(),AllBlocks.BLAZE_BURNER.getDefaultState().setValue(BlazeBurnerBlock.HEAT_LEVEL,BlazeBurnerBlock.HeatLevel.SEETHING));
        ((BlazeBurnerBlockEntity)h.getBlockEntity(base.below())).isCreative=true;
        h.setBlock(base,AllBlocks.FLUID_TANK.get());
        h.setBlock(base.above(),AllBlocks.FLUID_TANK.get());
        h.runAtTickTime(20,() -> {
            for (String id : java.util.List.of("copper_start","still_built","first_sip","herbal_notes")) {
                var advancement=h.getLevel().getServer().getAdvancements()
                    .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("alconautics","brewery/"+id));
                h.assertTrue(advancement!=null,"Brewery advancement did not load: "+id);
            }
            FluidTankBlockEntity tank=h.getBlockEntity(base);
            h.assertTrue(tank.getHeight()==2,"Create tank did not assemble");
            tank.getTankInventory().setFluid(Content.MASH.get(Drink.Kind.SUGAR).stack(600));
            h.getLevel().setBlockAndUpdate(h.absolutePos(base),tank.getBlockState()
                .setValue(FluidTankBlock.SHAPE,FluidTankBlock.Shape.WINDOW));
            h.assertTrue(TowerControllerItem.convert(h.getLevel(),h.absolutePos(base.above()),Direction.EAST),"Controller failed to convert tank");
            TowerBE lower=h.getBlockEntity(base), upper=h.getBlockEntity(base.above());
            h.assertTrue(lower.getBlockState().getValue(FluidTankBlock.SHAPE)==FluidTankBlock.Shape.PLAIN,
                "Converted tower retained a glass window");
            h.assertTrue(lower.controller()==upper,"Both levels must resolve the same controller");
            var mash=lower.port(Direction.WEST);
            h.assertTrue(mash!=null && mash.getFluidInTank(0).getAmount()==600,"Conversion lost mash");
            h.assertTrue(upper.port(Direction.EAST)!=null && upper.port(Direction.WEST)!=null
                && upper.port(Direction.UP)!=null && upper.port(Direction.DOWN)==null,"Top has incorrect steam ports");
            h.assertTrue(mash.fill(Content.MASH.get(Drink.Kind.SUGAR).stack(400),FluidAction.EXECUTE)==400,"Bottom must accept mash");
            checkLoconautics(h,lower);
            var whistle=AllBlocks.STEAM_WHISTLE.getDefaultState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING,Direction.NORTH)
                .setValue(com.simibubi.create.content.decoration.steamWhistle.WhistleBlock.WALL,true);
            var whistlePos=base.above().south();
            h.assertTrue(whistle.canSurvive(h.getLevel(),h.absolutePos(whistlePos)),"Create whistle must mount to the converted tank");
            h.setBlock(whistlePos,whistle);

            var section=Content.COIL.get().defaultBlockState().setValue(MachineBlock.FACING,Direction.WEST);
            h.setBlock(coil,section.setValue(com.simibubi.create.content.fluids.tank.FluidTankBlock.TOP,false));
            h.setBlock(coil.above(),section.setValue(com.simibubi.create.content.fluids.tank.FluidTankBlock.BOTTOM,false));
            var pipe=AllBlocks.FLUID_PIPE.getDefaultState()
                .setValue(FluidPipeBlock.PROPERTY_BY_DIRECTION.get(Direction.EAST),true)
                .setValue(FluidPipeBlock.PROPERTY_BY_DIRECTION.get(Direction.WEST),true);
            var pump=base.above().east();
            h.setBlock(pump,AllBlocks.MECHANICAL_PUMP.getDefaultState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,Direction.EAST));
            var cog=pump.south();
            h.setBlock(cog,AllBlocks.COGWHEEL.getDefaultState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS,Direction.Axis.X));
            h.setBlock(cog.east(),AllBlocks.CREATIVE_MOTOR.getDefaultState()
                .setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING,Direction.WEST));
            h.setBlock(base.above().east(2),pipe);
            for (int x=0;x<2;x++) for (int z=0;z<2;z++) h.setBlock(wideCoil.offset(x,0,z),section);
        });
        h.runAtTickTime(30,() -> {
            var player=h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
            var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
            var stack=new ItemStack(Content.COIL_ITEM.get(),4);
            player.setItemInHand(hand,stack);
            var pos=h.absolutePos(wideCoil);
            var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),
                Direction.UP,pos,false);
            h.getBlockState(wideCoil).useItemOn(stack,h.getLevel(),player,hand,hit);
        });
        h.runAtTickTime(35,() -> {
            for (int x=0;x<2;x++) for (int z=0;z<2;z++) {
                var bottom=h.getBlockState(wideCoil.offset(x,0,z));
                var top=h.getBlockState(wideCoil.offset(x,1,z));
                h.assertTrue(bottom.is(Content.COIL.get()) && !bottom.getValue(FluidTankBlock.TOP)
                    && top.is(Content.COIL.get()) && top.getValue(FluidTankBlock.TOP)
                    && !top.getValue(FluidTankBlock.BOTTOM),"A click must extend the entire 2×2 coil");
            }
        });
        h.runAtTickTime(920,() -> {
            CoilBE bottom=h.getBlockEntity(coil), top=h.getBlockEntity(coil.above());
            TowerBE upper=h.getBlockEntity(base.above());
            h.assertTrue(top.port(Direction.WEST)!=null && top.port(Direction.EAST)==null,"Top inlet must face the pipes");
            h.assertTrue(bottom.port(Direction.EAST)!=null && bottom.port(Direction.WEST)==null,"Bottom outlet must face away from the inlet");
            h.assertTrue(upper.whistle && upper.danger==0,"Whistle must keep the tower safe under sustained heat");
            var pump=(com.simibubi.create.content.fluids.pump.PumpBlockEntity)h.getBlockEntity(base.above().east());
            h.assertTrue(pump.getSpeed()!=0,"Mechanical pump must be driven by the adjacent cogwheel");
            h.assertTrue(bottom.output.getFluidAmount()>=100 && Drink.of(Drink.Kind.GRAIN,Drink.Variant.NORMAL)
                .equals(Content.spirit(bottom.output.getFluid().getFluid())),"Passive coil output "+bottom.output.getFluidAmount()
                +", tower steam "+upper.steam.getFluidAmount()+", status "+upper.status+", coil input "+bottom.input.getFluidAmount());
            h.setBlock(base.above(),net.minecraft.world.level.block.Blocks.AIR);
            h.runAfterDelay(3,() -> {
                var state = h.getBlockState(base);
                h.assertTrue(state.is(AllBlocks.FLUID_TANK.get()),"Broken tower did not return to Create tanks");
                h.assertTrue(state.getValue(FluidTankBlock.SHAPE)==FluidTankBlock.Shape.PLAIN,"Returned tank must be closed");
                FluidTankBlockEntity tank=h.getBlockEntity(base);
                h.assertTrue(Content.mashKind(tank.getTankInventory().getFluid().getFluid())==Drink.Kind.SUGAR,
                    "Disassembly lost the remaining mash");
                h.succeed();
            });
        });
    }

    private static void checkLoconautics(GameTestHelper h,TowerBE part) {
        if (!dev.alconautics.compat.LoconauticsVersion.supported()) return;
        try {
            Class<?> metric=Class.forName("com.lycoris.loconautics.content.controls.panelgauge.GaugeMetric");
            Class<?> group=Class.forName(metric.getName()+"$Group");
            Class<?> source=net.minecraft.world.level.block.entity.BlockEntity.class;
            h.assertTrue(group.getMethod("of",source).invoke(null,part)==group.getField("FIREBOX").get(null),
                "Loconautics did not recognize the tower");
            Object fill=metric.getField("WATER_LEVEL").get(null);
            String reading=(String)metric.getMethod("read",source).invoke(fill,part);
            h.assertTrue(reading.equals(part.fill()+" / "+part.capacity()+" mB"),"Wrong Loconautics fill reading: "+reading);
            Object pressure=metric.getField("PRESSURE").get(null);
            var root=part.controller();
            root.danger=Config.BURST_TICKS.get();
            h.assertTrue(metric.getMethod("read",source).invoke(pressure,part).equals("50%"),
                "Loconautics pressure gauge did not show half of the burst threshold");
            root.danger=0;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot query Loconautics gauges",e);
        }
    }

    @GameTest(template="empty",timeoutTicks=15)
    public static void buckets_place_and_pick_up_fluids(GameTestHelper h) {
        var pos=h.absolutePos(new BlockPos(2,2,2));
        var mash=Content.MASH.get(Drink.Kind.SUGAR);
        var spirit=Content.SPIRITS.get(Drink.of(Drink.Kind.SUGAR,Drink.Variant.NORMAL));
        for (var fluid:java.util.List.of(mash,spirit)) {
            var bucket=fluid.bucket.get();
            h.assertTrue(bucket.emptyContents(null,h.getLevel(),pos,null,new ItemStack(bucket)),"Bucket could not pour "+fluid.id);
            h.assertTrue(h.getLevel().getFluidState(pos).isSource() && h.getLevel().getFluidState(pos).getType()==fluid.source.get(),"Poured wrong fluid");
            var filled=fluid.block.get().pickupBlock(null,h.getLevel(),pos,h.getLevel().getBlockState(pos));
            h.assertTrue(filled.is(bucket) && h.getLevel().isEmptyBlock(pos),"Pickup did not return the same bucket");
        }
        h.succeed();
    }
}
