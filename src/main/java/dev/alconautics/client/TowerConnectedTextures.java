package dev.alconautics.client;

import com.simibubi.create.AllSpriteShifts;
import com.simibubi.create.content.fluids.tank.FluidTankCTBehaviour;
import com.simibubi.create.foundation.block.connected.AllCTTypes;
import com.simibubi.create.foundation.block.connected.CTSpriteShiftEntry;
import com.simibubi.create.foundation.block.connected.CTSpriteShifter;
import com.simibubi.create.foundation.block.connected.CTType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import dev.alconautics.TowerBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

final class TowerConnectedTextures extends FluidTankCTBehaviour {
    private static final ResourceLocation CONNECTED=texture("tower_copper_band_connected");
    private static final java.util.Map<ResourceLocation,CTSpriteShiftEntry> BANDS=new java.util.HashMap<>();
    static {
        for (String suffix:new String[]{"","_top","_middle","_bottom"}) {
            var sprite=texture("tower_copper_band"+suffix);
            BANDS.put(sprite,CTSpriteShifter.getCT(AllCTTypes.RECTANGLE,sprite,CONNECTED));
        }
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath("alconautics","block/"+name);
    }

    TowerConnectedTextures() {
        super(AllSpriteShifts.FLUID_TANK, AllSpriteShifts.FLUID_TANK_TOP, AllSpriteShifts.FLUID_TANK_INNER);
    }

    @Override public CTSpriteShiftEntry getShift(BlockState state, Direction face, TextureAtlasSprite sprite) {
        if (sprite!=null) {
            var bands=BANDS.get(sprite.contents().name());
            if (bands!=null) return bands;
        }
        return super.getShift(state,face,sprite);
    }

    @Override public CTType getDataType(BlockAndTintGetter level,BlockPos pos,BlockState state,Direction face) {
        return face.getAxis().isHorizontal()?AllCTTypes.RECTANGLE:super.getDataType(level,pos,state,face);
    }

    @Override public boolean connectsTo(BlockState state, BlockState neighbor, BlockAndTintGetter level,
            BlockPos pos, BlockPos other, Direction face) {
        return state.is(neighbor.getBlock()) && level.getBlockEntity(pos) instanceof TowerBE part
            && level.getBlockEntity(other) instanceof TowerBE adjacent && part.sameTower(adjacent);
    }
}
