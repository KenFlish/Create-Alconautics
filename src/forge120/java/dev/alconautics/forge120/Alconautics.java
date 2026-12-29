package dev.alconautics.forge120;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;
import java.util.function.Consumer;

@Mod(Alconautics.ID)
public final class Alconautics {
    public static final String ID = "alconautics";
    static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(ForgeRegistries.FLUIDS, ID);
    static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, ID);
    static final DeferredRegister<BlockEntityType<?>> ENTITIES =
        DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    static final RegistryObject<Block> TOWER = BLOCKS.register("distillation_tank",
        () -> new MachineBlock(true));
    static final RegistryObject<Block> COIL = BLOCKS.register("coil_condenser",
        () -> new MachineBlock(false));
    static final RegistryObject<BlockEntityType<Distillery>> MACHINE = ENTITIES.register("distillery",
        () -> BlockEntityType.Builder.of(Distillery::new, TOWER.get(), COIL.get()).build(null));
    static final RegistryObject<Item> CONTROLLER = ITEMS.register("distillation_controller",
        () -> new ControllerItem(new Item.Properties()));
    static final RegistryObject<Item> CONDENSER = ITEMS.register("coil_condenser",
        () -> new BlockItem(COIL.get(), new Item.Properties()));
    static final RegistryObject<Item> MOONSHINE_BOTTLE = ITEMS.register("grain_moonshine",
        () -> new MoonshineBottle(new Item.Properties().stacksTo(16).food(new FoodProperties.Builder()
            .nutrition(1).saturationMod(0.1f).alwaysEat().build())));
    static final Liquid MASH = new Liquid("grain_mash", "mash", true);
    static final Liquid VAPOUR = new Liquid("grain_moonshine_vapour", "moonshine", false);
    static final Liquid MOONSHINE = new Liquid("grain_moonshine", "moonshine", true);

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
            .title(net.minecraft.network.chat.Component.translatable("itemGroup.alconautics"))
            .icon(() -> new ItemStack(MOONSHINE_BOTTLE.get()))
            .displayItems((parameters, items) -> {
                items.accept(MOONSHINE_BOTTLE.get());
                items.accept(CONTROLLER.get());
                items.accept(CONDENSER.get());
                items.accept(MASH.bucket.get());
                items.accept(MOONSHINE.bucket.get());
            }).build());
    }

    public Alconautics() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        FLUIDS.register(bus);
        TYPES.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
        if (Boolean.getBoolean("alconautics.previewGameTest") && Boolean.getBoolean("forge.gameTestServer")
                && net.minecraftforge.fml.loading.FMLLoader.isProduction()) {
            bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent setup) ->
                setup.enqueueWork(DistilleryGameTests::enablePackagedRun));
        }
    }

    static ResourceLocation id(String path) {
        return new ResourceLocation(ID, path);
    }

    static final class Liquid {
        final RegistryObject<Fluid> source;
        final RegistryObject<Fluid> flowing;
        final RegistryObject<FluidType> type;
        final RegistryObject<Block> block;
        final RegistryObject<Item> bucket;

        Liquid(String name, String texture, boolean placeable) {
            type = TYPES.register(name, () -> new FluidType(FluidType.Properties.create()
                .density(placeable ? 1000 : -100).viscosity(placeable ? 1000 : 100)) {
                @Override
                public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(new IClientFluidTypeExtensions() {
                        @Override
                        public ResourceLocation getStillTexture() {
                            return texture.equals("mash") ? new ResourceLocation("minecraft", "block/water_still") : id("block/moonshine_still");
                        }

                        @Override
                        public ResourceLocation getFlowingTexture() {
                            return texture.equals("mash") ? new ResourceLocation("minecraft", "block/water_flow") : id("block/moonshine_flow");
                        }
                        @Override
                        public int getTintColor() {
                            return texture.equals("mash") ? 0xFF9C7855 : 0xFFFFFFFF;
                        }
                    });
                }
            });
            source = FLUIDS.register(name, () -> new ForgeFlowingFluid.Source(properties()));
            flowing = FLUIDS.register("flowing_" + name, () -> new ForgeFlowingFluid.Flowing(properties()));
            block = placeable ? BLOCKS.register(name + "_liquid", () -> new LiquidBlock(
                () -> (ForgeFlowingFluid) source.get(), BlockBehaviour.Properties.copy(Blocks.WATER))) : null;
            bucket = placeable ? ITEMS.register(name + "_bucket", () -> new BucketItem(source,
                new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))) : null;
        }

        private ForgeFlowingFluid.Properties properties() {
            var properties = new ForgeFlowingFluid.Properties(type, source, flowing);
            if (block != null) {
                properties.block(() -> (LiquidBlock) block.get()).bucket(bucket);
            }
            return properties;
        }
    }
}
