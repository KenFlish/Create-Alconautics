package dev.alconautics.forge120;

import com.simibubi.create.api.registry.CreateBuiltInRegistries;
import net.minecraft.core.Registry;
import com.simibubi.create.content.kinetics.mechanicalArm.AllArmInteractionPointTypes.DepositOnlyArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPointType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

final class DryArmPoint extends ArmInteractionPointType {
    static void register() {
        Registry.register(CreateBuiltInRegistries.ARM_INTERACTION_POINT_TYPE, Alconautics.id("dry_chamber"), new DryArmPoint());
    }

    @Override public boolean canCreatePoint(Level level,BlockPos pos,BlockState state) {
        return state.is(Alconautics.DRY_CHAMBER.get());
    }

    @Override public ArmInteractionPoint createPoint(Level level,BlockPos pos,BlockState state) {
        return new DepositOnlyArmInteractionPoint(this,level,pos,state) {
            @Override protected Vec3 getInteractionPositionVector() {
                return Vec3.atCenterOf(pos).add(0,.375,0);
            }
        };
    }
}
