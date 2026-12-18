package com.xeno.client.mixin.chunk;

import com.xeno.client.common.render.chunk.XenoSectionCopyCache;
import com.xeno.client.common.render.chunk.XenoSectionCopyExtension;
import com.xeno.client.common.render.chunk.XenoSectionCopyLifecycleExtension;
import net.minecraft.client.renderer.chunk.RenderRegionCache;
import net.minecraft.client.renderer.chunk.SectionCopy;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(RenderRegionCache.class)
public abstract class XenoRenderRegionCacheMixin {
    @Shadow
    private SectionCopy getSectionDataCopy(Level level, int sectionX, int sectionY, int sectionZ) {
        throw new AssertionError();
    }

    @Redirect(
        method = "createRegion",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/chunk/RenderRegionCache;getSectionDataCopy(Lnet/minecraft/world/level/Level;III)Lnet/minecraft/client/renderer/chunk/SectionCopy;"
        )
    )
    private SectionCopy xeno$reuseSectionCopy(
            RenderRegionCache instance,
            Level level,
            int sectionX,
            int sectionY,
            int sectionZ
    ) {
        SectionCopy cached = XenoSectionCopyCache.get(level, sectionX, sectionY, sectionZ);
        if (cached != null) {
            return cached;
        }
        SectionCopy created = ((XenoRenderRegionCacheMixin) (Object) instance).getSectionDataCopy(level, sectionX, sectionY, sectionZ);
        if (created != null) {
            ((XenoSectionCopyLifecycleExtension) created).xeno$retain();
            if (((XenoSectionCopyExtension) created).xeno$getBiomes() != null) {
                XenoSectionCopyCache.put(level, sectionX, sectionY, sectionZ, created);
            }
        }
        return created;
    }
}
