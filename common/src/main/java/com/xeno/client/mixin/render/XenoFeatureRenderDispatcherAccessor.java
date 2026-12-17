package com.xeno.client.mixin.render;

import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.feature.FeatureRendererMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(FeatureRenderDispatcher.class)
public interface XenoFeatureRenderDispatcherAccessor {
    @Accessor("featureRenderers")
    FeatureRendererMap xeno$getFeatureRenderers();
}
