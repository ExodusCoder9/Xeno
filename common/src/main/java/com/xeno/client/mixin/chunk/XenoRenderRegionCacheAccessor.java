package com.xeno.client.mixin.chunk;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionCopy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderRegionCache.class)
public interface XenoRenderRegionCacheAccessor {
    @Accessor("sectionCopyCache")
    Long2ObjectMap<SectionCopy> xeno$getSectionCopyCache();
}
