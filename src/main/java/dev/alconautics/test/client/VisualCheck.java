package dev.alconautics.test.client;

import dev.alconautics.*;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.*;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Development-only model render check; excluded from the released JAR. */
@EventBusSubscriber(modid=Alconautics.ID,value=Dist.CLIENT)
public final class VisualCheck {
    private static boolean started;
    private static boolean worldRequested;
    private static int ticks;
    private static List<Component> machineTooltip=List.of();
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if(!Boolean.getBoolean("alconautics.visualCheck")) return;
        var mc=Minecraft.getInstance();
        boolean ponder=Boolean.getBoolean("alconautics.ponderCheck");
        if(ponder && !worldRequested && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            worldRequested=true;
            String name=Boolean.getBoolean("alconautics.stockTowerCheck") ? "alconautics-stock-tower-check" : Boolean.getBoolean("alconautics.machineCheck") ? "alconautics-machine-check" : "alconautics-ponder-check";
            var flows=mc.createWorldOpenFlows();
            if(new java.io.File(mc.gameDirectory,"saves/"+name+"/level.dat").exists()) flows.openWorld(name,() -> {});
            else flows.createFreshLevel(name,new net.minecraft.world.level.LevelSettings(name,net.minecraft.world.level.GameType.CREATIVE,false,net.minecraft.world.Difficulty.PEACEFUL,true,new net.minecraft.world.level.GameRules(),net.minecraft.world.level.WorldDataConfiguration.DEFAULT),new net.minecraft.world.level.levelgen.WorldOptions(42,false,false),
                registries -> registries.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET).getOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT).createWorldDimensions(),new TitleScreen());
            return;
        }
        if (Boolean.getBoolean("alconautics.stockTowerCheck")) {
            if (mc.level != null && mc.player != null && mc.getSingleplayerServer() != null) runStockTowerCheck(mc);
            return;
        }
        if (Boolean.getBoolean("alconautics.machineCheck")) {
            if (mc.level != null && mc.player != null && mc.getSingleplayerServer() != null) runMachineCheck(mc);
            return;
        }
        if(ponder && !started && mc.level!=null && mc.player!=null && mc.getOverlay()==null) {
            started=true;
            var ui=net.createmod.ponder.foundation.ui.PonderUI.of(Boolean.getBoolean("alconautics.renderDry")?net.minecraft.world.item.Items.STICK.getDefaultInstance():Content.COIL_ITEM.get().getDefaultInstance());
            if(Boolean.getBoolean("alconautics.renderScene")) {
                mc.getWindow().setWindowed(1920,1080);
                mc.setScreen(new CleanRender(ui.getActiveScene()));
            } else mc.setScreen(ui);
        }
        if(!ponder && !started && mc.screen instanceof TitleScreen && mc.getOverlay()==null) {
            started=true;
            mc.setScreen(new Preview());
        }
        if(started && Boolean.getBoolean("alconautics.renderScene")) {
            ticks++;
            var ui=(CleanRender)mc.screen;
            if(ticks==5) ui.seekToTime(Boolean.getBoolean("alconautics.renderDry")?100:325);
            String name=Boolean.getBoolean("alconautics.renderDry")?"dry-chamber":"apparatus";
            if(ticks==60) Screenshot.grab(mc.gameDirectory,"alconautics-"+name+"-dark.png",mc.getMainRenderTarget(),message -> System.out.println("ALCONAUTICS_RENDER: "+message.getString()));
            if(ticks==80) ui.light=true;
            if(ticks==110) Screenshot.grab(mc.gameDirectory,"alconautics-"+name+"-light.png",mc.getMainRenderTarget(),message -> System.out.println("ALCONAUTICS_RENDER: "+message.getString()));
            if(ticks==140) mc.stop();
            return;
        }
        if(started && Boolean.getBoolean("alconautics.ponderCheck")) {
            ticks++;
            if(ticks>380) {
                if(ticks==400) Screenshot.grab(mc.gameDirectory,"alconautics-0.1.14-details.png",mc.getMainRenderTarget(),message -> System.out.println("ALCONAUTICS_VISUAL_CHECK: "+message.getString()));
                if(ticks==420) { System.out.println("ALCONAUTICS_PONDER_CHECK: Both scenes and details completed");mc.stop(); }
                return;
            }
            if(!(mc.screen instanceof net.createmod.ponder.foundation.ui.PonderUI ui)) throw new IllegalStateException("Ponder UI did not open");
            if(ticks%10==0 && ticks<180) ui.seekToTime(Math.min(ticks*8,ui.getActiveScene().getTotalTime()-1));
            if(ticks==180) ui.seekToTime(ui.getActiveScene().getKeyframeTime(1)+25);
            if(ticks==185) Screenshot.grab(mc.gameDirectory,"alconautics-0.1.14-apparatus.png",mc.getMainRenderTarget(),message -> System.out.println("ALCONAUTICS_PONDER_CHECK: "+message.getString()));
            if(ticks==185) {
                var scene=ui.getActiveScene();
                checkChapters(ui,2,400);
                var top=new net.minecraft.core.BlockPos(1,3,2);
                if (!(scene.getWorld().getBlockEntity(top) instanceof TowerBE tower) || tower.controller()!=tower)
                    throw new IllegalStateException("Ponder did not convert the tank into a tower");
                var info=new java.util.ArrayList<Component>();tower.addToGoggleTooltip(info,false);machineTooltip=info;
                if (!(scene.getWorld().getBlockEntity(new net.minecraft.core.BlockPos(3,2,2)) instanceof CoilBE c) || c.output.getFluidAmount()!=500)
                    throw new IllegalStateException("Ponder output demonstration failed");
                System.out.println("ALCONAUTICS_PONDER_CHECK: "+scene.getTitle()+"; duration="+scene.getTotalTime());
            }
            if(ticks==195) Screenshot.grab(mc.gameDirectory,"alconautics-tower-and-condenser.png",mc.getMainRenderTarget(),
                message -> System.out.println("ALCONAUTICS_PONDER_CHECK: "+message.getString()));
            if(ticks==200) mc.setScreen(net.createmod.ponder.foundation.ui.PonderUI.of(Content.DRY_ITEM.get().getDefaultInstance()));
            if(ticks>200 && ticks%10==0 && ticks<350) ui.seekToTime(Math.min((ticks-200)*8,ui.getActiveScene().getTotalTime()-1));
            if(ticks==300) ui.seekToTime(140);
            if(ticks==305) {
                checkRecipeHint(ui.getActiveScene());
                Screenshot.grab(mc.gameDirectory,"alconautics-0.1.14-mash.png",mc.getMainRenderTarget(),message -> System.out.println("ALCONAUTICS_PONDER_CHECK: "+message.getString()));
            }
            if(ticks==355) {
                var scene=ui.getActiveScene();
                checkChapters(ui,2,550);
                if(!(scene.getWorld().getBlockEntity(new net.minecraft.core.BlockPos(1,5,2)) instanceof DryBE d) || !d.items.getStackInSlot(0).is(Herbs.nettle())) throw new IllegalStateException("Ponder dry chamber demonstration failed");
                System.out.println("ALCONAUTICS_PONDER_CHECK: "+scene.getTitle()+"; duration="+scene.getTotalTime());
            }
            if(ticks==380) mc.setScreen(new DetailsPreview());
            return;
        }
        if(started && mc.screen instanceof Preview) {
            ticks++;
            if(ticks==60) Screenshot.grab(mc.gameDirectory,"alconautics-0.1.2-models.png",mc.getMainRenderTarget(),message -> System.out.println("ALCONAUTICS_VISUAL_CHECK: "+message.getString()));
            if(ticks==100) mc.stop();
        }
    }
    private static void checkChapters(net.createmod.ponder.foundation.ui.PonderUI ui,int separators,int maximumDuration) {
        var scene=ui.getActiveScene();
        if(scene.getKeyframeCount()!=separators || scene.getTotalTime()>maximumDuration) throw new IllegalStateException("Incorrect Ponder stages: "+scene.getKeyframeCount()+", duration="+scene.getTotalTime());
        int previous=0;
        for(int i=0;i<separators;i++) {
            int time=scene.getKeyframeTime(i);
            if(time-previous<90 || scene.getTotalTime()-time<90) throw new IllegalStateException("Ponder has an empty or crowded stage");
            ui.seekToTime(time+1);previous=time;
        }
        for(int i=separators-1;i>=0;i--) ui.seekToTime(scene.getKeyframeTime(i)+1);
        ui.seekToTime(scene.getTotalTime()-1);
    }
    private static void checkRecipeHint(net.createmod.ponder.foundation.PonderScene scene) {
        var bubbles=scene.getElements().stream().filter(e -> e instanceof net.createmod.ponder.foundation.element.InputWindowElement && e.isVisible()).toList();
        if(bubbles.size()!=4) throw new IllegalStateException("Mash must show four standard Ponder item bubbles");
        try {
            var type=net.createmod.ponder.foundation.element.InputWindowElement.class;
            var mouse=type.getDeclaredField("icon");mouse.setAccessible(true);
            var item=type.getDeclaredField("item");item.setAccessible(true);
            var actual=new java.util.HashSet<net.minecraft.world.item.Item>();
            for(var bubble:bubbles) {
                if(mouse.get(bubble)!=null) throw new IllegalStateException("Ingredients must not suggest a mouse click");
                actual.add(((ItemStack)item.get(bubble)).getItem());
            }
            var expected=java.util.Set.of(net.minecraft.world.item.Items.SUGAR,net.minecraft.world.item.Items.APPLE,net.minecraft.world.item.Items.POTATO,net.minecraft.world.item.Items.WHEAT);
            if(!actual.equals(expected)) throw new IllegalStateException("Missing ingredient example");
        } catch(ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    /** Native scene rendering, with no Ponder widgets, captions or game backdrop. */
    private static void runStockTowerCheck(Minecraft mc) {
        if (!started) {
            started = true;
            mc.options.hideGui = true;
            mc.options.pauseOnLostFocus = false;
            mc.getWindow().setWindowed(1440,810);
        }
        if (mc.isPaused()) return;
        int step = ++ticks;
        var server = mc.getSingleplayerServer();
        if (step == 40 || step == 80 || step == 115 || step == 160 || step == 195 || step == 215) server.execute(() -> {
            var level = server.overworld();
            var player = server.getPlayerList().getPlayers().getFirst();
            var commands = server.getCommands();
            var source = player.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            if (step == 40) {
                commands.performPrefixedCommand(source, "gamemode spectator @s");
                commands.performPrefixedCommand(source, "time set noon");
                commands.performPrefixedCommand(source, "weather clear");
                commands.performPrefixedCommand(source, "tp @s 5 -54 -9 0 16");
                commands.performPrefixedCommand(source, "fill -2 -59 -2 13 -59 4 minecraft:smooth_stone");
                commands.performPrefixedCommand(source, "fill 0 -58 0 10 -56 2 minecraft:air");
                for (var axis : net.minecraft.core.Direction.Axis.values()) {
                    var pos = new net.minecraft.core.BlockPos(3+axis.ordinal(),-58,-2);
                    level.setBlockAndUpdate(pos,Content.DRY.get().defaultBlockState()
                        .setValue(DryChamberBlock.INLINE,true)
                        .setValue(DryChamberBlock.VERTICAL,axis==net.minecraft.core.Direction.Axis.Y)
                        .setValue(MachineBlock.FACING,axis==net.minecraft.core.Direction.Axis.Z
                            ? net.minecraft.core.Direction.NORTH : net.minecraft.core.Direction.EAST));
                    ((DryBE)level.getBlockEntity(pos)).items.setStackInSlot(0,new ItemStack(Herbs.ribwort()));
                }
            }
            for (int size = 1; size <= 3; size++) {
                var base = new net.minecraft.core.BlockPos((size-1)*4,-58,0);
                var tower = net.minecraft.core.BlockPos.betweenClosed(base,base.offset(size-1,2,size-1));
                if (step == 40) {
                    for (var p : tower)
                        level.setBlockAndUpdate(p,com.simibubi.create.AllBlocks.FLUID_TANK.getDefaultState());
                } else if (step == 80) {
                    if (level.getBlockEntity(base) instanceof com.simibubi.create.content.fluids.tank.FluidTankBlockEntity tank
                            && tank.getWidth() == size && tank.getHeight() == 3) tank.setWindows(size == 2);
                    else throw new IllegalStateException("Create tank did not assemble at width " + size);
                } else if (step == 115) {
                    if (!TowerControllerItem.convert(level,base.above(2),net.minecraft.core.Direction.NORTH))
                        throw new IllegalStateException("Cannot convert tank width " + size);
                    for (var pos : tower) {
                        var state = level.getBlockState(pos);
                        if (state.getValue(TowerBlock.WIDTH) != size || state.getValue(com.simibubi.create.content.fluids.tank.FluidTankBlock.SHAPE)
                            != com.simibubi.create.content.fluids.tank.FluidTankBlock.Shape.PLAIN)
                            throw new IllegalStateException("Converted tower has an invalid shell at " + pos);
                    }
                    System.out.println("ALCONAUTICS_STOCK_TOWER: verified width " + size);
                }
            }
            if (step == 160) commands.performPrefixedCommand(source,"tp @s 6 -55 10 180 14");
            if (step == 195) {
                level.destroyBlock(new net.minecraft.core.BlockPos(8,-57,0),true);
                for (var p : net.minecraft.core.BlockPos.betweenClosed(8,-58,0,10,-56,2)) {
                    if (!p.equals(new net.minecraft.core.BlockPos(8,-57,0))
                        && !level.getBlockState(p).is(com.simibubi.create.AllBlocks.FLUID_TANK.get()))
                        throw new IllegalStateException("Unreleased tower part at " + p);
                }
                System.out.println("ALCONAUTICS_STOCK_TOWER: 3x3 disassembled");
            }
            if (step == 215) commands.performPrefixedCommand(source,"tp @s 4.5 -56.9 -6 0 20");
        });
        if (step == 147) capture(mc,"alconautics-release-tower.png");
        if (step == 188) capture(mc,"alconautics-release-tower-opposite.png");
        if (step == 211) capture(mc,"alconautics-release-disassembly.png");
        if (step == 240) capture(mc,"alconautics-release-dry-chamber.png");
        if (step == 260) mc.stop();
    }

    private static void runMachineCheck(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        if (!started) {
            started = true;
            mc.options.hideGui = true;
            mc.options.pauseOnLostFocus = false;
        }
        if (mc.isPaused()) return;
        int step = ++ticks;
        if (step == 35 || step == 75 || step == 105 || step == 145) server.execute(() -> {
            var level = server.overworld();
            var player = server.getPlayerList().getPlayers().getFirst();
            var commands = server.getCommands();
            var source = player.createCommandSourceStack().withPermission(4).withSuppressedOutput();
            switch (step) {
                case 35 -> {
                    commands.performPrefixedCommand(source, "time set noon");
                    commands.performPrefixedCommand(source, "weather clear");
                    commands.performPrefixedCommand(source, "gamemode spectator @s");
                    commands.performPrefixedCommand(source, "tp @s 3 -55 -9 0 14");
                    commands.performPrefixedCommand(source, "fill 5 -58 0 6 -56 1 minecraft:air");
                    commands.performPrefixedCommand(source, "fill -3 -59 -2 10 -59 4 minecraft:smooth_stone");
                    verifyCoilLayers(level, -57);
                    var facing = net.minecraft.core.Direction.NORTH;
                    var base = new net.minecraft.core.BlockPos(0,-58,0);
                    var controller = base.above(2);
                    for (var pos : net.minecraft.core.BlockPos.betweenClosed(base,base.offset(1,2,1))) {
                        level.setBlockAndUpdate(pos, Content.TOWER.get().defaultBlockState()
                            .setValue(MachineBlock.FACING,facing).setValue(TowerBlock.CONTROLLER,pos.equals(controller)));
                        if (level.getBlockEntity(pos) instanceof TowerBE tower)
                            tower.assemble(controller,base,2,3,8000,net.neoforged.neoforge.fluids.FluidStack.EMPTY);
                    }
                    level.setBlockAndUpdate(base.below(),com.simibubi.create.AllBlocks.BLAZE_BURNER.getDefaultState());
                }
                case 75 -> {
                    checkCoilPorts(level,-57);
                    level.setBlockAndUpdate(new net.minecraft.core.BlockPos(5,-56,0),coilState());
                }
                case 105 -> {
                    checkCoilPorts(level,-57);
                    verifyCoilLayers(level,-56);
                }
                case 145 -> {
                    checkCoilPorts(level,-56);
                    var inletPos = new net.minecraft.core.BlockPos(5,-56,1);
                    var handler = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK,
                        inletPos, net.minecraft.core.Direction.SOUTH);
                    var vapour = Content.VAPOUR.get(Drink.of(Drink.Kind.GRAIN, Drink.Variant.NORMAL)).stack(500);
                    if (handler == null || handler.fill(vapour,
                        net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE) != 500)
                        throw new IllegalStateException("Condenser inlet did not accept vapour");
                    commands.performPrefixedCommand(source,"tp @s 7.5 -59 -4 19 -5");
                    System.out.println("ALCONAUTICS_MACHINE_CHECK: partial and complete 2x2 layers passed");
                }
            }
        });
        if (step == 165) {
            var root = new net.minecraft.core.BlockPos(5,-58,0);
            if (!(mc.level.getBlockEntity(root) instanceof CoilBE coil)
                    || coil.output.getFluidAmount() != 500 || !coil.isWorking())
                throw new IllegalStateException("Client did not receive the running condenser and its 500 mB output");
            System.out.println("ALCONAUTICS_MACHINE_CHECK: active condenser and 500 mB output reached client");
        }
        if (step == 135) capture(mc,"alconautics-026-tower-and-coil.png");
        if (step == 172) capture(mc,"alconautics-026-coil-outlet.png");
        if (step == 180) server.execute(() -> {
            var pos = new net.minecraft.core.BlockPos(5,-56,0);
            server.overworld().removeBlock(pos, false);
            var player = server.getPlayerList().getPlayers().getFirst();
            server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4),
                "tp @s -1.5 -56 -5 -25 18");
        });
        if (step == 200) {
            var formerCap = new net.minecraft.core.BlockPos(5,-57,0);
            if (!mc.level.getBlockState(formerCap).getValue(com.simibubi.create.content.fluids.tank.FluidTankBlock.TOP))
                throw new IllegalStateException("Client did not receive the new condenser cap after removing an upper block");
        }
        if (step == 208) capture(mc,"alconautics-026-tower.png");
        if (step == 225) mc.stop();
    }

    private static net.minecraft.world.level.block.state.BlockState coilState() {
        return Content.COIL.get().defaultBlockState().setValue(MachineBlock.FACING,net.minecraft.core.Direction.SOUTH);
    }

    private static void verifyCoilLayers(net.minecraft.server.level.ServerLevel level,int top) {
        for (var pos : net.minecraft.core.BlockPos.betweenClosed(5,-58,0,6,top,1))
            level.setBlockAndUpdate(pos,coilState());
    }

    private static void checkCoilPorts(net.minecraft.server.level.ServerLevel level,int top) {
        int inputs=0, outputs=0;
        for (var pos : net.minecraft.core.BlockPos.betweenClosed(5,-58,0,6,-56,1)) {
            var state=level.getBlockState(pos);
            if (CoilBlock.isInlet(state,net.minecraft.core.Direction.SOUTH)) {
                if (pos.getY()!=top) throw new IllegalStateException("Wrong inlet height");
                inputs++;
            }
            if (CoilBlock.isOutlet(state,net.minecraft.core.Direction.NORTH)) {
                if (pos.getY()!=-58) throw new IllegalStateException("Wrong outlet height");
                outputs++;
            }
        }
        if (inputs!=1 || outputs!=1) throw new IllegalStateException("Expected one inlet and outlet: "+inputs+"/"+outputs);
    }

    private static void capture(Minecraft mc,String name) {
        Screenshot.grab(mc.gameDirectory,name,mc.getMainRenderTarget(),
            message -> System.out.println("ALCONAUTICS_MACHINE_CHECK: "+message.getString()));
    }

    private static final class CleanRender extends net.createmod.ponder.foundation.ui.PonderUI {
        boolean light;
        CleanRender(net.createmod.ponder.foundation.PonderScene scene) { super(List.of(scene)); }
        @Override public void render(GuiGraphics g,int mouseX,int mouseY,float partial) {
            g.fillGradient(0,0,width,height,light?0xffe9eff2:0xff273b4c,light?0xffc9d6df:0xff101b25);
            g.pose().pushPose();
            boolean dry=Boolean.getBoolean("alconautics.renderDry");
            g.pose().translate(dry?-width*.17:0,height*.055,0);
            g.pose().translate(width/2.0,height/2.0,0);
            g.pose().scale(1.13f,1.13f,1.13f);
            g.pose().translate(-width/2.0,-height/2.0,0);
            renderScene(g,0,0,0,partial);
            g.pose().popPose();
            if(dry) DryRender.cards(g,font,width,height,light);
        }
    }
    private static final class DetailsPreview extends Screen {
        DetailsPreview() { super(Component.literal("Alconautics details check")); }
        @Override public void render(GuiGraphics g,int mx,int my,float partial) {
            g.fill(0,0,width,height,0xff303238);
            g.drawCenteredString(font,"Create: Alconautics 0.1.14",width/2,12,0xffffffff);
            g.renderComponentTooltip(font,machineTooltip,20,40);
            var drink=Content.DRINKS.get(new Drink(Drink.Kind.SUGAR,Drink.Variant.STRONG)).get();
            var lines=new java.util.ArrayList<Component>();lines.add(drink.getDefaultInstance().getHoverName());
            drink.appendHoverText(drink.getDefaultInstance(),net.minecraft.world.item.Item.TooltipContext.of(Minecraft.getInstance().level),lines,net.minecraft.world.item.TooltipFlag.NORMAL);
            g.renderComponentTooltip(font,lines,20,180);
            for(int i=0;i<2;i++) {
                var id=net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("alconautics","textures/mob_effect/"+(i==0?"growth":"shrinking")+".png");
                g.blit(id,width-70+i*25,180,0,0,16,16,16,16);
            }
        }
    }
    private static final class Preview extends Screen {
        Preview() { super(Component.literal("Alconautics model check")); }
        @Override public void render(GuiGraphics g,int mx,int my,float partial) {
            g.fill(0,0,width,height,0xff303238);
            g.drawCenteredString(font,"Create: Alconautics 0.1.2 — model check",width/2,12,0xffffffff);
            var items=List.of(Content.HEAD_ITEM.get().getDefaultInstance(),Content.COOLER_ITEM.get().getDefaultInstance(),Content.DRY_ITEM.get().getDefaultInstance(),
                Content.DRINKS.get(new Drink(Drink.Kind.SUGAR,Drink.Variant.NORMAL)).get().getDefaultInstance(),
                Content.DRINKS.get(new Drink(Drink.Kind.FRUIT,Drink.Variant.NORMAL)).get().getDefaultInstance(),
                Content.DRINKS.get(new Drink(Drink.Kind.VEGETABLE,Drink.Variant.NORMAL)).get().getDefaultInstance());
            for(int i=0;i<items.size();i++) {
                int x=width/2-120+(i%3)*100,y=height/2-85+(i/3)*95;
                g.pose().pushPose();g.pose().translate(x,y,0);g.pose().scale(3,3,3);g.renderItem(items.get(i),0,0);g.pose().popPose();
                g.drawCenteredString(font,items.get(i).getHoverName(),x+24,y+58,0xffeeeeee);
            }
        }
    }
}

