package dev.alconautics.mixin;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class OptionalBreweryMixins implements IMixinConfigPlugin {
    @Override public boolean shouldApplyMixin(String target,String mixin) {
        return FMLLoader.getLoadingModList().getModFileById("brewery")!=null;
    }
    @Override public void onLoad(String pkg) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> mine,Set<String> others) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String name,ClassNode target,String mixin,IMixinInfo info) {}
    @Override public void postApply(String name,ClassNode target,String mixin,IMixinInfo info) {}
}
