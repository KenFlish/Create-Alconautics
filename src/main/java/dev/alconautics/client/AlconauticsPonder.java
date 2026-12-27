package dev.alconautics.client;

import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import dev.alconautics.*;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.*;
import net.createmod.ponder.api.scene.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

public final class AlconauticsPonder implements PonderPlugin {
    private static final BlockPos BURNER = new BlockPos(1,1,3);
    private static final BlockPos BASE = BURNER.above(), TOP = BASE.above();
    private static final BlockPos MASH_INLET = BASE.west();
    private static final BlockPos STEAM_PUMP = new BlockPos(2,3,3);
    private static final BlockPos WHISTLE = TOP.north();
    private static final BlockPos DRY = new BlockPos(3,3,3);
    private static final BlockPos COIL = new BlockPos(5,1,3);
    private static final BlockPos COIL_INLET = COIL.above(2);
    private static final BlockPos OUTLET = COIL.east();

    @Override public String getModId() { return Alconautics.ID; }

    @Override public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        for (var component : new ResourceLocation[]{Content.CONTROLLER.getId(), Content.COIL_ITEM.getId(), Content.DRY_ITEM.getId()}) {
            helper.addStoryBoard(component, "first_moonshine", AlconauticsPonder::distillation);
            helper.addStoryBoard(component, "moonshine_quality", AlconauticsPonder::quality).orderAfter("first_moonshine");
            helper.addStoryBoard(component,net.neoforged.fml.ModList.get().isLoaded("brewery") ? "tincture_aging_brewery" : "tincture_aging", AlconauticsPonder::tinctures).orderAfter("moonshine_quality");
        }
    }

    private static void start(SceneBuilder s, String id, String title) {
        s.title(id, title);
        s.configureBasePlate(0,0,7);
        s.scaleSceneView(.81f);
        s.removeShadow();
        s.showBasePlate();
        s.idle(12);
    }

    private static void show(SceneBuilder s, SceneBuildingUtil u, Direction from, BlockPos... positions) {
        for (var position : positions) s.world().showSection(u.select().position(position), from);
    }

    private static void caption(SceneBuilder s, SceneBuildingUtil u, BlockPos target, String message, int ticks) {
        s.overlay().showOutline(PonderPalette.WHITE,target,u.select().position(target),ticks);
        s.overlay().showText(ticks).text(message).pointAt(u.vector().topOf(target));
        s.idle(ticks+8);
    }

    private static void icon(SceneBuilder s, BlockPos target, ItemStack stack, boolean click) {
        var controls=s.overlay().showControls(Vec3.atCenterOf(target).add(0,.7,0), Pointing.DOWN, 44).withItem(stack);
        if (click) controls.rightClick();
    }

    private static void tower(SceneBuilder s, FluidStack mash) {
        s.world().modifyBlockEntity(BASE, TowerBE.class, part -> part.assemble(TOP,BASE,1,2,16000,FluidStack.EMPTY));
        s.world().modifyBlockEntity(TOP, TowerBE.class, part -> {
            part.assemble(TOP,BASE,1,2,16000,mash.copy());
            if (!mash.isEmpty()) {
                part.heat=1;
                part.operating=true;
                part.whistle=true;
                part.status="running";
            }
        });
    }

    private static void lit(SceneBuilder s) {
        s.world().modifyBlock(BURNER, state -> state.setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.KINDLED), false);
        tower(s,Content.MASH.get(Drink.Kind.GRAIN).stack(1000));
    }

    private static ItemStack moonshine(Drink.Variant variant) {
        return Content.DRINKS.get(Drink.of(Drink.Kind.GRAIN, variant)).get().getDefaultInstance();
    }

    private static void distillation(SceneBuilder s, SceneBuildingUtil u) {
        var create = new CreateSceneBuilder(s);
        start(s,"first_moonshine","1. First moonshine");
        s.world().modifyBlockEntity(BASE,FluidTankBlockEntity.class,tank -> tank.setHeight(2));
        s.world().modifyBlockEntity(TOP,FluidTankBlockEntity.class,tank -> tank.setController(BASE));
        s.world().showSection(u.select().fromTo(BURNER,TOP),Direction.DOWN);
        s.idle(14);
        icon(s,TOP,Content.CONTROLLER.get().getDefaultInstance(),true);
        s.idle(20);
        var state = Content.TOWER.get().defaultBlockState().setValue(MachineBlock.FACING,Direction.EAST);
        s.world().setBlock(BASE,state.setValue(FluidTankBlock.BOTTOM,true),true);
        s.world().setBlock(TOP,state.setValue(FluidTankBlock.TOP,true).setValue(TowerBlock.CONTROLLER,true),true);
        tower(s,FluidStack.EMPTY);
        caption(s,u,TOP,"Use the copper controller on a Fluid Tank at least two blocks tall above a Blaze Burner.",84);

        s.addKeyframe();
        show(s,u,Direction.NORTH,WHISTLE);
        s.idle(12);
        icon(s,MASH_INLET,Content.MASH.get(Drink.Kind.GRAIN).bucket.get().getDefaultInstance(),true);
        lit(s);
        s.effects().indicateSuccess(BASE);
        caption(s,u,BASE,"Fill the lowest tank with mash and light the burner. The Steam Whistle vents excess pressure.",92);

        s.addKeyframe();
        s.world().showSection(u.select().fromTo(COIL,COIL_INLET),Direction.DOWN);
        s.idle(12);
        s.world().showSection(u.select().fromTo(STEAM_PUMP,COIL_INLET.west()),Direction.WEST);
        create.world().setKineticSpeed(u.select().position(STEAM_PUMP),32);
        caption(s,u,DRY,"Pump vapour from the upper tank through the dry chamber into the coil's upper port. Leave the chamber empty for ordinary moonshine.",108);

        s.addKeyframe();
        show(s,u,Direction.EAST,OUTLET);
        s.world().modifyBlockEntity(COIL,CoilBE.class,coil ->
            coil.output.setFluid(Content.SPIRITS.get(Drink.of(Drink.Kind.GRAIN,Drink.Variant.NORMAL)).stack(500)));
        icon(s,COIL,new ItemStack(Items.GLASS_BOTTLE),true);
        s.effects().indicateSuccess(OUTLET);
        caption(s,u,COIL,"Build the coil two blocks high. Bottle the moonshine here or pump it from the lower port on the opposite side.",94);
        s.markAsFinished();
    }

    private static void quality(SceneBuilder s, SceneBuildingUtil u) {
        var create = new CreateSceneBuilder(s);
        start(s,"moonshine_quality","2. Moonshine quality");
        s.world().showSection(u.select().fromTo(1,1,2,6,3,3),Direction.DOWN);
        lit(s);
        create.world().setKineticSpeed(u.select().position(STEAM_PUMP),32);
        icon(s,DRY,new ItemStack(Herbs.ribwort()),true);
        s.world().modifyBlockEntity(DRY,DryBE.class,chamber -> chamber.items.setStackInSlot(0,new ItemStack(Herbs.ribwort())));
        caption(s,u,DRY,"Put herbs in the dry chamber. As vapour passes through before cooling, its quality improves by one level.",102);
        s.addKeyframe();
        s.world().modifyBlockEntity(COIL,CoilBE.class,coil ->
            coil.output.setFluid(Content.SPIRITS.get(Drink.of(Drink.Kind.GRAIN,Drink.Variant.LONG)).stack(500)));
        icon(s,COIL,moonshine(Drink.Variant.LONG),false);
        caption(s,u,COIL,"Bottle the result to see its quality. One herb treats up to 1,000 mB.",80);

        s.markAsFinished();
    }

    private static void tinctures(SceneBuilder s, SceneBuildingUtil u) {
        var create = new CreateSceneBuilder(s);
        start(s,"tincture_aging","3. Aging and tinctures");
        BlockPos barrel = new BlockPos(5,1,2);
        s.world().showSection(u.select().fromTo(4,1,2,5,2,3),Direction.DOWN);
        s.idle(17);
        icon(s,barrel,moonshine(Drink.Variant.LONG),true);
        caption(s,u,barrel,"Age quality II moonshine in a barrel for one day to get quality III.",86);
        icon(s,barrel,moonshine(Drink.Variant.AGED),false);
        s.idle(46);
        s.addKeyframe();
        BlockPos basin = new BlockPos(1,1,3);
        BlockPos mixer = basin.above(2);
        show(s,u,Direction.DOWN,basin,mixer,mixer.south());
        create.world().setKineticSpeed(u.select().fromTo(mixer,mixer.south()),32);
        s.world().modifyBlockEntity(basin,BasinBlockEntity.class,b -> b.inputInventory.setStackInSlot(0,new ItemStack(Items.DANDELION,4)));
        s.world().modifyBlockEntity(mixer,MechanicalMixerBlockEntity.class,MechanicalMixerBlockEntity::startProcessingBasin);
        var bottle=Content.TINCTURE_ITEMS.get(Tincture.DANDELION).get().getDefaultInstance();
        icon(s,basin,bottle,false);
        caption(s,u,basin,"Mix and bottle a tincture. The moonshine sets its effect level.",82);
        s.addKeyframe();
        icon(s,barrel,bottle,true);
        caption(s,u,barrel,"Age the bottled tincture to make its effect last longer.",78);
        s.markAsFinished();
    }
}
