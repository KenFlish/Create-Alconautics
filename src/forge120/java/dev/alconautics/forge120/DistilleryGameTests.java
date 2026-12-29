package dev.alconautics.forge120;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandler.FluidAction;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.registries.ForgeRegistries;

@GameTestHolder(Alconautics.ID)
@PrefixGameTestTemplate(false)
public final class DistilleryGameTests {
    static void enablePackagedRun() {
        // Forge only enables its built-in GameTest hooks in the development runtime.
        net.minecraft.gametest.framework.GameTestRegistry.register(DistilleryGameTests.class);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener(
            (net.minecraftforge.event.TickEvent.ServerTickEvent event) -> {
                if (event.phase == net.minecraftforge.event.TickEvent.Phase.END) {
                    net.minecraft.gametest.framework.GameTestTicker.SINGLETON.tick();
                }
            });
    }

    @GameTest(template = "distillery", timeoutTicks = 1300)
    public static void distilsThroughCreatePump(GameTestHelper test) {
        BlockPos burner = new BlockPos(2, 1, 2);
        BlockPos base = burner.above();
        BlockPos top = base.above();
        BlockPos pump = top.east();
        BlockPos corner = pump.east();
        BlockPos coil = corner.below();
        BlockPos cog = pump.south();
        BlockPos motor = cog.east();

        test.setBlock(burner, withValue(create("blaze_burner").defaultBlockState(), "blaze", "seething"));
        CompoundTag burnerData = new CompoundTag();
        burnerData.putInt("fuelLevel", 2);
        burnerData.putInt("burnTimeRemaining", 2000);
        test.getBlockEntity(burner).load(burnerData);
        test.setBlock(base, ControllerItem.createTank().defaultBlockState());
        test.setBlock(top, ControllerItem.createTank().defaultBlockState());
        test.assertTrue(test.getLevel().getRecipeManager().byKey(Alconautics.id("mixing/wheat_mash")).isPresent(),
            "Create did not load the wheat mash recipe");
        test.assertTrue(test.getLevel().getRecipeManager().byKey(Alconautics.id("mixing/potato_mash")).isPresent(),
            "Create did not load the potato mash recipe");
        test.assertTrue(test.getLevel().getRecipeManager().byKey(Alconautics.id("filling/moonshine")).isPresent(),
            "Create did not load the moonshine filling recipe");

        test.runAfterDelay(5, () -> {
            test.assertTrue(ControllerItem.assemble(test.getLevel(), test.absolutePos(top)),
                "The controller must convert an empty column of Create tanks");
            IFluidHandler inlet = fluidAt(test, base, Direction.NORTH);
            test.assertTrue(inlet.fill(new FluidStack(Alconautics.MASH.source.get(), 300), FluidAction.EXECUTE) == 300,
                "The base must accept mash");
            fluidAt(test, top, Direction.UP);
            fluidAt(test, top, Direction.EAST);

            test.setBlock(coil, Alconautics.COIL.get().defaultBlockState());
            test.setBlock(corner, create("fluid_pipe").defaultBlockState()
                .setValue(BlockStateProperties.WEST, true).setValue(BlockStateProperties.DOWN, true));
            test.setBlock(pump, withValue(create("mechanical_pump").defaultBlockState(), "facing", "east"));
            test.setBlock(cog, withValue(create("cogwheel").defaultBlockState(), "axis", "x"));
            test.setBlock(motor, withValue(create("creative_motor").defaultBlockState(), "facing", "west"));
        });
        test.runAfterDelay(325, () -> {
            int mash = fluidAt(test, base, Direction.NORTH).getFluidInTank(0).getAmount();
            int vapour = fluidAt(test, top, Direction.EAST).getFluidInTank(0).getAmount();
            int moonshine = fluidAt(test, coil, Direction.DOWN).getFluidInTank(0).getAmount();
            test.assertTrue(mash == 200, "The first batch must use 100 mB; burner " + test.getBlockState(burner)
                + ", mash " + mash + " mB");
            test.assertTrue(moonshine == 100, "First batch did not reach the condenser; vapor " + vapour
                + " mB, moonshine " + moonshine + " mB, pump "
                + test.getBlockEntity(pump).saveWithoutMetadata() + ", pipe " + test.getBlockState(corner));
        });
        test.succeedWhen(() -> {
            test.assertBlockPresent(Alconautics.COIL.get(), coil);
            IFluidHandler outlet = fluidAt(test, coil, Direction.DOWN);
            FluidStack result = outlet.drain(300, FluidAction.SIMULATE);
            test.assertTrue(result.getFluid() == Alconautics.MOONSHINE.source.get() && result.getAmount() == 300,
                "The Create pump and pipe must deliver 300 mB of vapor to the condenser");
            test.assertTrue(fluidAt(test, base, Direction.NORTH).getFluidInTank(0).isEmpty(),
                "Three batches must consume exactly 300 mB of mash");
            if (test.getBlockEntity(coil) instanceof Distillery condenser) {
                test.assertTrue(condenser.bottle(), "The condenser must fill a glass bottle from the result");
                test.assertTrue(outlet.getFluidInTank(0).getAmount() == 50, "Bottling must use exactly 250 mB");
            } else {
                test.fail("Missing condenser block entity");
            }
        });
    }

    private static Block create(String name) {
        return ForgeRegistries.BLOCKS.getValue(new ResourceLocation("create", name));
    }

    private static BlockState withValue(BlockState state, String name, String value) {
        return withValue(state, state.getBlock().getStateDefinition().getProperty(name), value);
    }

    private static <T extends Comparable<T>> BlockState withValue(BlockState state, Property<T> property, String value) {
        return state.setValue(property, property.getValue(value).orElseThrow());
    }

    private static IFluidHandler fluidAt(GameTestHelper test, BlockPos pos, Direction direction) {
        return test.getBlockEntity(pos).getCapability(ForgeCapabilities.FLUID_HANDLER, direction).orElseThrow(
            () -> new IllegalStateException("Missing fluid capability at " + pos + " on " + direction));
    }
}
