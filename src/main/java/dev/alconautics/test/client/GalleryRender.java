package dev.alconautics.test.client;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import dev.alconautics.*;
import java.io.File;
import java.util.List;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.foundation.PonderIndex;
import net.createmod.ponder.foundation.PonderScene;
import net.createmod.ponder.foundation.ui.PonderUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;

/** Renders the three gallery stills in an isolated development client. */
@EventBusSubscriber(modid=Alconautics.ID,value=Dist.CLIENT)
public final class GalleryRender implements PonderPlugin {
    private record Card(Item key,String name,String title,String subtitle) {}
    private static final List<Card> CARDS = List.of(
        new Card(Items.STICK,"01-distillation-tower","Distillation Tower","3 x 3 tank heated from below"),
        new Card(Items.FEATHER,"02-condenser-coil","Condenser Coil","Vapour in above, moonshine out below"),
        new Card(Items.FLINT,"03-dry-chamber","Dry Chamber","Ribwort extends. Nettle strengthens.")
    );
    private static boolean opening;
    private static int index;
    private static int ticks;

    @EventBusSubscriber(modid=Alconautics.ID,bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
    public static final class Setup {
        @SubscribeEvent public static void register(FMLClientSetupEvent event) {
            if (Boolean.getBoolean("alconautics.galleryRender"))
                event.enqueueWork(() -> PonderIndex.addPlugin(new GalleryRender()));
        }
    }

    @Override public String getModId() { return Alconautics.ID; }

    @Override public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.addStoryBoard(ResourceLocation.withDefaultNamespace("stick"),"mash_and_dry_chamber",GalleryRender::tower);
        helper.addStoryBoard(ResourceLocation.withDefaultNamespace("feather"),"mash_and_dry_chamber",GalleryRender::coil);
        helper.addStoryBoard(ResourceLocation.withDefaultNamespace("flint"),"mash_and_dry_chamber",GalleryRender::dry);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("alconautics.galleryRender")) return;
        var mc = Minecraft.getInstance();
        if (!opening && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            opening=true;
            String name="alconautics-stock-tower-check";
            if (!new File(mc.gameDirectory,"saves/"+name+"/level.dat").isFile())
                throw new IllegalStateException("Missing isolated gallery world");
            mc.createWorldOpenFlows().openWorld(name,() -> {});
            return;
        }
        if (mc.level==null || mc.player==null || mc.getOverlay()!=null) return;
        if (index>=CARDS.size()) { mc.stop(); return; }
        var card=CARDS.get(index);
        if (ticks==0) {
            if (index==0) {
                mc.options.pauseOnLostFocus=false;
                mc.getWindow().setWindowed(1920,1080);
            }
            var scene=PonderUI.of(card.key().getDefaultInstance()).getActiveScene();
            mc.setScreen(new Still(scene,card));
        }
        ticks++;
        if (ticks==4 && mc.screen instanceof Still still) still.seekToTime(100);
        if (ticks==20)
            Screenshot.grab(mc.gameDirectory,"ponder-"+card.name()+".png",mc.getMainRenderTarget(),
                message -> System.out.println("ALCONAUTICS_GALLERY: "+message.getString()));
        if (ticks==30) { index++; ticks=0; }
    }

    private static void base(SceneBuilder s,SceneBuildingUtil u,String title,float scale) {
        s.title("gallery_"+title.toLowerCase(java.util.Locale.ROOT).replace(' ','_'),title);
        s.configureBasePlate(0,0,5);
        s.scaleSceneView(scale);
        s.setSceneOffsetY(-1);
        s.world().setBlocks(u.select().fromTo(0,0,0,4,6,4),Blocks.AIR.defaultBlockState(),false);
        for (int x=0;x<5;x++) for (int z=0;z<5;z++)
            s.world().setBlock(new BlockPos(x,0,z),
                ((x+z)%2==0?Blocks.SNOW_BLOCK:Blocks.WHITE_CONCRETE).defaultBlockState(),false);
        s.showBasePlate();
    }

    private static void end(SceneBuilder s,SceneBuildingUtil u) {
        s.world().showSection(u.select().fromTo(0,1,0,4,6,4),Direction.DOWN);
        s.idle(130);
        s.markAsFinished();
    }

    private static void tower(SceneBuilder s,SceneBuildingUtil u) {
        base(s,u,"Distillation Tower",.82f);
        var bottom = new BlockPos(1,2,1);
        var controller = new BlockPos(2,4,3);
        for (int x=1;x<=3;x++) for (int z=1;z<=3;z++) {
            var burner = AllBlocks.BLAZE_BURNER.getDefaultState()
                .setValue(BlazeBurnerBlock.HEAT_LEVEL,BlazeBurnerBlock.HeatLevel.KINDLED);
            s.world().setBlock(new BlockPos(x,1,z),burner,false);
            for (int y=2;y<=4;y++) {
                var pos=new BlockPos(x,y,z);
                s.world().setBlock(pos,Content.TOWER.get().defaultBlockState()
                    .setValue(TowerBlock.WIDTH,3).setValue(TowerBlock.CONTROLLER,pos.equals(controller))
                    .setValue(MachineBlock.FACING,Direction.SOUTH)
                    .setValue(FluidTankBlock.TOP,y==4).setValue(FluidTankBlock.BOTTOM,y==2),false);
                s.world().modifyBlockEntity(pos,TowerBE.class,
                    part -> part.assemble(controller,bottom,3,3,216000,FluidStack.EMPTY));
            }
        }
        s.world().setBlock(new BlockPos(2,5,2),AllBlocks.STEAM_WHISTLE.getDefaultState(),false);
        end(s,u);
    }

    private static void coil(SceneBuilder s,SceneBuildingUtil u) {
        base(s,u,"Condenser Coil",.87f);
        var cap=(IntegerProperty)Content.COIL.get().getStateDefinition().getProperty("cap");
        for (int x=0;x<2;x++) for (int z=0;z<2;z++) for (int y=1;y<=4;y++)
            s.world().setBlock(new BlockPos(x+1,y,z+1),Content.COIL.get().defaultBlockState()
                .setValue(cap,1+x+2*z).setValue(MachineBlock.FACING,Direction.EAST)
                .setValue(FluidTankBlock.BOTTOM,y==1).setValue(FluidTankBlock.TOP,y==4),false);
        for (int x=3;x<=4;x++) s.world().setBlock(new BlockPos(x,4,1),pipe(),false);
        s.world().setBlock(new BlockPos(0,1,1),pipe(),false);
        bottle(s,new BlockPos(0,1,2),Drink.Kind.SUGAR);
        bottle(s,new BlockPos(0,1,3),Drink.Kind.GRAIN);
        end(s,u);
    }

    private static void dry(SceneBuilder s,SceneBuildingUtil u) {
        base(s,u,"Dry Chamber",1.02f);
        for (int x=0;x<5;x++) s.world().setBlock(new BlockPos(x,2,2),pipe(),false);
        var chamber = new BlockPos(2,2,2);
        s.world().setBlock(chamber,Content.DRY.get().defaultBlockState()
            .setValue(DryChamberBlock.INLINE,true).setValue(MachineBlock.FACING,Direction.EAST),false);
        s.world().modifyBlockEntity(chamber,DryBE.class,
            d -> d.items.setStackInSlot(0,new ItemStack(Herbs.ribwort())));
        bottle(s,new BlockPos(1,1,3),Drink.Kind.SUGAR);
        bottle(s,new BlockPos(2,1,3),Drink.Kind.FRUIT);
        bottle(s,new BlockPos(3,1,3),Drink.Kind.GRAIN);
        end(s,u);
    }

    private static BlockState pipe() {
        var state=AllBlocks.FLUID_PIPE.getDefaultState();
        for (var face:Direction.values())
            state=state.setValue(FluidPipeBlock.PROPERTY_BY_DIRECTION.get(face),face.getAxis()==Direction.Axis.X);
        return state;
    }

    private static void bottle(SceneBuilder s,BlockPos pos,Drink.Kind kind) {
        s.world().setBlock(pos,Content.BOTTLE.get().defaultBlockState(),false);
        s.world().modifyBlockEntity(pos,BottleBE.class,
            b -> b.placeFirst(Content.DRINKS.get(Drink.of(kind,Drink.Variant.NORMAL)).get().getDefaultInstance()));
    }

    private static final class Still extends PonderUI {
        private final Card card;
        Still(PonderScene scene,Card card) { super(List.of(scene)); this.card=card; }

        @Override public void render(GuiGraphics g,int mx,int my,float partial) {
            g.fillGradient(0,0,width,height,0xfff8f9f8,0xffe1e7e9);
            g.pose().pushPose();
            g.pose().translate(width*.025, height*.045,0);
            renderScene(g,0,0,0,partial);
            g.pose().popPose();
            var font = Minecraft.getInstance().font;
            g.drawString(font,card.title(),20,19,0xff263943,false);
            g.drawString(font,card.subtitle(),20,33,0xff51636b,false);
        }
    }
}
