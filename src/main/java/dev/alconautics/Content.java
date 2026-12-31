package dev.alconautics;

import java.util.*;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.*;
import net.neoforged.neoforge.registries.*;

public final class Content {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Alconautics.ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Alconautics.ID);
    public static final DeferredRegister<BlockEntityType<?>> BES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Alconautics.ID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(Registries.FLUID, Alconautics.ID);
    public static final DeferredRegister<FluidType> TYPES = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, Alconautics.ID);
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Alconautics.ID);
    public static final DeferredRegister.DataComponents COMPONENTS =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Alconautics.ID);
    public static final DeferredHolder<net.minecraft.core.component.DataComponentType<?>, net.minecraft.core.component.DataComponentType<PouredDrinks.Drink>> POURED_DRINK =
        COMPONENTS.registerComponentType("poured_drink", builder -> builder.persistent(PouredDrinks.Drink.CODEC).networkSynchronized(PouredDrinks.Drink.STREAM_CODEC));
    public static final DeferredBlock<ShotGlassBlock> SHOT_GLASSES = BLOCKS.register("shot_glasses",
        () -> new ShotGlassBlock(BlockBehaviour.Properties.of().strength(.3f).sound(SoundType.GLASS).noOcclusion()));
    public static final DeferredItem<ShotGlassItem> SHOT_GLASS = ITEMS.register("shot_glass",
        () -> new ShotGlassItem(SHOT_GLASSES.get(), new Item.Properties().stacksTo(8)));
    public static final DeferredItem<OpenedDrinkItem> OPENED_DRINK = ITEMS.register("opened_drink",
        () -> new OpenedDrinkItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShotGlassBE>> SHOT_GLASS_BE =
        BES.register("shot_glasses", () -> BlockEntityType.Builder.of(ShotGlassBE::new, SHOT_GLASSES.get()).build(null));
    private static BlockBehaviour.Properties machine() { return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(3).sound(SoundType.COPPER).noOcclusion(); }
    public static final DeferredBlock<MachineBlock> HEAD = BLOCKS.register("distillation_head", () -> new MachineBlock(machine(), MachineBlock.Kind.HEAD));
    public static final DeferredBlock<MachineBlock> COOLER = BLOCKS.register("condenser_base", () -> new MachineBlock(machine(), MachineBlock.Kind.COOLER));
    public static final DeferredBlock<TowerBlock> TOWER = BLOCKS.register("distillation_tank", () -> new TowerBlock(machine()));
    public static final DeferredBlock<CoilBlock> COIL = BLOCKS.register("coil_condenser", () -> new CoilBlock(machine()));
    public static final DeferredBlock<DryChamberBlock> DRY = BLOCKS.register("dry_chamber", () -> new DryChamberBlock(machine()));
    public static final DeferredBlock<BottleBlock> BOTTLE = BLOCKS.register("moonshine_bottle", () -> {
        var props=BlockBehaviour.Properties.of().instabreak().sound(SoundType.GLASS).noOcclusion();
        return net.neoforged.fml.ModList.get().isLoaded("sable")?dev.alconautics.compat.SableCompat.createBottle(props):new BottleBlock(props);
    });
    public static final DeferredBlock<TinctureBlock> TINCTURE_BOTTLES=BLOCKS.register("tincture_bottles",() -> new TinctureBlock(BlockBehaviour.Properties.of().instabreak().sound(SoundType.GLASS).noOcclusion()));
    public static final DeferredItem<BlockItem> HEAD_ITEM = ITEMS.registerSimpleBlockItem(HEAD);
    public static final DeferredItem<BlockItem> COOLER_ITEM = ITEMS.registerSimpleBlockItem(COOLER);
    public static final DeferredItem<BlockItem> DRY_ITEM = ITEMS.registerSimpleBlockItem(DRY);
    public static final DeferredItem<BlockItem> COIL_ITEM = ITEMS.registerSimpleBlockItem(COIL);
    public static final DeferredItem<TowerControllerItem> CONTROLLER = ITEMS.register("distillation_controller",
        () -> new TowerControllerItem(new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<BottleBE>> BOTTLE_BE = BES.register("moonshine_bottle",() -> BlockEntityType.Builder.of(BottleBE::new,BOTTLE.get(),TINCTURE_BOTTLES.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HeadBE>> HEAD_BE = BES.register("distillation_head", () -> BlockEntityType.Builder.of(HeadBE::new, HEAD.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CoolerBE>> COOLER_BE = BES.register("condenser_base", () -> BlockEntityType.Builder.of(CoolerBE::new, COOLER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DryBE>> DRY_BE = BES.register("dry_chamber", () -> BlockEntityType.Builder.of(DryBE::new, DRY.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TowerBE>> TOWER_BE = BES.register("distillation_tank",
        () -> BlockEntityType.Builder.of(TowerBE::new,TOWER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CoilBE>> COIL_BE = BES.register("coil_condenser",
        () -> BlockEntityType.Builder.of(CoilBE::new,COIL.get()).build(null));
    public static final DeferredHolder<MobEffect, MobEffect> GROW = EFFECTS.register("growth", () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xe4c277) {});
    public static final DeferredHolder<MobEffect, MobEffect> SHRINK = EFFECTS.register("shrinking", () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xcc6688) {});
    public static final DeferredHolder<MobEffect,MobEffect> COURAGE=EFFECTS.register("courage",CourageEffect::new);
    public static final DeferredHolder<MobEffect,MobEffect> VIGOUR=EFFECTS.register("vigour",VigourEffect::new);
    public static final DeferredHolder<MobEffect,MobEffect> DRUNK=EFFECTS.register("drunkenness",
        () -> new MobEffect(MobEffectCategory.HARMFUL,0xc2803d) {});
    public static final DeferredHolder<MobEffect,MobEffect> HANGOVER=EFFECTS.register("hangover",
        () -> new MobEffect(MobEffectCategory.HARMFUL,0xaa7843) {});
    public static final Map<Drink.Kind, FluidSet> MASH = new EnumMap<>(Drink.Kind.class);
    public static final Map<Drink, FluidSet> VAPOUR = new LinkedHashMap<>(), SPIRITS = new LinkedHashMap<>();
    public static final Map<Drink, DeferredItem<MoonshineItem>> DRINKS = new LinkedHashMap<>();
    public static final List<FluidSet> ALL_FLUIDS = new ArrayList<>();
    public static final Map<Tincture,FluidSet> TINCTURES=new EnumMap<>(Tincture.class);
    public static final Map<Tincture,DeferredItem<TinctureItem>> TINCTURE_ITEMS=new EnumMap<>(Tincture.class);
    public static final Map<FluidSet,Tincture> TINCTURE_FLUIDS=new LinkedHashMap<>();
    static {
        for (var kind : Drink.Kind.values()) MASH.put(kind, fluid(kind.id() + "_mash", false,true));
        for (var drink : Drink.ALL) {
            SPIRITS.put(drink, fluid(drink.id(), false,true));
            VAPOUR.put(drink, fluid(drink.id() + "_vapour", true,false));
            DRINKS.put(drink, ITEMS.register(drink.id(), () -> new MoonshineItem(new Item.Properties().stacksTo(16), drink)));
        }
        for(var tincture:Tincture.values()) {
            var base=fluid(tincture.id(),false,false);
            TINCTURES.put(tincture,base);
            TINCTURE_FLUIDS.put(base,tincture);
            TINCTURE_FLUIDS.put(fluid(tincture.id()+"_quality_2",false,false),tincture);
            TINCTURE_FLUIDS.put(fluid(tincture.id()+"_quality_3",false,false),tincture);
            TINCTURE_ITEMS.put(tincture,ITEMS.register(tincture.id(),() -> new TinctureItem(new Item.Properties().stacksTo(16),tincture)));
        }
    }
    public static final class FluidSet {
        public DeferredHolder<FluidType, FluidType> type;
        public DeferredHolder<Fluid, BaseFlowingFluid.Source> source;
        public DeferredHolder<Fluid, BaseFlowingFluid.Flowing> flowing;
        public DeferredItem<BucketItem> bucket;
        public DeferredBlock<LiquidBlock> block;
        public final String id;
        FluidSet(String id) { this.id = id; }
        public FluidStack stack(int amount) { return new FluidStack(source.get(), amount); }
        public boolean matches(Fluid fluid) { return fluid == source.get() || fluid == flowing.get(); }
    }
    private static FluidSet fluid(String id,boolean gas,boolean pourable) {
        var set = new FluidSet(id);
        set.type = TYPES.register(id, () -> new FluidType(FluidType.Properties.create().descriptionId("fluid.alconautics." + id)
            .density(gas ? -100 : 1000).viscosity(gas ? 100 : 1000).canSwim(false).canDrown(false)) {});
        if (pourable) {
            set.block=BLOCKS.register(id+"_liquid",() -> new LiquidBlock(set.source.get(),
                BlockBehaviour.Properties.ofFullCopy(Blocks.WATER)));
            set.bucket=ITEMS.register(id+"_bucket",() -> new BucketItem(set.source.get(),
                new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
        }
        Supplier<BaseFlowingFluid.Properties> props = () -> {
            var properties=new BaseFlowingFluid.Properties(set.type,set.source,set.flowing);
            return pourable?properties.block(set.block).bucket(set.bucket):properties;
        };
        set.source = FLUIDS.register(id, () -> new BaseFlowingFluid.Source(props.get()));
        set.flowing = FLUIDS.register("flowing_" + id, () -> new BaseFlowingFluid.Flowing(props.get()));
        ALL_FLUIDS.add(set);
        return set;
    }
    public static Drink.Kind mashKind(Fluid fluid) { return MASH.entrySet().stream().filter(e -> e.getValue().matches(fluid)).map(Map.Entry::getKey).findFirst().orElse(null); }
    public static Drink vapour(Fluid fluid) { return VAPOUR.entrySet().stream().filter(e -> e.getValue().matches(fluid)).map(Map.Entry::getKey).findFirst().orElse(null); }
    public static Drink spirit(Fluid fluid) { return SPIRITS.entrySet().stream().filter(e -> e.getValue().matches(fluid)).map(Map.Entry::getKey).findFirst().orElse(null); }
    public static boolean finishedDrink(Fluid fluid) { return spirit(fluid)!=null || TINCTURE_FLUIDS.keySet().stream().anyMatch(set -> set.matches(fluid)); }
    public static void register(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); BES.register(bus); TYPES.register(bus); FLUIDS.register(bus); EFFECTS.register(bus); COMPONENTS.register(bus); }
}
