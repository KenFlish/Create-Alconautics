package dev.alconautics.forge120;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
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
    static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, ID);
    static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(ForgeRegistries.FLUIDS, ID);
    static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, ID);
    static final DeferredRegister<BlockEntityType<?>> ENTITIES =
        DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final RegistryObject<Block> TOWER = BLOCKS.register("distillation_tank",
        () -> new MachineBlock(true));
    static final RegistryObject<Block> COIL = BLOCKS.register("coil_condenser",
        CoilBlock::new);
    static final RegistryObject<Block> DRY_CHAMBER = BLOCKS.register("dry_chamber", DryChamberBlock::new);
    static final RegistryObject<BlockEntityType<DryChamber>> DRY_ENTITY = ENTITIES.register("dry_chamber",
        () -> BlockEntityType.Builder.of(DryChamber::new, DRY_CHAMBER.get()).build(null));
    static final RegistryObject<BlockEntityType<Distillery>> MACHINE = ENTITIES.register("distillery",
        () -> BlockEntityType.Builder.of(Distillery::new, TOWER.get(), COIL.get()).build(null));
    static final RegistryObject<Item> CONTROLLER = ITEMS.register("distillation_controller",
        () -> new ControllerItem(new Item.Properties()));
    static final RegistryObject<Item> CONDENSER = ITEMS.register("coil_condenser",
        () -> new BlockItem(COIL.get(), new Item.Properties()));
    static final RegistryObject<Item> DRY_CHAMBER_ITEM = ITEMS.register("dry_chamber",
        () -> new BlockItem(DRY_CHAMBER.get(), new Item.Properties()));
    static final RegistryObject<Item> MOONSHINE_BOTTLE = ITEMS.register("grain_moonshine",
        () -> new MoonshineBottle(new Item.Properties().stacksTo(16).food(new FoodProperties.Builder()
            .nutrition(1).saturationMod(0.1f).alwaysEat().build()), 1));
    static final RegistryObject<Item> HERBAL_MOONSHINE_BOTTLE = ITEMS.register("grain_moonshine_long",
        () -> new MoonshineBottle(new Item.Properties().stacksTo(16).food(new FoodProperties.Builder()
            .nutrition(1).saturationMod(0.1f).alwaysEat().build()), 2));
    static final RegistryObject<Item> BARREL_MOONSHINE_BOTTLE = ITEMS.register("grain_moonshine_strong",
        () -> agedBottle(2));
    static final RegistryObject<Item> AGED_MOONSHINE_BOTTLE = ITEMS.register("grain_moonshine_aged",
        () -> agedBottle(3));
    static final RegistryObject<MobEffect> DRUNK = EFFECTS.register("drunkenness",
        () -> new MobEffect(MobEffectCategory.HARMFUL, 0xc2803d) {});
    static final RegistryObject<MobEffect> HANGOVER = EFFECTS.register("hangover",
        () -> new MobEffect(MobEffectCategory.HARMFUL, 0xaa7843) {});
    static final RegistryObject<MobEffect> COURAGE = EFFECTS.register("courage", CourageEffect::new);
    static final RegistryObject<Block> SHOT_GLASSES = BLOCKS.register("shot_glasses",
        () -> new ShotGlassBlock(BlockBehaviour.Properties.copy(Blocks.GLASS).instabreak().noOcclusion().noCollission().noLootTable()));
    static final RegistryObject<Block> BOTTLE_DISPLAY = BLOCKS.register("moonshine_bottle",
        () -> new BottleDisplayBlock(BlockBehaviour.Properties.copy(Blocks.GLASS).instabreak().noOcclusion().noCollission().noLootTable()));
    static final RegistryObject<BlockEntityType<ShotGlassBE>> SHOT_GLASS_BE = ENTITIES.register("shot_glasses",
        () -> BlockEntityType.Builder.of(ShotGlassBE::new, SHOT_GLASSES.get(), BOTTLE_DISPLAY.get()).build(null));
    static final RegistryObject<Item> SHOT_GLASS = ITEMS.register("shot_glass",
        () -> new ShotGlassItem(SHOT_GLASSES.get(), new Item.Properties().stacksTo(8)));
    static final RegistryObject<Item> OPENED_DRINK = ITEMS.register("opened_drink",
        () -> new OpenedDrinkItem(new Item.Properties().stacksTo(1)));

    static final Liquid MASH = new Liquid("grain_mash", "mash", true);
    public static final Liquid VAPOUR = new Liquid("grain_moonshine_vapour", "moonshine", false);
    static final Liquid MOONSHINE = new Liquid("grain_moonshine", "moonshine", true);
    public static final Liquid HERBAL_VAPOUR = new Liquid("grain_moonshine_long_vapour", "moonshine", false);
    static final Liquid HERBAL_MOONSHINE = new Liquid("grain_moonshine_long", "moonshine", true);
    static final Liquid BARREL_MOONSHINE = new Liquid("grain_moonshine_strong", "moonshine", true);
    static final Liquid AGED_MOONSHINE = new Liquid("grain_moonshine_aged", "moonshine", true);

    static {
        Tincture.register();
        TABS.register("main", () -> CreativeModeTab.builder()
            .title(net.minecraft.network.chat.Component.translatable("itemGroup.alconautics"))
            .icon(() -> new ItemStack(MOONSHINE_BOTTLE.get()))
            .displayItems((parameters, items) -> {
                items.accept(MOONSHINE_BOTTLE.get());
                items.accept(HERBAL_MOONSHINE_BOTTLE.get());
                items.accept(BARREL_MOONSHINE_BOTTLE.get());
                items.accept(AGED_MOONSHINE_BOTTLE.get());
                for (var kind : Tincture.values()) items.accept(Tincture.bottle(kind, kind == Tincture.HERBAL ? 2 : 1));
                items.accept(SHOT_GLASS.get());
                items.accept(CONTROLLER.get());
                items.accept(CONDENSER.get());
                items.accept(DRY_CHAMBER_ITEM.get());
                items.accept(MASH.bucket.get());
                items.accept(MOONSHINE.bucket.get());
            }).build());
    }

    public Alconautics() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        FLUIDS.register(bus);
        EFFECTS.register(bus);
        TYPES.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
        bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent setup) ->
            setup.enqueueWork(() -> {
                DryArmPoint.register();
                var registry = com.simibubi.create.api.effect.OpenPipeEffectHandler.REGISTRY;
                registry.register(MOONSHINE.source.get(), (level, area, stack) -> Alcohol.spray(level, area));
                registry.register(HERBAL_MOONSHINE.source.get(), (level, area, stack) -> Alcohol.spray(level, area, 2));
                registry.register(BARREL_MOONSHINE.source.get(), (level, area, stack) -> Alcohol.spray(level, area, 2));
                registry.register(AGED_MOONSHINE.source.get(), (level, area, stack) -> Alcohol.spray(level, area, 3));
                Tincture.registerSprays();
                if (net.minecraftforge.fml.ModList.get().isLoaded("createbigcannons")) {
                    for (var liquid : java.util.List.of(MOONSHINE, HERBAL_MOONSHINE, BARREL_MOONSHINE, AGED_MOONSHINE)) {
                        BigCannonsCompat.register(liquid);
                    }
                    Tincture.registerCannonFluids();
                }
            }));
        if (Boolean.getBoolean("alconautics.previewGameTest") && Boolean.getBoolean("forge.gameTestServer")
                && net.minecraftforge.fml.loading.FMLLoader.isProduction()) {
            bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent setup) ->
                setup.enqueueWork(DistilleryGameTests::enablePackagedRun));
        }
    }

    static ResourceLocation id(String path) {
        return new ResourceLocation(ID, path);
    }

    private static Item agedBottle(int quality) {
        return new MoonshineBottle(new Item.Properties().stacksTo(16).food(new FoodProperties.Builder()
            .nutrition(1).saturationMod(0.1f).alwaysEat().build()), quality);
    }

    public static final class Liquid {
        public final RegistryObject<Fluid> source;
        final RegistryObject<Fluid> flowing;
        final RegistryObject<FluidType> type;
        final RegistryObject<Block> block;
        final RegistryObject<Item> bucket;

        Liquid(String name, String texture, boolean placeable) {
            this(name, texture, placeable, true, 0xffffffff);
        }

        Liquid(String name, String texture, boolean placeable, boolean exposeBucket, int tint) {
            type = TYPES.register(name, () -> new FluidType(FluidType.Properties.create()
                .density(placeable ? 1000 : -100).viscosity(placeable ? 1000 : 100)) {
                @Override
                public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(new IClientFluidTypeExtensions() {
                        @Override
                        public ResourceLocation getStillTexture() {
                            return texture.equals("mash") ? new ResourceLocation("minecraft", "block/water_still") : id("block/" + texture + "_still");
                        }

                        @Override
                        public ResourceLocation getFlowingTexture() {
                            return texture.equals("mash") ? new ResourceLocation("minecraft", "block/water_flow") : id("block/" + texture + "_flow");
                        }
                        @Override
                        public int getTintColor() {
                            return texture.equals("mash") ? 0xFF9C7855 : tint;
                        }
                    });
                }
            });
            source = FLUIDS.register(name, () -> new ForgeFlowingFluid.Source(properties()));
            flowing = FLUIDS.register("flowing_" + name, () -> new ForgeFlowingFluid.Flowing(properties()));
            block = placeable ? BLOCKS.register(name + "_liquid", () -> new LiquidBlock(
                () -> (ForgeFlowingFluid) source.get(), BlockBehaviour.Properties.copy(Blocks.WATER))) : null;
            bucket = placeable && exposeBucket ? ITEMS.register(name + "_bucket", () -> new BucketItem(source,
                new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))) : null;
        }

        private ForgeFlowingFluid.Properties properties() {
            var properties = new ForgeFlowingFluid.Properties(type, source, flowing);
            if (block != null) {
                properties.block(() -> (LiquidBlock) block.get());
                if (bucket != null) properties.bucket(bucket);
            }
            return properties;
        }
    }
}
