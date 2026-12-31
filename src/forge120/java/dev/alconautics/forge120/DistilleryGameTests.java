package dev.alconautics.forge120;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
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
    @GameTest(template = "distillery", timeoutTicks = 40)
    public static void optionalDrinkIntegrations(GameTestHelper test) {
        var mods = net.minecraftforge.fml.ModList.get();
        if (mods.isLoaded("createdieselgenerators")) {
            var sprayer = ForgeRegistries.ITEMS.getValue(new ResourceLocation("createdieselgenerators", "chemical_sprayer"));
            test.assertTrue(sprayer != null && sprayer != Items.AIR, "Diesel Generators must supply its sprayer");
            for (var drink : java.util.List.of(Alconautics.MOONSHINE, Alconautics.HERBAL_MOONSHINE,
                    Alconautics.BARREL_MOONSHINE, Alconautics.AGED_MOONSHINE)) {
                var tank = sprayer.getDefaultInstance().getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).orElseThrow(IllegalStateException::new);
                test.assertTrue(tank.fill(new FluidStack(drink.source.get(), 100), FluidAction.EXECUTE) == 100,
                    "Diesel Generators must accept every moonshine grade");
            }
        }
        if (mods.isLoaded("vinery")) {
            var bottle = Tincture.bottle(Tincture.BERRY, 3).getDefaultInstance();
            var shelf = ForgeRegistries.BLOCKS.getValues().stream()
                .filter(block -> block.getClass().getName().equals("net.satisfy.vinery.core.block.BigBottleStorageBlock"))
                .findFirst().orElseThrow();
            try {
                var accepts = shelf.getClass().getMethod("canInsertStack", ItemStack.class);
                test.assertTrue((boolean) accepts.invoke(shelf, bottle), "Vinery must accept quality III tincture in a large shelf");
                test.assertTrue(!(boolean) accepts.invoke(shelf, Alconautics.SHOT_GLASS.get().getDefaultInstance()),
                    "Shot glasses must stay out of the large shelf");
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException(exception);
            }
        }
        if (mods.isLoaded("createbigcannons")) {
            var target = test.spawn(net.minecraft.world.entity.EntityType.PIG, new BlockPos(2, 1, 2));
            var center = target.position();
            test.assertTrue(rbasamoyai.createbigcannons.munitions.big_cannon.fluid_shell.FluidBlobEffectRegistry
                .effectOnFluidShellExplode(Alconautics.MOONSHINE.source.get(), test.getLevel(), center.x, center.y, center.z, 2),
                "Create Big Cannons must look up the moonshine payload");
            test.assertTrue(Alcohol.ownLevel(target) == 1, "A nearby entity must receive one dose");
        }
        test.succeed();
    }

    @GameTest(template = "distillery", timeoutTicks = 40)
    public static void dryChamberIsAnArmDestination(GameTestHelper test) {
        var pos = new BlockPos(2, 1, 2);
        test.setBlock(pos, Alconautics.DRY_CHAMBER.get());
        var worldPos = test.absolutePos(pos);
        var level = test.getLevel();
        var type = com.simibubi.create.api.registry.CreateBuiltInRegistries.ARM_INTERACTION_POINT_TYPE
            .get(Alconautics.id("dry_chamber"));
        test.assertTrue(type != null && type.canCreatePoint(level, worldPos, test.getBlockState(pos)),
            "Create must recognize the dry chamber as an arm destination");
        var destination = type.createPoint(level, worldPos, test.getBlockState(pos));
        var herb = new ItemStack(Items.FERN, 2);
        var chamber = (DryChamber) test.getBlockEntity(pos);
        test.assertTrue(destination.insert(herb, true).isEmpty() && chamber.treatmentCapacity() == 0,
            "Simulating an arm deposit must not consume an herb");
        test.assertTrue(destination.insert(herb, false).isEmpty() && chamber.treatmentCapacity() == 2000,
            "The arm must deposit both herbs");
        test.assertTrue(destination.extract(0, 1, false).isEmpty(), "An arm cannot remove herbs from the chamber");
        test.succeed();
    }

    @GameTest(template = "distillery", timeoutTicks = 40)
    public static void picklesCanBeEatenAndPlaced(GameTestHelper test) {
        var player = test.makeMockSurvivalPlayer();
        var stack = new ItemStack(Items.SEA_PICKLE, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        Alcohol.addMoonshine(player);
        var used = Items.SEA_PICKLE.use(test.getLevel(), player, InteractionHand.MAIN_HAND);
        test.assertTrue(used.getResult().consumesAction(), "A sea pickle must be edible at full hunger");
        Items.SEA_PICKLE.finishUsingItem(stack, test.getLevel(), player);
        Alcohol.drinkFinished(player, stack);
        test.assertTrue(stack.getCount() == 1 && Alcohol.ownLevel(player) == 1,
            "One pickle must consume one item and sober the player by one level");
        var floor = new BlockPos(2, 1, 2);
        test.setBlock(floor, Blocks.STONE);
        var world = test.absolutePos(floor);
        var hit = new BlockHitResult(Vec3.atCenterOf(world).add(0, .5, 0), Direction.UP, world, false);
        Items.SEA_PICKLE.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        test.assertBlockPresent(Blocks.SEA_PICKLE, floor.above());
        test.succeed();
    }

    @GameTest(template = "distillery", timeoutTicks = 45)
    public static void breweryBarrelStoresAndAgesDrinks(GameTestHelper test) {
        if (!net.minecraftforge.fml.ModList.get().isLoaded("brewery")) {
            test.succeed();
            return;
        }
        var level = test.getLevel();
        BlockPos base = new BlockPos(3, 1, 3);
        Direction facing = Direction.EAST;
        String[] ids = {"barrel_main", "barrel_main_head", "barrel_right", "barrel_head_right"};
        BlockPos headRight = base.relative(facing.getOpposite()).relative(facing.getCounterClockWise());
        for (int i = 0; i < ids.length; i++) {
            BlockPos part = (i & 1) == 0 ? base : base.relative(facing.getOpposite());
            if ((i & 2) != 0) part = part.relative(facing.getCounterClockWise());
            Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("brewery", ids[i]));
            for (var half : net.minecraft.world.level.block.state.properties.DoubleBlockHalf.values()) {
                BlockPos target = half == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER ? part.above() : part;
                level.setBlock(test.absolutePos(target), block.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
                    .setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, half), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }

        var player = test.makeMockSurvivalPlayer();
        var moonshine = new ItemStack(Alconautics.HERBAL_MOONSHINE_BOTTLE.get(), 2);
        moonshine.setHoverName(net.minecraft.network.chat.Component.literal("Reserve"));
        player.setItemInHand(InteractionHand.MAIN_HAND, moonshine);
        var clicked = test.absolutePos(headRight.above());
        var hit = new BlockHitResult(Vec3.atCenterOf(clicked), Direction.NORTH, clicked, false);
        var interaction = new net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock(
            player, InteractionHand.MAIN_HAND, clicked, hit);
        BreweryAging.interact(interaction);
        test.assertTrue(interaction.isCanceled() && moonshine.getCount() == 1,
            "Right-clicking the upper head must deposit exactly one bottle");
        var tincture = new ItemStack(Tincture.bottle(Tincture.BERRY, 2));
        var anchor = test.absolutePos(base);
        test.assertTrue(BreweryAging.insert(level, anchor, tincture), "The base must accept a tincture from another side");
        test.assertTrue(BreweryAging.insert(level, anchor, new ItemStack(Alconautics.MOONSHINE_BOTTLE.get()))
            && BreweryAging.insert(level, clicked, tincture) && !BreweryAging.insert(level, clicked, tincture),
            "The entire barrel must share four slots");
        var saved = BreweryAging.get(level).save(new CompoundTag());
        var batches = saved.getList("Barrels", 10);
        for (int i = 0; i < batches.size(); i++) {
            var batch = batches.getCompound(i);
            if (batch.getLong("Position") != anchor.asLong()) continue;
            var bottles = batch.getList("Bottles", 10);
            for (int j = 0; j < bottles.size(); j++) {
                var stored = bottles.getCompound(j);
                stored.putLong("Inserted", level.getGameTime() - BarrelAging.AGING_TICKS);
                var original = stored.getCompound("Item").getCompound("tag");
                if (original.contains("AlconauticsTinctureBorn")) {
                    long born = original.getLong("AlconauticsTinctureBorn");
                    original.putLong("AlconauticsTinctureBorn", born - BarrelAging.AGING_TICKS);
                }
            }
        }
        var reloaded = BreweryAging.load(saved);
        var aged = reloaded.take(clicked, level);
        test.assertTrue(aged.is(Alconautics.AGED_MOONSHINE_BOTTLE.get()) && aged.getHoverName().getString().equals("Reserve"),
            "Maturing and saving must preserve the name and raise moonshine quality only once");
        var agedTincture = reloaded.take(anchor, level);
        test.assertTrue(agedTincture.is(Tincture.bottle(Tincture.BERRY, 2)) && TinctureBottle.age(agedTincture) == 5,
            "Brewery must increase tincture duration without changing potency");
        test.assertTrue(reloaded.take(anchor, level).is(Alconautics.BARREL_MOONSHINE_BOTTLE.get()),
            "Plain moonshine must reach quality II");
        test.setBlock(headRight.above(), Blocks.AIR);
        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
            new net.minecraft.world.phys.AABB(anchor).inflate(3));
        test.assertTrue(drops.stream().map(net.minecraft.world.entity.item.ItemEntity::getItem)
            .filter(stack -> stack.is(Tincture.bottle(Tincture.BERRY, 2))).mapToInt(ItemStack::getCount).sum() == 2,
            "Breaking one barrel segment must drop its contents exactly once");
        test.succeed();
    }

    @GameTest(template = "distillery", timeoutTicks = 40)
    public static void foreignAlcoholCombinesWithMoonshine(GameTestHelper test) {
        var player = test.makeMockSurvivalPlayer();
        var brewery = ForgeRegistries.MOB_EFFECTS.getValue(Alcohol.BREWERY);
        var tipsy = ForgeRegistries.MOB_EFFECTS.getValue(Alcohol.TIPSY);
        int expected = 2;
        Alcohol.addMoonshine(player);
        if (brewery != null) {
            player.addEffect(new net.minecraft.world.effect.MobEffectInstance(brewery, 600, 0));
            expected++;
        }
        int tipsyLevel = 0;
        if (tipsy != null) {
            var vodka = ForgeRegistries.ITEMS.getValue(new ResourceLocation("brewinandchewin", "vodka"));
            test.assertTrue(vodka != null && vodka != Items.AIR, "Brewin' and Chewin's actual vodka item must be present");
            vodka.getDefaultInstance().finishUsingItem(test.getLevel(), player);
            tipsyLevel = Alcohol.foreignLevel(player, Alcohol.TIPSY);
            test.assertTrue(tipsyLevel > 0, "Drinking Brewin' and Chewin's vodka must grant native Tipsy");
            expected += tipsyLevel;
        }
        var brandy = ForgeRegistries.ITEMS.getValue(new ResourceLocation("kaleidoscope_tavern", "brandy"));
        if (brandy != null && brandy != Items.AIR) {
            Alcohol.drinkFinished(player, brandy.getDefaultInstance());
            expected++;
        }
        Alcohol.tick(player);
        test.assertTrue(player.getEffect(Alconautics.DRUNK.get()).getAmplifier() == expected - 1,
            "The three mods' alcohol must add to moonshine once each");
        if (tipsy != null) {
            player.removeEffect(tipsy);
            expected -= tipsyLevel;
            Alcohol.tick(player);
            test.assertTrue(player.getEffect(Alconautics.DRUNK.get()).getAmplifier() == expected - 1,
                "Native Tipsy expiring must remove only its share");
        }
        if (brewery != null) {
            var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("brewery", "breathalyzer"));
            ItemStack tool = item.getDefaultInstance();
            player.setItemInHand(InteractionHand.MAIN_HAND, tool);
            player.startUsingItem(InteractionHand.MAIN_HAND);
            Alcohol.addDose(player, 4);
            try {
                var read = item.getClass().getDeclaredMethod("addNbt", net.minecraft.world.entity.LivingEntity.class);
                read.setAccessible(true);
                read.invoke(item, player);
                test.assertTrue(tool.getOrCreateTag().getString("brewery.drunkenness").equals("DANGER"),
                    "Brewery's real breathalyzer must read Alconautics alcohol");
                Alcohol.clear(player);
                read.invoke(item, player);
                test.assertTrue(tool.getOrCreateTag().getString("brewery.drunkenness").equals("EASY"),
                    "The measurement must leave Brewery's native counter unchanged");
                var api = Class.forName("net.satisfy.brewery.core.effect.alcohol.AlcoholPlayer");
                var nativeAlcohol = api.getMethod("brewery$getAlcohol").invoke(player);
                nativeAlcohol.getClass().getMethod("drink", int.class).invoke(nativeAlcohol, 4);
                Items.MILK_BUCKET.getDefaultInstance().finishUsingItem(test.getLevel(), player);
                int remaining = (int) nativeAlcohol.getClass().getMethod("getDrunkenness").invoke(nativeAlcohol);
                test.assertTrue(remaining == 0, "Milk must also clear Brewery's native counter");
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Could not exercise Brewery's breathalyzer", exception);
            }
        }
        Items.MILK_BUCKET.getDefaultInstance().finishUsingItem(test.getLevel(), player);
        Alcohol.drinkFinished(player, Items.MILK_BUCKET.getDefaultInstance());
        Alcohol.tick(player);
        test.assertTrue(!player.hasEffect(Alconautics.DRUNK.get()) && Alcohol.ownLevel(player) == 0,
            "Milk must clear the Alconautics dose");
        test.succeed();
    }

    @GameTest(template = "distillery", timeoutTicks = 40)
    public static void tinctureRecipesAndSpout(GameTestHelper test) {
        var level = test.getLevel();
        var recipes = level.getRecipeManager();
        test.assertTrue(recipes.byKey(Alconautics.id("crafting/shot_glass")).isPresent(), "Shot glasses must be craftable");
        test.assertTrue(recipes.byKey(Alconautics.id("mixing/herbal_tincture_quality_1")).isEmpty(),
            "Absinthe must start at quality II");
        boolean breweryLoaded = net.minecraftforge.fml.ModList.get().isLoaded("brewery");
        boolean yeastExists = ForgeRegistries.ITEMS.containsKey(new ResourceLocation("farm_and_charm", "yeast"));
        for (String mash : java.util.List.of("wheat_mash", "potato_mash")) {
            String suffix = yeastExists ? "_yeast" : "";
            test.assertTrue(recipes.byKey(Alconautics.id("mixing/" + mash + suffix)).isPresent(),
                "Create must load " + mash + suffix);
            test.assertTrue(recipes.byKey(Alconautics.id("mixing/" + mash + (yeastExists ? "" : "_yeast"))).isEmpty(),
                "Only one ingredient variant of " + mash + " is expected");
        }
        test.assertTrue(level.getServer().getAdvancements().getAdvancement(Alconautics.id("brewery/herbal_notes")) != null,
            "The tincture advancement must load on Forge");

        BlockPos basinPos = new BlockPos(3, 2, 3);
        test.setBlock(basinPos, com.simibubi.create.AllBlocks.BASIN.get());
        var basin = (com.simibubi.create.content.processing.basin.BasinBlockEntity) test.getBlockEntity(basinPos);
        basin.inputInventory.setStackInSlot(0, new ItemStack(Items.DANDELION, 4));
        basin.inputInventory.setStackInSlot(1, new ItemStack(Items.SUGAR, 2));
        var inputTank = basin.inputTank.getPrimaryHandler();
        inputTank.setFluid(new FluidStack(Alconautics.AGED_MOONSHINE.source.get(), 250));
        var recipe = recipes.byKey(Alconautics.id("mixing/dandelion_tincture_quality_3")).orElseThrow();
        test.assertTrue(com.simibubi.create.content.processing.basin.BasinRecipe.match(basin, recipe)
            && com.simibubi.create.content.processing.basin.BasinRecipe.apply(basin, recipe),
            "Create's Basin must process quality III moonshine and the actual ingredients");
        var result = basin.getTanks().getSecond().getPrimaryHandler().getFluid();
        test.assertTrue(result.getFluid() == ForgeRegistries.FLUIDS.getValue(Alconautics.id("dandelion_tincture_quality_3"))
            && result.getAmount() == 250 && inputTank.isEmpty(), "Mixing must use the input and produce quality III tincture");
        for (var kind : Tincture.values()) {
            for (int quality = kind.minQuality; quality <= 3; quality++) {
                String name = kind.id + (quality == kind.minQuality ? "" : "_quality_" + quality);
                for (String category : java.util.List.of("mixing", "filling", "emptying")) {
                    String recipeName = category.equals("mixing") && kind == Tincture.HERBAL && breweryLoaded
                        ? name + "_brewery" : name;
                    test.assertTrue(recipes.byKey(Alconautics.id(category + "/" + recipeName)).isPresent(),
                        "Create must load " + category + "/" + recipeName);
                }
                var fluid = ForgeRegistries.FLUIDS.getValue(Alconautics.id(name));
                var glassBottle = new ItemStack(Items.GLASS_BOTTLE);
                var liquid = new FluidStack(fluid, 300);
                int amount = com.simibubi.create.content.fluids.spout.FillingBySpout.getRequiredAmountForItem(level, glassBottle, liquid);
                test.assertTrue(amount == 250, "Spout must fill a tincture bottle with 250 mB");
                var filled = com.simibubi.create.content.fluids.spout.FillingBySpout.fillItem(level, amount, glassBottle, liquid);
                test.assertTrue(filled.is(Tincture.bottle(kind, quality)) && liquid.getAmount() == 50,
                    "Spout must preserve tincture kind and quality");
            }
        }
        test.succeed();
    }

    @GameTest(template = "distillery", timeoutTicks = 40)
    public static void shotsPreserveQualityAndSplitDoses(GameTestHelper test) {
        var level = test.getLevel();
        var drink = Tincture.bottle(Tincture.BERRY, 3).getDefaultInstance();
        drink.getOrCreateTag().putLong("AlconauticsTinctureBorn", level.getGameTime() - 2 * 8 * 24000L);
        var player = test.makeMockSurvivalPlayer();
        var pos = new BlockPos(2, 2, 2);
        test.setBlock(pos.below(), Blocks.STONE);
        test.setBlock(pos, Alconautics.SHOT_GLASSES.get());
        var glasses = (ShotGlassBE)test.getBlockEntity(pos);
        for (int slot = 0; slot < 4; slot++) glasses.setGlass(slot, Alconautics.SHOT_GLASS.get().getDefaultInstance());
        test.assertTrue(glasses.freeSlot() < 0, "A block can hold four glasses");
        player.setItemInHand(InteractionHand.MAIN_HAND, drink);
        for (int slot = 0; slot < 4; slot++) {
            var center = ShotGlassBlock.center(glasses, slot);
            var world = test.absolutePos(pos);
            var hit = new BlockHitResult(new Vec3(world.getX() + center[0], world.getY() + .2, world.getZ() + center[1]),
                Direction.UP, world, false);
            test.assertTrue(test.getBlockState(pos).use(level, player, InteractionHand.MAIN_HAND, hit).consumesAction(),
                "Every empty glass must accept a serving");
            var filled = PouredDrinks.source(glasses.glass(slot));
            test.assertTrue(filled.is(Tincture.bottle(Tincture.BERRY, 3)) && TinctureBottle.age(filled) == 2,
                "Every serving must keep quality and the duration bonus");
            if (slot < 3) test.assertTrue(PouredDrinks.remaining(player.getMainHandItem()) == 3 - slot,
                "The open bottle must count down one portion at a time");
        }
        test.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "The final serving must return a glass bottle");
        var saved = glasses.saveWithoutMetadata();
        var restored = new ShotGlassBE(test.absolutePos(pos), test.getBlockState(pos));
        restored.load(saved);
        for (int slot = 0; slot < 4; slot++) {
            test.assertTrue(ItemStack.isSameItemSameTags(restored.glass(slot), glasses.glass(0)),
                "Identical servings must stack and survive a save");
            var empty = restored.glass(slot).copy().finishUsingItem(level, player);
            test.assertTrue(empty.is(Alconautics.SHOT_GLASS.get()) && PouredDrinks.source(empty).isEmpty(),
                "Drinking a serving must return the empty shot glass");
        }
        var template = Tincture.BERRY.effect(3, 1);
        var effect = player.getEffect(template.getEffect());
        test.assertTrue(effect != null && effect.getAmplifier() == 2 && effect.getDuration() == 720,
            "A shot of a two-year berry tincture must retain its effect level and halve its aged duration");
        test.assertTrue(player.getPersistentData().getInt("AlconauticsDose") == 1
            && player.getPersistentData().getInt("AlconauticsDoseFraction") == 0,
            "Four tincture shots must add exactly one whole dose");
        test.setBlock(pos.below(), Blocks.AIR);
        test.runAfterDelay(2, () -> {
            test.assertBlockPresent(Blocks.AIR, pos);
            var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(test.absolutePos(pos)).inflate(2));
            test.assertTrue(drops.stream().map(net.minecraft.world.entity.item.ItemEntity::getItem)
                .filter(s -> PouredDrinks.source(s).is(Tincture.bottle(Tincture.BERRY, 3)))
                .mapToInt(ItemStack::getCount).sum() == 4, "Losing support must drop four intact servings");
            test.succeed();
        });
    }

    @GameTest(template = "distillery", timeoutTicks = 30)
    public static void vanillaBarrelAgesMoonshine(GameTestHelper test) {
        var pos = new BlockPos(2, 1, 2);
        test.setBlock(pos, Blocks.BARREL);
        var barrel = (net.minecraft.world.level.block.entity.BarrelBlockEntity)test.getBlockEntity(pos);
        var batch = new ItemStack(Alconautics.HERBAL_MOONSHINE_BOTTLE.get(), 2);
        batch.setHoverName(net.minecraft.network.chat.Component.literal("Test batch"));
        barrel.setItem(0, batch);
        barrel.setItem(1, new ItemStack(Alconautics.MOONSHINE_BOTTLE.get()));
        test.assertTrue(barrel.getItem(0).is(Alconautics.HERBAL_MOONSHINE_BOTTLE.get()),
            "Freshly inserted moonshine must keep its quality");
        var data = barrel.getPersistentData().getCompound("AlconauticsBarrelAging");
        long ready = test.getLevel().getGameTime() - BarrelAging.AGING_TICKS;
        data.getCompound("0").putLong("Since", ready);
        data.getCompound("1").putLong("Since", ready);
        var saved = barrel.saveWithoutMetadata();
        test.setBlock(pos, Blocks.AIR);
        test.setBlock(pos, Blocks.BARREL);
        var restored = (net.minecraft.world.level.block.entity.BarrelBlockEntity)test.getBlockEntity(pos);
        restored.load(saved);
        var matured = restored.removeItem(0, 1);
        test.assertTrue(matured.is(Alconautics.AGED_MOONSHINE_BOTTLE.get()) && matured.hasCustomHoverName()
            && restored.getItem(0).getCount() == 1, "Reloading and splitting must preserve quality III, name and count");
        test.assertTrue(restored.removeItemNoUpdate(1).is(Alconautics.BARREL_MOONSHINE_BOTTLE.get()),
            "Ordinary moonshine must become quality II after a full day");
        restored.setItem(0, Alconautics.HERBAL_MOONSHINE_BOTTLE.get().getDefaultInstance());
        test.assertTrue(restored.removeItem(0, 1).is(Alconautics.HERBAL_MOONSHINE_BOTTLE.get()),
            "A new batch must start its own clock");
        test.assertTrue(test.getLevel().getRecipeManager().byKey(Alconautics.id("filling/aged_moonshine")).isPresent(),
            "Create must load the quality III filling recipe");
        test.succeed();
    }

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
        distilsThroughCreatePump(test, 1, 1, false, false);
    }

    @GameTest(template = "distillery", timeoutTicks = 1300)
    public static void stackedCondenserThroughCreatePump(GameTestHelper test) {
        distilsThroughCreatePump(test, 2, 1, false, false);
    }

    @GameTest(template = "distillery", timeoutTicks = 1300)
    public static void wideCondenserThroughCreatePump(GameTestHelper test) {
        distilsThroughCreatePump(test, 2, 2, false, false);
    }

    @GameTest(template = "distillery", timeoutTicks = 1300)
    public static void dryChamberTreatsVapourThroughOnePump(GameTestHelper test) {
        distilsThroughCreatePump(test, 1, 1, true, true);
    }

    @GameTest(template = "distillery", timeoutTicks = 1300)
    public static void emptyDryChamberPassesOrdinaryVapour(GameTestHelper test) {
        distilsThroughCreatePump(test, 1, 1, true, false);
    }

    private static void distilsThroughCreatePump(GameTestHelper test, int sections, int width,
                                                  boolean hasChamber, boolean treated) {
        BlockPos burner = new BlockPos(2, 1, 2);
        BlockPos base = burner.above();
        BlockPos top = base.above();
        BlockPos pump = top.east();
        BlockPos corner = pump.east();
        BlockPos chamber = corner.below();
        BlockPos coil = corner.below(hasChamber ? 2 : 1);
        BlockPos outputPos = coil.below(sections - 1);
        BlockPos cog = pump.south();
        BlockPos motor = cog.east();

        test.setBlock(burner, withValue(create("blaze_burner").defaultBlockState(), "blaze", "seething"));
        CompoundTag burnerData = new CompoundTag();
        burnerData.putInt("fuelLevel", 2);
        burnerData.putInt("burnTimeRemaining", 2000);
        test.getBlockEntity(burner).load(burnerData);
        test.setBlock(base, ControllerItem.createTank().defaultBlockState());
        test.setBlock(top, ControllerItem.createTank().defaultBlockState());
        test.assertTrue(test.getLevel().getRecipeManager().byKey(Alconautics.id("filling/moonshine")).isPresent(),
            "Create did not load the moonshine filling recipe");

        test.runAfterDelay(5, () -> {
            test.assertTrue(ControllerItem.assemble(test.getLevel(), test.absolutePos(top)),
                "The controller must convert an empty column of Create tanks");
            var whistle = ((Block) com.simibubi.create.AllBlocks.STEAM_WHISTLE.get()).defaultBlockState();
            test.assertTrue(whistle.canSurvive(test.getLevel(), test.absolutePos(top.above())),
                "A Create whistle must mount on the tower");
            test.setBlock(top.above(), whistle);
            IFluidHandler inlet = fluidAt(test, base, Direction.NORTH);
            test.assertTrue(inlet.fill(new FluidStack(Alconautics.MASH.source.get(), 300), FluidAction.EXECUTE) == 300,
                "The base must accept mash");
            fluidAt(test, top, Direction.UP);
            fluidAt(test, top, Direction.EAST);

            for (BlockPos part : BlockPos.betweenClosed(outputPos, coil.offset(width - 1, 0, width - 1))) {
                test.setBlock(part, Alconautics.COIL.get());
            }
            if (hasChamber) {
                test.setBlock(chamber, Alconautics.DRY_CHAMBER.get().defaultBlockState()
                    .setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
            }
            if (treated) {
                var dry = (DryChamber) test.getBlockEntity(chamber);
                var herbs = dry.getCapability(ForgeCapabilities.ITEM_HANDLER).orElseThrow(AssertionError::new);
                test.assertTrue(herbs.insertItem(0, new ItemStack(Items.FERN), false).isEmpty(),
                    "The dry chamber must accept a fern through the item capability");
            }
            test.setBlock(corner, create("fluid_pipe").defaultBlockState()
                .setValue(BlockStateProperties.WEST, true).setValue(BlockStateProperties.DOWN, true));
            test.setBlock(pump, withValue(create("mechanical_pump").defaultBlockState(), "facing", "east"));
            test.setBlock(cog, withValue(create("cogwheel").defaultBlockState(), "axis", "x"));
            test.setBlock(motor, withValue(create("creative_motor").defaultBlockState(), "facing", "west"));
        });
        // The extra pipe section adds propagation time before the condenser receives the whole batch.
        test.runAfterDelay(hasChamber ? 380 : 325, () -> {
            int mash = fluidAt(test, base, Direction.NORTH).getFluidInTank(0).getAmount();
            int vapour = fluidAt(test, top, Direction.EAST).getFluidInTank(0).getAmount();
            int moonshine = fluidAt(test, outputPos, Direction.DOWN).getFluidInTank(treated ? 1 : 0).getAmount();
            test.assertTrue(mash == 200, "The first batch must use 100 mB; burner " + test.getBlockState(burner)
                + ", mash " + mash + " mB");
            test.assertTrue(moonshine == 100, "First batch did not reach the condenser; vapor " + vapour
                + " mB, moonshine " + moonshine + " mB, pump "
                + test.getBlockEntity(pump).saveWithoutMetadata() + ", pipe " + test.getBlockState(corner));
        });
        test.succeedWhen(() -> {
            test.assertBlockPresent(Alconautics.COIL.get(), coil);
            IFluidHandler outlet = fluidAt(test, outputPos, Direction.DOWN);
            test.assertTrue(outlet.getTankCapacity(treated ? 1 : 0) == 4000 * sections * width * width,
                "The outlet must expose the actual capacity of the full condenser");
            FluidStack result = outlet.drain(300, FluidAction.SIMULATE);
            test.assertTrue(result.getFluid() == (treated ? Alconautics.HERBAL_MOONSHINE : Alconautics.MOONSHINE).source.get()
                && result.getAmount() == 300,
                "The Create pump and pipe must deliver 300 mB of vapor to the condenser");
            if (treated) test.assertTrue(((DryChamber) test.getBlockEntity(chamber)).treatmentCapacity() == 700,
                "Only the accepted vapour may consume herb capacity");
            test.assertTrue(fluidAt(test, base, Direction.NORTH).getFluidInTank(0).isEmpty(),
                "Three batches must consume exactly 300 mB of mash");
            var player = test.makeMockSurvivalPlayer();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
            var hit = hit(test, outputPos, Direction.NORTH);
            test.getBlockState(outputPos).use(test.getLevel(), player, InteractionHand.MAIN_HAND, hit);
            test.assertTrue(player.getMainHandItem().is((treated ? Alconautics.HERBAL_MOONSHINE_BOTTLE : Alconautics.MOONSHINE_BOTTLE).get()),
                "Right-clicking the condenser with glass must give a filled bottle");
            test.assertTrue(outlet.getFluidInTank(treated ? 1 : 0).getAmount() == 50, "Bottling must use exactly 250 mB");
        });
    }

    @GameTest(template = "distillery", timeoutTicks = 40)
    public static void incompleteWideCondenserLayerStaysSeparate(GameTestHelper test) {
        var corner = new BlockPos(2, 1, 2);
        for (BlockPos part : BlockPos.betweenClosed(corner, corner.offset(1, 0, 1))) {
            test.setBlock(part, Alconautics.COIL.get());
        }
        var extra = corner.above();
        test.setBlock(extra, Alconautics.COIL.get());
        test.runAfterDelay(4, () -> {
            var bottom = test.getBlockState(corner);
            var upper = test.getBlockState(extra);
            test.assertTrue(bottom.getValue(CoilBlock.QUADRANT) == 1 && bottom.getValue(CoilBlock.TOP)
                && upper.getValue(CoilBlock.QUADRANT) == 0 && upper.getValue(CoilBlock.BOTTOM),
                "A partial second layer must not change the finished 2x2 layer: " + bottom + ", " + upper);
            test.assertTrue(fluidAt(test, corner, Direction.DOWN).getTankCapacity(0) == 16000
                && fluidAt(test, extra, Direction.DOWN).getTankCapacity(0) == 4000,
                "The extra block must not share the wide condenser's storage");
            for (BlockPos part : BlockPos.betweenClosed(extra, extra.offset(1, 0, 1))) {
                test.setBlock(part, Alconautics.COIL.get());
            }
        });
        test.runAfterDelay(8, () -> {
            var upper = test.getBlockState(extra);
            test.assertTrue(upper.getValue(CoilBlock.QUADRANT) == 1 && !upper.getValue(CoilBlock.BOTTOM)
                && fluidAt(test, corner, Direction.DOWN).getTankCapacity(0) == 32000,
                "Completing the floor must join the two 2x2 layers");
            var entity = test.getBlockEntity(extra);
            test.assertTrue(!entity.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.EAST).isPresent()
                && entity.getCapability(ForgeCapabilities.FLUID_HANDLER, Direction.NORTH).isPresent(),
                "Pipes must connect to exterior sides of the upper layer only");
            test.succeed();
        });
    }

    @GameTest(template = "distillery", timeoutTicks = 50)
    public static void condenserSectionsSplitWithoutMovingStoredFluid(GameTestHelper test) {
        var bottom = new BlockPos(2, 1, 2);
        var middle = bottom.above();
        var top = middle.above();
        for (var pos : java.util.List.of(bottom, middle, top)) test.setBlock(pos, Alconautics.COIL.get());
        test.runAfterDelay(3, () -> {
            test.assertTrue(test.getBlockState(top).getValue(CoilBlock.TOP)
                && !test.getBlockState(top).getValue(CoilBlock.BOTTOM)
                && !test.getBlockState(middle).getValue(CoilBlock.TOP)
                && !test.getBlockState(middle).getValue(CoilBlock.BOTTOM)
                && test.getBlockState(bottom).getValue(CoilBlock.BOTTOM)
                && !test.getBlockState(bottom).getValue(CoilBlock.TOP), "The column must pick the correct visual sections");
            var middleEntity = test.getBlockEntity(middle);
            for (Direction face : Direction.values()) {
                test.assertTrue(!middleEntity.getCapability(ForgeCapabilities.FLUID_HANDLER, face).isPresent(),
                    "Middle sections must not expose pipe ports");
            }
            var inlet = fluidAt(test, top, Direction.NORTH);
            var outlet = fluidAt(test, bottom, Direction.SOUTH);
            var vapour = new FluidStack(Alconautics.VAPOUR.source.get(), 8300);
            test.assertTrue(inlet.getTankCapacity(0) == 12000 && outlet.getTankCapacity(0) == 12000,
                "Both ends must see the full column capacity");
            test.assertTrue(inlet.fill(vapour, FluidAction.SIMULATE) == 8300 && inlet.getFluidInTank(0).isEmpty(),
                "A simulated fill must leave all sections unchanged");
            test.assertTrue(inlet.fill(vapour, FluidAction.EXECUTE) == 8300 && vapour.getAmount() == 8300,
                "The inlet must fill across section boundaries without mutating the argument");
            test.setBlock(middle, Blocks.AIR);
        });
        test.runAfterDelay(6, () -> {
            var lower = fluidAt(test, bottom, Direction.UP);
            var upper = fluidAt(test, top, Direction.UP);
            test.assertTrue(lower.getTankCapacity(0) == 4000 && upper.getTankCapacity(0) == 4000,
                "Removing the middle must restore two independent condensers");
            test.assertTrue(lower.getFluidInTank(0).getAmount() == 4000
                && upper.getFluidInTank(0).getAmount() == 300,
                "Each surviving section must retain its own vapour");
            test.succeed();
        });
    }

    @GameTest(template = "distillery", timeoutTicks = 40)
    public static void towerControllerAndDisassembly(GameTestHelper test) {
        var base = new BlockPos(2, 1, 2);
        var middle = base.above();
        var top = middle.above();
        test.setBlock(base, ControllerItem.createTank().defaultBlockState());
        var player = test.makeMockSurvivalPlayer();
        var controller = new ItemStack(Alconautics.CONTROLLER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, controller);
        controller.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(test, base, Direction.NORTH)));
        test.assertTrue(controller.getCount() == 1, "A lone tank must not consume the controller");
        test.setBlock(middle, ControllerItem.createTank().defaultBlockState());
        test.setBlock(top, ControllerItem.createTank().defaultBlockState());
        test.runAfterDelay(5, () -> {
            var tank = fluidAt(test, base, Direction.NORTH);
            test.assertTrue(tank.fill(new FluidStack(Fluids.WATER, 1000), FluidAction.EXECUTE) == 1000,
                "A Create tank must accept water for the occupied-tank check");
            controller.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(test, middle, Direction.NORTH)));
            test.assertTrue(controller.getCount() == 1 && tank.getFluidInTank(0).getAmount() == 1000,
                "Conversion must preserve contents when the Create tank is occupied");
            tank.drain(1000, FluidAction.EXECUTE);
            controller.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit(test, middle, Direction.NORTH)));
            test.assertTrue(controller.isEmpty(), "Successful conversion must consume one controller");
            test.assertBlockPresent(Alconautics.TOWER.get(), base);
            test.assertBlockPresent(Alconautics.TOWER.get(), middle);
            test.assertBlockPresent(Alconautics.TOWER.get(), top);
            var mash = new FluidStack(Alconautics.MASH.source.get(), 300);
            test.assertTrue(fluidAt(test, base, Direction.NORTH).fill(mash, FluidAction.SIMULATE) == 300
                && fluidAt(test, top, Direction.UP).fill(mash, FluidAction.SIMULATE) == 0,
                "Only the lower inlet must accept mash");
            test.getLevel().destroyBlock(test.absolutePos(middle), true);
            test.assertBlockPresent(ControllerItem.createTank(), base);
            test.assertBlockPresent(Blocks.AIR, middle);
            test.assertBlockPresent(ControllerItem.createTank(), top);
            var drops = test.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(test.absolutePos(middle)).inflate(1));
            test.assertTrue(drops.stream().map(net.minecraft.world.entity.item.ItemEntity::getItem)
                .filter(stack -> stack.is(Alconautics.CONTROLLER.get())).mapToInt(ItemStack::getCount).sum() == 1,
                "Breaking one section must return exactly one controller");
            test.succeed();
        });
    }

    @GameTest(template = "distillery", timeoutTicks = 35)
    public static void pressureRupturesOnlyUnventedTower(GameTestHelper test) {
        var burner = new BlockPos(2, 1, 2);
        var bottom = burner.above();
        var top = bottom.above();
        var whistle = top.above();
        var adjacent = bottom.east();
        test.setBlock(burner, withValue(create("blaze_burner").defaultBlockState(), "blaze", "seething"));
        var fuel = new CompoundTag();
        fuel.putInt("fuelLevel", 2);
        fuel.putInt("burnTimeRemaining", 100);
        test.getBlockEntity(burner).load(fuel);
        test.setBlock(bottom, ControllerItem.createTank());
        test.setBlock(top, ControllerItem.createTank());
        test.setBlock(adjacent, Blocks.STONE);
        test.runAfterDelay(5, () -> {
            test.assertTrue(ControllerItem.assemble(test.getLevel(), test.absolutePos(top)), "The tower must form");
            var state = ((Block) com.simibubi.create.AllBlocks.STEAM_WHISTLE.get()).defaultBlockState();
            test.assertTrue(state.canSurvive(test.getLevel(), test.absolutePos(whistle)), "A whistle must attach on top");
            test.setBlock(whistle, state);
            fluidAt(test, bottom, Direction.NORTH).fill(new FluidStack(Alconautics.MASH.source.get(), 500), FluidAction.EXECUTE);
            var entity = test.getBlockEntity(bottom);
            var saved = entity.saveWithoutMetadata();
            saved.putInt("Pressure", TowerPressure.LIMIT - 2);
            entity.load(saved);
        });
        test.runAfterDelay(18, () -> {
            test.assertBlockPresent(Alconautics.TOWER.get(), bottom);
            test.assertBlockPresent(com.simibubi.create.AllBlocks.STEAM_WHISTLE.get(), whistle);
            test.assertTrue(test.getBlockEntity(bottom).saveWithoutMetadata().getInt("Pressure") == 0,
                "The native steam whistle must vent pressure");
            test.setBlock(whistle, Blocks.AIR);
        });
        test.runAfterDelay(30, () -> {
            var entity = test.getBlockEntity(bottom);
            var saved = entity.saveWithoutMetadata();
            test.assertTrue(saved.getInt("Pressure") > 0, "Pressure must build again after the whistle is removed");
            saved.putInt("Pressure", TowerPressure.LIMIT - 2);
            entity.load(saved);
        });
        test.runAfterDelay(33, () -> {
            test.assertBlockPresent(Blocks.AIR, bottom);
            test.assertBlockPresent(Blocks.AIR, top);
            test.assertBlockPresent(Blocks.STONE, adjacent);
            test.succeed();
        });
    }

    @GameTest(template = "distillery", timeoutTicks = 60)
    public static void convertWideTowerTwo(GameTestHelper test) {
        convertWideTower(test, 2);
    }

    @GameTest(template = "distillery", timeoutTicks = 60)
    public static void convertWideTowerThree(GameTestHelper test) {
        convertWideTower(test, 3);
    }

    private static void convertWideTower(GameTestHelper test, int width) {
        var bottom = new BlockPos(1, 1, 1);
        var far = bottom.offset(width - 1, 1, width - 1);
        for (BlockPos part : BlockPos.betweenClosed(bottom, far)) test.setBlock(part, ControllerItem.createTank());
        test.runAfterDelay(10, () -> {
            var createTank = (com.simibubi.create.content.fluids.tank.FluidTankBlockEntity)test.getBlockEntity(bottom);
            test.assertTrue(createTank.getWidth() == width && createTank.getHeight() == 2,
                "Create must first form the requested wide tank");
            int capacity = createTank.getTankInventory().getCapacity();
            var mash = new FluidStack(Alconautics.MASH.source.get(), 1500);
            test.assertTrue(createTank.getTankInventory().fill(mash, FluidAction.EXECUTE) == 1500,
                "The Create tank must accept mash before conversion");
            test.assertTrue(ControllerItem.assemble(test.getLevel(), test.absolutePos(far)),
                "The controller must detect a formed tank from its far corner");
            for (BlockPos part : BlockPos.betweenClosed(bottom, far)) {
                test.assertBlockPresent(Alconautics.TOWER.get(), part);
                test.assertTrue(test.getBlockState(part).getValue(MachineBlock.WIDE), "A wide tank must use the wide model");
            }
            var inlet = fluidAt(test, far.below(), Direction.EAST);
            test.assertTrue(inlet.getTankCapacity(0) == capacity && inlet.getFluidInTank(0).getAmount() == 1500,
                "Every bottom inlet must see the shared capacity and original mash");
            test.getLevel().destroyBlock(test.absolutePos(far), true);
            var controllers = new java.util.HashSet<BlockPos>();
            int retained = 0;
            for (BlockPos part : BlockPos.betweenClosed(bottom, far)) {
                if (part.equals(far)) continue;
                test.assertBlockPresent(ControllerItem.createTank(), part);
                var restored = (com.simibubi.create.content.fluids.tank.FluidTankBlockEntity)test.getBlockEntity(part);
                var owner = restored.getControllerBE();
                if (owner != null && controllers.add(owner.getController())) {
                    retained += owner.getTankInventory().getFluidAmount();
                }
            }
            test.assertTrue(retained == 1500, "Disassembly must preserve mash that fits in the surviving tanks");
            test.succeed();
        });
    }

    @GameTest(template = "distillery", timeoutTicks = 40)
    public static void condenserPortsAndSavedFluid(GameTestHelper test) {
        var coil = new BlockPos(2, 1, 2);
        test.setBlock(coil, Alconautics.COIL.get().defaultBlockState());
        var inlet = fluidAt(test, coil, Direction.UP);
        var outlet = fluidAt(test, coil, Direction.NORTH);
        var steam = new FluidStack(Alconautics.VAPOUR.source.get(), 200);
        test.assertTrue(inlet.fill(new FluidStack(Fluids.WATER, 200), FluidAction.EXECUTE) == 0
            && outlet.fill(steam, FluidAction.EXECUTE) == 0 && inlet.fill(steam, FluidAction.EXECUTE) == 200,
            "The condenser must accept vapor from above and reject other fluids");
        test.runAfterDelay(12, () -> {
            var condenser = test.getBlockEntity(coil);
            var saved = condenser.saveWithoutMetadata();
            test.setBlock(coil, Blocks.AIR);
            test.setBlock(coil, Alconautics.COIL.get().defaultBlockState());
            test.getBlockEntity(coil).load(saved);
            test.assertTrue(fluidAt(test, coil, Direction.UP).getFluidInTank(0).getAmount() == 100,
                "Saved condenser must preserve pending vapor");
            var output = fluidAt(test, coil, Direction.DOWN);
            test.assertTrue(output.getFluidInTank(0).getAmount() == 100,
                "Saved condenser must preserve the finished liquid");
            var player = test.makeMockSurvivalPlayer();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GLASS_BOTTLE));
            var hit = hit(test, coil, Direction.NORTH);
            test.getBlockState(coil).use(test.getLevel(), player, InteractionHand.MAIN_HAND, hit);
            test.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE)
                && output.getFluidInTank(0).getAmount() == 100,
                "A partial portion must leave the glass bottle and fluid untouched");
            test.succeed();
        });
    }

    @GameTest(template = "distillery", timeoutTicks = 30)
    public static void moonshineOpenPipe(GameTestHelper test) {
        var cow = test.spawn(net.minecraft.world.entity.EntityType.COW, new BlockPos(2, 1, 2));
        var liquid = new FluidStack(Alconautics.MOONSHINE.source.get(), 10);
        var handler = com.simibubi.create.api.effect.OpenPipeEffectHandler.REGISTRY.get(liquid.getFluid());
        test.assertTrue(handler != null, "Moonshine must register the Create open pipe effect");
        var area = cow.getBoundingBox().inflate(.1);
        handler.apply(test.getLevel(), area, liquid);
        handler.apply(test.getLevel(), area, liquid);
        var drunk = cow.getEffect(Alconautics.DRUNK.get());
        test.assertTrue(drunk != null && drunk.getAmplifier() == 1
                && cow.hasEffect(Alconautics.COURAGE.get()),
            "The spray must give Courage and a single dose while the cooldown is active");
        test.succeed();
    }

    @GameTest(template = "distillery", timeoutTicks = 30)
    public static void moonshineHangover(GameTestHelper test) {
        var player = test.makeMockSurvivalPlayer();
        var level = test.getLevel();
        var attributes = net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED;
        double normalMovement = player.getAttributeValue(attributes);
        for (int bottle = 0; bottle < 3; bottle++) {
            new net.minecraft.world.item.ItemStack(Alconautics.MOONSHINE_BOTTLE.get())
                .finishUsingItem(level, player);
        }
        var drunk = player.getEffect(Alconautics.DRUNK.get());
        test.assertTrue(drunk != null && drunk.getAmplifier() == 5, "Three bottles must reach level six");
        test.assertTrue(!player.hasEffect(Alconautics.HANGOVER.get()), "Hangover must wait until heavy intoxication fades");
        player.getPersistentData().putLong("AlconauticsDoseNext", level.getGameTime());
        Alcohol.tick(player);
        var hangover = player.getEffect(Alconautics.HANGOVER.get());
        test.assertTrue(hangover != null && hangover.getDuration() == 3600, "Fading intoxication must create a hangover");
        test.assertTrue(player.getAttributeValue(attributes) == normalMovement,
            "Hangover must preserve movement speed");
        player.removeEffect(Alconautics.COURAGE.get());
        var mining = new net.minecraftforge.event.entity.player.PlayerEvent.BreakSpeed(
            player, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 10, BlockPos.ZERO);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(mining);
        test.assertTrue(mining.getNewSpeed() == 10
            && Alconautics.HANGOVER.get().getColor() == 0xaa7843,
            "Hangover must preserve mining speed and use the warm particle tint");
        var milk = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.MILK_BUCKET);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(
            new net.minecraftforge.event.entity.living.LivingEntityUseItemEvent.Finish(player, milk, 0,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BUCKET)));
        test.assertTrue(!player.hasEffect(Alconautics.HANGOVER.get()) && !player.hasEffect(Alconautics.DRUNK.get()),
            "Milk must clear both alcohol statuses");
        test.succeed();
    }

    private static Block create(String name) {
        return ForgeRegistries.BLOCKS.getValue(new ResourceLocation("create", name));
    }

    private static BlockHitResult hit(GameTestHelper test, BlockPos pos, Direction face) {
        var worldPos = test.absolutePos(pos);
        return new BlockHitResult(Vec3.atCenterOf(worldPos), face, worldPos, false);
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
