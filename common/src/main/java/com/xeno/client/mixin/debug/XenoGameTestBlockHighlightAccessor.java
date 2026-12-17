package com.xeno.client.mixin.debug;

import net.minecraft.client.renderer.debug.GameTestBlockHighlightRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(GameTestBlockHighlightRenderer.class)
public interface XenoGameTestBlockHighlightAccessor {
    @Accessor("markers")
    Map<?, ?> xeno$getMarkers();
}
