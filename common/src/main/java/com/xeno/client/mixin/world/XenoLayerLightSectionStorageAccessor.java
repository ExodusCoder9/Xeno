package com.xeno.client.mixin.world;

import net.minecraft.world.level.lighting.DataLayerStorageMap;
import net.minecraft.world.level.lighting.LayerLightSectionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LayerLightSectionStorage.class)
public interface XenoLayerLightSectionStorageAccessor {
    @Accessor("visibleSectionData")
    DataLayerStorageMap<?> xeno$getVisibleSectionData();
}
