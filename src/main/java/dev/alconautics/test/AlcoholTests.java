package dev.alconautics.test;

import dev.alconautics.*;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("alconautics")
@PrefixGameTestTemplate(false)
public final class AlcoholTests {
    @GameTest(template="empty",timeoutTicks=25)
    public static void pour_four_shots(GameTestHelper h) {
        var level = h.getLevel();
        var pos = new BlockPos(1,2,1);
        h.setBlock(pos.below(), Blocks.STONE);
        h.setBlock(pos, Content.SHOT_GLASSES.get());
        var glasses = (ShotGlassBE) h.getBlockEntity(pos);
        for (int slot = 0; slot < 4; slot++) glasses.setGlass(slot, Content.SHOT_GLASS.get().getDefaultInstance());
        var actor = h.makeMockPlayer(GameType.SURVIVAL);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var source = moonshine(Drink.Variant.AGED);
        actor.setItemInHand(hand, source.copy());
        var worldPos = h.absolutePos(pos);
        for (int slot = 0; slot < 4; slot++) {
            var hit = new net.minecraft.world.phys.BlockHitResult(
                new net.minecraft.world.phys.Vec3(worldPos.getX() + ShotGlassBlock.center((ShotGlassBE)level.getBlockEntity(worldPos), slot)[0],
                    worldPos.getY() + .25, worldPos.getZ() + ShotGlassBlock.center((ShotGlassBE)level.getBlockEntity(worldPos), slot)[1]),
                net.minecraft.core.Direction.UP, worldPos, false);
            var result = h.getBlockState(pos).useItemOn(actor.getItemInHand(hand), level, actor, hand, hit);
            h.assertTrue(result.consumesAction(), "Pour must use a shot glass");
            h.assertTrue(ItemStack.isSameItemSameComponents(PouredDrinks.source(glasses.glass(slot)), source), "Pour must preserve the original drink");
            if (slot < 3) h.assertTrue(PouredDrinks.remaining(actor.getItemInHand(hand)) == 3 - slot, "Bottle lost track of its portions");
        }
        h.assertTrue(actor.getItemInHand(hand).is(Items.GLASS_BOTTLE), "Fourth pour must return the empty bottle");
        for (int slot = 0; slot < 4; slot++) {
            var empty = glasses.glass(slot).copy().finishUsingItem(level, actor);
            h.assertTrue(empty.is(Content.SHOT_GLASS.get()) && PouredDrinks.source(empty).isEmpty(), "Drinking should return an empty glass");
        }
        var courage = actor.getEffect(Content.COURAGE);
        h.assertTrue(courage != null && courage.getDuration() == Drink.Variant.AGED.ticks() / 2, "Shot effect duration must be halved");
        h.assertTrue(Alcohol.level(actor) == 2, "Four shots must add the same intoxication as one bottle");
        for (String id : java.util.List.of("brewinandchewin:beer", "brewery:beer_hops", "kaleidoscope_tavern:wine")) {
            BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).ifPresent(item -> {
                var drink = item.getDefaultInstance();
                h.assertTrue(PouredDrinks.isDrink(drink), "Drink must be pourable: " + id);
                h.assertTrue(ItemStack.isSameItemSameComponents(PouredDrinks.source(PouredDrinks.filledGlass(drink)), drink),
                    "Shot must preserve a drink from another mod: " + id);
            });
        }
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=20)
    public static void drink_spray_and_shot_support(GameTestHelper h) {
        var pos = new BlockPos(2, 2, 2);
        h.setBlock(pos.below(), Blocks.STONE);
        h.setBlock(pos, Content.SHOT_GLASSES.get());
        ShotGlassBE glasses = h.getBlockEntity(pos);
        glasses.setGlass(0, Content.SHOT_GLASS.get().getDefaultInstance());
        h.setBlock(pos.below(), Blocks.AIR);
        h.assertBlockPresent(Blocks.AIR, pos);
        var cow = h.spawn(net.minecraft.world.entity.EntityType.COW, pos.below());
        var liquid = Content.SPIRITS.get(Drink.of(Drink.Kind.GRAIN, Drink.Variant.NORMAL)).stack(10);
        var handler = com.simibubi.create.api.effect.OpenPipeEffectHandler.REGISTRY.get(liquid.getFluid());
        h.assertTrue(handler != null, "Moonshine must register an open pipe effect");
        var area = cow.getBoundingBox().inflate(.1);
        handler.apply(h.getLevel(), area, liquid);
        handler.apply(h.getLevel(), area, liquid);
        h.assertTrue(cow.hasEffect(Content.COURAGE) && Alcohol.level(cow) == 2,
            "The spray must grant Courage and a single dose while the cooldown is active");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=20)
    public static void creative_tab_routing(GameTestHelper h) {
        var level = h.getLevel();
        net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(level.enabledFeatures(), true, level.registryAccess());
        var own = AlconauticsTab.TAB.get();
        var create = com.simibubi.create.AllCreativeModeTabs.BASE_CREATIVE_TAB.get();
        var brewin = BuiltInRegistries.CREATIVE_MODE_TAB.get(ResourceLocation.parse("brewinandchewin:brewinandchewin"));
        var destination = net.neoforged.fml.ModList.get().isLoaded("brewery")
            ? net.satisfy.brewery.core.registry.TabRegistry.BREWERY_TAB.get() : brewin;
        var spirit = moonshine(Drink.Variant.NORMAL);
        var machine = Content.CONTROLLER.get().getDefaultInstance();
        h.assertTrue(own.contains(spirit) == (destination == null), "Own tab must appear only in standalone mode");
        h.assertTrue(create.contains(machine), "Copper equipment must appear in Create");
        if (destination != null) {
            h.assertTrue(own.getDisplayItems().isEmpty() && destination.contains(spirit),
                "Drinks must appear in the installed addon's tab");
            h.assertTrue(brewin == null || brewin == destination || !brewin.contains(spirit),
                "Brewery must take priority when both addons are installed");
        } else {
            h.assertTrue(List.copyOf(own.getDisplayItems()).subList(0, 9).stream().allMatch(ItemStack::isEmpty),
                "Standalone tab must reserve the banner row");
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void shot_layout_and_opened_bottle_round_trip(GameTestHelper h) {
        var level = h.getLevel();
        var support = new BlockPos(1, 1, 1);
        var shotPos = support.above();
        h.setBlock(support, Blocks.STONE);
        h.setBlock(shotPos, Content.SHOT_GLASSES.get());
        ShotGlassBE glasses = h.getBlockEntity(shotPos);
        glasses.setGlass(0, PouredDrinks.filledGlass(moonshine(Drink.Variant.AGED)));
        h.assertTrue(java.util.Arrays.equals(ShotGlassBlock.center(glasses, 0), new double[]{.5, .5}),
            "A single glass must appear centered");
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, Content.SHOT_GLASS.get().getDefaultInstance());
        var target = h.absolutePos(support);
        var point = new net.minecraft.world.phys.Vec3(target.getX() + .1, target.getY() + 1, target.getZ() + .1);
        var hit = new net.minecraft.world.phys.BlockHitResult(point, net.minecraft.core.Direction.UP, target, false);
        var context = new net.minecraft.world.item.context.UseOnContext(player, hand, hit);
        h.assertTrue(Content.SHOT_GLASS.get().useOn(context).consumesAction(),
            "Clicking the support should add a second glass");
        h.assertTrue(!glasses.glass(1).isEmpty() && ShotGlassBlock.center(glasses, 1)[0] > .5,
            "The second glass should use the centered pair layout");
        glasses.takeGlass(0);
        h.assertTrue(java.util.Arrays.equals(ShotGlassBlock.center(glasses, 1), new double[]{.5, .5}),
            "The remaining occupied slot must move back to the center");

        var bottleSupport = new BlockPos(3, 1, 1);
        h.setBlock(bottleSupport, Blocks.STONE);
        var opened = PouredDrinks.openedBottle(moonshine(Drink.Variant.AGED), 3);
        player.setItemInHand(hand, opened.copy());
        player.setShiftKeyDown(true);
        var absolute = h.absolutePos(bottleSupport);
        var bottleHit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(absolute),
            net.minecraft.core.Direction.UP, absolute, false);
        h.assertTrue(Content.OPENED_DRINK.get().useOn(new net.minecraft.world.item.context.UseOnContext(player, hand, bottleHit))
            .consumesAction(), "A partially filled bottle must place with Shift");
        BottleBE placed = h.getBlockEntity(bottleSupport.above());
        h.assertTrue(ItemStack.isSameItemSameComponents(placed.takeBottle(0), opened),
            "Placement and pickup must retain remaining portions and drink quality");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void absinthe_recipe_matches_installed_brewery(GameTestHelper h) {
        var recipes = h.getLevel().getRecipeManager();
        boolean brewery = net.neoforged.fml.ModList.get().isLoaded("brewery");
        for (int quality : new int[]{2, 3}) {
            String path = "mixing/herbal_tincture_quality_" + quality;
            var plain = recipes.byKey(ResourceLocation.fromNamespaceAndPath(Alconautics.ID, path));
            var hops = recipes.byKey(ResourceLocation.fromNamespaceAndPath(Alconautics.ID, path + "_brewery"));
            h.assertTrue(plain.isPresent() != brewery && hops.isPresent() == brewery,
                "Exactly one absinthe recipe must load for each supported quality");
        }
        h.succeed();
    }

    private static ItemStack moonshine(Drink.Variant quality) {
        return Content.DRINKS.get(Drink.of(Drink.Kind.GRAIN,quality)).get().getDefaultInstance();
    }

    private static void drink(GameTestHelper h,net.minecraft.world.entity.LivingEntity entity,ItemStack stack) {
        var original=stack.copy();
        var returned=stack.finishUsingItem(h.getLevel(),entity);
        EventHooks.onItemUseFinish(entity,original,0,returned);
    }

    @GameTest(template="empty",timeoutTicks=20)
    public static void dose_strength_and_cures(GameTestHelper h) {
        var player=h.makeMockPlayer(GameType.SURVIVAL);
        drink(h,player,moonshine(Drink.Variant.NORMAL));
        h.assertTrue(Alcohol.level(player)==2,"Moonshine must add two doses");
        var absinthe=Content.TINCTURE_ITEMS.get(Tincture.HERBAL).get().getDefaultInstance();
        drink(h,player,absinthe);
        h.assertTrue(Alcohol.level(player)==5,"Absinthe must add three doses");
        drink(h,player,moonshine(Drink.Variant.NORMAL));
        h.assertTrue(Alcohol.level(player)==7 && player.hasEffect(MobEffects.BLINDNESS),"Strong intoxication should briefly blind");
        Alcohol.tick(player);
        h.assertTrue(player.hasEffect(MobEffects.CONFUSION),"Heavy intoxication should trigger a brief bout of nausea");
        drink(h,player,new ItemStack(Items.SEA_PICKLE));
        h.assertTrue(Alcohol.level(player)==6,"A pickle must remove one shared dose");
        player.removeEffect(Content.COURAGE);
        var movement = net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED;
        double movementBeforeHangover = player.getAttributeValue(movement);
        player.getPersistentData().putLong("AlconauticsDoseNext",h.getLevel().getGameTime());
        Alcohol.tick(player);
        var hangover = player.getEffect(Content.HANGOVER);
        var mining = new net.neoforged.neoforge.event.entity.player.PlayerEvent.BreakSpeed(
            player, Blocks.STONE.defaultBlockState(), 10, BlockPos.ZERO);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(mining);
        h.assertTrue(mining.getNewSpeed() == 10 && player.getAttributeValue(movement) == movementBeforeHangover
            && Content.HANGOVER.value().getColor() == 0xaa7843, "Hangover must preserve speed and use the warm particle tint");
        h.assertTrue(Alcohol.level(player)==5 && hangover!=null && hangover.getDuration()==4200,
            "Hangover must start as heavy intoxication fades and scale with peak strength");
        drink(h,player,new ItemStack(Items.MILK_BUCKET));
        h.assertTrue(Alcohol.level(player)==0 && !player.hasEffect(Content.DRUNK)
            && !player.hasEffect(Content.HANGOVER),"Milk must clear the shared meter and hangover");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=20)
    public static void vanilla_barrel_ages_moonshine(GameTestHelper h) {
        var pos=new BlockPos(1,2,1);
        h.setBlock(pos,Blocks.BARREL);
        var barrel=(BarrelBlockEntity)h.getBlockEntity(pos);
        barrel.setItem(0,moonshine(Drink.Variant.LONG));
        var saved=barrel.saveWithFullMetadata(h.getLevel().registryAccess());
        var restored=new BarrelBlockEntity(h.absolutePos(pos),barrel.getBlockState());
        restored.setLevel(h.getLevel());restored.loadWithComponents(saved,h.getLevel().registryAccess());
        var stack=restored.getItem(0);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,stack,
            tag -> tag.putLong("alconautics.barrel_stored",TinctureAge.now(h.getLevel())-24000));
        var matured=restored.removeItem(0,1);
        h.assertTrue(matured.is(moonshine(Drink.Variant.AGED).getItem()),"Stored quality II must mature to III");
        h.assertTrue(PouredDrinks.source(PouredDrinks.filledGlass(matured)).is(matured.getItem()),
            "A poured shot must keep the barrel-aged drink");
        for (var variant : java.util.List.of(Drink.Variant.STRONG, Drink.Variant.AGED)) {
            var output=Drink.of(Drink.Kind.GRAIN,variant);
            var id=ResourceLocation.fromNamespaceAndPath("alconautics","tavern/"+output.id());
            h.assertTrue(h.getLevel().getRecipeManager().byKey(id).isEmpty(),
                "Tavern barrels must not process Alconautics moonshine");
        }
        h.assertTrue(!BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse("alconautics:aging_tank"))
            && !BuiltInRegistries.ITEM.containsKey(ResourceLocation.parse("alconautics:aging_hoops")),
            "The experimental aging tank and hoops must be absent from the registries");
        h.succeed();
    }

    @GameTest(template="empty",timeoutTicks=20)
    public static void mixed_optional_drinks(GameTestHelper h) {
        var player=new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(),
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"AlcoGameTest"));
        drink(h,player,moonshine(Drink.Variant.NORMAL));
        int total=2;
        var beer=BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("brewinandchewin:beer"));
        if (beer.isPresent()) {
            drink(h,player,beer.get().getDefaultInstance());
            total++;
            h.assertTrue(Alcohol.hasForeignEffect(player,Alcohol.TIPSY),"Brewin’ and Chewin’ must still apply native Tipsy");
            h.assertTrue(Alcohol.level(player)==total,"Beer must add its dose once");
        }
        var wine=BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("kaleidoscope_tavern:wine"));
        if (wine.isPresent()) {
            drink(h,player,wine.get().getDefaultInstance());
            total++;
            h.assertTrue(Alcohol.level(player)==total,"Tavern wine must add its dose once");
        }
        var nativeBeer=BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("brewery:beer_hops"));
        if (nativeBeer.isPresent()) {
            drink(h,player,nativeBeer.get().getDefaultInstance());
            total++;
            h.assertTrue(Alcohol.level(player)==total,"Brewery beer must add its dose once");
            h.assertTrue(player.getEffect(Content.DRUNK).getAmplifier()==total-1,
                "The client-facing effect must stay active at the combined level after Brewery beer");
            var breathalyzer=BuiltInRegistries.ITEM.get(ResourceLocation.parse("brewery:breathalyzer")).getDefaultInstance();
            player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,breathalyzer);
            player.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
            int remaining=breathalyzer.getUseDuration(player)-60;
            breathalyzer.getItem().onUseTick(h.getLevel(),player,breathalyzer,remaining);
            player.stopUsingItem();
            var reading=breathalyzer.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getString("brewery.drunkenness");
            h.assertTrue(reading.equals(total>=5?"DANGER":"WARNING"),"Breathalyzer must read the combined dose, got "+reading);
        }
        var reverse=new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(),
            new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(),"AlcoReverseTest"));
        nativeBeer.ifPresent(item -> drink(h,reverse,item.getDefaultInstance()));
        wine.ifPresent(item -> drink(h,reverse,item.getDefaultInstance()));
        beer.ifPresent(item -> drink(h,reverse,item.getDefaultInstance()));
        drink(h,reverse,moonshine(Drink.Variant.NORMAL));
        h.assertTrue(Alcohol.level(reverse)==total,"The order of drinks must not affect the total dose");
        h.succeed();
    }
}
