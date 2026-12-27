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
        h.assertTrue(create.contains(machine) == (destination != null), "Equipment must be routed to Create when an addon is installed");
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
        player.getPersistentData().putLong("AlconauticsDoseNext",h.getLevel().getGameTime());
        Alcohol.tick(player);
        var hangover = player.getEffect(Content.HANGOVER);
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
        h.assertTrue(restored.removeItem(0,1).is(moonshine(Drink.Variant.AGED).getItem()),"Stored quality II must mature to III");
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
