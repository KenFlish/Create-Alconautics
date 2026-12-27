package dev.alconautics.client;

import com.mojang.serialization.MapCodec;
import dev.alconautics.Alconautics;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** Reuses the installed Aeronautics animation frames and only changes their color and opacity. */
public final class MoonshineSpriteSource implements SpriteSource {
    static final ResourceLocation ID=ResourceLocation.fromNamespaceAndPath(Alconautics.ID,"moonshine_palette");
    static final SpriteSourceType TYPE=new SpriteSourceType(MapCodec.unit(new MoonshineSpriteSource()));

    @Override
    public void run(ResourceManager manager,Output output) {
        add(manager,output,"still");
        add(manager,output,"flow");
    }

    private void add(ResourceManager manager,Output output,String suffix) {
        var source=ResourceLocation.fromNamespaceAndPath("aeronautics","fluid/levitite_blend_"+suffix);
        var target=ResourceLocation.fromNamespaceAndPath(Alconautics.ID,"block/moonshine_"+suffix);
        manager.getResource(TEXTURE_ID_CONVERTER.idToFile(source)).ifPresent(resource ->
            output.add(target, loader -> loader.loadSprite(target,resource,(id,size,image,metadata) -> {
                for (int y=0;y<image.getHeight();y++) for (int x=0;x<image.getWidth();x++) {
                    int rgba=image.getPixelRGBA(x,y);
                    int luminance=(54*(rgba&255)+183*((rgba>>>8)&255)+19*((rgba>>>16)&255))>>>8;
                    int shade=Math.clamp(119+luminance*3/4,0,255);
                    int alpha=(rgba>>>24)*218/255;
                    image.setPixelRGBA(x,y,alpha<<24 | shade<<16 | shade<<8 | shade);
                }
                return new SpriteContents(id,size,image,metadata);
            }))
        );
    }

    @Override
    public SpriteSourceType type() {
        return TYPE;
    }
}
