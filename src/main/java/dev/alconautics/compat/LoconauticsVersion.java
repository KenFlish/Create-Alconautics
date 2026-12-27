package dev.alconautics.compat;

import net.neoforged.fml.ModList;

public final class LoconauticsVersion {
    public static boolean supported() {
        return ModList.get().getModContainerById("loconautics")
            .map(mod -> mod.getModInfo().getVersion().toString().equals("0.1.4BETA")).orElse(false);
    }

    private LoconauticsVersion() {}
}
