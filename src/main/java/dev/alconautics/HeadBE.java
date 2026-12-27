package dev.alconautics;

import java.util.*;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.decoration.steamWhistle.WhistleBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public class HeadBE extends MachineBE {
    public final FluidTank steam = new FluidTank(1000) { protected void onContentsChanged() { setChanged(); } };
    public final Ports outlet = new Ports(steam,false);
    public int heat, danger;
    public boolean whistle, operating;
    public String status="empty";
    private int whistleTime, whistleBurst, normalBurners, superBurners;
    private double batchProgress;
    private PipeRoute route;
    private BlockPos whistlePos;
    private boolean primary, engine, wasBoiling;
    private long nextStructureCheck, nextRouteCheck, nextSteamWarning;
    public HeadBE(BlockPos pos,BlockState state) { super(Content.HEAD_BE.get(),pos,state); }
    protected HeadBE(net.minecraft.world.level.block.entity.BlockEntityType<?> type,BlockPos pos,BlockState state) {
        super(type,pos,state);
    }

    protected record Vessel(BlockPos origin,int width,int height,FluidTank mash,FluidTankBlockEntity createTank) {
        void update() { if (createTank!=null) createTank.notifyUpdate(); }
    }

    protected Vessel vessel() {
        var tank=tank();
        return tank==null?null:new Vessel(tank.getBlockPos(),tank.getWidth(),tank.getHeight(),tank.getTankInventory(),tank);
    }

    protected boolean isPrimary(Vessel vessel) { return find(vessel.createTank())==this; }

    public FluidTankBlockEntity tank() {
        if (level==null || !(level.getBlockEntity(worldPosition.below()) instanceof FluidTankBlockEntity part)) return null;
        var t=part.getControllerBE();
        return t!=null && worldPosition.getY()==t.getBlockPos().getY()+t.getHeight() ? t : null;
    }
    public static HeadBE find(FluidTankBlockEntity part) {
        if (part==null || part.getLevel()==null) return null;
        var t=part.getControllerBE(); if (t==null) return null;
        BlockPos top=t.getBlockPos().above(t.getHeight());
        for (int x=0;x<t.getWidth();x++) for (int z=0;z<t.getWidth();z++) {
            BlockPos p=top.offset(x,0,z);
            if (t.getLevel().hasChunkAt(p) && t.getLevel().getBlockEntity(p) instanceof HeadBE head) return head;
        }
        return null;
    }
    @Override public void tick() {
        super.tick();
        var t=vessel();
        if (level.isClientSide) {
            if(t!=null && t.createTank()!=null) t.createTank().boiler.gauge.chase(heat/2f,.15f,net.createmod.catnip.animation.LerpedFloat.Chaser.EXP);
            if(whistleBurst>0) whistleBurst--;
            return;
        }
        if (t==null) {
            nextStructureCheck=0;
            clearRoute();
            stop("tank");
            return;
        }
        long now=level.getGameTime();
        if (now>=nextStructureCheck) {
            nextStructureCheck=now+10;
            primary=isPrimary(t);
            if (primary) {
                readStructure(t);
                engine=hasEngine(t);
            }
        }
        if (!primary) { clearRoute(); stop("heads"); return; }
        var mash=t.mash();
        var kind=Content.mashKind(mash.getFluid().getFluid());
        boolean boiling=heat>0 && ((kind!=null && mash.getFluidAmount()>0) || !steam.isEmpty());
        if (boiling && !whistle) {
            danger+=heat;
            int limit=Config.BURST_TICKS.get()*2;
            if (danger>=limit) { rupture(t); return; }
            if (now>=nextSteamWarning) {
                float pressure=(float)danger/limit;
                nextSteamWarning=now+steamWarning(pressure);
            }
            if (now%8==0) changed();
        } else if (danger!=0) {
            if (danger>=Config.BURST_TICKS.get()/2 && level instanceof ServerLevel server) {
                ventSteam(server,9,.045);
                level.playSound(null,worldPosition,SoundEvents.FIRE_EXTINGUISH,SoundSource.BLOCKS,.45f,1.2f);
            }
            danger=0;
            nextSteamWarning=0;
            changed();
        }
        // Retain pressure while already-produced vapour can still be in the pipe network.
        // An apparatus which has never had a batch has no route to maintain.
        if (!(this instanceof TowerBE) && (boiling || route!=null)
            && (now>=nextRouteCheck || (boiling && !wasBoiling))) {
            var next=PipeRoute.scan(level,worldPosition);
            if (route!=null && route.valid() && (!next.valid() || !route.nodes().equals(next.nodes()))) {
                route.pressure(level,0);
            }
            route=next;
            if (route.valid()) route.pressure(level,32);
            nextRouteCheck=now+(boiling?10:40);
        }
        wasBoiling=boiling;
        if(heat==0) { stop("heat"); return; }
        if(kind==null) { stop(mash.isEmpty()?"empty":"wrong_fluid"); return; }
        if (engine) { stop("engine"); return; }
        boolean routed=route!=null && route.valid();
        if (!routed && !(this instanceof TowerBE)) {
            stop(route==null || route.valid()?"route":route.error());
            return;
        }
        var cooler=routed?route.cooler():null;
        if (cooler!=null && cooler.isRemoved()) cooler=null;
        var dry=routed?route.dry():null;
        if (dry!=null && dry.isRemoved()) dry=null;
        var variant=dry!=null && !dry.getBlockState().getValue(DryChamberBlock.INLINE)
            && dry.variant()!=Drink.Variant.NORMAL ? Drink.Variant.LONG : Drink.Variant.NORMAL;
        var drink=Drink.of(Drink.Kind.GRAIN,variant);
        boolean inlineDry=dry!=null && dry.getBlockState().getValue(DryChamberBlock.INLINE);
        var expected=inlineDry && dry.variant()!=Drink.Variant.NORMAL ? Drink.of(Drink.Kind.GRAIN,Drink.Variant.LONG) : drink;
        String problem=cooler==null?"":cooler.ready(expected);
        if(!problem.isEmpty()) { stop(problem); return; }
        var vapour=Content.VAPOUR.get(drink);
        if (mash.getFluidAmount()<100 || steam.getSpace()<100
            || (!steam.isEmpty() && steam.getFluid().getFluid()!=vapour.source.get())) {
            stop("buffer");
            return;
        }
        String runningStatus=whistle?"running":"no_whistle";
        if (!operating || !status.equals(runningStatus)) {
            operating=true;
            status=runningStatus;
            changed();
        }
        if (cooler!=null) cooler.keepOperating(worldPosition,expected);
        double rate=(double)normalBurners/Config.NORMAL_TICKS.get()+(double)superBurners/Config.SUPER_TICKS.get();
        batchProgress+=rate;
        if (batchProgress>=1-1e-9) {
            batchProgress=Math.max(0,batchProgress-1);
            mash.drain(100,FluidAction.EXECUTE);
            steam.fill(vapour.stack(100),FluidAction.EXECUTE);
            if (dry!=null && variant!=Drink.Variant.NORMAL) dry.pay(100);
            t.update(); changed();
        }
        if(whistle && --whistleTime<=0) { whistleTime=600+level.random.nextInt(601); whistleBurst=90; t.update(); changed(); }
        if(whistleBurst>0) {
            whistleBurst--;
            if(isWhistling() && whistleBurst%10==0 && level instanceof net.minecraft.server.level.ServerLevel server)
                server.sendParticles(new com.simibubi.create.content.kinetics.steamEngine.SteamJetParticleData(.25f),whistlePos.getX()+.5,whistlePos.getY()+.8,whistlePos.getZ()+.5,1,.025,.05,.025,.025);
        }
        if(level.getGameTime()%20==0) setChanged();
    }
    public float batchFraction() { return (float)batchProgress; }
    public int ticksToRupture() {
        if (danger<=0 || heat<=0 || whistle || !Config.SPEC.isLoaded()) return -1;
        return Math.max(0,(Config.BURST_TICKS.get()*2-danger+heat-1)/heat);
    }
    public boolean isWhistling() { return whistle && operating && (whistleBurst>60 || (whistleBurst>15 && whistleBurst<=45)); }
    private void stop(String why) { if(operating || !status.equals(why)) { operating=false; status=why; changed(); } }
    private void readStructure(Vessel t) {
        int previousHeat=heat;
        normalBurners=0;
        superBurners=0;
        whistle=false;
        whistlePos=worldPosition;
        for (int x=0;x<t.width();x++) for(int z=0;z<t.width();z++) {
            var state=level.getBlockState(t.origin().offset(x,-1,z));
            if(state.is(AllBlocks.BLAZE_BURNER.get())) {
                HeatLevel h=state.getValue(BlazeBurnerBlock.HEAT_LEVEL);
                if (h==HeatLevel.SEETHING) superBurners++;
                else if (h==HeatLevel.KINDLED || h==HeatLevel.FADING) normalBurners++;
            }
        }
        heat=superBurners>0?2:normalBurners>0?1:0;
        for(BlockPos p:positions(t)) for(Direction d:Direction.values()) {
            var state=level.getBlockState(p.relative(d));
            if(state.is(AllBlocks.STEAM_WHISTLE.get()) && WhistleBlock.getAttachedDirection(state).getOpposite()==d) { whistle=true; whistlePos=p.relative(d); }
        }
        if(t.createTank()!=null) {
            t.createTank().boiler.activeHeat=heat;
            t.createTank().boiler.passiveHeat=false;
            Arrays.fill(t.createTank().boiler.occludedDirections,false);
        }
        if(previousHeat!=heat) {
            t.update();
            changed();
        }
    }
    private boolean hasEngine(Vessel tank) {
        BlockPos origin=tank.origin();
        var cursor=new BlockPos.MutableBlockPos();
        int width=tank.width();
        for (int y=0;y<tank.height();y++) {
            for (int i=0;i<width;i++) {
                if (isEngine(cursor.setWithOffset(origin,-1,y,i))
                    || isEngine(cursor.setWithOffset(origin,width,y,i))
                    || isEngine(cursor.setWithOffset(origin,i,y,-1))
                    || isEngine(cursor.setWithOffset(origin,i,y,width))) return true;
            }
        }
        for (int x=0;x<width;x++) for (int z=0;z<width;z++) {
            if (isEngine(cursor.setWithOffset(origin,x,-1,z))
                || isEngine(cursor.setWithOffset(origin,x,tank.height(),z))) return true;
        }
        return false;
    }
    private boolean isEngine(BlockPos pos) {
        return level.getBlockState(pos).is(AllBlocks.STEAM_ENGINE.get());
    }

    protected void clearRoute() {
        if (route!=null && route.valid()) route.pressure(level,0);
        route=null;
        nextRouteCheck=0;
    }
    private static List<BlockPos> positions(Vessel t) {
        List<BlockPos> out=new ArrayList<>();
        for(int y=0;y<t.height();y++) for(int x=0;x<t.width();x++) for(int z=0;z<t.width();z++) out.add(t.origin().offset(x,y,z));
        return out;
    }
    protected Vec3 steamOutlet() {
        return Vec3.atBottomCenterOf(worldPosition).add(0,1.04,0);
    }

    private int steamWarning(float pressure) {
        if (pressure<.2f) return 10;
        if (level instanceof ServerLevel server) {
            ventSteam(server,2+(int)(pressure*7),.025+.06*pressure);
            if (pressure>=.72f) {
                var outlet=steamOutlet();
                server.sendParticles(new com.simibubi.create.content.kinetics.steamEngine.SteamJetParticleData(.25f+pressure*.18f),
                    outlet.x,outlet.y,outlet.z,pressure>.9f?3:1,.07,.025,.07,.045);
            }
            if (pressure>=.78f && level.random.nextInt(3)==0) {
                level.playSound(null,worldPosition,SoundEvents.COPPER_HIT,SoundSource.BLOCKS,.55f,.76f);
            }
        }
        if (pressure<.78f || level.random.nextInt(3)==0) {
            level.playSound(null,worldPosition,SoundEvents.FIRE_EXTINGUISH,SoundSource.BLOCKS,
                .18f+pressure*.42f,.85f+pressure*.45f);
        }
        return 34-(int)(pressure*30);
    }

    private void ventSteam(ServerLevel server,int amount,double spread) {
        Vec3 outlet=steamOutlet();
        for (int i=0;i<amount;i++) {
            double x=(server.random.nextDouble()-.5)*spread;
            double z=(server.random.nextDouble()-.5)*spread;
            double rise=.035+server.random.nextDouble()*spread;
            server.sendParticles(ParticleTypes.CLOUD,outlet.x+x,outlet.y,outlet.z+z,0,x,rise,z,1);
        }
    }

    protected void beforeRupture() {}

    private void rupture(Vessel t) {
        beforeRupture();
        BlockPos origin=t.origin();
        List<BlockPos> tankBlocks=positions(t);
        double width=t.width();
        if (route!=null) route.pressure(level,0);
        Vec3 center=new Vec3(origin.getX()+width/2,origin.getY()+t.height()*.5,origin.getZ()+width/2);
        level.explode(null,center.x,center.y,center.z,2.45f,Level.ExplosionInteraction.NONE);
        if (level instanceof ServerLevel server) {
            Vec3 outlet=steamOutlet();
            ventSteam(server,36,.29);
            server.sendParticles(ParticleTypes.POOF,outlet.x,outlet.y,outlet.z,28,.6,.26,.6,.17);
            server.sendParticles(new com.simibubi.create.content.kinetics.steamEngine.SteamJetParticleData(.45f),
                outlet.x,outlet.y,outlet.z,4,.18,.12,.18,.08);
            server.sendParticles(ParticleTypes.LARGE_SMOKE,center.x,center.y,center.z,24,
                width*.33,t.height()*.24,width*.33,.09);
            server.sendParticles(ParticleTypes.SMOKE,outlet.x,outlet.y,outlet.z,12,.23,.2,.23,.05);
            var fragments=new BlockParticleOption(ParticleTypes.BLOCK,AllBlocks.FLUID_TANK.getDefaultState());
            server.sendParticles(fragments,outlet.x,outlet.y-.29,outlet.z,25,.41,.2,.41,.18);
            level.playSound(null,worldPosition,SoundEvents.COPPER_BREAK,SoundSource.BLOCKS,1.2f,.68f);
            VapourCloud.spawn(server,center,4,240);
        }
        level.destroyBlock(worldPosition,true);
        for (BlockPos pos:tankBlocks) {
            if (level.getBlockState(pos).is(t.createTank()==null?Content.TOWER.get():AllBlocks.FLUID_TANK.get())) level.destroyBlock(pos,true);
        }
        if(level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOFIRETICK)) {
            int fires=0;
            for(BlockPos p:List.of(origin,origin.east(),origin.west(),origin.north(),origin.south())) {
                if(fires>=2) break;
                if(level.isEmptyBlock(p) && net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState().canSurvive(level,p)) {
                    level.setBlockAndUpdate(p,net.minecraft.world.level.block.Blocks.FIRE.defaultBlockState());fires++;
                }
            }
        }
    }
    @Override public void dropContents() { if(route!=null && !level.isClientSide) route.pressure(level,0); }
    @Override public boolean addToGoggleTooltip(List<Component> out,boolean sneaking) {
        var t=vessel();
        line(out,"status_header");
        float fraction=t==null?0:(float)t.mash().getFluidAmount()/t.mash().getCapacity();
        out.add(Component.literal("    ").append(Goggles.gauge("mash",Math.clamp((int)Math.ceil(fraction*3),0,3))));
        var kind=t==null?null:Content.mashKind(t.mash().getFluid().getFluid());
        out.add(Component.literal("    ").append(Goggles.gauge("heat",heat==0?0:heat+1)));
        out.add(Component.literal("    ").append(Component.translatable("tooltip.alconautics.kind_label").withStyle(net.minecraft.ChatFormatting.GRAY))
            .append(Component.translatable("kind.alconautics."+(kind==null?"none":kind.id())).withStyle(net.minecraft.ChatFormatting.WHITE)));
        out.add(Component.empty());
        out.add(Component.literal("    ").append(Component.translatable("status.alconautics."+status).withStyle(net.minecraft.ChatFormatting.GRAY)));
        return true;
    }
    private double legacyProgress(int ticks) {
        if (ticks<=0 || !Config.SPEC.isLoaded()) return 0;
        return Math.clamp((double)ticks/(heat==2?Config.SUPER_TICKS.get():Config.NORMAL_TICKS.get()),0,1);
    }
    @Override protected void write(CompoundTag tag,HolderLookup.Provider r,boolean packet) { super.write(tag,r,packet); tag.put("Steam",steam.writeToNBT(r,new CompoundTag())); tag.putDouble("BatchProgress",batchProgress); tag.putInt("Heat",heat); tag.putInt("Danger",danger); tag.putBoolean("Whistle",whistle); tag.putBoolean("Operating",operating); tag.putString("Status",status); tag.putInt("WhistleTime",whistleTime); tag.putInt("WhistleBurst",whistleBurst); }
    @Override protected void read(CompoundTag tag,HolderLookup.Provider r,boolean packet) { super.read(tag,r,packet); steam.readFromNBT(r,tag.getCompound("Steam")); heat=Math.clamp(tag.getInt("Heat"),0,2); batchProgress=tag.contains("BatchProgress")?Math.clamp(tag.getDouble("BatchProgress"),0,1):legacyProgress(tag.getInt("Progress")); danger=Math.max(0,tag.getInt("Danger")); whistle=tag.getBoolean("Whistle"); operating=tag.getBoolean("Operating"); status=tag.getString("Status"); if(status.isEmpty()) status="empty"; whistleTime=tag.getInt("WhistleTime"); whistleBurst=Math.clamp(tag.getInt("WhistleBurst"),0,90); }
}
