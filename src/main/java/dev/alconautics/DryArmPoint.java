package dev.alconautics;

import com.simibubi.create.api.registry.CreateRegistries;
import com.simibubi.create.content.kinetics.mechanicalArm.AllArmInteractionPointTypes.DepositOnlyArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class DryArmPoint extends ArmInteractionPointType {
    static void register(IEventBus bus) {
        var points=DeferredRegister.create(CreateRegistries.ARM_INTERACTION_POINT_TYPE,Alconautics.ID);
        points.register("dry_chamber",DryArmPoint::new);
        points.register(bus);
    }

    @Override public boolean canCreatePoint(Level level,BlockPos pos,BlockState state) {
        return state.is(Content.DRY.get());
    }

    @Override public ArmInteractionPoint createPoint(Level level,BlockPos pos,BlockState state) {
        return new DepositOnlyArmInteractionPoint(this,level,pos,state) {
            @Override protected Vec3 getInteractionPositionVector() {
                return Vec3.atCenterOf(pos).add(0,.375,0);
            }
        };
    }
}
