package dev.alconautics;

import net.minecraft.core.Direction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

@Mod(Alconautics.ID)
public final class Alconautics {
    public static final String ID = "alconautics";
    public Alconautics(IEventBus bus, ModContainer container) {
        Content.register(bus);
        DryArmPoint.register(bus);
        container.registerConfig(ModConfig.Type.SERVER, Config.SPEC);
        bus.addListener(this::capabilities);
        AlconauticsTab.register(bus);
        bus.addListener(this::foods);
        bus.addListener(this::commonSetup);
    }
    private void commonSetup(net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) {
        event.enqueueWork(() -> Content.VAPOUR.values().forEach(fluid ->
            com.simibubi.create.api.effect.OpenPipeEffectHandler.REGISTRY.register(fluid.source.get(),
                (level,area,stack) -> {
                    if (!(level instanceof net.minecraft.server.level.ServerLevel server)
                        || level.getGameTime()%6!=0) return;
                    var center=area.getCenter();
                    server.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                        center.x,center.y,center.z,2,.07,.06,.07,.025);
                })));
        event.enqueueWork(DrinkSpray::register);
        if(net.neoforged.fml.ModList.get().isLoaded("createbigcannons")) event.enqueueWork(dev.alconautics.compat.BigCannonsCompat::register);
    }
    private void foods(net.neoforged.neoforge.event.ModifyDefaultComponentsEvent event) {
        event.modify(net.minecraft.world.item.Items.SEA_PICKLE,builder -> builder.set(net.minecraft.core.component.DataComponents.FOOD,
            new net.minecraft.world.food.FoodProperties.Builder().nutrition(1).saturationModifier(.1f).alwaysEdible().build()));
    }
    private void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, Content.HEAD_BE.get(), (be, side) -> MachineBlock.isHeadOutlet(be.getBlockState(), side) ? be.outlet : null);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, Content.COOLER_BE.get(), (be, side) -> side == Direction.UP ? be.inlet : be.outlet);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Content.COOLER_BE.get(), (be, side) -> be.items);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK,Content.DRY_BE.get(),DryBE::port);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, Content.DRY_BE.get(), (be, side) -> be.items);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK,Content.TOWER_BE.get(),TowerBE::port);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK,Content.COIL_BE.get(),CoilBE::port);
    }
}
